package net.claustra01.clayium;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.claustra01.clayium.component.ClayiumDataComponentTypes.FilterConfigData;
import net.claustra01.clayium.component.ClayiumDataComponentTypes.StorageContentData;
import net.claustra01.clayium.datagen.recipe.ClayiumRecipeHelper;
import net.claustra01.clayium.recipe.AutoEatGadgetSwitchRecipe;
import net.claustra01.clayium.recipe.ChemicalMetalSeparatorRecipe;
import net.claustra01.clayium.recipe.ChemicalMetalSeparatorRecipe.WeightedOutput;
import net.claustra01.clayium.recipe.ClayMachineRecipe;
import net.claustra01.clayium.recipe.ClayMachineRecipe.MachineInput;
import net.claustra01.clayium.recipe.ClayWorkTableRecipe;
import net.claustra01.clayium.recipe.CountedIngredient;
import net.claustra01.clayium.recipe.StorageContainerUpgradeRecipe;
import net.claustra01.clayium.registry.ClayiumDataComponents;
import net.claustra01.clayium.registry.ClayiumItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeParityTest {
    private static RegistryAccess.Frozen registries;

    @BeforeAll
    static void setup() {
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    @Test
    void recipeEnergyFormulaMatchesOriginal() {
        assertEquals(10L, ClayiumRecipeHelper.e(3));
        assertEquals(100L, ClayiumRecipeHelper.e(4));
        assertEquals(2500000L, ClayiumRecipeHelper.e(2.5, 8));
        assertEquals(900000000000L, ClayiumRecipeHelper.e(90.0, 12));
        assertEquals(1000000000000L, ClayiumRecipeHelper.e(10.0, 13));
    }

    @Test
    void clayMachineRecipeCodecAndStreamRoundTripPreservesLargeLongValues() {
        ClayMachineRecipe original = new ClayMachineRecipe(
                "reactor",
                List.of(
                        new CountedIngredient(Ingredient.of(Items.DIAMOND), 4),
                        new CountedIngredient(Ingredient.of(Items.EMERALD), 16)
                ),
                List.of(new ItemStack(Items.NETHER_STAR, 2)),
                13,
                100000000000L,
                1000000000000000000L,
                -5
        );

        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        DataResult<JsonElement> encoded = ClayMachineRecipe.Serializer.CODEC.codec().encodeStart(ops, original);
        assertTrue(encoded.isSuccess(), () -> "Encode failed: " + encoded.error());

        DataResult<ClayMachineRecipe> decoded = ClayMachineRecipe.Serializer.CODEC.codec().parse(ops, encoded.getOrThrow());
        assertTrue(decoded.isSuccess(), () -> "Decode failed: " + decoded.error());
        ClayMachineRecipe jsonCopy = decoded.getOrThrow();
        assertEquals("reactor", jsonCopy.categoryId());
        assertEquals(13, jsonCopy.tier());
        assertEquals(100000000000L, jsonCopy.energyPerTick());
        assertEquals(1000000000000000000L, jsonCopy.durationTicks());
        assertEquals(-5, jsonCopy.priority());
        assertEquals(2, jsonCopy.inputs().size());
        assertEquals(16, jsonCopy.inputs().get(1).count());
        assertEquals(2, jsonCopy.results().getFirst().getCount());

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        ClayMachineRecipe.Serializer.STREAM_CODEC.encode(buf, original);
        ClayMachineRecipe netCopy = ClayMachineRecipe.Serializer.STREAM_CODEC.decode(buf);
        assertEquals(1000000000000000000L, netCopy.durationTicks());
        assertEquals(100000000000L, netCopy.energyPerTick());
        assertEquals(13, netCopy.tier());
    }

    @Test
    void clayMachineRecipeMatchingHandlesTierCountSwappedOrderAndExtraSlotRejection() {
        ClayMachineRecipe oneInput = new ClayMachineRecipe(
                "grinder",
                List.of(new CountedIngredient(Ingredient.of(Items.COBBLESTONE), 4)),
                List.of(new ItemStack(Items.GRAVEL, 4)),
                4,
                100L,
                10L,
                0
        );
        assertFalse(oneInput.matches(new MachineInput(List.of(new ItemStack(Items.COBBLESTONE, 4)), 3), null));
        assertFalse(oneInput.matches(new MachineInput(List.of(new ItemStack(Items.COBBLESTONE, 3)), 4), null));
        assertTrue(oneInput.matches(new MachineInput(List.of(new ItemStack(Items.COBBLESTONE, 4)), 4), null));
        assertFalse(oneInput.matches(new MachineInput(List.of(new ItemStack(Items.COBBLESTONE, 4), new ItemStack(Items.DIRT)), 4), null));

        ClayMachineRecipe twoInputs = new ClayMachineRecipe(
                "alloy_smelter",
                List.of(
                        new CountedIngredient(Ingredient.of(Items.COPPER_INGOT), 3),
                        new CountedIngredient(Ingredient.of(Items.GOLD_INGOT), 1)
                ),
                List.of(new ItemStack(Items.NETHERITE_INGOT, 1)),
                6,
                10000L,
                40L,
                0
        );
        assertTrue(twoInputs.matches(new MachineInput(List.of(new ItemStack(Items.COPPER_INGOT, 3), new ItemStack(Items.GOLD_INGOT, 1)), 6), null));
        assertTrue(twoInputs.matches(new MachineInput(List.of(new ItemStack(Items.GOLD_INGOT, 1), new ItemStack(Items.COPPER_INGOT, 3)), 6), null));
        assertFalse(twoInputs.matches(new MachineInput(List.of(new ItemStack(Items.GOLD_INGOT, 1), new ItemStack(Items.COPPER_INGOT, 2)), 6), null));
    }

    @Test
    void clayWorkTableButtonToolRulesAndRoundTripMatchOriginal() {
        ClayWorkTableRecipe recipe = new ClayWorkTableRecipe(
                new CountedIngredient(Ingredient.of(Items.CLAY_BALL), 1),
                3,
                new ItemStack(Items.CLAY, 1),
                new ItemStack(Items.CLAY_BALL, 2),
                4
        );
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonElement json = ClayWorkTableRecipe.Serializer.CODEC.codec().encodeStart(ops, recipe).getOrThrow();
        ClayWorkTableRecipe parsed = ClayWorkTableRecipe.Serializer.CODEC.codec().parse(ops, json).getOrThrow();
        assertEquals(3, parsed.buttonId());
        assertEquals(4, parsed.clicks());
        assertEquals(2, parsed.secondaryResult().getCount());

        ItemStack pin = new ItemStack(ClayiumItems.byPath("clay_rolling_pin").get());
        ItemStack slicer = new ItemStack(ClayiumItems.byPath("clay_slicer").get());
        ItemStack spatula = new ItemStack(ClayiumItems.byPath("clay_spatula").get());
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(1, ItemStack.EMPTY));
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(2, ItemStack.EMPTY));
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(3, pin));
        assertFalse(ClayWorkTableRecipe.toolMatchesButton(3, slicer));
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(4, slicer));
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(4, spatula));
        assertFalse(ClayWorkTableRecipe.toolMatchesButton(5, slicer));
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(5, spatula));
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(6, slicer));
        assertTrue(ClayWorkTableRecipe.toolMatchesButton(6, spatula));
    }

    @Test
    void chemicalMetalSeparatorRollBoundaryMatchesWeightedSum() {
        ChemicalMetalSeparatorRecipe recipe = new ChemicalMetalSeparatorRecipe(
                new CountedIngredient(Ingredient.of(Items.CLAY_BALL), 1),
                6,
                5000L,
                40L,
                List.of(
                        new WeightedOutput(new ItemStack(Items.IRON_NUGGET), 200),
                        new WeightedOutput(new ItemStack(Items.GOLD_NUGGET), 288)
                )
        );
        assertEquals(488, recipe.totalWeight());
        assertTrue(recipe.selectRandom(new FixedRandom(0)).is(Items.IRON_NUGGET));
        assertTrue(recipe.selectRandom(new FixedRandom(199)).is(Items.IRON_NUGGET));
        assertTrue(recipe.selectRandom(new FixedRandom(200)).is(Items.GOLD_NUGGET));
        assertTrue(recipe.selectRandom(new FixedRandom(487)).is(Items.GOLD_NUGGET));
    }

    @Test
    void specialCraftingRecipesPreserveComponentsAndTransformCorrectly() {
        // AutoEat toggle preserves FILTER_CONFIG
        AutoEatGadgetSwitchRecipe autoEatRecipe = new AutoEatGadgetSwitchRecipe(CraftingBookCategory.MISC);
        ItemStack eat0 = new ItemStack(ClayiumItems.byPath("gadget_auto_eat0").get());
        FilterConfigData filter = new FilterConfigData("apple", true, ItemContainerContents.EMPTY);
        eat0.set(ClayiumDataComponents.FILTER_CONFIG.get(), filter);
        CraftingInput eatIn = CraftingInput.of(1, 1, List.of(eat0));
        assertTrue(autoEatRecipe.matches(eatIn, null));
        ItemStack eat1 = autoEatRecipe.assemble(eatIn, registries);
        assertTrue(eat1.is(ClayiumItems.byPath("gadget_auto_eat1").get()));
        assertEquals(filter, eat1.get(ClayiumDataComponents.FILTER_CONFIG.get()));

        // StorageContainer upgrade preserves stored item & count, upgrades maxStorage to Integer.MAX_VALUE
        StorageContainerUpgradeRecipe storageRecipe = new StorageContainerUpgradeRecipe(CraftingBookCategory.MISC);
        ItemStack container = new ItemStack(ClayiumItems.byPath("storage_container").get());
        container.set(ClayiumDataComponents.STORAGE_CONTENT.get(), new StorageContentData(Items.DIAMOND, 12345L, 65536));
        ItemStack core = new ItemStack(ClayiumItems.byPath("clay_core").get());
        CraftingInput storageIn = CraftingInput.of(2, 1, List.of(container, core));
        assertTrue(storageRecipe.matches(storageIn, null));
        ItemStack upgraded = storageRecipe.assemble(storageIn, registries);
        StorageContentData upgradedData = upgraded.get(ClayiumDataComponents.STORAGE_CONTENT.get());
        assertEquals(Items.DIAMOND, upgradedData.item());
        assertEquals(12345L, upgradedData.count());
        assertEquals(Integer.MAX_VALUE, upgradedData.maxStorage());
        // Already-upgraded storage_container cannot be upgraded again
        assertFalse(storageRecipe.matches(CraftingInput.of(2, 1, List.of(upgraded, core)), null));
    }

    @Test
    void fluidTranslatorAssemblerRecipeUsesVanillaBucketInsteadOfCapsules() throws java.io.IOException {
        java.nio.file.Path projectDir = java.nio.file.Path.of(System.getProperty("clayium.projectDir", "."));
        java.nio.file.Path recipeFile = projectDir.resolve("src/generated/resources/data/clayium_neoforged/recipe/assembler/basic_fluid_translator.json");
        String content = java.nio.file.Files.readString(recipeFile);
        assertTrue(content.contains("minecraft:bucket"), "Fluid translator recipe must use vanilla bucket");
        assertFalse(content.contains("fluid_capsule"), "Fluid translator recipe must not reference fluid capsules");
    }

    @Test
    void copperUnificationNetheriteAndModernVanillaRecipesMatchPhase2Spec() throws java.io.IOException {
        java.nio.file.Path projectDir = java.nio.file.Path.of(System.getProperty("clayium.projectDir", "."));
        java.nio.file.Path recipeRoot = projectDir.resolve("src/generated/resources/data/clayium_neoforged/recipe");

        // Copper dust smelting outputs vanilla copper ingot
        String copperSmelt = java.nio.file.Files.readString(recipeRoot.resolve("smelting/copper_ingot_from_dust.json"));
        assertTrue(copperSmelt.contains("\"clayium_neoforged:copper_dust\""));
        assertTrue(copperSmelt.contains("\"minecraft:copper_ingot\""));

        // No generated recipe references the removed Clayium copper ingot/block; exactly 2 netherite recipes exist
        List<String> netheriteFiles = new java.util.ArrayList<>();
        java.util.Map<String, String> transformerInputs = new java.util.HashMap<>();
        try (var stream = java.nio.file.Files.walk(recipeRoot)) {
            for (java.nio.file.Path p : stream.filter(java.nio.file.Files::isRegularFile)
                    .filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String rel = recipeRoot.relativize(p).toString().replace('\\', '/');
                String text = java.nio.file.Files.readString(p);
                assertFalse(text.contains("clayium_neoforged:copper_ingot"), "Old copper_ingot in " + rel);
                assertFalse(text.contains("clayium_neoforged:copper_block"), "Old copper_block in " + rel);
                if (text.contains("ancient_debris") || text.contains("netherite_scrap") || text.contains("netherite_ingot")) {
                    netheriteFiles.add(rel);
                }
                if (rel.startsWith("matter_transformer/")) {
                    com.google.gson.JsonObject obj = com.google.gson.JsonParser.parseString(text).getAsJsonObject();
                    String key = obj.getAsJsonArray("inputs").toString()
                            + (obj.has("neoforge:conditions") ? obj.get("neoforge:conditions").toString() : "");
                    String previous = transformerInputs.put(key, rel);
                    assertEquals(null, previous, "Matter Transformer input conflict between " + previous + " and " + rel);
                }
            }
        }
        java.util.Collections.sort(netheriteFiles);
        assertEquals(List.of("alloy_smelter/netherite_ingot.json", "grinder/netherite_scrap.json"), netheriteFiles);

        com.google.gson.JsonObject scrap = readJson(recipeRoot.resolve("grinder/netherite_scrap.json"));
        assertEquals(6, scrap.get("tier").getAsInt());
        assertEquals(1000L, scrap.get("energy").getAsLong());
        assertEquals(200L, scrap.get("time").getAsLong());
        assertEquals("minecraft:ancient_debris", firstInputIngredient(scrap).get("item").getAsString());
        assertEquals(2, scrap.getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt());

        com.google.gson.JsonObject ingot = readJson(recipeRoot.resolve("alloy_smelter/netherite_ingot.json"));
        assertEquals(6, ingot.get("tier").getAsInt());
        assertEquals(10000L, ingot.get("energy").getAsLong());
        assertEquals(100L, ingot.get("time").getAsLong());
        var ingotInputs = ingot.getAsJsonArray("inputs");
        assertEquals("minecraft:netherite_scrap",
                ingotInputs.get(0).getAsJsonObject().getAsJsonObject("ingredient").get("item").getAsString());
        assertEquals(4, ingotInputs.get(0).getAsJsonObject().get("count").getAsInt());
        assertEquals("c:ingots/gold",
                ingotInputs.get(1).getAsJsonObject().getAsJsonObject("ingredient").get("tag").getAsString());
        assertEquals(4, ingotInputs.get(1).getAsJsonObject().get("count").getAsInt());
        assertEquals(1, ingot.getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt());

        // Copper ore (incl. deepslate via c:ores/copper) and raw ore grinding, deepslate crushing, amethyst pair
        java.util.Set<String> grinderTags = new java.util.HashSet<>();
        try (var stream = java.nio.file.Files.list(recipeRoot.resolve("grinder"))) {
            for (java.nio.file.Path p : stream.toList()) {
                var ing = firstInputIngredient(readJson(p));
                if (ing.has("tag")) {
                    grinderTags.add(ing.get("tag").getAsString());
                }
            }
        }
        for (String tag : List.of("c:ores/copper", "c:raw_materials/iron", "c:raw_materials/gold", "c:raw_materials/copper",
                "c:storage_blocks/raw_iron", "c:storage_blocks/raw_gold", "c:storage_blocks/raw_copper")) {
            assertTrue(grinderTags.contains(tag), "Missing grinder recipe for " + tag);
        }
        for (String rel : List.of(
                "grinder/cobbled_deepslate.json",
                "condenser/amethyst_block.json",
                "decomposer/amethyst_shard.json",
                "matter_transformer/mangrove_log.json",
                "matter_transformer/mangrove_propagule.json",
                "matter_transformer/cherry_sapling.json",
                "matter_transformer/crimson_fungus.json",
                "matter_transformer/bamboo.json",
                "matter_transformer/cornflower.json",
                "matter_transformer/wither_rose.json",
                "matter_transformer/beetroot.json",
                "matter_transformer/sweet_berries.json",
                "matter_transformer/glow_berries.json",
                "matter_transformer/kelp.json",
                "matter_transformer/moss_block.json",
                "matter_transformer/mud.json",
                "matter_transformer/granite.json",
                "matter_transformer/deepslate.json",
                "matter_transformer/tuff.json",
                "matter_transformer/dripstone_block.json",
                "matter_transformer/blackstone.json",
                "matter_transformer/basalt.json",
                "matter_transformer/phantom_membrane.json",
                "matter_transformer/shulker_shell.json",
                "matter_transformer/amethyst_shard.json",
                "matter_transformer/prismarine_shard.json")) {
            assertTrue(java.nio.file.Files.isRegularFile(recipeRoot.resolve(rel)), "Missing " + rel);
        }
    }

    private static com.google.gson.JsonObject readJson(java.nio.file.Path path) throws java.io.IOException {
        return com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(path)).getAsJsonObject();
    }

    private static com.google.gson.JsonObject firstInputIngredient(com.google.gson.JsonObject recipe) {
        if (!recipe.has("inputs")) {
            return new com.google.gson.JsonObject();
        }
        return recipe.getAsJsonArray("inputs").get(0).getAsJsonObject().getAsJsonObject("ingredient");
    }

    private static final class FixedRandom implements RandomSource {
        private final int nextIntVal;

        FixedRandom(int nextIntVal) {
            this.nextIntVal = nextIntVal;
        }

        @Override
        public int nextInt(int bound) {
            return this.nextIntVal;
        }

        @Override
        public RandomSource fork() {
            return this;
        }

        @Override
        public net.minecraft.world.level.levelgen.PositionalRandomFactory forkPositional() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setSeed(long seed) {}

        @Override
        public int nextInt() {
            return this.nextIntVal;
        }

        @Override
        public long nextLong() {
            return this.nextIntVal;
        }

        @Override
        public boolean nextBoolean() {
            return false;
        }

        @Override
        public float nextFloat() {
            return 0.0F;
        }

        @Override
        public double nextDouble() {
            return 0.0;
        }

        @Override
        public double nextGaussian() {
            return 0.0;
        }
    }
}
