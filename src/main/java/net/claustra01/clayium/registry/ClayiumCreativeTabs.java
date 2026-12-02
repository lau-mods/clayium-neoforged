package net.claustra01.clayium.registry;

import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.component.ClayiumDataComponentTypes.StorageContentData;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ClayiumCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> REGISTRY =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ClayiumMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = REGISTRY.register(
            "clayium",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ClayiumMod.MOD_ID + ".clayium"))
                    .icon(() -> new ItemStack(ClayiumItems.byPath("clay_work_table").get()))
                    .displayItems((parameters, output) -> {
                        for (var entry : ClayiumItems.blockItems().entrySet()) {
                            Item item = entry.getValue().get();
                            output.accept(item);
                            if ("storage_container".equals(entry.getKey())) {
                                ItemStack upgraded = new ItemStack(item);
                                upgraded.set(
                                        ClayiumDataComponents.STORAGE_CONTENT.get(),
                                        new StorageContentData(Items.AIR, 0L, Integer.MAX_VALUE)
                                );
                                output.accept(upgraded);
                            }
                        }
                        for (var entry : ClayiumItems.standaloneItems().entrySet()) {
                            output.accept(entry.getValue().get());
                        }
                    })
                    .build()
    );

    private ClayiumCreativeTabs() {}

    public static void register(IEventBus eventBus) {
        REGISTRY.register(eventBus);
    }
}
