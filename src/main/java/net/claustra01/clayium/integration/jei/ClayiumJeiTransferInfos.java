package net.claustra01.clayium.integration.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import net.claustra01.clayium.menu.ClayCraftingTableMenu;
import net.claustra01.clayium.menu.ClayWorkTableMenu;
import net.claustra01.clayium.menu.ProcessingMachineMenu;
import net.claustra01.clayium.recipe.ClayWorkTableRecipe;
import net.claustra01.clayium.registry.ClayiumMenus;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI {@link IRecipeTransferInfo} handlers for Clay Crafting Table (with adjacent chest lookup),
 * Clay Work Table (material + tool slots), and Processing Machines (gated by category, tier, and slot count).
 */
public final class ClayiumJeiTransferInfos {
    private ClayiumJeiTransferInfos() {}

    public static final class ClayCraftingTableTransferInfo
            implements IRecipeTransferInfo<ClayCraftingTableMenu, RecipeHolder<CraftingRecipe>> {
        private final RecipeType<RecipeHolder<CraftingRecipe>> recipeType;

        public ClayCraftingTableTransferInfo(RecipeType<RecipeHolder<CraftingRecipe>> recipeType) {
            this.recipeType = recipeType;
        }

        @Override
        public Class<? extends ClayCraftingTableMenu> getContainerClass() {
            return ClayCraftingTableMenu.class;
        }

        @Override
        public Optional<MenuType<ClayCraftingTableMenu>> getMenuType() {
            return Optional.of(ClayiumMenus.CLAY_CRAFTING_TABLE.get());
        }

        @Override
        public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
            return this.recipeType;
        }

        @Override
        public boolean canHandle(ClayCraftingTableMenu container, RecipeHolder<CraftingRecipe> recipe) {
            return true;
        }

        @Override
        public List<Slot> getRecipeSlots(ClayCraftingTableMenu container, RecipeHolder<CraftingRecipe> recipe) {
            if (container.slots.size() < 9) {
                return List.of();
            }
            return List.copyOf(container.slots.subList(0, 9));
        }

        @Override
        public List<Slot> getInventorySlots(ClayCraftingTableMenu container, RecipeHolder<CraftingRecipe> recipe) {
            List<Slot> list = new ArrayList<>();
            int resultIdx = container.getResultSlotIndex();
            for (int i = 9; i < resultIdx && i < container.slots.size(); i++) {
                list.add(container.slots.get(i));
            }
            for (int i = container.getMachineSlotCount(); i < container.slots.size(); i++) {
                list.add(container.slots.get(i));
            }
            return list;
        }
    }

    public static final class ClayWorkTableTransferInfo
            implements IRecipeTransferInfo<ClayWorkTableMenu, RecipeHolder<ClayWorkTableRecipe>> {
        @Override
        public Class<? extends ClayWorkTableMenu> getContainerClass() {
            return ClayWorkTableMenu.class;
        }

        @Override
        public Optional<MenuType<ClayWorkTableMenu>> getMenuType() {
            return Optional.of(ClayiumMenus.CLAY_WORK_TABLE.get());
        }

        @Override
        public RecipeType<RecipeHolder<ClayWorkTableRecipe>> getRecipeType() {
            return ClayiumJeiRecipeTypes.CLAY_WORK_TABLE;
        }

        @Override
        public boolean canHandle(ClayWorkTableMenu container, RecipeHolder<ClayWorkTableRecipe> recipe) {
            return true;
        }

        @Override
        public List<Slot> getRecipeSlots(ClayWorkTableMenu container, RecipeHolder<ClayWorkTableRecipe> recipe) {
            if (container.slots.size() < 2) {
                return List.of();
            }
            return List.copyOf(container.slots.subList(0, 2));
        }

        @Override
        public List<Slot> getInventorySlots(ClayWorkTableMenu container, RecipeHolder<ClayWorkTableRecipe> recipe) {
            if (container.slots.size() <= 4) {
                return List.of();
            }
            return List.copyOf(container.slots.subList(4, container.slots.size()));
        }
    }

    public static final class ProcessingMachineTransferInfo<R>
            implements IRecipeTransferInfo<ProcessingMachineMenu, R> {
        private final RecipeType<R> recipeType;
        private final String categoryId;
        private final ToIntFunction<R> minTierFn;
        private final ToIntFunction<R> inputCountFn;

        public ProcessingMachineTransferInfo(
                RecipeType<R> recipeType,
                String categoryId,
                ToIntFunction<R> minTierFn,
                ToIntFunction<R> inputCountFn) {
            this.recipeType = recipeType;
            this.categoryId = categoryId;
            this.minTierFn = minTierFn;
            this.inputCountFn = inputCountFn;
        }

        @Override
        public Class<? extends ProcessingMachineMenu> getContainerClass() {
            return ProcessingMachineMenu.class;
        }

        @Override
        public Optional<MenuType<ProcessingMachineMenu>> getMenuType() {
            return Optional.of(ClayiumMenus.PROCESSING_MACHINE.get());
        }

        @Override
        public RecipeType<R> getRecipeType() {
            return this.recipeType;
        }

        @Override
        public boolean canHandle(ProcessingMachineMenu container, R recipe) {
            return this.categoryId.equals(container.getRecipeCategoryId())
                    && this.minTierFn.applyAsInt(recipe) <= container.getRecipeTier()
                    && this.inputCountFn.applyAsInt(recipe) <= container.getInputSlotCount();
        }

        @Override
        public List<Slot> getRecipeSlots(ProcessingMachineMenu container, R recipe) {
            int count = Math.min(container.getInputSlotCount(), container.slots.size());
            return List.copyOf(container.slots.subList(0, count));
        }

        @Override
        public List<Slot> getInventorySlots(ProcessingMachineMenu container, R recipe) {
            int start = container.getMachineSlotCount();
            if (start < 0 || start >= container.slots.size()) {
                return List.of();
            }
            return List.copyOf(container.slots.subList(start, container.slots.size()));
        }
    }
}
