package cn.autoforged.into_dream.event;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 入梦死亡的登记与复活流程：入梦期间死亡记录死亡地点与是否虚空；
 * 复活完成后根据玩家选择执行“原位入梦重生”或“退出并回重生点”。
 * 同时登记入梦玩家击杀的非玩家生物，供退出入梦时重建（可逆沙盒）。
 */
@Mod.EventBusSubscriber(modid = IntoDream.MOD_ID)
public final class DreamDeathEvents {

    private DreamDeathEvents() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            // 入梦玩家本人死亡：登记死亡点供复活二选一。
            if (DreamStateManager.isDreaming(player)) {
                boolean outOfWorld = "outOfWorld".equals(event.getSource().getMsgId());
                DreamStateManager.recordDeath(player, outOfWorld);
            }
        } else if (event.getSource().getEntity() instanceof ServerPlayer killer
                && !(event.getEntity() instanceof Player)) {
            // 入梦玩家击杀非玩家生物：记录快照，退出时重建还原。
            // LivingDeathEvent 的 entity 本来就是 LivingEntity，直接使用即可。
            if (DreamStateManager.isDreaming(killer)) {
                DreamStateManager.logKilledMob(killer, event.getEntity());
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            DreamStateManager.finishRespawn(serverPlayer);
        }
    }
}
