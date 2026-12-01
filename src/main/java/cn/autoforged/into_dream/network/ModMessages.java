package cn.autoforged.into_dream.network;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.network.packet.DreamChoicePacket;
import cn.autoforged.into_dream.network.packet.DreamStateSyncPacket;
import cn.autoforged.into_dream.network.packet.OpenDreamGuiPacket;
import cn.autoforged.into_dream.network.packet.RespawnChoicePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModMessages {

    public static final String PROTOCOL_VERSION = "1";

    private static SimpleChannel channel;
    private static int nextId = 0;

    private ModMessages() {
    }

    private static int nextId() {
        return nextId++;
    }

    public static void register() {
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(IntoDream.MOD_ID, "main"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals);

        // 客户端 -> 服务端
        channel.messageBuilder(DreamChoicePacket.class, nextId(), NetworkDirection.PLAY_TO_SERVER)
                .encoder(DreamChoicePacket::encode)
                .decoder(DreamChoicePacket::new)
                .consumerMainThread(DreamChoicePacket::handle)
                .add();
        channel.messageBuilder(RespawnChoicePacket.class, nextId(), NetworkDirection.PLAY_TO_SERVER)
                .encoder(RespawnChoicePacket::encode)
                .decoder(RespawnChoicePacket::new)
                .consumerMainThread(RespawnChoicePacket::handle)
                .add();
        // 服务端 -> 客户端
        channel.messageBuilder(OpenDreamGuiPacket.class, nextId(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenDreamGuiPacket::encode)
                .decoder(OpenDreamGuiPacket::new)
                .consumerMainThread(OpenDreamGuiPacket::handle)
                .add();
        channel.messageBuilder(DreamStateSyncPacket.class, nextId(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DreamStateSyncPacket::encode)
                .decoder(DreamStateSyncPacket::new)
                .consumerMainThread(DreamStateSyncPacket::handle)
                .add();
    }

    public static <MSG> void sendToServer(MSG message) {
        if (channel != null) {
            channel.sendToServer(message);
        }
    }

    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        if (channel != null && player.connection != null) {
            channel.send(PacketDistributor.PLAYER.with(() -> player), message);
        }
    }

    public static <MSG> void sendToTrackingEntityAndSelf(MSG message, net.minecraft.world.entity.Entity target) {
        if (channel != null) {
            channel.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> target), message);
        }
    }
}
