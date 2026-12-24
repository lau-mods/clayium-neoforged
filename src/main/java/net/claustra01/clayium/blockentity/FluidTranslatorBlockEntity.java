package net.claustra01.clayium.blockentity;

import javax.annotation.Nullable;
import net.claustra01.clayium.registry.ClayiumBlockEntities;
import net.claustra01.clayium.registry.ClayiumDataComponents;
import net.claustra01.clayium.transfer.ClayiumFluidTransfer;
import net.claustra01.clayium.transfer.FluidContainerHelper;
import net.claustra01.clayium.util.ClayDirection;
import net.claustra01.clayium.util.ClayDirection.RelativeSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Fluid Buffer (T4..T13): stores fluid directly in a tier-scaled NeoForge {@link FluidTank}
 * and exposes {@link IFluidHandler}. Route 0 handles fluid auto-extract/insert in mB;
 * route 1 handles container item transport across input slot 0 and output slot 1.
 */
public class FluidTranslatorBlockEntity extends TieredClayContainerBlockEntity {
    public static final int SLOT_CONTAINER_IN = 0;
    public static final int SLOT_CONTAINER_OUT = 1;

    private final FluidTank tank = new FluidTank(capacityForTier(4)) {
        @Override
        protected void onContentsChanged() {
            FluidTranslatorBlockEntity.this.markForSync();
        }
    };

    public FluidTranslatorBlockEntity(BlockPos pos, BlockState state) {
        super(ClayiumBlockEntities.FLUID_TRANSLATOR.get(), pos, state, 2);
        ensureTierInitialized();
    }

    public static int capacityForTier(int tier) {
        int clamped = Math.max(4, Math.min(13, tier));
        return 1000 * (1 << (clamped - 2)); // T4=4000, T5=8000, T6=16000, ..., T13=2048000 mB
    }

    @Override
    protected void initParams() {
        super.initParams();
        this.items = NonNullList.withSize(2, ItemStack.EMPTY);
        this.insertRoutes = new int[]{ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, 0, ROUTE_DISABLED, ROUTE_DISABLED};
        this.extractRoutes = new int[]{ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED};
        this.autoInsert = true;
        this.autoExtract = true;
        this.clayEnergySlot = -1;
        this.slotsDrop = new int[]{SLOT_CONTAINER_IN, SLOT_CONTAINER_OUT};
        this.listSlotsInsert.clear();
        this.listSlotsExtract.clear();
        // Route 0: fluid piping only (empty item slot array); Route 1: container input/output slots
        this.listSlotsInsert.add(new int[0]);
        this.listSlotsInsert.add(new int[]{SLOT_CONTAINER_IN});
        this.listSlotsExtract.add(new int[0]);
        this.listSlotsExtract.add(new int[]{SLOT_CONTAINER_OUT});
    }

    @Override
    protected void initParamsByTier(int tier) {
        setDefaultTransportationParamsByTier(tier, ParamMode.BUFFER);
        this.tank.setCapacity(capacityForTier(tier));
        if (!this.tank.getFluid().isEmpty() && this.tank.getFluidAmount() > this.tank.getCapacity()) {
            this.tank.getFluid().setAmount(this.tank.getCapacity());
        }
    }

    public FluidTank getTank() {
        return this.tank;
    }

    public FluidStack getFluid() {
        return this.tank.getFluid();
    }

    public int getTransferRateMb() {
        return Math.min(this.tank.getCapacity(), Math.max(1000, this.maxAutoExtractDefault * 250));
    }

    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        // Original TileFluidTranslator accepts passive transfers on every face.
        // Routes select which faces actively push/pull fluid or containers.
        return this.tank;
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot == SLOT_CONTAINER_IN && FluidContainerHelper.isFluidContainer(stack);
    }

    public boolean canPushOrPullContainers() {
        return !getStack(SLOT_CONTAINER_IN).isEmpty();
    }

    @Override
    public void serverTick() {
        if (this.level != null && !this.level.isClientSide && canPushOrPullContainers()) {
            if (ClayiumFluidTransfer.tryDrainOrFillContainerSlot(
                    this.tank,
                    this.items,
                    SLOT_CONTAINER_IN,
                    SLOT_CONTAINER_OUT,
                    SLOT_CONTAINER_OUT + 1,
                    getInventoryStackLimit(SLOT_CONTAINER_OUT),
                    true)) {
                markForSync();
            }
        }
        super.serverTick();
    }

    @Override
    protected void doAutoExtractFromSide(RelativeSide relSide, Direction front) {
        int route = this.insertRoutes[relSide.id()];
        if (route == 0 && this.level != null) {
            int maxMb = this.maxAutoExtract != null && route < this.maxAutoExtract.length && this.maxAutoExtract[route] >= 0
                    ? Math.max(1000, this.maxAutoExtract[route] * 250)
                    : getTransferRateMb();
            ClayiumFluidTransfer.pullFluidFromNeighbor(
                    this.level, this.worldPosition, ClayDirection.sideToDirection(front, relSide), this.tank, maxMb);
        } else {
            super.doAutoExtractFromSide(relSide, front);
        }
    }

    @Override
    protected void doAutoInsertToSide(RelativeSide relSide, Direction front) {
        int route = this.extractRoutes[relSide.id()];
        if (route == 0 && this.level != null) {
            int maxMb = this.maxAutoInsert != null && route < this.maxAutoInsert.length && this.maxAutoInsert[route] >= 0
                    ? Math.max(1000, this.maxAutoInsert[route] * 250)
                    : getTransferRateMb();
            ClayiumFluidTransfer.pushFluidToNeighbor(
                    this.level, this.worldPosition, ClayDirection.sideToDirection(front, relSide), this.tank, maxMb);
        } else {
            super.doAutoInsertToSide(relSide, front);
        }
    }

    public void applyStackComponentData(ItemStack stack) {
        SimpleFluidContent content = stack.get(ClayiumDataComponents.FLUID_CONTENT.get());
        if (content != null && !content.isEmpty()) {
            FluidStack copy = content.copy();
            if (copy.getAmount() > this.tank.getCapacity()) {
                copy.setAmount(this.tank.getCapacity());
            }
            this.tank.setFluid(copy);
            markForSync();
        }
    }

    @Override
    public boolean canInsertItemUnsafe(int slot, ItemStack stack, int route) {
        return route == 1 && slot == SLOT_CONTAINER_IN;
    }

    @Override
    public boolean canExtractItemUnsafe(int slot, ItemStack stack, int route) {
        return route == 1 && slot == SLOT_CONTAINER_OUT;
    }

    @Override
    public boolean acceptEnergyClay() {
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag tankTag = new CompoundTag();
        this.tank.writeToNBT(registries, tankTag);
        tag.put("Tank", tankTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Tank")) {
            this.tank.readFromNBT(registries, tag.getCompound("Tank"));
        } else {
            this.tank.setFluid(FluidStack.EMPTY);
        }
    }
}
