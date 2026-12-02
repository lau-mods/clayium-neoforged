package net.claustra01.clayium.recipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/**
 * Fluid container capability helpers and JEI display recipe builders for the
 * NeoForge {@code IFluidHandler}-backed Fluid Transfer Machine (Tier 5).
 */
public final class FluidTransferMachineRecipes {
    public static final int REQUIRED_TIER = 5;
    public static final long ENERGY_PER_TICK = 1_000L;
    public static final long DURATION_TICKS = 1L;
    private static final String CATEGORY_ID = "fluid_transfer_machine";

    private FluidTransferMachineRecipes() {}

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

    public static Ingredient ingredientForStack(ItemStack stack) {
        ItemStack single = stack.copyWithCount(1);
        return single.isComponentsPatchEmpty()
                ? Ingredient.of(single)
                : DataComponentIngredient.of(false, single);
    }

    /**
     * Builds representative JEI display recipes showing container emptying/refilling pairs
     * for all registered fluid containers.
     */
    public static List<ClayMachineRecipe> buildDisplayRecipes() {
        List<ClayMachineRecipe> out = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        List<Map.Entry<ResourceKey<Item>, Item>> itemEntries = new ArrayList<>(BuiltInRegistries.ITEM.entrySet());
        itemEntries.sort(Comparator.comparing(e -> e.getKey().location().toString()));
        for (var entry : itemEntries) {
            Item item = entry.getValue();
            ItemStack filled = new ItemStack(item, 1);
            Optional<IFluidHandlerItem> opt = getFluidHandler(filled.copyWithCount(1));
            if (opt.isEmpty()) {
                continue;
            }
            IFluidHandlerItem handler = opt.get();
            FluidStack drained = handler.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }
            ItemStack emptyContainer = handler.getContainer();
            if (emptyContainer.isEmpty()) {
                continue;
            }
            addRecipeIfUnique(out, seenKeys, new ClayMachineRecipe(
                    CATEGORY_ID,
                    List.of(new CountedIngredient(ingredientForStack(filled), 1)),
                    List.of(emptyContainer.copy()),
                    REQUIRED_TIER,
                    ENERGY_PER_TICK,
                    DURATION_TICKS,
                    0
            ));

            Optional<IFluidHandlerItem> refillOpt = getFluidHandler(emptyContainer.copyWithCount(1));
            if (refillOpt.isPresent()) {
                IFluidHandlerItem refill = refillOpt.get();
                if (refill.fill(drained.copy(), FluidAction.EXECUTE) == drained.getAmount()
                        && ItemStack.isSameItemSameComponents(refill.getContainer(), filled)) {
                    addRecipeIfUnique(out, seenKeys, new ClayMachineRecipe(
                            CATEGORY_ID,
                            List.of(new CountedIngredient(ingredientForStack(emptyContainer), 1)),
                            List.of(filled.copy()),
                            REQUIRED_TIER,
                            ENERGY_PER_TICK,
                            DURATION_TICKS,
                            0
                    ));
                }
            }
        }
        return out;
    }

    private static void addRecipeIfUnique(List<ClayMachineRecipe> out, Set<String> seenKeys, ClayMachineRecipe recipe) {
        StringBuilder key = new StringBuilder();
        for (CountedIngredient ci : recipe.inputs()) {
            ItemStack[] stacks = ci.ingredient().getItems();
            key.append(stacks.length > 0 ? BuiltInRegistries.ITEM.getKey(stacks[0].getItem()) : "empty").append('|');
        }
        key.append("=>");
        for (ItemStack res : recipe.results()) {
            key.append(BuiltInRegistries.ITEM.getKey(res.getItem())).append('x').append(res.getCount()).append('|');
        }
        if (seenKeys.add(key.toString())) {
            out.add(recipe);
        }
    }
}
