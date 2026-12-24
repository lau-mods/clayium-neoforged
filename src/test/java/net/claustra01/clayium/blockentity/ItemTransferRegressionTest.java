package net.claustra01.clayium.blockentity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.claustra01.clayium.registry.ClayiumBlocks;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ItemTransferRegressionTest {
    private static RegistryAccess.Frozen registries;

    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private static BlockState state(String id) {
        return ClayiumBlocks.byPath(id).get().defaultBlockState();
    }

    @Test
    void metalChestPreservesEverySlotAcrossByteBoundariesAndReadsLegacySaves() {
        MetalChestBlockEntity chest = new MetalChestBlockEntity(BlockPos.ZERO, state("europium_chest"));
        for (int i = 0; i < chest.getInventorySize(); i++) {
            chest.setStack(i, new ItemStack(i % 3 == 0 ? Items.GOLD_INGOT : Items.CLAY_BALL, i % 63 + 1));
        }
        CompoundTag legacy = ContainerHelper.saveAllItems(new CompoundTag(), chest.getItems(), registries);
        for (CompoundTag tag : new CompoundTag[]{legacy, chest.saveCustomOnly(registries), chest.getUpdateTag(registries)}) {
            MetalChestBlockEntity loaded = new MetalChestBlockEntity(BlockPos.ZERO, state("europium_chest"));
            loaded.loadCustomOnly(tag, registries);
            for (int i = 0; i < chest.getInventorySize(); i++) {
                assertTrue(ItemStack.matches(chest.getStack(i), loaded.getStack(i)), "slot " + i);
            }
        }
        chest.getItems().clear();
        chest.setStack(831, new ItemStack(Items.DIAMOND));
        chest.loadCustomOnly(chest.saveCustomOnly(registries), registries);
        assertTrue(chest.getStack(831).is(Items.DIAMOND));
        assertTrue(chest.getStack(63).isEmpty());
    }

    @Test
    void workTableEjectsOneResultPerNeighborAndLeavesToolAlone() {
        ClayWorkTableBlockEntity table = new ClayWorkTableBlockEntity(BlockPos.ZERO, state("clay_work_table"));
        table.setStack(1, new ItemStack(Items.STICK));
        table.setStack(2, new ItemStack(Items.CLAY));
        table.setStack(3, new ItemStack(Items.CLAY_BALL, 2));
        ItemStackHandler target = new ItemStackHandler(2);
        table.transferOutputs(target);
        assertTrue(target.getStackInSlot(0).is(Items.CLAY));
        assertTrue(target.getStackInSlot(1).isEmpty());
        assertTrue(table.getStack(2).isEmpty());
        table.transferOutputs(target);
        assertTrue(target.getStackInSlot(1).is(Items.CLAY_BALL));
        assertEquals(1, table.getStack(3).getCount());
        assertTrue(table.getStack(1).is(Items.STICK));
        assertTrue(table.getItemHandler(Direction.DOWN).extractItem(1, 1, false).isEmpty());
    }

    @Test
    void unsidedAutomationCannotMaterializeGhostItemsOrTamperWithWorkBuffers() {
        PANAdapterBlockEntity adapter = new PANAdapterBlockEntity(BlockPos.ZERO, state("pure_antimatter_pan_adapter"));
        adapter.setStack(0, new ItemStack(Items.STONE));
        adapter.setStack(9, new ItemStack(Items.DIAMOND));
        IItemHandler patterns = adapter.getItemHandler(null);
        for (int slot : new int[]{0, 9}) {
            assertTrue(patterns.getStackInSlot(slot).isEmpty());
            assertTrue(patterns.extractItem(slot, 1, true).isEmpty());
            assertTrue(patterns.extractItem(slot, 1, false).isEmpty());
            assertFalse(adapter.getStack(slot).isEmpty());
        }
        assertTrue(patterns.insertItem(PANAdapterBlockEntity.SUB_SLOT_START, new ItemStack(Items.STICK), false).isEmpty());
        assertTrue(patterns.extractItem(PANAdapterBlockEntity.SUB_SLOT_START, 1, false).is(Items.STICK));

        SimpleClayMachineBlockEntity grinder = new SimpleClayMachineBlockEntity(BlockPos.ZERO, state("basic_grinder"));
        IItemHandler machine = grinder.getItemHandler(null);
        grinder.setStack(2, new ItemStack(Items.COBBLESTONE));
        assertTrue(machine.extractItem(2, 1, false).isEmpty());
        assertFalse(machine.insertItem(2, new ItemStack(Items.COBBLESTONE), false).isEmpty());
        assertEquals(1, grinder.getStack(2).getCount());
        assertTrue(machine.insertItem(0, new ItemStack(Items.COBBLESTONE), false).isEmpty());
        grinder.setStack(1, new ItemStack(Items.GRAVEL));
        assertTrue(machine.extractItem(1, 1, false).is(Items.GRAVEL));

        BufferBlockEntity buffer = new BufferBlockEntity(BlockPos.ZERO, state("basic_buffer"));
        assertEquals(2, buffer.getItemHandler(null).getSlots());
        assertFalse(buffer.getItemHandler(null).insertItem(2, new ItemStack(Items.STONE), false).isEmpty());
    }
}
