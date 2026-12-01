package cn.autoforged.into_dream.registry;

import cn.autoforged.into_dream.IntoDream;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IntoDream.MOD_ID);

    public static final RegistryObject<CreativeModeTab> DREAM_TAB = TABS.register("dream",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + IntoDream.MOD_ID))
                    .icon(() -> new ItemStack(ModItems.ENERGY_BOTTLE.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.ENERGY_BOTTLE.get());
                        output.accept(ModItems.DREAM_CORE.get());
                        output.accept(ModItems.DREAM_ROD.get());
                        output.accept(ModItems.MEMORY_STAR.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
