package cn.autoforged.into_dream.item;

import cn.autoforged.into_dream.dream.DreamStateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 入梦杖：右键直接入梦（无 GUI），入梦期间再次右键或下蹲则退出，回到用杖入梦时所在的位置。
 * 物品仅为“站位入梦开关”，本身无耐久/攻击等附加能力。
 */
public class DreamRodItem extends Item {

    public DreamRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            // 客户端仅触发挥动动画，实际入梦/退出在服务端完成。
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (DreamStateManager.isDreaming(serverPlayer)) {
                // 入梦中再右键：退出并回到原用杖位置。
                DreamStateManager.exitDream(serverPlayer);
            } else {
                // 未入梦：直接入梦（无 GUI），记录当前为返回点。
                DreamStateManager.enterDreamAtRod(serverPlayer);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, false);
    }
}
