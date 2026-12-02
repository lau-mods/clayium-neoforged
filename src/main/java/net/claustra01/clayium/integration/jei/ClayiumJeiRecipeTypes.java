package net.claustra01.clayium.integration.jei;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import mezz.jei.api.recipe.RecipeType;
import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.ClayTreeEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.CobblestoneGeneratorEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineCategorySpec;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineDisplayEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.QuartzCrucibleEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SaltExtractorEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SeparatorDisplayEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SolarClayFabricatorEntry;
import net.claustra01.clayium.recipe.ClayWorkTableRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI {@link RecipeType} constants covering all 25 Clayium machine categories,
 * Chemical Metal Separator, Clay Work Table, and 5 passive/world description categories.
 */
public final class ClayiumJeiRecipeTypes {
    private static final Map<String, RecipeType<MachineDisplayEntry>> MACHINE_TYPES = createMachineTypes();

    public static final RecipeType<SeparatorDisplayEntry> CHEMICAL_METAL_SEPARATOR =
            RecipeType.create(ClayiumMod.MOD_ID, "chemical_metal_separator", SeparatorDisplayEntry.class);

    @SuppressWarnings("unchecked")
    public static final RecipeType<RecipeHolder<ClayWorkTableRecipe>> CLAY_WORK_TABLE =
            (RecipeType<RecipeHolder<ClayWorkTableRecipe>>) (RecipeType<?>) RecipeType.create(
                    ClayiumMod.MOD_ID, "clay_work_table", RecipeHolder.class);

    public static final RecipeType<CobblestoneGeneratorEntry> COBBLESTONE_GENERATOR =
            RecipeType.create(ClayiumMod.MOD_ID, "cobblestone_generator", CobblestoneGeneratorEntry.class);
    public static final RecipeType<SaltExtractorEntry> SALT_EXTRACTOR =
            RecipeType.create(ClayiumMod.MOD_ID, "salt_extractor", SaltExtractorEntry.class);
    public static final RecipeType<QuartzCrucibleEntry> QUARTZ_CRUCIBLE =
            RecipeType.create(ClayiumMod.MOD_ID, "quartz_crucible", QuartzCrucibleEntry.class);
    public static final RecipeType<SolarClayFabricatorEntry> SOLAR_CLAY_FABRICATOR =
            RecipeType.create(ClayiumMod.MOD_ID, "solar_clay_fabricator", SolarClayFabricatorEntry.class);
    public static final RecipeType<ClayTreeEntry> CLAY_TREE =
            RecipeType.create(ClayiumMod.MOD_ID, "clay_tree", ClayTreeEntry.class);

    private ClayiumJeiRecipeTypes() {}

    private static Map<String, RecipeType<MachineDisplayEntry>> createMachineTypes() {
        Map<String, RecipeType<MachineDisplayEntry>> map = new LinkedHashMap<>();
        for (MachineCategorySpec spec : ClayiumJeiCatalog.machineCategorySpecs()) {
            map.put(spec.categoryId(), RecipeType.create(ClayiumMod.MOD_ID, spec.categoryId(), MachineDisplayEntry.class));
        }
        return Collections.unmodifiableMap(map);
    }

    public static Map<String, RecipeType<MachineDisplayEntry>> machineTypes() {
        return MACHINE_TYPES;
    }

    @Nullable
    public static RecipeType<MachineDisplayEntry> forMachineCategory(@Nullable String categoryId) {
        return categoryId != null ? MACHINE_TYPES.get(categoryId) : null;
    }
}
