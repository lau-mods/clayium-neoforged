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
import net.claustra01.clayium.recipe.ClayWorkTableRecipe;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI category for Clay Work Table matching 1.7.10 {@code NEIClayWorkTable}
 * (material/tool inputs, primary/secondary results, animated kneading bar, 6 action buttons, click count).
 */
public class ClayWorkTableJeiCategory implements IRecipeCategory<RecipeHolder<ClayWorkTableRecipe>> {
    public static final int WIDTH = 166;
    public static final int HEIGHT = 65;

    private static final ResourceLocation WORK_TABLE_TEXTURE = ClayiumMod.id("textures/gui/clayworktable.png");

    private final Component title = Component.translatable("recipe.ClayWorkTable");
    private final IDrawable icon;
    private final IDrawableStatic background;
    private final IDrawableAnimated progressAnimated;

    public ClayWorkTableJeiCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath("clay_work_table").get());
        this.background = guiHelper.drawableBuilder(WORK_TABLE_TEXTURE, 5, 11, WIDTH, HEIGHT).setTextureSize(256, 256).build();
        IDrawableStatic progress = guiHelper.drawableBuilder(WORK_TABLE_TEXTURE, 176, 0, 80, 16).setTextureSize(256, 256).build();
        this.progressAnimated = guiHelper.createAnimatedDrawable(progress, 40, IDrawableAnimated.StartDirection.LEFT, false);
    }

    @Override
    public RecipeType<RecipeHolder<ClayWorkTableRecipe>> getRecipeType() {
        return ClayiumJeiRecipeTypes.CLAY_WORK_TABLE;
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
    public void setRecipe(
            IRecipeLayoutBuilder builder,
            RecipeHolder<ClayWorkTableRecipe> holder,
            IFocusGroup focuses) {
        ClayWorkTableRecipe recipe = holder.value();
        List<ItemStack> inputs = ClayiumJeiCatalog.expandedInputStacks(recipe.input());
        var inputSlot = builder.addInputSlot(12, 19);
        if (!inputs.isEmpty()) {
            inputSlot.addItemStacks(inputs);
        }

        List<ItemStack> tools = ClayiumJeiCatalog.toolsForButton(recipe.buttonId());
        if (!tools.isEmpty()) {
            builder.addInputSlot(75, 6).addItemStacks(tools);
        }

        builder.addOutputSlot(138, 19).addItemStack(recipe.primaryResult());
        if (!recipe.secondaryResult().isEmpty()) {
            builder.addOutputSlot(138, 44).addItemStack(recipe.secondaryResult());
        }
    }

    @Override
    public void draw(
            RecipeHolder<ClayWorkTableRecipe> holder,
            IRecipeSlotsView recipeSlotsView,
            GuiGraphics guiGraphics,
            double mouseX,
            double mouseY) {
        ClayWorkTableRecipe recipe = holder.value();
        this.background.draw(guiGraphics);
        this.progressAnimated.draw(guiGraphics, 43, 18);

        for (int n = 0; n < 6; n++) {
            int j = n / 5;
            int i = n - j * 5;
            int x = 35 + 16 * n;
            int y = 41;
            int tx = 176 + 16 * i;
            int ty = 32 + 48 * j;
            guiGraphics.blit(WORK_TABLE_TEXTURE, x, y, tx, ty, 16, 16, 256, 256);
            if (n == recipe.buttonId() - 1) {
                guiGraphics.blit(WORK_TABLE_TEXTURE, x, y, tx, ty + 16, 16, 16, 256, 256);
            }
        }

        Font font = Minecraft.getInstance().font;
        String clicks = String.valueOf(recipe.clicks());
        int activeIdx = Math.max(0, recipe.buttonId() - 1);
        int textX = 35 + 16 * activeIdx + 8 - font.width(clicks) / 2;
        guiGraphics.drawString(font, clicks, textX, 31, 0xFF000000, false);
    }
}
