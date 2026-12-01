package cn.autoforged.into_dream.network.packet;

import cn.autoforged.into_dream.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 通知客户端打开入梦 GUI，携带当前能量值用于左上角展示。 */
public class OpenDreamGuiPacket {

    private final int energy;

    public OpenDreamGuiPacket(int energy) {
        this.energy = energy;
    }

    public OpenDreamGuiPacket(FriendlyByteBuf buf) {
        this.energy = buf.readInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(this.energy);
    }

    public int getEnergy() {
        return this.energy;
    }

    public boolean handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientPacketHandlers.openDreamGui(this)));
        ctx.setPacketHandled(true);
        return true;
    }
}
