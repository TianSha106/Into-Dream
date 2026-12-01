package cn.autoforged.into_dream.data;

import cn.autoforged.into_dream.IntoDream;
import cn.autoforged.into_dream.registry.ModItems;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import java.util.function.Consumer;

/**
 * 能量瓶配方（3x3）：
 * <pre>
 * 钻石 下界之星 钻石
 * 玻璃 海洋之心 玻璃
 *      玻璃
 * </pre>
 */
public class ModRecipeProvider extends RecipeProvider {

    public ModRecipeProvider(PackOutput output) {
        super(output);
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> writer) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.ENERGY_BOTTLE.get())
                .pattern("DND")
                .pattern("GHG")
                .pattern(" G ")
                .define('D', Items.DIAMOND)
                .define('N', Items.NETHER_STAR)
                .define('G', Items.GLASS)
                .define('H', Items.HEART_OF_THE_SEA)
                .unlockedBy("has_nether_star", InventoryChangeTrigger.TriggerInstance.hasItems(Items.NETHER_STAR))
                .save(writer, new ResourceLocation(IntoDream.MOD_ID, "energy_bottle"));
    }
}
