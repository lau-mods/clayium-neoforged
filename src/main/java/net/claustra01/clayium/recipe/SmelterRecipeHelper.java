package net.claustra01.clayium.recipe;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * Vanilla furnace fallback of the Clayium Smelter matching 1.7.10 {@code SmeltingRecipe}: any furnace-smeltable
 * input is processed as a 1-input recipe (tier 0, 4 CE/t, 200 ticks before tier multipliers) and takes precedence
 * over the Clayium {@code smelter} recipes for that input.
 */
public final class SmelterRecipeHelper {
    public static final String CATEGORY = "smelter";
    public static final int VANILLA_SMELTING_TIER = 0;
    public static final long VANILLA_SMELTING_ENERGY = 4L;
    public static final long VANILLA_SMELTING_TIME = 200L;

    private SmelterRecipeHelper() {}

    @Nullable
    public static ClayMachineRecipe vanillaSmelting(@Nullable Level level, ItemStack input) {
        if (level == null || input.isEmpty()) {
            return null;
        }
        ItemStack single = input.copyWithCount(1);
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(single), level)
                .map(holder -> holder.value().getResultItem(level.registryAccess()).copy())
                .filter(out -> !out.isEmpty())
                .map(out -> new ClayMachineRecipe(
                        CATEGORY,
                        List.of(new CountedIngredient(Ingredient.of(single.getItem()), 1)),
                        List.of(out),
                        VANILLA_SMELTING_TIER,
                        VANILLA_SMELTING_ENERGY,
                        VANILLA_SMELTING_TIME,
                        0))
                .orElse(null);
    }
}
