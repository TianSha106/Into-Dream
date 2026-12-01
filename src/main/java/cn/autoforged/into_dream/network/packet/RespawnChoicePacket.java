package cn.autoforged.into_dream.network.packet;

import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 入梦死亡后的复活方式选择：true=原位入梦重生，false=退出并回重生点。 */
public class RespawnChoicePacket {

    private final boolean inPlace;

    public RespawnChoicePacket(boolean inPlace) {
        this.inPlace = inPlace;
    }

    public RespawnChoicePacket(FriendlyByteBuf buf) {
        this.inPlace = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(this.inPlace);
    }

    public boolean handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender == null || sender.isAlive()) {
                return;
            }
            // 只有确实处于“入梦死亡”状态时才记录原位/退出选择，否则一律走默认重生点复活。
            if (DreamStateManager.isPendingDeath(sender.getUUID())) {
                DreamStateManager.registerInPlaceChoice(sender, this.inPlace);
            }
            // 服务端主动走一遍原版复活流程（等价于客户端点了重生按钮），避免客户端卡在死亡界面。
            sender.server.getPlayerList().respawn(sender, false);
        });
        ctx.setPacketHandled(true);
        return true;
    }
}
