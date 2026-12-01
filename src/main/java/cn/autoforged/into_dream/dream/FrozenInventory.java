package cn.autoforged.into_dream.dream;

import cn.autoforged.into_dream.item.MemoryStarItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 入梦时的物品栏快照，用于实现“物品栏完全冻结，包括耐久与数量”。
 *
 * <p>入梦开始时捕获 41 个槽位（主手 36 + 盔甲 4 + 副手 1）与当前选中栏位，
 * 服务端每 tick 比对一次，任何被改动/消耗/拾取的物品立即还原，因此耐久与数量都不会减少。
 * 退出入梦时同样执行一次还原，保证“退出后恢复原状”。
 */
public final class FrozenInventory {

    private final ItemStack[] slots;
    private final int selectedSlot;

    private FrozenInventory(ItemStack[] slots, int selectedSlot) {
        this.slots = slots;
        this.selectedSlot = selectedSlot;
    }

    public static FrozenInventory capture(Player player) {
        Inventory inventory = player.getInventory();
        int size = inventory.getContainerSize();
        ItemStack[] copies = new ItemStack[size];
        for (int i = 0; i < size; i++) {
            copies[i] = inventory.getItem(i).copy();
        }
        return new FrozenInventory(copies, inventory.selected);
    }

    /** 将玩家物品栏强制还原到快照状态（改动过的槽位才下发）。 */
    public void restore(Player player) {
        Inventory inventory = player.getInventory();
        int size = Math.min(this.slots.length, inventory.getContainerSize());
        for (int i = 0; i < size; i++) {
            ItemStack current = inventory.getItem(i);
            ItemStack frozen = this.slots[i];
            if (!ItemStack.matches(current, frozen)) {
                inventory.setItem(i, frozen.copy());
            }
        }
        if (inventory.selected != this.selectedSlot) {
            inventory.selected = this.selectedSlot;
        }
    }

    /** 快照里是否包含记忆之星（只有入梦开始时就带着星，才启用“保留获得物品”的语义）。 */
    public boolean containsMemoryStar() {
        for (ItemStack stack : this.slots) {
            if (stack.getItem() instanceof MemoryStarItem) {
                return true;
            }
        }
        return false;
    }

    /**
     * 带记忆之星的还原（退出入梦时调用）：与 {@link #restore(Player)} 不同，本次入梦中
     * <ul>
     *   <li>新获得的物品（快照里没有/多出来的部分）不被还原掉，而是保存进记忆之星；</li>
     *   <li>被消耗掉的物品（快照有、现在变少/没有的部分）保持已消耗，不再补回；</li>
     *   <li>工具/物品的耐久（NBT）仍按快照还原，即“工具耐久度也要回复”。</li>
     * </ul>
     *
     * @param starSlot 当前记忆之星所在的物品栏槽位（跳过它，保证星本身不被覆盖）
     */
    public void restoreWithMemoryStar(Player player, int starSlot) {
        Inventory inventory = player.getInventory();
        int size = Math.min(this.slots.length, inventory.getContainerSize());
        List<ItemStack> gains = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            if (i == starSlot) {
                continue;
            }
            ItemStack current = inventory.getItem(i);
            ItemStack frozen = this.slots[i];
            if (ItemStack.matches(current, frozen)) {
                continue;
            }
            if (frozen.isEmpty()) {
                // 全新获得的整叠物品：记入记忆之星，槽位清空。
                if (!current.isEmpty()) {
                    gains.add(current.copy());
                }
                inventory.setItem(i, ItemStack.EMPTY);
            } else if (current.isEmpty()) {
                // 整个被消耗：不补回（“不包括消耗的”）。
                inventory.setItem(i, ItemStack.EMPTY);
            } else if (ItemStack.isSameItem(current, frozen)) {
                int frozenCount = frozen.getCount();
                int currentCount = current.getCount();
                if (currentCount > frozenCount) {
                    // 数量变多：保留原数量（并按快照还原耐久），多出的部分记入记忆之星。
                    ItemStack extra = current.copy();
                    extra.setCount(currentCount - frozenCount);
                    gains.add(extra);
                    ItemStack kept = frozen.copy();
                    kept.setCount(frozenCount);
                    inventory.setItem(i, kept);
                } else if (currentCount < frozenCount) {
                    // 消耗了一部分：保留现在较少的数量，但耐久/NBT 按快照还原。
                    ItemStack kept = frozen.copy();
                    kept.setCount(currentCount);
                    inventory.setItem(i, kept);
                } else {
                    // 数量不变、仅耐久/NBT 变化：整体按快照还原（耐久回复）。
                    inventory.setItem(i, frozen.copy());
                }
            } else {
                // 物品被替换（旧物消耗/新物获得）：旧物保持已消耗，新物记入记忆之星。
                gains.add(current.copy());
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        if (inventory.selected != this.selectedSlot) {
            inventory.selected = this.selectedSlot;
        }
        if (!gains.isEmpty()) {
            ItemStack star = inventory.getItem(starSlot);
            MemoryStarItem.storeItems(star, gains);
        }
    }
}
