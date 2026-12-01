package net.claustra01.clayium.integration.jei;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.block.StorageContainerBlock;
import net.claustra01.clayium.blockentity.SaltExtractorBlockEntity;
import net.claustra01.clayium.blockentity.SimpleClayMachineBlockEntity;
import net.claustra01.clayium.blockentity.SolarClayFabricatorBlockEntity;
import net.claustra01.clayium.component.ClayiumDataComponentTypes.StorageContentData;
import net.claustra01.clayium.item.FluidCapsuleItem;
import net.claustra01.clayium.recipe.ChemicalMetalSeparatorRecipe;
import net.claustra01.clayium.recipe.ClayMachineRecipe;
import net.claustra01.clayium.recipe.ClayWorkTableRecipe;
import net.claustra01.clayium.recipe.CountedIngredient;
import net.claustra01.clayium.recipe.FluidTransferMachineRecipes;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.registry.ClayiumCreativeTabs;
import net.claustra01.clayium.registry.ClayiumDataComponents;
import net.claustra01.clayium.registry.ClayiumItems;
import net.claustra01.clayium.util.ProgressionRate;
import net.claustra01.clayium.util.UtilTier;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * Pure data catalog for JEI integration (zero {@code mezz.jei.*} dependencies),
 * preserving 1.7.10 NEI category metadata, tier scaling, sorting, description generators, and dynamic crafting displays.
 */
public final class ClayiumJeiCatalog {
    public static final ResourceLocation PLUGIN_UID = ClayiumMod.id("jei_plugin");
    public static final TagKey<Item> LITHIUM_INGOT_TAG =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "ingots/lithium"));

    public static final String[] COMPRESSED_CLAY_PATHS = {
            "dense_clay",
            "compressed_clay",
            "industrial_clay",
            "advanced_industrial_clay",
            "energetic_clay",
            "compressed_energetic_clay",
            "double_compressed_energetic_clay",
            "triple_compressed_energetic_clay",
            "quadruple_compressed_energetic_clay",
            "quintuple_compressed_energetic_clay",
            "sextuple_compressed_energetic_clay",
            "septuple_compressed_energetic_clay",
            "octuple_compressed_energetic_clay"
    };

    private static final String[] CAPSULE_CHAIN_PATHS = {
            "fluid_capsule_1",
            "fluid_capsule_5",
            "fluid_capsule_25",
            "fluid_capsule_125",
            "fluid_capsule_1000"
    };
    private static final int[] CAPSULE_CHAIN_RATIOS = {5, 5, 5, 8};

    public record MachineCategorySpec(
            String categoryId,
            String titleKey,
            @Nullable UtilTier.CraftingTierTable tierTable,
            List<String> catalystPaths) {}

    public record MachineDisplayEntry(
            ResourceLocation id,
            String categoryId,
            List<CountedIngredient> inputs,
            List<ItemStack> results,
            int tier,
            long energyPerTick,
            long durationTicks,
            int priority) {
        public static MachineDisplayEntry fromRecipe(
                ResourceLocation id,
                ClayMachineRecipe recipe,
                @Nullable UtilTier.CraftingTierTable tierTable) {
            long energy = recipe.energyPerTick();
            long time = recipe.durationTicks();
            if (tierTable != null) {
                energy = (long) ((float) energy * tierTable.multConsumingEnergy(recipe.tier()));
                time = (long) ((float) time * tierTable.multCraftTime(recipe.tier()));
            }
            return new MachineDisplayEntry(
                    id,
                    recipe.categoryId(),
                    recipe.inputs(),
                    recipe.results(),
                    recipe.tier(),
                    energy,
                    time,
                    recipe.priority()
            );
        }
    }

    public record SeparatorDisplayEntry(
            ResourceLocation id,
            CountedIngredient input,
            ItemStack result,
            int tier,
            long energyPerTick,
            long durationTicks,
            double probability) {}

    public record CobblestoneGeneratorEntry(
            int tier,
            ItemStack machine,
            ItemStack result,
            double blocksPerTick) {}

    public record SaltExtractorEntry(
            int tier,
            ItemStack machine,
            ItemStack result,
            double itemsPerTick,
            long energyPerTick) {}

    public record QuartzCrucibleEntry(
            int count,
            ItemStack crucible,
            ItemStack impureSilicon,
            ItemStack catalystString,
            ItemStack result,
            int ticks) {}

    public record SolarClayFabricatorEntry(
            ItemStack machine,
            Ingredient input,
            ItemStack result,
            long timeToCraft,
            long totalEnergy) {}

    public record ClayTreeEntry(List<ItemStack> treeItems) {}

    public static final Comparator<MachineDisplayEntry> MACHINE_COMPARATOR = (a, b) -> {
        int p = Integer.compare(a.priority(), b.priority());
        if (p != 0) {
            return p;
        }
        int t = Integer.compare(a.tier(), b.tier());
        if (t != 0) {
            return t;
        }
        double aTotal = (double) a.energyPerTick() * (double) a.durationTicks();
        double bTotal = (double) b.energyPerTick() * (double) b.durationTicks();
        int tot = Double.compare(aTotal, bTotal);
        if (tot != 0) {
            return tot;
        }
        int e = Long.compare(a.energyPerTick(), b.energyPerTick());
        if (e != 0) {
            return e;
        }
        int d = Long.compare(a.durationTicks(), b.durationTicks());
        if (d != 0) {
            return d;
        }
        return a.id().compareTo(b.id());
    };

    public static final Comparator<SeparatorDisplayEntry> SEPARATOR_COMPARATOR = (a, b) -> {
        int prob = Double.compare(b.probability(), a.probability());
        if (prob != 0) {
            return prob;
        }
        String ak = BuiltInRegistries.ITEM.getKey(a.result().getItem()).toString();
        String bk = BuiltInRegistries.ITEM.getKey(b.result().getItem()).toString();
        return ak.compareTo(bk);
    };

    public static final Comparator<RecipeHolder<ClayWorkTableRecipe>> WORK_TABLE_COMPARATOR = (a, b) -> {
        int btn = Integer.compare(a.value().buttonId(), b.value().buttonId());
        return btn != 0 ? btn : a.id().compareTo(b.id());
    };

    private static volatile @Nullable List<MachineCategorySpec> machineSpecs;
    private static volatile @Nullable Map<String, MachineCategorySpec> machineSpecById;

    private ClayiumJeiCatalog() {}

    private static synchronized void ensureSpecsInitialized() {
        if (machineSpecs == null) {
            List<MachineCategorySpec> specs = List.copyOf(buildMachineSpecs());
            Map<String, MachineCategorySpec> byId = new LinkedHashMap<>();
            for (MachineCategorySpec spec : specs) {
                byId.put(spec.categoryId(), spec);
            }
            machineSpecById = Map.copyOf(byId);
            machineSpecs = specs;
        }
    }

    public static List<MachineCategorySpec> machineCategorySpecs() {
        ensureSpecsInitialized();
        return machineSpecs;
    }

    @Nullable
    public static MachineCategorySpec machineCategorySpec(String categoryId) {
        ensureSpecsInitialized();
        return machineSpecById.get(categoryId);
    }

    private static List<MachineCategorySpec> buildMachineSpecs() {
        Map<String, List<String>> catalystsByCat = new LinkedHashMap<>();
        String[] orderedCats = {
                "bending_machine",
                "wire_drawing_machine",
                "pipe_drawing_machine",
                "cutting_machine",
                "lathe",
                "milling_machine",
                "condenser",
                "grinder",
                "decomposer",
                "energetic_clay_condenser",
                "assembler",
                "inscriber",
                "centrifuge",
                "smelter",
                "chemical_reactor",
                "alloy_smelter",
                "blast_furnace",
                "electrolysis_reactor",
                "reactor",
                "matter_transformer",
                "ca_condenser",
                "ca_injector",
                "ca_reactor",
                "energetic_clay_decomposer",
                "fluid_transfer_machine"
        };
        for (String cat : orderedCats) {
            catalystsByCat.put(cat, new ArrayList<>());
        }
        for (var entry : ClayiumBlocks.all().entrySet()) {
            String path = entry.getKey();
            Block block = entry.getValue().get();
            String cat = resolveCategoryForBlockPath(path, block);
            if (cat != null && catalystsByCat.containsKey(cat)) {
                catalystsByCat.get(cat).add(path);
            }
        }

        Map<String, String> titleKeys = Map.ofEntries(
                Map.entry("bending_machine", "recipe.BendingMachine"),
                Map.entry("wire_drawing_machine", "recipe.WireDrawingMachine"),
                Map.entry("pipe_drawing_machine", "recipe.PipeDrawingMachine"),
                Map.entry("cutting_machine", "recipe.CuttingMachine"),
                Map.entry("lathe", "recipe.Lathe"),
                Map.entry("milling_machine", "recipe.MillingMachine"),
                Map.entry("condenser", "recipe.Condenser"),
                Map.entry("grinder", "recipe.Grinder"),
                Map.entry("decomposer", "recipe.Decomposer"),
                Map.entry("energetic_clay_condenser", "recipe.ECCondenser"),
                Map.entry("assembler", "recipe.Assembler"),
                Map.entry("inscriber", "recipe.Inscriber"),
                Map.entry("centrifuge", "recipe.Centrifuge"),
                Map.entry("smelter", "recipe.Smelter"),
                Map.entry("chemical_reactor", "recipe.ChemicalReactor"),
                Map.entry("alloy_smelter", "recipe.AlloySmelter"),
                Map.entry("blast_furnace", "recipe.BlastFurnace"),
                Map.entry("electrolysis_reactor", "recipe.ElectrolysisReactor"),
                Map.entry("reactor", "recipe.Reactor"),
                Map.entry("matter_transformer", "recipe.MatterTransformer"),
                Map.entry("ca_condenser", "recipe.CACondenser"),
                Map.entry("ca_injector", "recipe.CAInjector"),
                Map.entry("ca_reactor", "recipe.CAReactor"),
                Map.entry("energetic_clay_decomposer", "recipe.ECDecomposer"),
                Map.entry("fluid_transfer_machine", "recipe.FluidTransferMachine")
        );

        List<MachineCategorySpec> list = new ArrayList<>(orderedCats.length);
        for (String cat : orderedCats) {
            UtilTier.CraftingTierTable tierTable = "smelter".equals(cat) ? UtilTier.SMELTER : null;
            list.add(new MachineCategorySpec(
                    cat,
                    titleKeys.get(cat),
                    tierTable,
                    List.copyOf(catalystsByCat.get(cat))
            ));
        }
        return List.copyOf(list);
    }

    @Nullable
    public static String resolveCategoryForBlockPath(String path, Block block) {
        String simpleCat = SimpleClayMachineBlockEntity.resolveMachineConfig(block.defaultBlockState()).categoryId();
        if (!simpleCat.isEmpty()) {
            return simpleCat;
        }
        if (path.endsWith("_assembler")) {
            return "assembler";
        }
        if (path.endsWith("_inscriber")) {
            return "inscriber";
        }
        if (path.endsWith("_alloy_smelter")) {
            return "alloy_smelter";
        }
        if (path.endsWith("_centrifuge")) {
            return "centrifuge";
        }
        if (path.endsWith("_chemical_reactor")) {
            return "chemical_reactor";
        }
        if ("clay_blast_furnace".equals(path)) {
            return "blast_furnace";
        }
        if ("clay_reactor".equals(path)) {
            return "reactor";
        }
        if (path.endsWith("_ca_condenser")) {
            return "ca_condenser";
        }
        if (path.endsWith("_ca_injector")) {
            return "ca_injector";
        }
        if (path.endsWith("_ca_reactor_core")) {
            return "ca_reactor";
        }
        if ("advanced_fluid_transfer_machine".equals(path)) {
            return "fluid_transfer_machine";
        }
        return null;
    }

    public static List<ItemStack> expandedInputStacks(CountedIngredient ci) {
        ItemStack[] base = ci.ingredient().getItems();
        if (base.length == 0) {
            return List.of();
        }
        List<ItemStack> out = new ArrayList<>(base.length);
        for (ItemStack s : base) {
            if (!s.isEmpty()) {
                out.add(s.copyWithCount(ci.count()));
            }
        }
        return out;
    }

    public static List<SeparatorDisplayEntry> expandSeparatorRecipes(
            List<RecipeHolder<ChemicalMetalSeparatorRecipe>> holders) {
        List<SeparatorDisplayEntry> entries = new ArrayList<>();
        for (RecipeHolder<ChemicalMetalSeparatorRecipe> holder : holders) {
            ChemicalMetalSeparatorRecipe recipe = holder.value();
            int weightSum = recipe.totalWeight();
            if (weightSum <= 0) {
                continue;
            }
            for (var out : recipe.outputs()) {
                entries.add(new SeparatorDisplayEntry(
                        holder.id(),
                        recipe.input(),
                        out.stack().copy(),
                        recipe.tier(),
                        recipe.energyPerTick(),
                        recipe.durationTicks(),
                        (double) out.weight() / (double) weightSum
                ));
            }
        }
        entries.sort(SEPARATOR_COMPARATOR);
        return entries;
    }

    public static List<ItemStack> toolsForButton(int buttonId) {
        return switch (buttonId) {
            case 3 -> List.of(new ItemStack(ClayiumItems.byPath("clay_rolling_pin").get()));
            case 4, 6 -> List.of(
                    new ItemStack(ClayiumItems.byPath("clay_slicer").get()),
                    new ItemStack(ClayiumItems.byPath("clay_spatula").get())
            );
            case 5 -> List.of(new ItemStack(ClayiumItems.byPath("clay_spatula").get()));
            default -> List.of();
        };
    }

    public static List<CobblestoneGeneratorEntry> buildCobblestoneGeneratorEntries() {
        String[] paths = {
                "clay_cobblestone_generator",
                "dense_clay_cobblestone_generator",
                "simple_cobblestone_generator",
                "basic_cobblestone_generator",
                "advanced_cobblestone_generator",
                "precision_cobblestone_generator",
                "clay_steel_cobblestone_generator"
        };
        int[] efficiencies = {2, 5, 15, 50, 200, 1000, 8000};
        List<CobblestoneGeneratorEntry> out = new ArrayList<>(paths.length);
        ItemStack result = new ItemStack(Items.COBBLESTONE);
        for (int i = 0; i < paths.length; i++) {
            int tier = i + 1;
            double rate = (double) ProgressionRate.multiplyI(efficiencies[i]) / 100.0;
            out.add(new CobblestoneGeneratorEntry(
                    tier,
                    new ItemStack(ClayiumBlocks.byPath(paths[i]).get()),
                    result.copy(),
                    rate
            ));
        }
        return out;
    }

    public static List<SaltExtractorEntry> buildSaltExtractorEntries() {
        String[] paths = {
                "basic_salt_extractor",
                "advanced_salt_extractor",
                "precision_salt_extractor",
                "clay_steel_salt_extractor"
        };
        int[] efficiencies = {50, 200, 1000, 8000};
        List<SaltExtractorEntry> out = new ArrayList<>(paths.length);
        ItemStack salt = new ItemStack(ClayiumItems.byPath("salt").get());
        for (int i = 0; i < paths.length; i++) {
            int tier = i + 4;
            int scaled = ProgressionRate.multiplyI(efficiencies[i]);
            double rate = (double) scaled / 100.0;
            long energy = (long) scaled * (long) SaltExtractorBlockEntity.ENERGY_PER_WORK;
            out.add(new SaltExtractorEntry(
                    tier,
                    new ItemStack(ClayiumBlocks.byPath(paths[i]).get()),
                    salt.copy(),
                    rate,
                    energy
            ));
        }
        return out;
    }

    public static List<QuartzCrucibleEntry> buildQuartzCrucibleEntries() {
        List<QuartzCrucibleEntry> out = new ArrayList<>(9);
        ItemStack crucible = new ItemStack(ClayiumBlocks.byPath("quartz_crucible").get());
        Item impure = ClayiumItems.byPath("impure_silicon_ingot").get();
        Item silicon = ClayiumItems.byPath("silicon_ingot").get();
        for (int i = 1; i <= 9; i++) {
            out.add(new QuartzCrucibleEntry(
                    i,
                    crucible.copy(),
                    new ItemStack(impure, i),
                    new ItemStack(Items.STRING, 1),
                    new ItemStack(silicon, i),
                    600 * i
            ));
        }
        return out;
    }

    public static List<SolarClayFabricatorEntry> buildSolarClayFabricatorEntries() {
        String[] paths = {
                "solar_clay_fabricator_mk1",
                "solar_clay_fabricator_mk2",
                "lithium_solar_clay_fabricator"
        };
        int[] acceptableTiers = {4, 6, 9};
        float[] baseCraftTimes = {4.0F, 3.0F, 2.0F};
        float[] efficiencies = {5000.0F, 50000.0F, 3000000.0F};

        List<List<Ingredient>> inputsByTier = new ArrayList<>(13);
        for (int t = 0; t <= 12; t++) {
            List<Ingredient> list = new ArrayList<>();
            list.add(Ingredient.of(ClayiumBlocks.byPath(COMPRESSED_CLAY_PATHS[t]).get()));
            if (t == 2) {
                list.add(Ingredient.of(Blocks.SAND));
            }
            if (t == 8) {
                list.add(Ingredient.of(LITHIUM_INGOT_TAG));
            }
            inputsByTier.add(list);
        }

        List<SolarClayFabricatorEntry> out = new ArrayList<>();
        for (int m = 0; m < paths.length; m++) {
            ItemStack machine = new ItemStack(ClayiumBlocks.byPath(paths[m]).get());
            float multCraftTime = SolarClayFabricatorBlockEntity.computeSolarInitCraftTime(
                    acceptableTiers[m], baseCraftTimes[m], efficiencies[m]);
            for (int t = 0; t <= acceptableTiers[m]; t++) {
                long energy = t + 1 < 5 ? 0L : (long) Math.pow(10.0, t + 1);
                long timeToCraft = Math.max(1L, (long) (Math.pow(baseCraftTimes[m], t) * (double) multCraftTime));
                ItemStack result = new ItemStack(ClayiumBlocks.byPath(COMPRESSED_CLAY_PATHS[t + 1]).get());
                for (Ingredient in : inputsByTier.get(t)) {
                    out.add(new SolarClayFabricatorEntry(machine.copy(), in, result.copy(), timeToCraft, energy));
                }
            }
        }
        return out;
    }

    public static List<ClayTreeEntry> buildClayTreeEntries() {
        return List.of(new ClayTreeEntry(List.of(
                new ItemStack(ClayiumBlocks.byPath("clay_tree_sapling").get()),
                new ItemStack(ClayiumBlocks.byPath("clay_tree_log").get()),
                new ItemStack(ClayiumBlocks.byPath("clay_tree_leaves").get())
        )));
    }

    public static List<RecipeHolder<CraftingRecipe>> buildSpecialCraftingRecipes() {
        List<RecipeHolder<CraftingRecipe>> out = new ArrayList<>();

        // 1. Auto Eat Gadget Toggle (0 <-> 1)
        ItemStack eat0 = new ItemStack(ClayiumItems.byPath("gadget_auto_eat0").get());
        ItemStack eat1 = new ItemStack(ClayiumItems.byPath("gadget_auto_eat1").get());
        out.add(shapeless("jei/auto_eat_0_to_1", eat1, List.of(Ingredient.of(eat0))));
        out.add(shapeless("jei/auto_eat_1_to_0", eat0, List.of(Ingredient.of(eat1))));

        // 2. Storage Container Upgrade (+ clay_core -> Integer.MAX_VALUE capacity)
        ItemStack baseStorage = new ItemStack(ClayiumItems.byPath("storage_container").get());
        ItemStack upgradedStorage = baseStorage.copy();
        upgradedStorage.set(
                ClayiumDataComponents.STORAGE_CONTENT.get(),
                new StorageContentData(Items.AIR, 0L, Integer.MAX_VALUE)
        );
        ItemStack clayCore = new ItemStack(ClayiumItems.byPath("clay_core").get());
        out.add(shapeless("jei/storage_container_upgrade", upgradedStorage,
                List.of(Ingredient.of(baseStorage), Ingredient.of(clayCore))));

        // 3 & 4. Fluid Capsule Transfer Chain & Container Packaging/Unpackaging
        if (FluidTransferMachineRecipes.isFluidCapsuleEnabled()) {
            addCapsuleChainRecipes(out, null);
            List<Map.Entry<net.minecraft.resources.ResourceKey<Fluid>, Fluid>> fluids =
                    new ArrayList<>(BuiltInRegistries.FLUID.entrySet());
            fluids.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            for (var entry : fluids) {
                Fluid fluid = entry.getValue();
                if (fluid != Fluids.EMPTY && fluid.isSource(fluid.defaultFluidState())) {
                    addCapsuleChainRecipes(out, fluid);
                }
            }

            int idx = 0;
            for (ClayMachineRecipe ftm : FluidTransferMachineRecipes.buildDisplayRecipes()) {
                if (ftm.inputs().size() == 2 && ftm.results().size() == 1) {
                    // Unpackaging in crafting grid: [emptyContainer, filledCapsule] -> filledContainer
                    List<Ingredient> unpackIngs = List.of(
                            ftm.inputs().get(0).ingredient(),
                            ftm.inputs().get(1).ingredient()
                    );
                    out.add(shapeless("jei/capsule_unpackaging_" + (idx++), ftm.results().get(0).copy(), unpackIngs));
                } else if (ftm.inputs().size() == 1 && ftm.results().size() == 2) {
                    // Packaging in crafting grid: [emptyCapsule, filledContainer] -> filledCapsule
                    ItemStack emptyCapsule = new ItemStack(ftm.results().get(1).getItem(), 1);
                    List<Ingredient> packIngs = List.of(
                            ftm.inputs().get(0).ingredient(),
                            Ingredient.of(emptyCapsule)
                    );
                    out.add(shapeless("jei/capsule_packaging_" + (idx++), ftm.results().get(1).copy(), packIngs));
                }
            }
        }
        return out;
    }

    private static void addCapsuleChainRecipes(List<RecipeHolder<CraftingRecipe>> out, @Nullable Fluid fluid) {
        String fluidSlug = fluid == null
                ? "empty"
                : BuiltInRegistries.FLUID.getKey(fluid).getPath();
        for (int i = 0; i < CAPSULE_CHAIN_RATIOS.length; i++) {
            FluidCapsuleItem smaller = (FluidCapsuleItem) ClayiumItems.byPath(CAPSULE_CHAIN_PATHS[i]).get();
            FluidCapsuleItem larger = (FluidCapsuleItem) ClayiumItems.byPath(CAPSULE_CHAIN_PATHS[i + 1]).get();
            int ratio = CAPSULE_CHAIN_RATIOS[i];

            ItemStack smallStack = fluid == null
                    ? new ItemStack(smaller, 1)
                    : ClayiumCreativeTabs.createFilledCapsule(smaller, fluid);
            ItemStack largeStack = fluid == null
                    ? new ItemStack(larger, 1)
                    : ClayiumCreativeTabs.createFilledCapsule(larger, fluid);

            Ingredient smallIng = fluid == null
                    ? Ingredient.of(smallStack)
                    : DataComponentIngredient.of(false, smallStack);
            Ingredient largeIng = fluid == null
                    ? Ingredient.of(largeStack)
                    : DataComponentIngredient.of(false, largeStack);

            List<Ingredient> compressIngs = new ArrayList<>(ratio);
            for (int n = 0; n < ratio; n++) {
                compressIngs.add(smallIng);
            }
            out.add(shapeless("jei/capsule_compress_" + fluidSlug + "_" + i, largeStack.copyWithCount(1), compressIngs));
            out.add(shapeless("jei/capsule_decompress_" + fluidSlug + "_" + i, smallStack.copyWithCount(ratio), List.of(largeIng)));
        }
    }

    public static @Nullable String interpretFluidCapsuleSubtype(ItemStack stack) {
        SimpleFluidContent content = stack.get(ClayiumDataComponents.FLUID_CONTENT.get());
        if (content != null && !content.isEmpty()) {
            return BuiltInRegistries.FLUID.getKey(content.getFluid()) + ":" + content.getAmount();
        }
        return null;
    }

    public static @Nullable String interpretStorageContainerSubtype(ItemStack stack) {
        return StorageContainerBlock.isUpgradedStack(stack) ? "upgraded" : null;
    }

    private static RecipeHolder<CraftingRecipe> shapeless(
            String idPath,
            ItemStack result,
            List<Ingredient> ingredients) {
        NonNullList<Ingredient> list = NonNullList.create();
        list.addAll(ingredients);
        return new RecipeHolder<>(
                ClayiumMod.id(idPath),
                new ShapelessRecipe("", CraftingBookCategory.MISC, result, list)
        );
    }
}
