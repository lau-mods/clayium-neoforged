package net.claustra01.clayium.transfer;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Direct NeoForge {@link IFluidHandler} and {@link IFluidHandlerItem} fluid transfer helpers
 * between NeoForge fluid handlers.
 */
public final class ClayiumFluidTransfer {
    private ClayiumFluidTransfer() {}

    /**
     * Pushes up to {@code maxMb} from {@code source} into an adjacent {@link IFluidHandler} in direction {@code worldDir}.
     *
     * @return actual mB transferred
     */
    public static int pushFluidToNeighbor(
            Level level,
            BlockPos pos,
            Direction worldDir,
            IFluidHandler source,
            int maxMb) {
        if (level == null || maxMb <= 0) {
            return 0;
        }
        BlockPos targetPos = pos.relative(worldDir);
        if (!level.hasChunkAt(targetPos)) {
            return 0;
        }
        IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, worldDir.getOpposite());
        if (target == null) {
            return 0;
        }
        FluidStack moved = FluidUtil.tryFluidTransfer(target, source, maxMb, true);
        return moved.getAmount();
    }

    /**
     * Pulls up to {@code maxMb} from an adjacent {@link IFluidHandler} in direction {@code worldDir} into {@code dest}.
     *
     * @return actual mB transferred
     */
    public static int pullFluidFromNeighbor(
            Level level,
            BlockPos pos,
            Direction worldDir,
            IFluidHandler dest,
            int maxMb) {
        if (level == null || maxMb <= 0) {
            return 0;
        }
        BlockPos sourcePos = pos.relative(worldDir);
        if (!level.hasChunkAt(sourcePos)) {
            return 0;
        }
        IFluidHandler source = level.getCapability(Capabilities.FluidHandler.BLOCK, sourcePos, worldDir.getOpposite());
        if (source == null) {
            return 0;
        }
        // A generic drain chooses the first available fluid, which may not match
        // a partially filled buffer even when another source tank has that fluid.
        if (dest.getTanks() == 1 && !dest.getFluidInTank(0).isEmpty()) {
            FluidStack requested = dest.getFluidInTank(0).copyWithAmount(maxMb);
            return FluidUtil.tryFluidTransfer(dest, source, requested, true).getAmount();
        }
        return FluidUtil.tryFluidTransfer(dest, source, maxMb, true).getAmount();
    }

    /**
     * Safely simulates draining or filling {@code inputSlot} against {@code tank} before committing
     * so a full output slot never partially consumes or duplicates fluid.
     */
    public static boolean tryDrainOrFillContainerSlot(
            FluidTank tank,
            List<ItemStack> inventory,
            int inputSlot,
            int outputRangeStart,
            int outputRangeEndExclusive,
            int outputSlotLimit,
            boolean execute) {
        if (inputSlot < 0 || inputSlot >= inventory.size()) {
            return false;
        }
        ItemStack input = inventory.get(inputSlot);
        if (input.isEmpty()) {
            return false;
        }
        // Check Drain first using pure ItemStack copy + tank.fill(..., SIMULATE)
        Optional<IFluidHandlerItem> probeDrainOpt = FluidContainerHelper.getFluidHandler(input.copyWithCount(1));
        if (probeDrainOpt.isPresent()) {
            IFluidHandlerItem probeDrain = probeDrainOpt.get();
            FluidStack simDrained = probeDrain.drain(Math.max(1, tank.getSpace()), FluidAction.EXECUTE);
            if (!simDrained.isEmpty()) {
                int accepted = tank.fill(simDrained, FluidAction.SIMULATE);
                if (accepted > 0) {
                    IFluidHandlerItem verifyDrain = FluidContainerHelper.getFluidHandler(input.copyWithCount(1)).orElseThrow();
                    FluidStack exactDrain = verifyDrain.drain(accepted, FluidAction.EXECUTE);
                    if (!exactDrain.isEmpty() && tank.fill(exactDrain, FluidAction.SIMULATE) == exactDrain.getAmount()) {
                        ItemStack expectedOut = verifyDrain.getContainer();
                        boolean fits = expectedOut.isEmpty() || ClayiumTransfer.canProduceItemStack(
                                expectedOut, inventory, outputRangeStart, outputRangeEndExclusive, outputSlotLimit) >= expectedOut.getCount();
                        if (fits) {
                            if (!execute) {
                                return true;
                            }
                            tank.fill(exactDrain, FluidAction.EXECUTE);
                            if (!expectedOut.isEmpty()) {
                                ClayiumTransfer.produceItemStack(expectedOut, inventory, outputRangeStart, outputRangeEndExclusive, outputSlotLimit);
                            }
                            input.shrink(1);
                            if (input.isEmpty()) {
                                inventory.set(inputSlot, ItemStack.EMPTY);
                            }
                            return true;
                        }
                    }
                }
            }
        }

        // Check Fill using pure ItemStack copy + tank.drain(..., SIMULATE)
        if (!tank.isEmpty()) {
            Optional<IFluidHandlerItem> probeFillOpt = FluidContainerHelper.getFluidHandler(input.copyWithCount(1));
            if (probeFillOpt.isPresent()) {
                IFluidHandlerItem probeFill = probeFillOpt.get();
                FluidStack avail = tank.getFluid();
                int accepted = probeFill.fill(avail.copy(), FluidAction.EXECUTE);
                if (accepted > 0) {
                    FluidStack simTankDrain = tank.drain(avail.copyWithAmount(accepted), FluidAction.SIMULATE);
                    if (simTankDrain.getAmount() == accepted) {
                        ItemStack expectedOut = probeFill.getContainer();
                        boolean fits = expectedOut.isEmpty() || ClayiumTransfer.canProduceItemStack(
                                expectedOut, inventory, outputRangeStart, outputRangeEndExclusive, outputSlotLimit) >= expectedOut.getCount();
                        if (fits) {
                            if (!execute) {
                                return true;
                            }
                            FluidStack drainedFromTank = tank.drain(simTankDrain, FluidAction.EXECUTE);
                            if (drainedFromTank.getAmount() == accepted) {
                                if (!expectedOut.isEmpty()) {
                                    ClayiumTransfer.produceItemStack(expectedOut, inventory, outputRangeStart, outputRangeEndExclusive, outputSlotLimit);
                                }
                                input.shrink(1);
                                if (input.isEmpty()) {
                                    inventory.set(inputSlot, ItemStack.EMPTY);
                                }
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }
}
