package net.claustra01.clayium.recipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.claustra01.clayium.item.FluidCapsuleFluidHandler;
import net.claustra01.clayium.item.FluidCapsuleItem;
import net.claustra01.clayium.recipe.ClayMachineRecipeLookup.PermutationMatch;
import net.claustra01.clayium.registry.ClayiumCreativeTabs;
import net.claustra01.clayium.registry.ClayiumDataComponents;
import net.claustra01.clayium.registry.ClayiumItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/**
 * Dynamic container-capsule exchange recipes for the Fluid Transfer Machine (Tier 5, 1,000 uCE/t x 1 tick),
 * matching 1.7.10 {@code ClayiumCore} FluidContainerRegistry integration via NeoForge fluid capabilities.
 */
public final class FluidTransferMachineRecipes {
    public static final int REQUIRED_TIER = 5;
    public static final long ENERGY_PER_TICK = 1_000L;
    public static final long DURATION_TICKS = 1L;
    private static final String CATEGORY_ID = "fluid_transfer_machine";
    private static final String[] CAPSULE_PATHS = {
            "fluid_capsule_1000",
            "fluid_capsule_125",
            "fluid_capsule_25",
            "fluid_capsule_5",
            "fluid_capsule_1"
    };

    private FluidTransferMachineRecipes() {}

    public static boolean isFluidCapsuleEnabled() {
        return ClayiumCreativeTabs.isFluidCapsuleEnabled();
    }

    @Nullable
    public static FluidCapsuleItem findCapsuleForCapacity(int amountMb) {
        for (String path : CAPSULE_PATHS) {
            if (ClayiumItems.byPath(path).get() instanceof FluidCapsuleItem cap && cap.getCapacityMb() == amountMb) {
                return cap;
            }
        }
        return null;
    }

    public static Optional<IFluidHandlerItem> getFluidHandler(ItemStack singleCopy) {
        if (singleCopy.isEmpty()) {
            return Optional.empty();
        }
        Optional<IFluidHandlerItem> cap = FluidUtil.getFluidHandler(singleCopy);
        if (cap.isPresent()) {
            return cap;
        }
        if (singleCopy.getItem() instanceof FluidCapsuleItem) {
            return Optional.of(new FluidCapsuleFluidHandler(singleCopy));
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

    @Nullable
    public static PermutationMatch findDynamicMatch(
            ItemStack slot0,
            ItemStack slot1,
            int machineTier,
            Predicate<ClayMachineRecipe> canFitOutputs) {
        if (machineTier < REQUIRED_TIER || !isFluidCapsuleEnabled()) {
            return null;
        }

        // Case A: 2-input filling (filled FluidCapsuleItem + empty external fluid container)
        int[][] fillPerms = {{0, 1}, {1, 0}};
        for (int[] perm : fillPerms) {
            ItemStack first = perm[0] == 0 ? slot0 : slot1;
            ItemStack second = perm[1] == 0 ? slot0 : slot1;
            if (first.isEmpty() || second.isEmpty()) {
                continue;
            }
            if (!(first.getItem() instanceof FluidCapsuleItem cap) || second.getItem() instanceof FluidCapsuleItem) {
                continue;
            }
            SimpleFluidContent content = first.get(ClayiumDataComponents.FLUID_CONTENT.get());
            if (content == null || content.isEmpty() || content.getAmount() != cap.getCapacityMb()) {
                continue;
            }
            Optional<IFluidHandlerItem> opt = getFluidHandler(second.copyWithCount(1));
            if (opt.isEmpty()) {
                continue;
            }
            IFluidHandlerItem handler = opt.get();
            if (handler.getTanks() <= 0 || !handler.getFluidInTank(0).isEmpty()) {
                continue;
            }
            int filled = handler.fill(content.copy(), FluidAction.EXECUTE);
            ItemStack resultContainer = handler.getContainer();
            if (filled == cap.getCapacityMb() && !resultContainer.isEmpty()) {
                ClayMachineRecipe recipe = new ClayMachineRecipe(
                        CATEGORY_ID,
                        List.of(
                                new CountedIngredient(ingredientForStack(first), 1),
                                new CountedIngredient(ingredientForStack(second), 1)
                        ),
                        List.of(resultContainer),
                        REQUIRED_TIER,
                        ENERGY_PER_TICK,
                        DURATION_TICKS,
                        0
                );
                if (canFitOutputs.test(recipe)) {
                    return new PermutationMatch(perm, recipe);
                }
            }
        }

        // Case B: 1-input emptying (filled external fluid container -> [emptyContainer], filledCapsule)
        int[][] emptyPerms = slot1.isEmpty() ? new int[][]{{0}}
                : (slot0.isEmpty() ? new int[][]{{1}} : new int[0][]);
        for (int[] perm : emptyPerms) {
            ItemStack container = perm[0] == 0 ? slot0 : slot1;
            if (container.isEmpty() || container.getItem() instanceof FluidCapsuleItem) {
                continue;
            }
            Optional<IFluidHandlerItem> opt = getFluidHandler(container.copyWithCount(1));
            if (opt.isEmpty()) {
                continue;
            }
            IFluidHandlerItem handler = opt.get();
            FluidStack drained = handler.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }
            FluidCapsuleItem targetCap = findCapsuleForCapacity(drained.getAmount());
            if (targetCap == null) {
                continue;
            }
            ItemStack filledCapsule = new ItemStack(targetCap, 1);
            filledCapsule.set(ClayiumDataComponents.FLUID_CONTENT.get(),
                    SimpleFluidContent.copyOf(drained.copyWithAmount(targetCap.getCapacityMb())));
            ItemStack emptyContainer = handler.getContainer();
            List<ItemStack> outputs = !emptyContainer.isEmpty()
                    ? List.of(emptyContainer, filledCapsule)
                    : List.of(filledCapsule);
            ClayMachineRecipe recipe = new ClayMachineRecipe(
                    CATEGORY_ID,
                    List.of(new CountedIngredient(ingredientForStack(container), 1)),
                    outputs,
                    REQUIRED_TIER,
                    ENERGY_PER_TICK,
                    DURATION_TICKS,
                    0
            );
            if (canFitOutputs.test(recipe)) {
                return new PermutationMatch(perm, recipe);
            }
        }

        return null;
    }

    public static List<ClayMachineRecipe> buildDisplayRecipes() {
        if (!isFluidCapsuleEnabled()) {
            return List.of();
        }
        List<ClayMachineRecipe> out = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        List<Fluid> sourceFluids = new ArrayList<>();
        List<Map.Entry<ResourceKey<Fluid>, Fluid>> fluidEntries = new ArrayList<>(BuiltInRegistries.FLUID.entrySet());
        fluidEntries.sort(Comparator.comparing(e -> e.getKey().location().toString()));
        for (var entry : fluidEntries) {
            Fluid fluid = entry.getValue();
            if (fluid != Fluids.EMPTY && fluid.isSource(fluid.defaultFluidState())) {
                sourceFluids.add(fluid);
            }
        }

        List<Map.Entry<ResourceKey<Item>, Item>> itemEntries = new ArrayList<>(BuiltInRegistries.ITEM.entrySet());
        itemEntries.sort(Comparator.comparing(e -> e.getKey().location().toString()));
        for (var entry : itemEntries) {
            Item item = entry.getValue();
            if (item instanceof FluidCapsuleItem) {
                continue;
            }
            ItemStack base = new ItemStack(item, 1);
            Optional<IFluidHandlerItem> initialOpt = getFluidHandler(base.copyWithCount(1));
            if (initialOpt.isEmpty()) {
                continue;
            }

            IFluidHandlerItem initial = initialOpt.get();
            FluidStack drained = initial.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                FluidCapsuleItem cap = findCapsuleForCapacity(drained.getAmount());
                if (cap != null) {
                    ItemStack filledCap = new ItemStack(cap, 1);
                    filledCap.set(ClayiumDataComponents.FLUID_CONTENT.get(),
                            SimpleFluidContent.copyOf(drained.copyWithAmount(cap.getCapacityMb())));
                    ItemStack emptyContainer = initial.getContainer();
                    addEmptyingAndRefillRecipes(out, seenKeys, base, emptyContainer, filledCap, drained);
                }
                continue;
            }

            // Empty external container: probe all registered source fluids across capsule capacities
            for (String capPath : CAPSULE_PATHS) {
                if (!(ClayiumItems.byPath(capPath).get() instanceof FluidCapsuleItem cap)) {
                    continue;
                }
                for (Fluid fluid : sourceFluids) {
                    Optional<IFluidHandlerItem> fillOpt = getFluidHandler(base.copyWithCount(1));
                    if (fillOpt.isEmpty()) {
                        continue;
                    }
                    IFluidHandlerItem fillHandler = fillOpt.get();
                    if (fillHandler.getTanks() <= 0 || !fillHandler.getFluidInTank(0).isEmpty()) {
                        continue;
                    }
                    FluidStack probe = new FluidStack(fluid, cap.getCapacityMb());
                    int accepted = fillHandler.fill(probe, FluidAction.EXECUTE);
                    ItemStack filledContainer = fillHandler.getContainer();
                    if (accepted == cap.getCapacityMb() && !filledContainer.isEmpty()) {
                        ItemStack filledCap = ClayiumCreativeTabs.createFilledCapsule(cap, fluid);
                        addRecipeIfUnique(out, seenKeys, new ClayMachineRecipe(
                                CATEGORY_ID,
                                List.of(
                                        new CountedIngredient(ingredientForStack(base), 1),
                                        new CountedIngredient(ingredientForStack(filledCap), 1)
                                ),
                                List.of(filledContainer),
                                REQUIRED_TIER,
                                ENERGY_PER_TICK,
                                DURATION_TICKS,
                                0
                        ));
                        addRecipeIfUnique(out, seenKeys, new ClayMachineRecipe(
                                CATEGORY_ID,
                                List.of(new CountedIngredient(ingredientForStack(filledContainer), 1)),
                                List.of(base.copy(), filledCap.copy()),
                                REQUIRED_TIER,
                                ENERGY_PER_TICK,
                                DURATION_TICKS,
                                0
                        ));
                    }
                }
            }
        }
        return out;
    }

    private static void addEmptyingAndRefillRecipes(
            List<ClayMachineRecipe> out,
            Set<String> seenKeys,
            ItemStack filledContainer,
            ItemStack emptyContainer,
            ItemStack filledCapsule,
            FluidStack fluid) {
        if (!emptyContainer.isEmpty()) {
            boolean canRoundTripRefill = false;
            Optional<IFluidHandlerItem> refillOpt = getFluidHandler(emptyContainer.copyWithCount(1));
            if (refillOpt.isPresent()) {
                IFluidHandlerItem refillHandler = refillOpt.get();
                if (refillHandler.getTanks() > 0 && refillHandler.getFluidInTank(0).isEmpty()) {
                    int accepted = refillHandler.fill(fluid.copy(), FluidAction.EXECUTE);
                    ItemStack refilled = refillHandler.getContainer();
                    canRoundTripRefill = accepted == fluid.getAmount()
                            && ItemStack.isSameItemSameComponents(refilled, filledContainer);
                }
            }
            if (canRoundTripRefill) {
                addRecipeIfUnique(out, seenKeys, new ClayMachineRecipe(
                        CATEGORY_ID,
                        List.of(
                                new CountedIngredient(ingredientForStack(emptyContainer), 1),
                                new CountedIngredient(ingredientForStack(filledCapsule), 1)
                        ),
                        List.of(filledContainer.copy()),
                        REQUIRED_TIER,
                        ENERGY_PER_TICK,
                        DURATION_TICKS,
                        0
                ));
            }
            addRecipeIfUnique(out, seenKeys, new ClayMachineRecipe(
                    CATEGORY_ID,
                    List.of(new CountedIngredient(ingredientForStack(filledContainer), 1)),
                    List.of(emptyContainer.copy(), filledCapsule.copy()),
                    REQUIRED_TIER,
                    ENERGY_PER_TICK,
                    DURATION_TICKS,
                    0
            ));
        } else {
            addRecipeIfUnique(out, seenKeys, new ClayMachineRecipe(
                    CATEGORY_ID,
                    List.of(new CountedIngredient(ingredientForStack(filledContainer), 1)),
                    List.of(filledCapsule.copy()),
                    REQUIRED_TIER,
                    ENERGY_PER_TICK,
                    DURATION_TICKS,
                    0
            ));
        }
    }

    private static void addRecipeIfUnique(List<ClayMachineRecipe> out, Set<String> seenKeys, ClayMachineRecipe recipe) {
        StringBuilder key = new StringBuilder();
        for (CountedIngredient ci : recipe.inputs()) {
            ItemStack[] stacks = ci.ingredient().getItems();
            key.append(stacks.length > 0 ? stackSignature(stacks[0]) : "empty").append('|');
        }
        key.append("=>");
        for (ItemStack res : recipe.results()) {
            key.append(stackSignature(res)).append('|');
        }
        if (seenKeys.add(key.toString())) {
            out.add(recipe);
        }
    }

    private static String stackSignature(ItemStack stack) {
        String itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        SimpleFluidContent fc = stack.get(ClayiumDataComponents.FLUID_CONTENT.get());
        if (fc != null && !fc.isEmpty()) {
            String fluidKey = BuiltInRegistries.FLUID.getKey(fc.getFluid()).toString();
            return itemKey + "@" + fluidKey + ":" + fc.getAmount() + "x" + stack.getCount();
        }
        return itemKey + "x" + stack.getCount();
    }
}
