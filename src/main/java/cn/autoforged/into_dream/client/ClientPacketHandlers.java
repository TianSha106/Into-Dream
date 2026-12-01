package cn.autoforged.into_dream.client;

import cn.autoforged.into_dream.client.screen.DreamScreen;
import cn.autoforged.into_dream.network.packet.DreamStateSyncPacket;
import cn.autoforged.into_dream.network.packet.OpenDreamGuiPacket;
import net.minecraft.client.Minecraft;

/** 客户端侧网络包处理器（仅 Dist.CLIENT 加载）。 */
public final class ClientPacketHandlers {

    private ClientPacketHandlers() {
    }

    public static void openDreamGui(OpenDreamGuiPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.isDeadOrDying()) {
            return;
        }
        // 仅当当前没有界面时打开，避免叠层。
        if (minecraft.screen == null) {
            minecraft.setScreen(new DreamScreen(packet.getEnergy()));
        }
    }

    public static void syncDreamState(DreamStateSyncPacket packet) {
        DreamClientData.setDreaming(packet.getPlayerId(), packet.isDreaming());
    }
}
