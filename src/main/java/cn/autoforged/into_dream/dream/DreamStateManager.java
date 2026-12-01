package cn.autoforged.into_dream.dream;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.capability.IDreamEnergy;
import cn.autoforged.into_dream.capability.ModCapabilities;
import cn.autoforged.into_dream.item.MemoryStarItem;
import cn.autoforged.into_dream.network.ModMessages;
import cn.autoforged.into_dream.network.packet.DreamStateSyncPacket;
import cn.autoforged.into_dream.network.packet.OpenDreamGuiPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 入梦状态的服务端管理：入梦/退出、能量结算、入梦 GUI 挂起交互、物品栏快照与入梦死亡记录。
 *
 * <p>设计假设（规格冲突的取舍记录）：入梦采用“站位”状态而非躺床睡眠。入梦期间玩家是“可逆沙盒”：
 * 仍会被环境/生物伤害（仅其他玩家无法攻击），可自由破坏/放置方块、使用物品、战斗，
 * 但物品栏被持续快照——退出入梦时按快照整体还原（覆盖工具耐久与物品消耗/拾取），
 * 并还原入梦期间破坏/放置的方块与击杀的生物，随后把玩家传送回出生点。右键床/重生锚或长按潜行退出。
 * 入梦不推进时间；GUI 中“否”在夜晚时才会落到原版睡觉。
 *
 * <p>还原属于“尽力而为”近似（见 PROJECT_STATE 未验证清单）：被破坏容器的内容物、掉落物等
 * 不追踪；击杀还原通过在退出时按快照重建实体副本实现，掉落物不回收。
 */
public final class DreamStateManager {

    private static final long PENDING_TTL_TICKS = 15 * 20L;

    /** 打开入梦 GUI 时挂起的交互（用于之后解析“是/否”指向的目标）。 */
    private record PendingChoice(BlockPos pos, boolean isBed, long gameTime) {
    }

    /** 入梦期间死亡的信息。 */
    public record DreamDeath(ServerLevel level, BlockPos pos, boolean outOfWorld) {
    }

    /** 用入梦杖入梦时记录的返回落点（原用杖位置）。 */
    private record RodReturn(ResourceKey<Level> dimension, BlockPos pos) {
    }

    /** 入梦期间被（入梦玩家）击杀的生物快照，退出时据此重建。 */
    private record KilledMobRecord(ResourceKey<Level> dimension, CompoundTag data) {
    }

    private static final Map<UUID, PendingChoice> PENDING = new HashMap<>();
    private static final Map<UUID, DreamDeath> DIED_DREAMING = new HashMap<>();
    private static final Map<UUID, Boolean> IN_PLACE_CHOICE = new HashMap<>();
    /** 入梦时物品栏快照：退出入梦时整体还原（覆盖耐久/数量/拾取变化）。 */
    private static final Map<UUID, FrozenInventory> FROZEN = new HashMap<>();
    /** 入梦期间被破坏/放置过的方块位置 -> 应还原到的原状（首个改动优先，先到先记）。 */
    private static final Map<UUID, Map<BlockPos, BlockState>> BLOCK_LOG = new HashMap<>();
    /** 入梦期间被入梦玩家击杀、退出时需重建的生物快照。 */
    private static final Map<UUID, List<KilledMobRecord>> KILLED_MOBS = new HashMap<>();
    /** 用入梦杖入梦时记录的原用杖位置；入梦杖退出（右键/下蹲）回到此处，而非出生点。 */
    private static final Map<UUID, RodReturn> ROD_RETURN = new HashMap<>();

    private DreamStateManager() {
    }

    public static boolean isDreaming(Player player) {
        return player.getCapability(ModCapabilities.DREAM_ENERGY)
                .map(IDreamEnergy::isDreaming).orElse(false);
    }

    // ---------------- 入梦 GUI 触发 ----------------

    /** 服务端判定通过后打开发放入梦 GUI 包并挂起本次交互。 */
    public static void openDreamGui(ServerPlayer player, BlockPos pos, boolean isBed) {
        PENDING.put(player.getUUID(), new PendingChoice(pos, isBed, player.level().getGameTime()));
        IDreamEnergy energy = player.getCapability(ModCapabilities.DREAM_ENERGY).orElse(null);
        int value = energy != null ? energy.getEnergy() : 0;
        ModMessages.sendToPlayer(new OpenDreamGuiPacket(value), player);
    }

    /** 收到 GUI 的“是/否”选择后处理。 */
    public static void handleDreamChoice(ServerPlayer player, boolean enterDream) {
        PendingChoice pending = PENDING.remove(player.getUUID());
        if (pending == null) {
            return;
        }
        long age = player.level().getGameTime() - pending.gameTime;
        if (age > PENDING_TTL_TICKS) {
            return;
        }
        if (enterDream) {
            enterDream(player);
        } else if (pending.isBed()) {
            // “否”：落到原版睡觉逻辑。夜晚会正常睡觉；白天（NOT_POSSIBLE_NOW）静默关闭 GUI，不打扰。
            player.startSleepInBed(pending.pos()).ifLeft(problem -> {
                if (problem != Player.BedSleepingProblem.NOT_POSSIBLE_NOW && problem.getMessage() != null) {
                    player.displayClientMessage(problem.getMessage(), true);
                }
            });
        }
        // “否” + 非床（下界重生锚）：直接关闭 GUI，不做任何事。
    }

    // ---------------- 入梦 / 退出 ----------------

    /** 尝试进入入梦状态：入梦本身不消耗能量，直接进入（能量仅在死亡时扣除）。 */
    public static void enterDream(ServerPlayer player) {
        if (isDreaming(player) || player.isSleeping()) {
            return;
        }
        IDreamEnergy energy = player.getCapability(ModCapabilities.DREAM_ENERGY).orElse(null);
        if (energy == null) {
            return;
        }
        energy.setDreaming(true);
        FROZEN.put(player.getUUID(), FrozenInventory.capture(player));
        broadcastDreamState(player, true);
        player.displayClientMessage(Component.translatable("message." + IntoDream.MOD_ID + ".dream_entered",
                energy.getEnergy()), true);
    }

    /**
     * 用入梦杖直接入梦（无 GUI）：记录用杖时所在的维度与位置作为返回点。
     * 该入梦退出（入梦杖再次右键 / 下蹲 / 其它退出路径）会回到此处，而非出生点。
     */
    public static void enterDreamAtRod(ServerPlayer player) {
        ROD_RETURN.put(player.getUUID(), new RodReturn(player.level().dimension(), player.blockPosition()));
        enterDream(player);
    }

    /** 退出入梦状态：还原入梦期间的一切改动、回到记录的原点（入梦杖）或出生点并广播。 */
    public static void exitDream(ServerPlayer player) {
        if (!isDreaming(player)) {
            return;
        }
        UUID uuid = player.getUUID();
        RodReturn rodReturn = ROD_RETURN.remove(uuid);
        // 还原入梦期间世界改动与物品栏快照。
        revertDreamWorld(player);
        player.getCapability(ModCapabilities.DREAM_ENERGY).ifPresent(cap -> cap.setDreaming(false));
        broadcastDreamState(player, false);
        // 用入梦杖入梦 → 回到原用杖位置；普通（床/锚）入梦 → 回出生点。
        if (rodReturn != null) {
            returnToOrigin(player, rodReturn);
        } else {
            returnToSpawn(player);
        }
        player.displayClientMessage(Component.translatable("message." + IntoDream.MOD_ID + ".dream_exited"), true);
    }

    /** 登出清理：还原入梦期间改动（不广播，玩家已不在线），丢弃所有挂起记录。 */
    public static void onPlayerLogout(ServerPlayer player) {
        UUID uuid = player.getUUID();
        // 若仍处于入梦（被踢/断线等），世界改动不能残留，先还原。
        revertDreamWorld(player);
        player.getCapability(ModCapabilities.DREAM_ENERGY).ifPresent(cap -> cap.setDreaming(false));
        FROZEN.remove(uuid);
        PENDING.remove(uuid);
        DIED_DREAMING.remove(uuid);
        IN_PLACE_CHOICE.remove(uuid);
        ROD_RETURN.remove(uuid);
    }

    private static void broadcastDreamState(ServerPlayer target, boolean dreaming) {
        ModMessages.sendToTrackingEntityAndSelf(new DreamStateSyncPacket(target.getUUID(), dreaming), target);
    }

    // ---------------- 入梦期间的改动记录与还原 ----------------

    /**
     * 记录一次入梦玩家对某方块的改动，用于退出时还原。
     *
     * <p>首个改动先到先记：破坏时由 BreakEvent（方块尚在）传入被破坏方块的旧态；
     * 放置时由 EntityPlaceEvent 的 BlockSnapshot 传入被替换前的方块态。
     * 同一位置后续改动不再覆盖首次记录，保证最终还原到“入梦前”的原状。
     */
    public static void logBlockChange(Player player, BlockPos pos, BlockState originalState) {
        if (player == null || player.level().isClientSide || !isDreaming(player) || originalState == null) {
            return;
        }
        BLOCK_LOG.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).putIfAbsent(pos, originalState);
    }

    /** 记录一个被入梦玩家击杀的非玩家生物，退出时重建。 */
    public static void logKilledMob(ServerPlayer killer, LivingEntity victim) {
        if (victim == null || killer == null || killer.level().isClientSide || !isDreaming(killer)) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        if (!victim.save(tag)) {
            // 乘客等无法带 id 保存：补 id 用 saveWithoutId 兜底。
            tag = victim.saveWithoutId(new CompoundTag());
            tag.putString("id", EntityType.getKey(victim.getType()).toString());
        }
        KILLED_MOBS.computeIfAbsent(killer.getUUID(), k -> new ArrayList<>())
                .add(new KilledMobRecord(victim.level().dimension(), tag));
    }

    /** 把玩家传回出生点（床/重生锚设置的出生点，否则为世界出生点）。退出入梦后调用。 */
    private static void returnToSpawn(ServerPlayer player) {
        if (player.level().isClientSide) {
            return;
        }
        ResourceKey<Level> respawnDim = player.getRespawnDimension();
        ServerLevel level = player.server.getLevel(respawnDim);
        if (level != null && player.getRespawnPosition() != null) {
            // pRespawnAfterWinningTheGame=true 以免空手退出时消耗重生锚能量。
            Optional<Vec3> target = Player.findRespawnPositionAndUseSpawnBlock(
                    level, player.getRespawnPosition(), player.getRespawnAngle(), player.isRespawnForced(), true);
            if (target.isPresent()) {
                Vec3 v = target.get();
                player.teleportTo(level, v.x, v.y, v.z, player.getYRot(), player.getXRot());
                return;
            }
        }
        // 无有效出生点（未设床/锚，或出生点被遮挡/维度未加载）→ 世界出生点。
        ServerLevel overworld = player.server.overworld();
        Vec3 ws = Vec3.atBottomCenterOf(overworld.getSharedSpawnPos());
        player.teleportTo(overworld, ws.x, ws.y, ws.z, player.getYRot(), player.getXRot());
    }

    /** 把玩家传送回用入梦杖入梦时的原位置（找到脚下首个无碰撞的落点）。 */
    private static void returnToOrigin(ServerPlayer player, RodReturn origin) {
        if (player.level().isClientSide) {
            return;
        }
        ServerLevel level = player.server.getLevel(origin.dimension());
        if (level == null) {
            returnToSpawn(player);
            return;
        }
        BlockPos pos = origin.pos();
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        // 从记录高度向上找到首个不碰撞的落点（该处本来能站，通常立即命中）。
        while (y < level.getMaxBuildHeight() && !level.noCollision(player.getBoundingBox().move(x, y, z))) {
            y += 1.0;
        }
        player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
    }

    /**
     * 还原入梦期间对该玩家记录的所有世界改动（方块位置恢复 + 击杀生物重建 + 物品栏快照还原），
     * 并清除对应记录。仅在真正离开入梦（退出/登出）时调用。
     */
    private static void revertDreamWorld(ServerPlayer player) {
        revertWorldAndMobs(player);
        UUID uuid = player.getUUID();
        FrozenInventory frozen = FROZEN.remove(uuid);
        if (frozen != null) {
            // 记忆之星：入梦开始就带着星的话，醒来时把本次新获得的物品保存进星里，
            // 消耗掉的物品不补回，工具耐久仍按快照还原。没有星则维持整档还原。
            int starSlot = frozen.containsMemoryStar() ? findMemoryStarSlot(player) : -1;
            if (starSlot >= 0) {
                frozen.restoreWithMemoryStar(player, starSlot);
                player.getInventory().setChanged();
            } else {
                frozen.restore(player);
            }
        }
    }

    /** 返回玩家物品栏中第一颗记忆之星所在槽位，找不到返回 -1。 */
    private static int findMemoryStarSlot(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof MemoryStarItem) {
                return i;
            }
        }
        return -1;
    }

    /** 只还原方块与击杀生物，不还原物品栏（由调用方决定是否调用 {@link #revertDreamWorld}）。 */
    private static void revertWorldAndMobs(ServerPlayer player) {
        UUID uuid = player.getUUID();

        Map<BlockPos, BlockState> blocks = BLOCK_LOG.remove(uuid);
        if (blocks != null && !player.level().isClientSide) {
            ServerLevel level = player.serverLevel();
            for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), 3);
            }
        }

        List<KilledMobRecord> mobs = KILLED_MOBS.remove(uuid);
        if (mobs != null) {
            for (KilledMobRecord record : mobs) {
                ServerLevel level = player.server.getLevel(record.dimension());
                if (level == null || level.isClientSide) {
                    continue;
                }
                CompoundTag data = record.data().copy();
                data.remove("UUID"); // 旧实体已移除，避免同 UUID 冲突，改分配新 UUID。
                EntityType.create(data, level).ifPresent(entity -> {
                    if (entity instanceof LivingEntity living && !living.isAlive()) {
                        living.setHealth(living.getMaxHealth());
                    }
                    level.addFreshEntity(entity);
                });
            }
        }
    }

    /** 丢弃物品栏快照（死亡离梦时，还原会把掉落物重复给玩家，故只丢弃不还原）。 */
    private static void discardInventorySnapshot(UUID uuid) {
        FROZEN.remove(uuid);
    }

    // ---------------- 入梦死亡 ----------------

    public static boolean isPendingDeath(UUID uuid) {
        return DIED_DREAMING.containsKey(uuid);
    }

    public static void recordDeath(ServerPlayer player, boolean outOfWorld) {
        DIED_DREAMING.put(player.getUUID(), new DreamDeath(player.serverLevel(), player.blockPosition(), outOfWorld));
    }

    /** 记录客户端选择的复活方式。 */
    public static void registerInPlaceChoice(ServerPlayer player, boolean inPlace) {
        IN_PLACE_CHOICE.put(player.getUUID(), inPlace);
    }

    /** 入梦者死亡在虚空等无法原位复活的位置。 */
    public static boolean dreamDeathWasOutOfWorld(UUID uuid) {
        DreamDeath death = DIED_DREAMING.get(uuid);
        return death != null && death.outOfWorld();
    }

    /**
     * 在服务端复活流程彻底完成后收尾：决定“原位入梦重生”还是“退出并回重生点”，
     * 必要时传送回死亡位置、恢复冻结快照并广播梦境状态。在 PlayerRespawnEvent 中调用。
     */
    public static void finishRespawn(ServerPlayer newPlayer) {
        UUID uuid = newPlayer.getUUID();
        DreamDeath death = DIED_DREAMING.remove(uuid);
        Boolean inPlace = IN_PLACE_CHOICE.remove(uuid);
        if (death == null) {
            return;
        }
        boolean respawnInDream = inPlace != null && inPlace && !death.outOfWorld();
        if (respawnInDream) {
            ServerLevel deathLevel = death.level();
            if (deathLevel != null && !deathLevel.isClientSide) {
                BlockPos pos = death.pos();
                double x = pos.getX() + 0.5;
                double y = pos.getY();
                double z = pos.getZ() + 0.5;
                while (y < deathLevel.getMaxBuildHeight() && !deathLevel.noCollision(newPlayer.getBoundingBox().move(x, y, z))) {
                    y += 1.0;
                }
                newPlayer.teleportTo(deathLevel, x, y, z, newPlayer.getYRot(), newPlayer.getXRot());
            }
            newPlayer.getCapability(ModCapabilities.DREAM_ENERGY).ifPresent(cap -> cap.setDreaming(true));
            FROZEN.put(uuid, FrozenInventory.capture(newPlayer));
            broadcastDreamState(newPlayer, true);
            newPlayer.displayClientMessage(Component.translatable("message." + IntoDream.MOD_ID + ".dream_entered",
                    newPlayer.getCapability(ModCapabilities.DREAM_ENERGY).map(IDreamEnergy::getEnergy).orElse(0)), true);
        } else {
            // 选择“退出梦境”：还原入梦期间的世界改动（方块/生物）。
            // 物品栏快照不还原——死亡已把原物品掉落在死亡点，直接还原会造成重复。
            revertWorldAndMobs(newPlayer);
            discardInventorySnapshot(uuid);
            ROD_RETURN.remove(uuid);
            newPlayer.getCapability(ModCapabilities.DREAM_ENERGY).ifPresent(cap -> cap.setDreaming(false));
            broadcastDreamState(newPlayer, false);
            if (death.outOfWorld()) {
                newPlayer.displayClientMessage(
                        Component.translatable("message." + IntoDream.MOD_ID + ".dream_void_respawn"), true);
            }
        }
    }

    // ---------------- 登录时清理（防服务器崩溃残留） ----------------

    public static void onPlayerLogin(ServerPlayer player) {
        UUID uuid = player.getUUID();
        IN_PLACE_CHOICE.remove(uuid);
        DIED_DREAMING.remove(uuid);
        PENDING.remove(uuid);
        FROZEN.remove(uuid);
        BLOCK_LOG.remove(uuid);
        KILLED_MOBS.remove(uuid);
        ROD_RETURN.remove(uuid);
        player.getCapability(ModCapabilities.DREAM_ENERGY).ifPresent(cap -> cap.setDreaming(false));
        broadcastDreamState(player, false);
        // 玩家中途加入时，把他人的“已在入梦”状态补发一份，保证淡蓝光效对晚加入者同样可见。
        for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
            if (other != player && isDreaming(other)) {
                ModMessages.sendToPlayer(new DreamStateSyncPacket(other.getUUID(), true), player);
            }
        }
    }
}
