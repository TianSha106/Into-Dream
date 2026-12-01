package cn.autoforged.into_dream.network.packet;

import cn.autoforged.into_dream.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** 广播某个玩家的入梦状态（供淡蓝光效与入梦 GUI/死亡界面判断）。 */
public class DreamStateSyncPacket {

    private final UUID playerId;
    private final boolean dreaming;

    public DreamStateSyncPacket(UUID playerId, boolean dreaming) {
        this.playerId = playerId;
        this.dreaming = dreaming;
    }

    public DreamStateSyncPacket(FriendlyByteBuf buf) {
        this.playerId = buf.readUUID();
        this.dreaming = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.playerId);
        buf.writeBoolean(this.dreaming);
    }

    public UUID getPlayerId() {
        return this.playerId;
    }

    public boolean isDreaming() {
        return this.dreaming;
    }

    public boolean handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientPacketHandlers.syncDreamState(this)));
        ctx.setPacketHandled(true);
        return true;
    }
}
