package cn.autoforged.into_dream.registry;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.item.DreamRodItem;
import cn.autoforged.into_dream.item.EnergyBottleItem;
import cn.autoforged.into_dream.item.MemoryStarItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, IntoDream.MOD_ID);

    /** 能量瓶：回复 10 点能量，使用后消耗，稀有（蓝名）。 */
    public static final RegistryObject<Item> ENERGY_BOTTLE = ITEMS.register("energy_bottle",
            () -> new EnergyBottleItem(new Item.Properties().stacksTo(64).rarity(Rarity.RARE)));

    /** 入梦核心：入梦杖的合成材料，本身无任何功能。 */
    public static final RegistryObject<Item> DREAM_CORE = ITEMS.register("dream_core",
            () -> new Item(new Item.Properties()));

    /** 入梦杖：右键直接入梦/再右键退出回到原用杖位置，无 GUI。 */
    public static final RegistryObject<Item> DREAM_ROD = ITEMS.register("dream_rod",
            () -> new DreamRodItem(new Item.Properties().stacksTo(1)));

    /** 记忆之星：入梦结束后保存本次入梦新获得的物品（不补回消耗品，工具耐久仍还原）。 */
    public static final RegistryObject<Item> MEMORY_STAR = ITEMS.register("memory_star",
            () -> new MemoryStarItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    private ModItems() {
    }
}
