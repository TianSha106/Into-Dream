package cn.autoforged.into_dream.client.screen;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.network.ModMessages;
import cn.autoforged.into_dream.network.packet.DreamChoicePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * 入梦 GUI：左上角显示“能量值：X”，中心显示“是否入梦”，下方提供“入梦 / 否”两个按钮。
 * 选择后回传服务端，由服务端决定入梦、睡觉（夜晚的床）或直接关闭。
 */
public class DreamScreen extends Screen {

    private static final int ENERGY_COLOR = 0xFFB9E7FF;
    private static final int TEXT_COLOR = 0xFFEAF6FF;
    private static final int HINT_COLOR = 0xFFCCE7FF;
    private static final String PREFIX = "gui." + IntoDream.MOD_ID + ".";

    private final int energy;
    private boolean chosen = false;

    public DreamScreen(int energy) {
        super(Component.translatable(PREFIX + "ask"));
        this.energy = energy;
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        // 按钮固定在内容区底部，避免被多行说明文字覆盖。
        int buttonY = Math.max(this.height - 60, this.height / 2 + 60);
        this.addRenderableWidget(Button.builder(
                        Component.translatable(PREFIX + "yes"),
                        button -> choose(true))
                .bounds(cx - 90, buttonY, 84, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable(PREFIX + "no"),
                        button -> choose(false))
                .bounds(cx + 6, buttonY, 84, 20)
                .build());
    }

    private void choose(boolean dream) {
        if (this.chosen) {
            return;
        }
        this.chosen = true;
        ModMessages.sendToServer(new DreamChoicePacket(dream));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 梦幻淡蓝背景铺满整个屏幕。
        guiGraphics.fillGradient(0, 0, this.width, this.height, 0xC0449FD8, 0xE6051130);
        int cx = this.width / 2;
        int lineHeight = this.font.lineHeight;
        // 说明文字按当前窗口宽度换行，保证完整显示。
        List<FormattedCharSequence> hintLines =
                this.font.split(Component.translatable(PREFIX + "hint"), Math.max(200, this.width - 40));

        int hintHeight = hintLines.size() * lineHeight;
        int blockHeight = lineHeight + 18 + hintHeight; // 标题 + 间距 + 说明
        // 内容区：顶栏之下、按钮之上的可用竖向空间。
        int contentTop = 30;
        int contentBottom = Math.max(contentTop, this.height - 80);
        int blockTop = Math.max(16, contentTop + (contentBottom - contentTop - blockHeight) / 2);

        // 主文案：是否入梦
        guiGraphics.drawCenteredString(this.font,
                Component.translatable(PREFIX + "ask"), cx, blockTop, TEXT_COLOR);

        // 说明行（多行居中，全部显示）
        int lineY = blockTop + lineHeight + 18;
        for (FormattedCharSequence line : hintLines) {
            guiGraphics.drawCenteredString(this.font, line, cx, lineY, HINT_COLOR);
            lineY += lineHeight;
        }

        // 左上角：能量值
        guiGraphics.drawString(this.font,
                Component.translatable(PREFIX + "energy", this.energy), 12, 12, ENERGY_COLOR);

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }
}
