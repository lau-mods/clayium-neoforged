package net.claustra01.clayium.transfer;

import java.util.Optional;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/**
 * Resolves the NeoForge {@link IFluidHandlerItem} of a single fluid container item (buckets, bottles, tanks).
 */
public final class FluidContainerHelper {
    private FluidContainerHelper() {}

    public static boolean isFluidContainer(ItemStack stack) {
        return !stack.isEmpty() && getFluidHandler(stack.copyWithCount(1)).isPresent();
    }

    public static Optional<IFluidHandlerItem> getFluidHandler(ItemStack singleCopy) {
        if (singleCopy.isEmpty()) {
            return Optional.empty();
        }
        Optional<IFluidHandlerItem> cap = FluidUtil.getFluidHandler(singleCopy);
        if (cap.isPresent()) {
            return cap;
        }
        if (singleCopy.getItem().getClass() == BucketItem.class || singleCopy.getItem() instanceof MilkBucketItem) {
            return Optional.of(new FluidBucketWrapper(singleCopy));
        }
        return Optional.empty();
    }
}
