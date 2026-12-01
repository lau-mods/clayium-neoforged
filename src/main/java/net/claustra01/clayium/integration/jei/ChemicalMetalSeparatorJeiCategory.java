package net.claustra01.clayium.integration.jei;

import java.util.List;
import java.util.Locale;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SeparatorDisplayEntry;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * JEI category for Chemical Metal Separator showing weighted drop probabilities matching 1.7.10 {@code NEIMetalSeparator}.
 */
public class ChemicalMetalSeparatorJeiCategory implements IRecipeCategory<SeparatorDisplayEntry> {
    private final Component title = Component.translatable("recipe.ChemicalMetalSeparator");
    private final IDrawable icon;
    private final IDrawableStatic background;
    private final IDrawableStatic progressEmpty;
    private final IDrawableAnimated progressAnimated;

    public ChemicalMetalSeparatorJeiCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath("chemical_metal_separator").get());
        this.background = guiHelper.drawableBuilder(ClayMachineJeiCategory.NEI_TEXTURE, 5, 11,
                ClayMachineJeiCategory.WIDTH, ClayMachineJeiCategory.HEIGHT).setTextureSize(256, 256).build();
        this.progressEmpty = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 0, 24, 17)
                .setTextureSize(256, 256).build();
        IDrawableStatic filled = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 17, 24, 17)
                .setTextureSize(256, 256).build();
        this.progressAnimated = guiHelper.createAnimatedDrawable(filled, 40, IDrawableAnimated.StartDirection.LEFT, false);
    }

    @Override
    public RecipeType<SeparatorDisplayEntry> getRecipeType() {
        return ClayiumJeiRecipeTypes.CHEMICAL_METAL_SEPARATOR;
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    @Override
    public int getWidth() {
        return ClayMachineJeiCategory.WIDTH;
    }

    @Override
    public int getHeight() {
        return ClayMachineJeiCategory.HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, SeparatorDisplayEntry recipe, IFocusGroup focuses) {
        List<ItemStack> stacks = ClayiumJeiCatalog.expandedInputStacks(recipe.input());
        var inputSlot = builder.addInputSlot(52, 21);
        if (!stacks.isEmpty()) {
            inputSlot.addItemStacks(stacks);
        }
        builder.addOutputSlot(98, 21).addItemStack(recipe.result());
    }

    @Override
    public void draw(
            SeparatorDisplayEntry recipe,
            IRecipeSlotsView recipeSlotsView,
            GuiGraphics guiGraphics,
            double mouseX,
            double mouseY) {
        this.background.draw(guiGraphics);
        this.progressEmpty.draw(guiGraphics, 71, 21);
        this.progressAnimated.draw(guiGraphics, 71, 21);

        Font font = Minecraft.getInstance().font;
        String prob = String.format(Locale.US, "%3.2f%%", recipe.probability() * 100.0);
        guiGraphics.drawString(font, prob, 69, 10, 0xFF000000, false);
        guiGraphics.drawString(font, "Tier: " + recipe.tier(), 6, 43, 0xFF000000, false);
        String energyLine = ClayMachineJeiCategory.formatEnergyTimeLine(recipe.energyPerTick(), recipe.durationTicks());
        guiGraphics.drawString(font, energyLine, 6, 52, 0xFF000000, false);
    }
}
