package cn.autoforged.into_dream.event;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 入梦状态的行为约束与可逆沙盒：
 * <ul>
 *   <li>入梦者并非无敌：来自其它玩家（PVP）的伤害被取消，但环境与生物伤害照常生效（会受伤甚至死亡）。</li>
 *   <li>PVP 双向排除：其它玩家不能攻击入梦者，入梦者也不能攻击其它玩家；对非玩家生物的战斗不受限。</li>
 *   <li>入梦者可自由破坏/放置方块、使用物品、战斗、拾取——入梦期间的世界改动会被记录，
 *       退出时由 {@link DreamStateManager} 还原（破坏/放置的方块、击杀生物、物品栏快照）。</li>
 *   <li>禁止丢弃物品（防退出还原时物品重复）。</li>
 *   <li>长按潜行（约 1 秒）退出入梦。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = IntoDream.MOD_ID)
public final class DreamProtectionEvents {

    private static final int SNEAK_EXIT_TICKS = 20;
    private static final Map<UUID, Integer> SNEAK_TICKS = new HashMap<>();

    private DreamProtectionEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) {
            return;
        }
        Player player = event.player;
        if (DreamStateManager.isDreaming(player)) {
            if (player.isShiftKeyDown()) {
                int count = SNEAK_TICKS.compute(player.getUUID(), (uuid, v) -> v == null ? 1 : v + 1);
                if (count >= SNEAK_EXIT_TICKS) {
                    SNEAK_TICKS.remove(player.getUUID());
                    if (player instanceof ServerPlayer serverPlayer) {
                        DreamStateManager.exitDream(serverPlayer);
                    }
                }
            } else {
                SNEAK_TICKS.remove(player.getUUID());
            }
        } else {
            SNEAK_TICKS.remove(player.getUUID());
        }
    }

    // ---------------- PVP 双向排除（非玩家伤害照常，入梦者不再无敌） ----------------

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        LivingEntity target = event.getEntity();
        boolean targetDreaming = target instanceof Player tp && DreamStateManager.isDreaming(tp);
        if (targetDreaming) {
            // 入梦者受伤：仅来自其它玩家的攻击被取消（PVP 保护）；环境/生物伤害放行。
            if (event.getSource().getEntity() instanceof Player) {
                event.setCanceled(true);
            }
        } else if (target instanceof Player && event.getSource().getEntity() instanceof Player attacker) {
            // 入梦者攻击其它玩家：取消（PVP 双向，入梦者也不能打玩家）。
            if (DreamStateManager.isDreaming(attacker)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        LivingEntity target = event.getEntity();
        boolean targetDreaming = target instanceof Player tp && DreamStateManager.isDreaming(tp);
        if (targetDreaming) {
            if (event.getSource().getEntity() instanceof Player) {
                event.setCanceled(true);
            }
        } else if (target instanceof Player && event.getSource().getEntity() instanceof Player attacker) {
            if (DreamStateManager.isDreaming(attacker)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        // 入梦者允许近战打生物；仅对其它玩家禁止（配合 LivingAttack 的双向取消）。
        if (event.getTarget() instanceof Player
                && DreamStateManager.isDreaming(event.getEntity())
                && !event.getEntity().level().isClientSide) {
            event.setCanceled(true);
        }
    }

    // ---------------- 方块改动记录（入梦者可破坏/放置，退出时还原） ----------------

    @SubscribeEvent
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (player == null || player.level().isClientSide || !DreamStateManager.isDreaming(player)) {
            return;
        }
        // BreakEvent 在方块移除前触发，此刻的方块态即“被破坏前的原状”。
        DreamStateManager.logBlockChange(player, event.getPos(), event.getState());
    }

    @SubscribeEvent
    public static void onPlaceBlock(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!DreamStateManager.isDreaming(player)) {
            return;
        }
        // BlockSnapshot 的 replacedBlock 即放置前被替换掉的原方块态。
        DreamStateManager.logBlockChange(player, event.getPos(), event.getBlockSnapshot().getReplacedBlock());
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        Player player = event.getPlayer();
        if (player != null && DreamStateManager.isDreaming(player)) {
            event.setCanceled(true);
        }
    }
}
