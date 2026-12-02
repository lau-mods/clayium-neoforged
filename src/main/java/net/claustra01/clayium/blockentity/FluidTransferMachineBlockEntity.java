package net.claustra01.clayium.blockentity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.claustra01.clayium.recipe.ClayMachineRecipe;
import net.claustra01.clayium.recipe.FluidTransferMachineRecipes;
import net.claustra01.clayium.registry.ClayiumBlockEntities;
import net.claustra01.clayium.transfer.ClayiumFluidTransfer;
import net.claustra01.clayium.transfer.ClayiumTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Advanced Fluid Transfer Machine (Tier 5): CE-powered fluid container filler/emptier and
 * direct container-to-container fluid exchanger backed by a 16,000 mB NeoForge {@link FluidTank}.
 */
public class FluidTransferMachineBlockEntity extends AbstractClayMachineBlockEntity {
    public static final int TANK_CAPACITY_MB = 16_000;
    public static final int SLOT_IN_A = 0;
    public static final int SLOT_IN_B = 1;
    public static final int SLOT_OUT_A = 2;
    public static final int SLOT_OUT_B = 3;
    public static final int SLOT_CE = 4;

    private final FluidTank tank = new FluidTank(TANK_CAPACITY_MB) {
        @Override
        protected void onContentsChanged() {
            FluidTransferMachineBlockEntity.this.markForSync();
        }
    };

    private int activeMode = MODE_NONE;
    private int activeSlot = -1;

    private static final int MODE_NONE = 0;
    private static final int MODE_PAIR = 1;
    private static final int MODE_DRAIN_TO_TANK = 2;
    private static final int MODE_FILL_FROM_TANK = 3;

    public FluidTransferMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ClayiumBlockEntities.FLUID_TRANSFER_MACHINE.get(), pos, state, 5);
        ensureTierInitialized();
    }

    @Override
    protected void initParams() {
        this.items = NonNullList.withSize(5, ItemStack.EMPTY);
        this.clayEnergySlot = SLOT_CE;
        this.listSlotsInsert.clear();
        this.listSlotsExtract.clear();
        this.listSlotsInsert.add(new int[]{SLOT_IN_A});
        this.listSlotsInsert.add(new int[]{SLOT_IN_B});
        this.listSlotsInsert.add(new int[]{SLOT_IN_A, SLOT_IN_B});
        this.listSlotsInsert.add(new int[]{SLOT_CE});
        this.listSlotsExtract.add(new int[]{SLOT_OUT_A});
        this.listSlotsExtract.add(new int[]{SLOT_OUT_B});
        this.listSlotsExtract.add(new int[]{SLOT_OUT_A, SLOT_OUT_B});
        this.insertRoutes = new int[]{ROUTE_DISABLED, 2, ROUTE_DISABLED, 3, ROUTE_DISABLED, ROUTE_DISABLED};
        this.maxAutoExtract = new int[]{-1, -1, -1, 1};
        this.extractRoutes = new int[]{2, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED};
        this.maxAutoInsert = new int[]{-1, -1, -1};
        this.slotsDrop = new int[]{SLOT_IN_A, SLOT_IN_B, SLOT_OUT_A, SLOT_OUT_B, SLOT_CE};
        this.autoInsert = true;
        this.autoExtract = true;
    }

    @Override
    protected void initParamsByTier(int tier) {
        setDefaultTransportationParamsByTier(tier, ParamMode.MACHINE);
    }

    @Override
    public String getRecipeCategoryId() {
        return "fluid_transfer_machine";
    }

    @Override
    public java.util.Collection<ClayMachineRecipe> getAvailableRecipes() {
        return FluidTransferMachineRecipes.buildDisplayRecipes();
    }

    public FluidTank getTank() {
        return this.tank;
    }

    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        return this.tank;
    }

    @Nullable
    private PairTransferPlan findPairTransfer() {
        ItemStack stackA = getStack(SLOT_IN_A);
        ItemStack stackB = getStack(SLOT_IN_B);
        if (stackA.isEmpty() || stackB.isEmpty()) {
            return null;
        }
        int[][] perms = {{SLOT_IN_A, SLOT_IN_B}, {SLOT_IN_B, SLOT_IN_A}};
        for (int[] perm : perms) {
            ItemStack srcStack = getStack(perm[0]);
            ItemStack dstStack = getStack(perm[1]);
            Optional<IFluidHandlerItem> srcOpt = FluidTransferMachineRecipes.getFluidHandler(srcStack.copyWithCount(1));
            Optional<IFluidHandlerItem> dstOpt = FluidTransferMachineRecipes.getFluidHandler(dstStack.copyWithCount(1));
            if (srcOpt.isEmpty() || dstOpt.isEmpty()) {
                continue;
            }
            IFluidHandlerItem srcHandler = srcOpt.get();
            IFluidHandlerItem dstHandler = dstOpt.get();
            FluidStack simDrain = srcHandler.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            if (simDrain.isEmpty()) {
                continue;
            }
            int accepted = dstHandler.fill(simDrain.copy(), FluidAction.EXECUTE);
            if (accepted <= 0) {
                continue;
            }
            // Re-verify exact partial drain if destination did not accept full drain
            IFluidHandlerItem exactSrc = FluidTransferMachineRecipes.getFluidHandler(srcStack.copyWithCount(1)).orElseThrow();
            FluidStack moved = exactSrc.drain(accepted, FluidAction.EXECUTE);
            if (moved.isEmpty()) {
                continue;
            }
            IFluidHandlerItem exactDst = FluidTransferMachineRecipes.getFluidHandler(dstStack.copyWithCount(1)).orElseThrow();
            int actualAccepted = exactDst.fill(moved.copy(), FluidAction.EXECUTE);
            if (actualAccepted != moved.getAmount()) {
                continue;
            }
            List<ItemStack> outputs = new ArrayList<>(2);
            ItemStack srcOut = exactSrc.getContainer();
            if (!srcOut.isEmpty()) {
                outputs.add(srcOut);
            }
            ItemStack dstOut = exactDst.getContainer();
            if (!dstOut.isEmpty()) {
                outputs.add(dstOut);
            }
            if (outputs.isEmpty() || ClayiumTransfer.canProduceItemStacks(
                    outputs, this.items, SLOT_OUT_A, SLOT_OUT_B + 1, getInventoryStackLimit(SLOT_OUT_A))) {
                return new PairTransferPlan(outputs);
            }
        }
        return null;
    }

    @Nullable
    private SingleTransferPlan findSingleTransfer() {
        int slotLimit = getInventoryStackLimit(SLOT_OUT_A);
        for (int slot : new int[]{SLOT_IN_A, SLOT_IN_B}) {
            ItemStack stack = getStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            // Check drain container -> tank
            Optional<IFluidHandlerItem> drainOpt = FluidTransferMachineRecipes.getFluidHandler(stack.copyWithCount(1));
            if (drainOpt.isPresent()) {
                IFluidHandlerItem probeDrain = drainOpt.get();
                FluidStack drained = probeDrain.drain(Math.max(1, this.tank.getSpace()), FluidAction.EXECUTE);
                if (!drained.isEmpty() && this.tank.fill(drained, FluidAction.SIMULATE) == drained.getAmount()) {
                    ItemStack out = probeDrain.getContainer();
                    if (out.isEmpty() || ClayiumTransfer.canProduceItemStack(out, this.items, SLOT_OUT_A, SLOT_OUT_B + 1, slotLimit) >= out.getCount()) {
                        return new SingleTransferPlan(MODE_DRAIN_TO_TANK, slot);
                    }
                }
            }
            // Check fill container <- tank
            if (!this.tank.isEmpty()) {
                Optional<IFluidHandlerItem> fillOpt = FluidTransferMachineRecipes.getFluidHandler(stack.copyWithCount(1));
                if (fillOpt.isPresent()) {
                    IFluidHandlerItem probeFill = fillOpt.get();
                    FluidStack avail = this.tank.getFluid();
                    int accepted = probeFill.fill(avail.copy(), FluidAction.EXECUTE);
                    if (accepted > 0 && this.tank.drain(avail.copyWithAmount(accepted), FluidAction.SIMULATE).getAmount() == accepted) {
                        ItemStack out = probeFill.getContainer();
                        if (out.isEmpty() || ClayiumTransfer.canProduceItemStack(out, this.items, SLOT_OUT_A, SLOT_OUT_B + 1, slotLimit) >= out.getCount()) {
                            return new SingleTransferPlan(MODE_FILL_FROM_TANK, slot);
                        }
                    }
                }
            }
        }
        return null;
    }

    private void resetActiveJob() {
        this.activeMode = MODE_NONE;
        this.activeSlot = -1;
        this.machineCraftTime = 0L;
        this.machineConsumingEnergy = 0L;
    }

    @Override
    public boolean canProceedCraft() {
        return findPairTransfer() != null || findSingleTransfer() != null;
    }

    @Override
    public void proceedCraft() {
        if (this.activeMode == MODE_NONE) {
            if (findPairTransfer() != null) {
                this.activeMode = MODE_PAIR;
                this.activeSlot = -1;
            } else {
                SingleTransferPlan plan = findSingleTransfer();
                if (plan == null) {
                    return;
                }
                this.activeMode = plan.mode();
                this.activeSlot = plan.slot();
            }
            this.machineConsumingEnergy = Math.max(1L, (long) ((float) FluidTransferMachineRecipes.ENERGY_PER_TICK * this.multConsumingEnergy));
            this.machineTimeToCraft = Math.max(1L, (long) ((float) FluidTransferMachineRecipes.DURATION_TICKS * this.multCraftTime));
        }

        if (!canProceedCraft()) {
            resetActiveJob();
            return;
        }

        if (consumeClayEnergy(this.machineConsumingEnergy)) {
            this.machineCraftTime++;
            this.doingWork = true;
            if (this.machineCraftTime >= this.machineTimeToCraft) {
                completeJob();
                resetActiveJob();
                if (this.externalControlState > 0) {
                    this.externalControlState--;
                    if (this.externalControlState == 0) {
                        this.externalControlState = -1;
                    }
                }
                markForSync();
            }
        }
    }

    private void completeJob() {
        int slotLimit = getInventoryStackLimit(SLOT_OUT_A);
        if (this.activeMode == MODE_PAIR) {
            PairTransferPlan pair = findPairTransfer();
            if (pair != null) {
                for (ItemStack out : pair.outputs()) {
                    ClayiumTransfer.produceItemStack(out, this.items, SLOT_OUT_A, SLOT_OUT_B + 1, slotLimit);
                }
                consumeSingleInput(SLOT_IN_A);
                consumeSingleInput(SLOT_IN_B);
                return;
            }
        }
        int targetSlot = this.activeSlot >= 0 ? this.activeSlot : SLOT_IN_A;
        if (!ClayiumFluidTransfer.tryDrainOrFillContainerSlot(
                this.tank, this.items, targetSlot, SLOT_OUT_A, SLOT_OUT_B + 1, slotLimit, true)) {
            int other = targetSlot == SLOT_IN_A ? SLOT_IN_B : SLOT_IN_A;
            ClayiumFluidTransfer.tryDrainOrFillContainerSlot(
                    this.tank, this.items, other, SLOT_OUT_A, SLOT_OUT_B + 1, slotLimit, true);
        }
    }

    private void consumeSingleInput(int slot) {
        ItemStack stack = getStack(slot);
        if (!stack.isEmpty()) {
            stack.shrink(1);
            if (stack.isEmpty()) {
                setStack(slot, ItemStack.EMPTY);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag tankTag = new CompoundTag();
        this.tank.writeToNBT(registries, tankTag);
        tag.put("Tank", tankTag);
        tag.putByte("ActiveMode", (byte) this.activeMode);
        tag.putByte("ActiveSlot", (byte) this.activeSlot);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Tank")) {
            this.tank.readFromNBT(registries, tag.getCompound("Tank"));
        } else {
            this.tank.setFluid(FluidStack.EMPTY);
        }
        this.activeMode = tag.getByte("ActiveMode");
        this.activeSlot = tag.getByte("ActiveSlot");
    }

    private record PairTransferPlan(List<ItemStack> outputs) {}

    private record SingleTransferPlan(int mode, int slot) {}
}
