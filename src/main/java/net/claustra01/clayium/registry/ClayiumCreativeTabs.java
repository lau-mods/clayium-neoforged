package net.claustra01.clayium.registry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.claustra01.clayium.ClayiumConfig;
import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.component.ClayiumDataComponentTypes.StorageContentData;
import net.claustra01.clayium.item.FluidCapsuleItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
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
                            String path = entry.getKey();
                            if (path.startsWith("fluid_capsule_") && getCapsuleTabMode() != 0) {
                                continue;
                            }
                            output.accept(entry.getValue().get());
                        }
                    })
                    .build()
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CAPSULES = REGISTRY.register(
            "clayium_capsule",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ClayiumMod.MOD_ID + ".clayium_capsule"))
                    .icon(() -> new ItemStack(ClayiumItems.byPath("fluid_capsule_1000").get()))
                    .displayItems((parameters, output) -> {
                        if (!isFluidCapsuleEnabled() || getCapsuleTabMode() == 0) {
                            return;
                        }
                        int mode = getCapsuleTabMode();
                        for (MapEntryHelper capsule : MapEntryHelper.CAPSULE_PATHS) {
                            DeferredItem<? extends Item> holder = ClayiumItems.byPath(capsule.path());
                            output.accept(holder.get());
                        }
                        List<Map.Entry<ResourceKey<Fluid>, Fluid>> fluids = new ArrayList<>(BuiltInRegistries.FLUID.entrySet());
                        fluids.sort(Comparator.comparing(e -> e.getKey().location().toString()));
                        for (var entry : fluids) {
                            Fluid fluid = entry.getValue();
                            if (fluid == Fluids.EMPTY || !fluid.isSource(fluid.defaultFluidState())) {
                                continue;
                            }
                            if (mode == 1) {
                                if (ClayiumItems.byPath("fluid_capsule_1000").get() instanceof FluidCapsuleItem cap1000) {
                                    output.accept(createFilledCapsule(cap1000, fluid));
                                }
                            } else {
                                for (MapEntryHelper capsule : MapEntryHelper.CAPSULE_PATHS) {
                                    if (ClayiumItems.byPath(capsule.path()).get() instanceof FluidCapsuleItem capItem) {
                                        output.accept(createFilledCapsule(capItem, fluid));
                                    }
                                }
                            }
                        }
                    })
                    .build()
    );

    public static boolean isFluidCapsuleEnabled() {
        try {
            return ClayiumConfig.ENABLE_FLUID_CAPSULE.get();
        } catch (IllegalStateException ignored) {
            return true;
        }
    }

    public static int getCapsuleTabMode() {
        try {
            return ClayiumConfig.FLUID_CAPSULE_CREATIVE_TAB_MODE.get();
        } catch (IllegalStateException ignored) {
            return 1;
        }
    }

    public static ItemStack createFilledCapsule(FluidCapsuleItem capsule, Fluid fluid) {
        ItemStack stack = new ItemStack(capsule, 1);
        stack.set(
                ClayiumDataComponents.FLUID_CONTENT.get(),
                SimpleFluidContent.copyOf(new FluidStack(fluid, capsule.getCapacityMb()))
        );
        return stack;
    }

    private record MapEntryHelper(String path) {
        private static final MapEntryHelper[] CAPSULE_PATHS = {
                new MapEntryHelper("fluid_capsule_1000"),
                new MapEntryHelper("fluid_capsule_125"),
                new MapEntryHelper("fluid_capsule_25"),
                new MapEntryHelper("fluid_capsule_5"),
                new MapEntryHelper("fluid_capsule_1")
        };
    }

    private ClayiumCreativeTabs() {}

    public static void register(IEventBus eventBus) {
        REGISTRY.register(eventBus);
    }
}
