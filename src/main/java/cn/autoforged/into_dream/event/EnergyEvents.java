package cn.autoforged.into_dream.event;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.capability.ModCapabilities;
import cn.autoforged.into_dream.capability.PlayerEnergyProvider;
import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 能量系统的实体生命周期处理：给玩家挂能量 capability、死亡重生时拷贝能量并扣除死亡惩罚、
 * 登录清理入梦残留状态、登出时退出入梦。
 */
@Mod.EventBusSubscriber(modid = IntoDream.MOD_ID)
public final class EnergyEvents {

    private static final ResourceLocation DREAM_ENERGY_KEY = new ResourceLocation(IntoDream.MOD_ID, "dream_energy");

    private EnergyEvents() {
    }

    @SubscribeEvent
    public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(DREAM_ENERGY_KEY, new PlayerEnergyProvider());
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        Player oldPlayer = event.getOriginal();
        Player newPlayer = event.getEntity();
        oldPlayer.reviveCaps();
        try {
            oldPlayer.getCapability(ModCapabilities.DREAM_ENERGY).ifPresent(oldCap ->
                    newPlayer.getCapability(ModCapabilities.DREAM_ENERGY).ifPresent(newCap -> {
                        int penalty = event.isWasDeath() ? IntoDream.DEATH_ENERGY_LOSS : 0;
                        newCap.setEnergy(Math.max(0, oldCap.getEnergy() - penalty));
                    }));
        } finally {
            oldPlayer.invalidateCaps();
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            DreamStateManager.onPlayerLogin(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            DreamStateManager.onPlayerLogout(serverPlayer);
        }
    }
}
