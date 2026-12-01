package cn.autoforged.into_dream.client;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.client.screen.DreamDeathScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 客户端 FORGE 总线事件：把入梦死亡的死亡界面替换成“原位/退出”二选一，并在复活后关闭。 */
@Mod.EventBusSubscriber(modid = IntoDream.MOD_ID, value = Dist.CLIENT)
public final class ClientForgeEvents {

    private ClientForgeEvents() {
    }

    @SubscribeEvent
    public static void onScreenOpen(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof DeathScreen)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player != null && DreamClientData.isDreaming(player.getUUID())) {
            event.setNewScreen(new DreamDeathScreen());
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof DreamDeathScreen
                && minecraft.player != null
                && minecraft.player.isAlive()) {
            // 服务端已完成复活，关闭自定义死亡界面。
            minecraft.setScreen(null);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        DreamClientData.clear();
    }
}
