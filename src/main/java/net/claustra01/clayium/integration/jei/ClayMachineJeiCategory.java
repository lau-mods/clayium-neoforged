package net.claustra01.clayium.integration.jei;

import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineCategorySpec;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineDisplayEntry;
import net.claustra01.clayium.recipe.CountedIngredient;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.util.ClayiumFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * JEI category for all 25 {@code ClayMachineRecipe} machine categories matching 1.7.10 {@code NEIClayMachines}.
 */
public class ClayMachineJeiCategory implements IRecipeCategory<MachineDisplayEntry> {
    public static final int WIDTH = 166;
    public static final int HEIGHT = 65;

    static final ResourceLocation NEI_TEXTURE = ClayiumMod.id("textures/gui/nei.png");
    static final ResourceLocation PROGRESS_TEXTURE = ClayiumMod.id("textures/gui/progressbarfurnace.png");

    private final RecipeType<MachineDisplayEntry> recipeType;
    private final Component title;
    private final IDrawable icon;
    private final IDrawableStatic background;
    private final IDrawableStatic progressEmpty;
    private final IDrawableAnimated progressAnimated;

    public ClayMachineJeiCategory(IGuiHelper guiHelper, RecipeType<MachineDisplayEntry> recipeType, MachineCategorySpec spec) {
        this.recipeType = recipeType;
        this.title = Component.translatable(spec.titleKey());
        String iconPath = spec.catalystPaths().isEmpty() ? "basic_assembler" : spec.catalystPaths().getFirst();
        this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath(iconPath).get());
        this.background = guiHelper.drawableBuilder(NEI_TEXTURE, 5, 11, WIDTH, HEIGHT).setTextureSize(256, 256).build();
        this.progressEmpty = guiHelper.drawableBuilder(PROGRESS_TEXTURE, 0, 0, 24, 17).setTextureSize(256, 256).build();
        IDrawableStatic filled = guiHelper.drawableBuilder(PROGRESS_TEXTURE, 0, 17, 24, 17).setTextureSize(256, 256).build();
        this.progressAnimated = guiHelper.createAnimatedDrawable(filled, 40, IDrawableAnimated.StartDirection.LEFT, false);
    }

    @Override
    public RecipeType<MachineDisplayEntry> getRecipeType() {
        return this.recipeType;
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MachineDisplayEntry recipe, IFocusGroup focuses) {
        List<CountedIngredient> inputs = recipe.inputs();
        for (int i = 0; i < inputs.size(); i++) {
            List<ItemStack> stacks = ClayiumJeiCatalog.expandedInputStacks(inputs.get(i));
            var slot = builder.addInputSlot(52 - i * 17, 21);
            if (!stacks.isEmpty()) {
                slot.addItemStacks(stacks);
            }
        }
        List<ItemStack> results = recipe.results();
        for (int i = 0; i < results.size(); i++) {
            builder.addOutputSlot(98 + i * 17, 21).addItemStack(results.get(i));
        }
    }

    @Override
    public void draw(
            MachineDisplayEntry recipe,
            IRecipeSlotsView recipeSlotsView,
            GuiGraphics guiGraphics,
            double mouseX,
            double mouseY) {
        this.background.draw(guiGraphics);
        this.progressEmpty.draw(guiGraphics, 71, 21);
        this.progressAnimated.draw(guiGraphics, 71, 21);

        Font font = Minecraft.getInstance().font;
        if (recipe.tier() >= 0) {
            guiGraphics.drawString(font, "Tier: " + recipe.tier(), 6, 43, 0xFF000000, false);
        }
        String energyLine = formatEnergyTimeLine(recipe.energyPerTick(), recipe.durationTicks());
        if (!energyLine.isEmpty()) {
            guiGraphics.drawString(font, energyLine, 6, 52, 0xFF000000, false);
        }
    }

    public static String formatEnergyTimeLine(long energy, long time) {
        if (energy < 0L) {
            return time < 0L ? "" : ClayiumFormatting.formatCraftTime(time) + "t";
        }
        if (time < 0L) {
            return ClayiumFormatting.formatClayEnergy(energy) + "CE";
        }
        return ClayiumFormatting.formatClayEnergy(energy)
                + "CE/t x "
                + ClayiumFormatting.formatCraftTime(time)
                + "t = "
                + ClayiumFormatting.formatClayEnergy((double) energy * (double) time)
                + "CE";
    }
}
