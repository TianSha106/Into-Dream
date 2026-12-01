package cn.autoforged.into_dream.network.packet;

import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 入梦 GUI 选择：true=入梦，false=否。 */
public class DreamChoicePacket {

    private final boolean dream;

    public DreamChoicePacket(boolean dream) {
        this.dream = dream;
    }

    public DreamChoicePacket(FriendlyByteBuf buf) {
        this.dream = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(this.dream);
    }

    public boolean handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                DreamStateManager.handleDreamChoice(sender, this.dream);
            }
        });
        ctx.setPacketHandled(true);
        return true;
    }
}
