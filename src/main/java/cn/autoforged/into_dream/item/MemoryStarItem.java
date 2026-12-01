package cn.autoforged.into_dream.item;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
 * 记忆之星：入梦结束后把本次入梦中“新获得”的物品记录进自身 NBT（消耗掉的物品不算获得）。
 * 记录沿用入梦的“可逆沙盒”语义：醒来时工具耐久照常还原，而新获得的物品被这颗星保留下来。
 *
 * <p>非入梦状态下右键使用：把星里保存的物品全部取出（物品栏放不下就掉在脚下）。
 * 入梦期间禁止使用，避免与退出时的快照还原冲突。
 */
public class MemoryStarItem extends Item {

    /** 保存的物品列表（ListTag of CompoundTag，每个元素是一个 ItemStack 的 save 结果）。 */
    public static final String SAVED_ITEMS = "into_dream:saved_items";

    public MemoryStarItem(Properties properties) {
        super(properties);
    }

    /** 把一组物品追加保存到记忆之星中（调用方保证 star 是记忆之星）。 */
    public static void storeItems(ItemStack star, List<ItemStack> items) {
        if (star.isEmpty() || !(star.getItem() instanceof MemoryStarItem)) {
            return;
        }
        ListTag list = star.getOrCreateTag().getList(SAVED_ITEMS, Tag.TAG_COMPOUND).copy();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                list.add(stack.copy().save(new CompoundTag()));
            }
        }
        star.getOrCreateTag().put(SAVED_ITEMS, list);
    }

    private static ListTag getSavedItems(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return new ListTag();
        }
        return tag.getList(SAVED_ITEMS, Tag.TAG_COMPOUND);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (player instanceof ServerPlayer serverPlayer && DreamStateManager.isDreaming(serverPlayer)) {
            // 入梦期间不使用：避免取出物品后退出时被快照还原造成丢失/重复。
            return InteractionResultHolder.pass(stack);
        }
        ListTag saved = getSavedItems(stack);
        if (saved.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message." + IntoDream.MOD_ID + ".memory_star_empty"), true);
            return InteractionResultHolder.sidedSuccess(stack, false);
        }
        for (int i = 0; i < saved.size(); i++) {
            ItemStack stored = ItemStack.of(saved.getCompound(i));
            if (stored.isEmpty()) {
                continue;
            }
            if (!player.getInventory().add(stored)) {
                player.drop(stored, false);
            }
        }
        stack.removeTagKey(SAVED_ITEMS);
        player.displayClientMessage(
                Component.translatable("message." + IntoDream.MOD_ID + ".memory_star_released"), true);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        ListTag saved = getSavedItems(stack);
        if (saved.isEmpty()) {
            tooltip.add(Component.translatable("item." + IntoDream.MOD_ID + ".memory_star.empty")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        tooltip.add(Component.translatable("item." + IntoDream.MOD_ID + ".memory_star.stored",
                saved.size()).withStyle(ChatFormatting.GRAY));
        int shown = 0;
        for (int i = 0; i < saved.size() && shown < 8; i++) {
            ItemStack stored = ItemStack.of(saved.getCompound(i));
            if (stored.isEmpty()) {
                continue;
            }
            tooltip.add(Component.literal(" - " + stored.getHoverName().getString() + " x" + stored.getCount())
                    .withStyle(ChatFormatting.DARK_AQUA));
            shown++;
        }
        if (saved.size() > shown) {
            tooltip.add(Component.literal(" - ...").withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
