package cn.autoforged.into_dream.item;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.capability.IDreamEnergy;
import cn.autoforged.into_dream.capability.ModCapabilities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 能量瓶：右键饮用回复 {@value IntoDream#BOTTLE_RESTORE_AMOUNT} 点能量。
 *
 * <p>采用消耗品语义：饮用后 {@code shrink(1)}，冷却 10 tick。能量储存无上限，因此每次饮用必定回复且消耗。
 */
public class EnergyBottleItem extends Item {

    public EnergyBottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            // 客户端只播放动画/结果，实际消耗在服务端完成。
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return InteractionResultHolder.pass(stack);
        }
        IDreamEnergy energy = player.getCapability(ModCapabilities.DREAM_ENERGY).orElse(null);
        if (energy == null) {
            return InteractionResultHolder.pass(stack);
        }

        int before = energy.getEnergy();
        energy.addEnergy(IntoDream.BOTTLE_RESTORE_AMOUNT);
        int restored = energy.getEnergy() - before;
        player.getCooldowns().addCooldown(stack.getItem(), IntoDream.BOTTLE_USE_COOLDOWN);
        stack.shrink(1);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HONEY_DRINK,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("message." + IntoDream.MOD_ID + ".energy_restored", restored), true);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item." + IntoDream.MOD_ID + ".energy_bottle.desc")
                .withStyle(ChatFormatting.AQUA));
    }
}
