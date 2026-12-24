package net.claustra01.clayium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.claustra01.clayium.blockentity.FluidTranslatorBlockEntity;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.transfer.ClayiumFluidTransfer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FluidRegressionTest {
    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private FluidTranslatorBlockEntity buffer() {
        return new FluidTranslatorBlockEntity(BlockPos.ZERO, ClayiumBlocks.byPath("basic_fluid_translator").get().defaultBlockState());
    }

    @Test
    void containerRouteSkipsUnrelatedItemsAndSupportsStacksOfEmptyBuckets() {
        var buffer = buffer();
        var handler = buffer.getItemHandler(Direction.SOUTH);
        var buckets = new ItemStack(Items.BUCKET, 3);
        assertFalse(handler.isItemValid(0, buckets)); // default fluid route
        buffer.insertRoutes[buffer.toRelativeSide(Direction.SOUTH).id()] = 1;
        assertFalse(handler.isItemValid(0, new ItemStack(Items.STONE)));
        assertFalse(buffer.getItemHandler(null).isItemValid(1, buckets));
        assertTrue(handler.isItemValid(0, buckets));
        assertTrue(handler.insertItem(0, buckets, false).isEmpty());
        buffer.getTank().setFluid(new FluidStack(Fluids.WATER, 2000));
        assertTrue(process(buffer, false));
        assertEquals(3, buffer.getStack(0).getCount());
        assertEquals(2000, buffer.getTank().getFluidAmount());
        assertTrue(process(buffer, true));
        assertFalse(process(buffer, true)); // filled bucket already occupies output
        assertEquals(2, buffer.getStack(0).getCount());
        assertTrue(buffer.getStack(1).is(Items.WATER_BUCKET));
        assertEquals(1000, buffer.getTank().getFluidAmount());
    }

    @Test
    void fullOrIncompatibleTankKeepsInputBucket() {
        var buffer = buffer();
        buffer.setStack(0, new ItemStack(Items.LAVA_BUCKET));
        buffer.getTank().setFluid(new FluidStack(Fluids.WATER, 1000));
        assertFalse(process(buffer, true));
        buffer.getTank().setFluid(new FluidStack(Fluids.LAVA, 3001));
        assertFalse(process(buffer, true));
        assertTrue(buffer.getStack(0).is(Items.LAVA_BUCKET));
        assertEquals(3001, buffer.getTank().getFluidAmount());
        buffer.getTank().setFluid(new FluidStack(Fluids.LAVA, 3000));
        assertTrue(process(buffer, true));
        assertEquals(4000, buffer.getTank().getFluidAmount());
        assertTrue(buffer.getStack(0).isEmpty());
        assertTrue(buffer.getStack(1).is(Items.BUCKET));
    }

    private boolean process(FluidTranslatorBlockEntity buffer, boolean execute) {
        return ClayiumFluidTransfer.tryDrainOrFillContainerSlot(buffer.getTank(), buffer.getItems(), 0, 1, 2, 64, execute);
    }
}
