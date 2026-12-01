package cn.autoforged.into_dream.event;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.capability.IDreamEnergy;
import cn.autoforged.into_dream.capability.ModCapabilities;
import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 点击床（主世界）/ 重生锚（下界）触发入梦 GUI。
 *
 * <ul>
 *   <li>主世界点床、下界点重生锚：直接打开入梦 GUI（入梦不消耗能量），并拦截原版行为。</li>
 *   <li>末地下无任何入梦效果：拦截床/重生锚的原版爆炸行为，避免误伤。</li>
 *   <li>入梦者点击床/重生锚则退出入梦；点击其它方块一律无操作。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = IntoDream.MOD_ID)
public final class DreamTriggerEvents {

    private DreamTriggerEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // 只在空主手点击时拦截（原版睡床/使用重生锚同样要求空手）。
        // 手持物品时保留原版行为：可放置方块、可持荧石给重生锚充能等。
        if (!player.getMainHandItem().isEmpty()) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        boolean isBed = state.getBlock() instanceof BedBlock;
        boolean isAnchor = state.getBlock() instanceof RespawnAnchorBlock;
        if (!isBed && !isAnchor) {
            return;
        }

        boolean bedDimension = level.dimensionType().bedWorks();
        boolean anchorDimension = level.dimensionType().respawnAnchorWorks();

        // 入梦者：点击床/重生锚（各自可用维度）醒来，其它情况只提示。
        if (DreamStateManager.isDreaming(player)) {
            event.setCanceled(true);
            boolean wakePoint = (isBed && bedDimension) || (isAnchor && anchorDimension);
            if (wakePoint) {
                DreamStateManager.exitDream(player);
            } else {
                player.displayClientMessage(
                        Component.translatable("message." + IntoDream.MOD_ID + ".dream_wake_hint"), true);
            }
            return;
        }

        // 床出现在不能睡床的维度（下界/末地），重生锚出现在非下界：拦截原版爆炸，“无效果”。
        if ((isBed && !bedDimension) || (isAnchor && !anchorDimension)) {
            event.setCanceled(true);
            player.displayClientMessage(
                    Component.translatable("message." + IntoDream.MOD_ID + ".no_dream_here"), true);
            return;
        }

        // 下界的重生锚：潜行点击保留原版“设置重生点”的用法。
        if (isAnchor && player.isShiftKeyDown()) {
            return;
        }

        IDreamEnergy energy = player.getCapability(ModCapabilities.DREAM_ENERGY).orElse(null);
        if (energy == null) {
            event.setCanceled(true);
            return;
        }

        event.setCanceled(true);
        BlockPos usePos = pos;
        if (isBed && state.getValue(BedBlock.PART) == BedPart.FOOT) {
            // 若点到床尾，把落点校正到床头，供“否 -> 睡觉”使用。
            usePos = pos.relative(state.getValue(BedBlock.FACING));
        }
        DreamStateManager.openDreamGui(player, usePos, isBed);
    }
}
