package cn.autoforged.into_dream.data;

import cn.autoforged.into_dream.IntoDream;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 数据生成入口：物品模型 + 合成配方。 */
@Mod.EventBusSubscriber(modid = IntoDream.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModDataGen {

    private ModDataGen() {
    }

    @SubscribeEvent
    public static void onGatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper helper = event.getExistingFileHelper();
        generator.addProvider(event.includeClient(), new ModItemModelProvider(output, IntoDream.MOD_ID, helper));
        generator.addProvider(event.includeServer(), new ModRecipeProvider(output));
    }
}
