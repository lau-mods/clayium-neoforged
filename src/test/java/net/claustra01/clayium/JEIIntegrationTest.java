package net.claustra01.clayium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import mezz.jei.api.IModPlugin;
import net.claustra01.clayium.blockentity.ChemicalReactorBlockEntity;
import net.claustra01.clayium.component.ClayiumDataComponentTypes.StorageContentData;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineCategorySpec;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineDisplayEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SeparatorDisplayEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiPlugin;
import net.claustra01.clayium.integration.jei.ClayiumJeiRecipeTypes;
import net.claustra01.clayium.item.FluidCapsuleFluidHandler;
import net.claustra01.clayium.item.FluidCapsuleItem;
import net.claustra01.clayium.recipe.ChemicalMetalSeparatorRecipe;
import net.claustra01.clayium.recipe.ChemicalMetalSeparatorRecipe.WeightedOutput;
import net.claustra01.clayium.recipe.ClayMachineRecipe;
import net.claustra01.clayium.recipe.CountedIngredient;
import net.claustra01.clayium.recipe.FluidTransferMachineRecipes;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.registry.ClayiumCreativeTabs;
import net.claustra01.clayium.registry.ClayiumDataComponents;
import net.claustra01.clayium.registry.ClayiumItems;
import net.claustra01.clayium.registry.ClayiumRecipeTypes;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class JEIIntegrationTest {
    private static RegistryAccess.Frozen registries;
    private static Path projectDir;

    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        projectDir = Path.of(System.getProperty("clayium.projectDir", "."));
    }

    @Test
    void coreAndServerCodeNeverReferencesJeiOutsideIntegrationPackage() throws IOException {
        Path javaRoot = projectDir.resolve("src/main/java/net/claustra01/clayium");
        assertTrue(Files.isDirectory(javaRoot), "Missing source root: " + javaRoot);
        Path jeiPackage = javaRoot.resolve("integration/jei");
        try (Stream<Path> walk = Files.walk(javaRoot)) {
            List<Path> offending = walk
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.startsWith(jeiPackage))
                    .filter(p -> {
                        try {
                            String text = Files.readString(p);
                            return text.contains("mezz.jei") || text.contains("integration.jei");
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .toList();
            assertEquals(List.of(), offending, "Non-JEI sources must never reference JEI classes: " + offending);
        }
    }

    @Test
    void all32JeiCategoriesCatalystsAndTranslationsExist() throws IOException {
        List<MachineCategorySpec> machineSpecs = ClayiumJeiCatalog.machineCategorySpecs();
        assertEquals(25, machineSpecs.size());
        assertEquals(ClayiumRecipeTypes.machineCategories().keySet(),
                machineSpecs.stream().map(MachineCategorySpec::categoryId).collect(Collectors.toSet()));

        JsonObject en = JsonParser.parseString(Files.readString(
                projectDir.resolve("src/generated/resources/assets/clayium_neoforged/lang/en_us.json"))).getAsJsonObject();
        JsonObject ja = JsonParser.parseString(Files.readString(
                projectDir.resolve("src/generated/resources/assets/clayium_neoforged/lang/ja_jp.json"))).getAsJsonObject();

        for (MachineCategorySpec spec : machineSpecs) {
            assertNotNull(ClayiumJeiRecipeTypes.forMachineCategory(spec.categoryId()),
                    "Missing JEI RecipeType for " + spec.categoryId());
            assertFalse(spec.catalystPaths().isEmpty(), "Missing catalysts for " + spec.categoryId());
            for (String path : spec.catalystPaths()) {
                assertNotNull(ClayiumBlocks.byPath(path).get());
            }
            assertTrue(en.has(spec.titleKey()), "Missing EN translation for " + spec.titleKey());
            assertTrue(ja.has(spec.titleKey()), "Missing JA translation for " + spec.titleKey());
        }

        List<String> extraTitleKeys = List.of(
                "recipe.ChemicalMetalSeparator",
                "recipe.ClayWorkTable",
                "recipe.CobblestoneGenerator",
                "recipe.SaltExtractor",
                "recipe.QuartzCrucible",
                "recipe.SolarClayFabricator",
                "recipe.ClayTree"
        );
        for (String key : extraTitleKeys) {
            assertTrue(en.has(key), "Missing EN translation for " + key);
            assertTrue(ja.has(key), "Missing JA translation for " + key);
        }

        // Verify original LoadNEIConfig description entry counts and formulas
        var cobble = ClayiumJeiCatalog.buildCobblestoneGeneratorEntries();
        assertEquals(7, cobble.size());
        assertEquals(0.02, cobble.getFirst().blocksPerTick(), 1e-6);
        assertEquals(80.0, cobble.getLast().blocksPerTick(), 1e-6);

        var salt = ClayiumJeiCatalog.buildSaltExtractorEntries();
        assertEquals(4, salt.size());
        assertEquals(4, salt.getFirst().tier());
        assertEquals(1500L, salt.getFirst().energyPerTick());
        assertEquals(240_000L, salt.getLast().energyPerTick());

        var crucible = ClayiumJeiCatalog.buildQuartzCrucibleEntries();
        assertEquals(9, crucible.size());
        assertEquals(600, crucible.getFirst().ticks());
        assertEquals(5400, crucible.getLast().ticks());

        var solar = ClayiumJeiCatalog.buildSolarClayFabricatorEntries();
        assertEquals(26, solar.size());
        assertTrue(ClayiumJeiCatalog.buildClayTreeEntries().size() == 1
                && ClayiumJeiCatalog.buildClayTreeEntries().getFirst().treeItems().size() == 3);
    }

    @Test
    void smelterMultiplierSortingAndSeparatorProbabilityOrderingMatchOriginal() {
        MachineCategorySpec smelterSpec = ClayiumJeiCatalog.machineCategorySpec("smelter");
        MachineCategorySpec grinderSpec = ClayiumJeiCatalog.machineCategorySpec("grinder");
        assertNotNull(smelterSpec);
        assertNotNull(grinderSpec);

        ClayMachineRecipe smelterRecipe = new ClayMachineRecipe(
                "smelter",
                List.of(new CountedIngredient(Ingredient.of(Items.IRON_ORE), 1)),
                List.of(new ItemStack(Items.IRON_INGOT)),
                6,
                4L,
                200L,
                0
        );
        MachineDisplayEntry scaledSmelter = MachineDisplayEntry.fromRecipe(
                ClayiumMod.id("test_smelter"), smelterRecipe, smelterSpec.tierTable());
        // UtilTier.SMELTER tier 6: energy * 200, time * 0.0625? -> actually SMELTER tier 6 time=0.125F, energy=200.0F
        assertEquals(800L, scaledSmelter.energyPerTick());
        assertEquals(25L, scaledSmelter.durationTicks());

        MachineDisplayEntry unscaledGrinder = MachineDisplayEntry.fromRecipe(
                ClayiumMod.id("test_grinder"), smelterRecipe, grinderSpec.tierTable());
        assertEquals(4L, unscaledGrinder.energyPerTick());
        assertEquals(200L, unscaledGrinder.durationTicks());

        // Chemical Metal Separator descending probability ordering
        ItemStack indDust = new ItemStack(ClayiumItems.byPath("industrial_clay_dust").get());
        ChemicalMetalSeparatorRecipe sepRecipe = new ChemicalMetalSeparatorRecipe(
                new CountedIngredient(Ingredient.of(indDust), 1),
                6,
                5000L,
                40L,
                List.of(
                        new WeightedOutput(new ItemStack(Items.COAL), 10),
                        new WeightedOutput(new ItemStack(Items.DIAMOND), 50),
                        new WeightedOutput(new ItemStack(Items.GOLD_INGOT), 40)
                )
        );
        List<SeparatorDisplayEntry> sepEntries = ClayiumJeiCatalog.expandSeparatorRecipes(
                List.of(new RecipeHolder<>(ClayiumMod.id("sep_test"), sepRecipe)));
        assertEquals(3, sepEntries.size());
        assertEquals(Items.DIAMOND, sepEntries.get(0).result().getItem());
        assertEquals(0.50, sepEntries.get(0).probability(), 1e-6);
        assertEquals(Items.GOLD_INGOT, sepEntries.get(1).result().getItem());
        assertEquals(0.40, sepEntries.get(1).probability(), 1e-6);
        assertEquals(Items.COAL, sepEntries.get(2).result().getItem());
        assertEquals(0.10, sepEntries.get(2).probability(), 1e-6);
    }

    @Test
    void fluidCapsuleHandlerFluidTransferMachineAndSpecialCraftingWork() {
        FluidCapsuleItem cap1000 = (FluidCapsuleItem) ClayiumItems.byPath("fluid_capsule_1000").get();
        ItemStack capsule = new ItemStack(cap1000, 1);
        FluidCapsuleFluidHandler handler = new FluidCapsuleFluidHandler(capsule);
        assertEquals(1000, handler.getTankCapacity(0));
        assertEquals(0, handler.fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE));
        assertEquals(1000, handler.fill(new FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE));
        assertEquals(Fluids.WATER, handler.getFluidInTank(0).getFluid());
        assertEquals(1000, handler.getFluidInTank(0).getAmount());
        assertTrue(handler.drain(500, FluidAction.EXECUTE).isEmpty());
        FluidStack drained = handler.drain(1000, FluidAction.EXECUTE);
        assertEquals(Fluids.WATER, drained.getFluid());
        assertEquals(1000, drained.getAmount());
        assertTrue(handler.getFluidInTank(0).isEmpty());

        // Fluid Transfer Machine empties WATER_BUCKET -> BUCKET + filled fluid_capsule_1000
        ChemicalReactorBlockEntity ftm = new ChemicalReactorBlockEntity(
                BlockPos.ZERO,
                ClayiumBlocks.byPath("advanced_fluid_transfer_machine").get().defaultBlockState()
        );
        assertEquals("fluid_transfer_machine", ftm.getRecipeCategoryId());
        ftm.getClayEnergyStorage().setStored(10_000L);
        ftm.setStack(0, new ItemStack(Items.WATER_BUCKET));
        assertTrue(ftm.canProceedCraft());
        ftm.proceedCraft();
        assertTrue(ftm.getStack(0).isEmpty());
        assertTrue(ftm.getStack(2).is(Items.BUCKET));
        ItemStack filledCapOut = ftm.getStack(3);
        assertTrue(filledCapOut.is(cap1000));
        assertEquals(Fluids.WATER, filledCapOut.get(ClayiumDataComponents.FLUID_CONTENT.get()).getFluid());
        assertEquals(1000, filledCapOut.get(ClayiumDataComponents.FLUID_CONTENT.get()).getAmount());
        assertEquals(9_000L, ftm.getClayEnergy());

        // Fluid Transfer Machine refills BUCKET + filled fluid_capsule_1000 -> WATER_BUCKET
        ftm.setStack(2, ItemStack.EMPTY);
        ftm.setStack(3, ItemStack.EMPTY);
        ftm.setStack(0, new ItemStack(Items.BUCKET));
        ftm.setStack(1, filledCapOut.copy());
        assertTrue(ftm.canProceedCraft());
        ftm.proceedCraft();
        assertTrue(ftm.getStack(0).isEmpty());
        assertTrue(ftm.getStack(1).isEmpty());
        assertTrue(ftm.getStack(2).is(Items.WATER_BUCKET));
        assertEquals(8_000L, ftm.getClayEnergy());

        // Dynamic special crafting recipes cover Auto-Eat, Storage upgrade, capsules, and fluid buckets
        List<RecipeHolder<CraftingRecipe>> specials = ClayiumJeiCatalog.buildSpecialCraftingRecipes();
        Set<ResourceLocation> ids = specials.stream().map(RecipeHolder::id).collect(Collectors.toSet());
        assertTrue(ids.contains(ClayiumMod.id("jei/auto_eat_0_to_1")));
        assertTrue(ids.contains(ClayiumMod.id("jei/auto_eat_1_to_0")));
        assertTrue(ids.contains(ClayiumMod.id("jei/storage_container_upgrade")));
        assertTrue(ids.stream().anyMatch(id -> id.getPath().startsWith("jei/capsule_compress_water_")));
        assertTrue(ids.stream().anyMatch(id -> id.getPath().startsWith("jei/capsule_packaging_")));
        assertTrue(ids.stream().anyMatch(id -> id.getPath().startsWith("jei/capsule_unpackaging_")));
    }

    @Test
    void jeiPluginAnnotationUidAndSubtypeInterpretersAreValid() throws IOException {
        assertTrue(IModPlugin.class.isAssignableFrom(ClayiumJeiPlugin.class));
        try (InputStream in = ClayiumJeiPlugin.class.getResourceAsStream("ClayiumJeiPlugin.class")) {
            assertNotNull(in);
            String bytecode = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            assertTrue(bytecode.contains("Lmezz/jei/api/JeiPlugin;"));
            assertTrue(bytecode.contains("getPluginUid"));
        }
        assertEquals(ClayiumMod.id("jei_plugin"), ClayiumJeiCatalog.PLUGIN_UID);

        FluidCapsuleItem cap1000 = (FluidCapsuleItem) ClayiumItems.byPath("fluid_capsule_1000").get();
        ItemStack emptyCap = new ItemStack(cap1000);
        ItemStack waterCap = ClayiumCreativeTabs.createFilledCapsule(cap1000, Fluids.WATER);
        ItemStack lavaCap = ClayiumCreativeTabs.createFilledCapsule(cap1000, Fluids.LAVA);

        assertNull(ClayiumJeiCatalog.interpretFluidCapsuleSubtype(emptyCap));
        String waterSub = ClayiumJeiCatalog.interpretFluidCapsuleSubtype(waterCap);
        String lavaSub = ClayiumJeiCatalog.interpretFluidCapsuleSubtype(lavaCap);
        assertNotNull(waterSub);
        assertNotEquals(waterSub, lavaSub);

        ItemStack baseStorage = new ItemStack(ClayiumItems.byPath("storage_container").get());
        ItemStack upgradedStorage = baseStorage.copy();
        upgradedStorage.set(
                ClayiumDataComponents.STORAGE_CONTENT.get(),
                new StorageContentData(Items.AIR, 0L, Integer.MAX_VALUE)
        );
        assertNull(ClayiumJeiCatalog.interpretStorageContainerSubtype(baseStorage));
        assertEquals("upgraded",
                ClayiumJeiCatalog.interpretStorageContainerSubtype(upgradedStorage));
    }
}
