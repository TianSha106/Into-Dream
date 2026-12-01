package cn.autoforged.into_dream;

import cn.autoforged.into_dream.network.ModMessages;
import cn.autoforged.into_dream.registry.ModCreativeTabs;
import cn.autoforged.into_dream.registry.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(IntoDream.MOD_ID)
public class IntoDream {

    public static final String MOD_ID = "into_dream";

    /** 玩家初始能量（能量储存无上限，仅作为开局默认值）。 */
    public static final int DEFAULT_ENERGY = 100;
    /** 死亡惩罚：扣除的能量（入梦本身不消耗能量，仅死亡扣除）。 */
    public static final int DEATH_ENERGY_LOSS = 20;
    /** 能量瓶每次回复的能量。 */
    public static final int BOTTLE_RESTORE_AMOUNT = 10;
    /** 能量瓶使用冷却（tick）。 */
    public static final int BOTTLE_USE_COOLDOWN = 10;

    public IntoDream() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        modBus.addListener(this::commonSetup);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModMessages::register);
    }
}
