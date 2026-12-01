package cn.autoforged.into_dream.client.render;

import cn.autoforged.into_dream.client.DreamClientData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * 入梦淡蓝光效层：给入梦玩家叠加一层全亮度、半透明的淡蓝体形光晕，
 * 类似原版“发光”但只叠加在身体上，不会被墙壁透视。
 */
public class DreamGlowLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public DreamGlowLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                       AbstractClientPlayer entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!DreamClientData.isDreaming(entity.getUUID())) {
            return;
        }
        poseStack.pushPose();
        VertexConsumer vertexConsumer = bufferSource.getBuffer(RenderType.entityTranslucent(entity.getSkinTextureLocation()));
        // 全亮度 + 淡蓝半透明，模拟“自发光但不透视”。
        this.getParentModel().renderToBuffer(poseStack, vertexConsumer,
                0xF000F0, OverlayTexture.NO_OVERLAY, 0.45F, 0.80F, 1.0F, 0.35F);
        poseStack.popPose();
    }
}
