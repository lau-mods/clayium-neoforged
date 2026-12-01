package net.claustra01.clayium.item;

import net.claustra01.clayium.registry.ClayiumDataComponents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Fixed-volume {@link IFluidHandlerItem} for {@link FluidCapsuleItem} matching 1.7.10 {@code FluidContainerRegistry}
 * exact-capacity packaging/unpackaging semantics.
 */
public class FluidCapsuleFluidHandler implements IFluidHandlerItem {
    private ItemStack container;

    public FluidCapsuleFluidHandler(ItemStack container) {
        this.container = container;
    }

    @Override
    public ItemStack getContainer() {
        return this.container;
    }

    private int capacityMb() {
        return this.container.getItem() instanceof FluidCapsuleItem cap ? cap.getCapacityMb() : 0;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (tank != 0) {
            return FluidStack.EMPTY;
        }
        SimpleFluidContent content = this.container.get(ClayiumDataComponents.FLUID_CONTENT.get());
        return content != null && !content.isEmpty() ? content.copy() : FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return tank == 0 ? capacityMb() : 0;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0 && !stack.isEmpty();
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        int cap = capacityMb();
        if (cap <= 0 || this.container.getCount() != 1 || resource.isEmpty()) {
            return 0;
        }
        SimpleFluidContent existing = this.container.get(ClayiumDataComponents.FLUID_CONTENT.get());
        if (existing != null && !existing.isEmpty()) {
            return 0;
        }
        if (resource.getAmount() < cap) {
            return 0;
        }
        if (action.execute()) {
            FluidStack filled = resource.copyWithAmount(cap);
            this.container.set(ClayiumDataComponents.FLUID_CONTENT.get(), SimpleFluidContent.copyOf(filled));
        }
        return cap;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        int cap = capacityMb();
        if (cap <= 0 || this.container.getCount() != 1 || resource.isEmpty() || resource.getAmount() < cap) {
            return FluidStack.EMPTY;
        }
        SimpleFluidContent existing = this.container.get(ClayiumDataComponents.FLUID_CONTENT.get());
        if (existing == null || existing.isEmpty()) {
            return FluidStack.EMPTY;
        }
        FluidStack stored = existing.copy();
        if (stored.getAmount() != cap || !FluidStack.isSameFluidSameComponents(stored, resource)) {
            return FluidStack.EMPTY;
        }
        if (action.execute()) {
            this.container.remove(ClayiumDataComponents.FLUID_CONTENT.get());
        }
        return stored.copyWithAmount(cap);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        int cap = capacityMb();
        if (cap <= 0 || this.container.getCount() != 1 || maxDrain < cap) {
            return FluidStack.EMPTY;
        }
        SimpleFluidContent existing = this.container.get(ClayiumDataComponents.FLUID_CONTENT.get());
        if (existing == null || existing.isEmpty()) {
            return FluidStack.EMPTY;
        }
        FluidStack stored = existing.copy();
        if (stored.getAmount() != cap) {
            return FluidStack.EMPTY;
        }
        if (action.execute()) {
            this.container.remove(ClayiumDataComponents.FLUID_CONTENT.get());
        }
        return stored.copyWithAmount(cap);
    }
}
