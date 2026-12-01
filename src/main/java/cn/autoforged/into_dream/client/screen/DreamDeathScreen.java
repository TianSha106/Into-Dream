package cn.autoforged.into_dream.client.screen;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.network.ModMessages;
import cn.autoforged.into_dream.network.packet.RespawnChoicePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 入梦死亡界面：提供“原位入梦重生”与“退出梦境，回重生点重生”两个选择。
 * 选择后回传服务端，由服务端走原版复活流程；界面会在复活完成后自动关闭。
 */
public class DreamDeathScreen extends Screen {

    private static final String PREFIX = "death." + IntoDream.MOD_ID + ".";
    private boolean chosen = false;
    private Button inPlaceButton;
    private Button exitButton;

    public DreamDeathScreen() {
        super(Component.translatable(PREFIX + "title"));
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        int cy = this.height / 2;
        this.inPlaceButton = this.addRenderableWidget(Button.builder(
                        Component.translatable(PREFIX + "in_place"),
                        button -> choose(true))
                .bounds(cx - 120, cy + 20, 240, 20)
                .build());
        this.exitButton = this.addRenderableWidget(Button.builder(
                        Component.translatable(PREFIX + "exit"),
                        button -> choose(false))
                .bounds(cx - 120, cy + 46, 240, 20)
                .build());
    }

    private void choose(boolean inPlace) {
        if (this.chosen) {
            return;
        }
        this.chosen = true;
        ModMessages.sendToServer(new RespawnChoicePacket(inPlace));
        // 按钮置灰，等服务端复活完成后由 ClientForgeEvents 关闭本界面。
        if (this.inPlaceButton != null) {
            this.inPlaceButton.active = false;
        }
        if (this.exitButton != null) {
            this.exitButton.active = false;
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fillGradient(0, 0, this.width, this.height, 0x55223366, 0xCC00040F);
        int cx = this.width / 2;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(2.0F, 2.0F, 2.0F);
        guiGraphics.drawCenteredString(this.font, this.title, cx / 2, 30, 0xFFB9E7FF);
        guiGraphics.pose().popPose();
        guiGraphics.drawCenteredString(this.font,
                Component.translatable(PREFIX + "desc", IntoDream.DEATH_ENERGY_LOSS), cx, 92, 0xFFDCEFFF);
        if (this.chosen) {
            guiGraphics.drawCenteredString(this.font,
                    Component.translatable(PREFIX + "respawning"), cx, this.height / 2 - 12, 0xFFFFFFFF);
        }
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }
}
