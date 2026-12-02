package net.claustra01.clayium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.claustra01.clayium.block.MetalChestBlock;
import net.claustra01.clayium.blockentity.CentrifugeBlockEntity;
import net.claustra01.clayium.blockentity.ChemicalReactorBlockEntity;
import net.claustra01.clayium.blockentity.ClayFabricatorBlockEntity;
import net.claustra01.clayium.blockentity.ClayWorkTableBlockEntity;
import net.claustra01.clayium.blockentity.PANAdapterBlockEntity;
import net.claustra01.clayium.blockentity.SimpleClayMachineBlockEntity;
import net.claustra01.clayium.client.renderer.MetalChestRenderer;
import net.claustra01.clayium.menu.ClayWorkTableMenu;
import net.claustra01.clayium.pan.PANClayMachinesFactory;
import net.claustra01.clayium.recipe.ClayMachineRecipe;
import net.claustra01.clayium.recipe.ClayMachineRecipeLookup;
import net.claustra01.clayium.recipe.ClayWorkTableRecipe;
import net.claustra01.clayium.recipe.CountedIngredient;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.registry.ClayiumItems;
import net.minecraft.SharedConstants;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MachineAndGuiBugfixTest {
    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void simpleMachineFallsBackToSmallerBatchRecipesWhenOutputIsPartiallyFilled() {
        SimpleClayMachineBlockEntity grinder = assertInstanceOf(
                SimpleClayMachineBlockEntity.class,
                createBe("basic_grinder")
        );
        grinder.setOverrideRecipesForTest(List.of(
                batchRecipe("grinder", Items.COBBLESTONE, Items.GRAVEL, 1, 1),
                batchRecipe("grinder", Items.COBBLESTONE, Items.GRAVEL, 4, 4),
                batchRecipe("grinder", Items.COBBLESTONE, Items.GRAVEL, 16, 16),
                batchRecipe("grinder", Items.COBBLESTONE, Items.GRAVEL, 64, 64)
        ));

        grinder.setStack(0, new ItemStack(Items.COBBLESTONE, 64));
        grinder.setStack(1, new ItemStack(Items.GRAVEL, 50));
        grinder.getClayEnergyStorage().addEnergy(10_000L);

        // 64x does not fit (50 + 64 > 64) -> must fall back to 4x (50 + 4 = 54 <= 64), NOT stall
        assertTrue(grinder.canProceedCraft());
        while (grinder.canProceedCraft()) {
            grinder.proceedCraft();
        }
        assertEquals(64, grinder.getStack(1).getCount());
        assertEquals(50, grinder.getStack(0).getCount());
        assertFalse(grinder.canProceedCraft());
    }

    @Test
    void recipeSelectionPrefersLargestInputCountLikeOriginalRegardlessOfOrder() {
        // Generated data carries no explicit priority (0), so the input count alone must decide
        List<ClayMachineRecipe> recipes = new java.util.ArrayList<>();
        for (int count : new int[]{1, 64, 4, 16}) {
            recipes.add(new ClayMachineRecipe("grinder",
                    List.of(new CountedIngredient(Ingredient.of(Items.COBBLESTONE), count)),
                    List.of(new ItemStack(Items.GRAVEL, count)), 0, 1L, 1L, 0));
        }
        assertEquals(16, ClayMachineRecipeLookup.findBestSingle(recipes, new ItemStack(Items.COBBLESTONE, 20), 0)
                .inputs().getFirst().count());
        assertEquals(64, ClayMachineRecipeLookup.findBestSingle(recipes.reversed(), new ItemStack(Items.COBBLESTONE, 64), 0)
                .inputs().getFirst().count());
        assertEquals(1, ClayMachineRecipeLookup.findBestSingle(recipes, new ItemStack(Items.COBBLESTONE, 3), 0)
                .inputs().getFirst().count());

        // Clay Work Table: button 3 on 7 plates -> large plate (6) wins over blade (1), and the work buffer is fully consumed
        ClayWorkTableBlockEntity wt = assertInstanceOf(ClayWorkTableBlockEntity.class, createBe("clay_work_table"));
        Item plate = ClayiumItems.byPath("clay_plate").get();
        Item largePlate = ClayiumItems.byPath("clay_large_plate").get();
        wt.setOverrideRecipesForTest(List.of(
                new ClayWorkTableRecipe(new CountedIngredient(Ingredient.of(plate), 1), 3,
                        new ItemStack(ClayiumItems.byPath("clay_blade").get()), new ItemStack(Items.CLAY_BALL, 2), 1),
                new ClayWorkTableRecipe(new CountedIngredient(Ingredient.of(plate), 6), 3,
                        new ItemStack(largePlate), ItemStack.EMPTY, 2)
        ));
        wt.setStack(0, new ItemStack(plate, 7));
        wt.setStack(1, new ItemStack(ClayiumItems.byPath("clay_rolling_pin").get()));
        wt.pushButton(3);
        wt.pushButton(3);
        assertTrue(wt.getStack(2).is(largePlate));
        assertTrue(wt.getStack(4).isEmpty());
        assertEquals(1, wt.getStack(0).getCount());
    }

    @Test
    void multiOutputMachinesMergeAcrossOutputRangeEvenWhenFirstOutputSlotDiffers() {
        CentrifugeBlockEntity cf = assertInstanceOf(
                CentrifugeBlockEntity.class,
                createBe("precision_centrifuge")
        );
        cf.setOverrideRecipesForTest(List.of(
                batchRecipe("centrifuge", Items.GRAVEL, Items.CLAY, 1, 1)
        ));
        cf.setStack(0, new ItemStack(Items.GRAVEL, 5));
        cf.setStack(1, new ItemStack(Items.IRON_INGOT, 1));
        cf.setStack(2, new ItemStack(Items.CLAY, 62));
        cf.setStack(3, new ItemStack(Items.GOLD_INGOT, 1));
        cf.setStack(4, new ItemStack(Items.DIAMOND, 1));
        cf.getClayEnergyStorage().addEnergy(100_000L);

        assertTrue(cf.canProceedCraft());
        while (cf.canProceedCraft()) {
            cf.proceedCraft();
        }
        assertEquals(1, cf.getStack(1).getCount());
        assertEquals(64, cf.getStack(2).getCount());
        assertEquals(3, cf.getStack(0).getCount());

        ChemicalReactorBlockEntity cr = assertInstanceOf(
                ChemicalReactorBlockEntity.class,
                createBe("basic_chemical_reactor")
        );
        cr.setOverrideRecipesForTest(List.of(
                new ClayMachineRecipe(
                        "chemical_reactor",
                        List.of(
                                new CountedIngredient(Ingredient.of(Items.SAND), 1),
                                new CountedIngredient(Ingredient.of(Items.WATER_BUCKET), 1)
                        ),
                        List.of(new ItemStack(Items.CLAY_BALL, 2)),
                        4,
                        1L,
                        1L,
                        0
                )
        ));
        cr.setStack(0, new ItemStack(Items.SAND, 2));
        cr.setStack(1, new ItemStack(Items.WATER_BUCKET, 1));
        cr.setStack(2, new ItemStack(Items.GOLD_INGOT, 1));
        cr.setStack(3, new ItemStack(Items.CLAY_BALL, 62));
        cr.getClayEnergyStorage().addEnergy(10_000L);

        assertTrue(cr.canProceedCraft());
        cr.proceedCraft();
        assertEquals(64, cr.getStack(3).getCount());
        assertEquals(1, cr.getStack(2).getCount());

        ClayFabricatorBlockEntity fabricator = assertInstanceOf(
                ClayFabricatorBlockEntity.class,
                createBe("clay_fabricator_mk1")
        );
        Item clayBlock = Items.CLAY;
        fabricator.setStack(0, new ItemStack(clayBlock, 10));
        fabricator.setStack(1, new ItemStack(clayBlock, 60));
        assertFalse(fabricator.canProceedCraft());
        fabricator.setStack(1, new ItemStack(clayBlock, 54));
        assertTrue(fabricator.canProceedCraft());
    }

    @Test
    void clayWorkTableKeepsButtonsEnabledWithWorkBufferAndCraftsIntoNonEmptyOutput() {
        ClayWorkTableBlockEntity wt = assertInstanceOf(
                ClayWorkTableBlockEntity.class,
                createBe("clay_work_table")
        );
        Item plate = ClayiumItems.byPath("clay_plate").get();
        wt.setOverrideRecipesForTest(List.of(new ClayWorkTableRecipe(
                new CountedIngredient(Ingredient.of(Items.CLAY_BALL), 1),
                3,
                new ItemStack(plate, 1),
                ItemStack.EMPTY,
                2
        )));

        wt.setStack(0, new ItemStack(Items.CLAY_BALL, 1));
        wt.setStack(1, new ItemStack(ClayiumItems.byPath("clay_rolling_pin").get()));
        wt.setStack(2, new ItemStack(plate, 1));

        // Before click 1: button 3 enabled even with existing output
        assertEquals(1 << 2, ClayWorkTableMenu.computeButtonMask(wt));

        // Click 1 moves sole item from Slot 0 to Slot 4 work buffer; Slot 0 is now EMPTY
        wt.pushButton(3);
        assertTrue(wt.getStack(0).isEmpty());
        assertFalse(wt.getStack(4).isEmpty());
        assertEquals(1, wt.cookTime);
        assertEquals(3, wt.cookingMethod);
        // Synced button mask must STILL report button 3 active on click 2
        assertEquals(1 << 2, ClayWorkTableMenu.computeButtonMask(wt));

        // Click 2 finishes continuously into Slot 2 (count 1 -> 2)
        wt.pushButton(3);
        assertEquals(2, wt.getStack(2).getCount());
        assertTrue(wt.getStack(4).isEmpty());

        // Continuous craft with new material while Slot 2 is non-empty
        wt.setStack(0, new ItemStack(Items.CLAY_BALL, 1));
        assertEquals(1 << 2, ClayWorkTableMenu.computeButtonMask(wt));
        wt.pushButton(3);
        wt.pushButton(3);
        assertEquals(3, wt.getStack(2).getCount());
    }

    @Test
    void panAdapterAggregatesSplitPatternItemsAndPreservesPagesIndependently() {
        List<ItemStack> merged = PANClayMachinesFactory.mergePatternItems(List.of(
                new ItemStack(Items.CLAY_BALL, 1),
                new ItemStack(Items.CLAY_BALL, 1),
                ItemStack.EMPTY,
                new ItemStack(Items.CLAY_BALL, 2)
        ));
        assertEquals(1, merged.size());
        assertEquals(4, merged.getFirst().getCount());

        ClayMachineRecipe fourToOne = batchRecipe("condenser", Items.CLAY_BALL, Items.CLAY, 4, 1);
        ClayMachineRecipe matched = ClayMachineRecipeLookup.findBestSingle(List.of(fourToOne), merged.getFirst(), 4);
        assertNotNull(matched);
        assertEquals(Items.CLAY, matched.results().getFirst().getItem());

        PANAdapterBlockEntity adapter = assertInstanceOf(
                PANAdapterBlockEntity.class,
                createBe("pure_antimatter_pan_adapter")
        );
        assertEquals(2, adapter.getPageNum());
        adapter.setStack(0, new ItemStack(Items.COBBLESTONE, 1));
        adapter.setStack(9, new ItemStack(Items.GRAVEL, 1));
        adapter.setStack(PANAdapterBlockEntity.SLOTS_PER_PAGE, new ItemStack(Items.SAND, 1));

        assertEquals(Items.COBBLESTONE, adapter.getStack(0).getItem());
        assertEquals(Items.GRAVEL, adapter.getStack(9).getItem());
        assertEquals(Items.SAND, adapter.getStack(PANAdapterBlockEntity.SLOTS_PER_PAGE).getItem());
    }

    @Test
    void metalChestLayerAndGeneratedChestItemModelsAreValid() throws IOException {
        ModelPart root = MetalChestRenderer.createBodyLayer().bakeRoot();
        for (int i = 0; i < 3; i++) {
            assertNotNull(root.getChild("lid_" + i));
            assertNotNull(root.getChild("lock_" + i));
            assertNotNull(root.getChild("bottom_" + i));
        }

        Path projectDir = Path.of(System.getProperty("clayium.projectDir", "."));
        Path genItems = projectDir.resolve("src/generated/resources/assets/clayium_neoforged/models/item");
        int checked = 0;
        for (var entry : ClayiumBlocks.all().entrySet()) {
            if (entry.getValue().get() instanceof MetalChestBlock) {
                JsonObject obj = JsonParser.parseString(
                        Files.readString(genItems.resolve(entry.getKey() + ".json"))
                ).getAsJsonObject();
                assertEquals("minecraft:item/chest", obj.get("parent").getAsString(), entry.getKey());
                checked++;
            }
        }
        assertEquals(57, checked);
    }

    private static ClayMachineRecipe batchRecipe(
            String category,
            Item input,
            Item output,
            int inCount,
            int outCount) {
        return new ClayMachineRecipe(
                category,
                List.of(new CountedIngredient(Ingredient.of(input), inCount)),
                List.of(new ItemStack(output, outCount)),
                1,
                1L,
                1L,
                inCount
        );
    }

    private static BlockEntity createBe(String path) {
        Block block = ClayiumBlocks.byPath(path).get();
        return ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
    }
}
