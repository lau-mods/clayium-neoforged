package net.claustra01.clayium.integration.jei;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.ClayTreeEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.CobblestoneGeneratorEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.QuartzCrucibleEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SaltExtractorEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SolarClayFabricatorEntry;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.util.ClayiumFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * JEI description categories matching 1.7.10 {@code LoadNEIConfig} {@code NEIDescription} entries
 * (Cobblestone Generator, Salt Extractor, Quartz Crucible, Solar Clay Fabricator, and Clay Tree).
 */
public final class DescriptionJeiCategories {
    public static final int WIDTH = 166;
    public static final int TALL_HEIGHT = 120;
    public static final int COMPACT_HEIGHT = 65;

    private static final ResourceLocation SLOT_TEXTURE = ClayiumMod.id("textures/gui/slot.png");
    private static final ResourceLocation GUI_BACK = ClayiumMod.id("textures/gui/gui_back.png");

    private DescriptionJeiCategories() {}

    private static void drawExtendedBackground(
            IDrawableStatic topPane,
            IDrawableStatic slotBg,
            GuiGraphics guiGraphics,
            int totalHeight) {
        if (totalHeight > COMPACT_HEIGHT) {
            guiGraphics.fill(0, COMPACT_HEIGHT - 2, WIDTH, totalHeight, 0xFFC6C6C6);
        }
        topPane.draw(guiGraphics);
        slotBg.draw(guiGraphics, 74, 4);
    }

    public static final class CobblestoneGeneratorCategory implements IRecipeCategory<CobblestoneGeneratorEntry> {
        private final Component title = Component.translatable("recipe.CobblestoneGenerator");
        private final IDrawable icon;
        private final IDrawableStatic topPane;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic progressEmpty;
        private final IDrawableAnimated progressAnimated;

        public CobblestoneGeneratorCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath("clay_cobblestone_generator").get());
            this.topPane = guiHelper.drawableBuilder(ClayMachineJeiCategory.NEI_TEXTURE, 5, 11, WIDTH, COMPACT_HEIGHT)
                    .setTextureSize(256, 256).build();
            this.slotBg = guiHelper.drawableBuilder(SLOT_TEXTURE, 0, 0, 18, 18).setTextureSize(256, 256).build();
            this.progressEmpty = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 0, 24, 17)
                    .setTextureSize(256, 256).build();
            IDrawableStatic filled = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 17, 24, 17)
                    .setTextureSize(256, 256).build();
            this.progressAnimated = guiHelper.createAnimatedDrawable(filled, 40, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<CobblestoneGeneratorEntry> getRecipeType() {
            return ClayiumJeiRecipeTypes.COBBLESTONE_GENERATOR;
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
            return TALL_HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CobblestoneGeneratorEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.CATALYST, 75, 5).addItemStack(recipe.machine());
            builder.addOutputSlot(98, 21).addItemStack(recipe.result());
        }

        @Override
        public void draw(
                CobblestoneGeneratorEntry recipe,
                IRecipeSlotsView recipeSlotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            drawExtendedBackground(this.topPane, this.slotBg, guiGraphics, TALL_HEIGHT);
            this.progressEmpty.draw(guiGraphics, 71, 21);
            this.progressAnimated.draw(guiGraphics, 71, 21);

            Font font = Minecraft.getInstance().font;
            String ratePattern = Component.translatable("recipe.CobblestoneGenerator.efficiency").getString();
            String rateText = String.format(Locale.US, ratePattern, recipe.blocksPerTick());
            guiGraphics.drawString(font, rateText, 6, 43, 0xFF000000, false);
            guiGraphics.drawWordWrap(font, Component.translatable("recipe.CobblestoneGenerator.description"), 6, 54, 154, 0x404040);
        }
    }

    public static final class SaltExtractorCategory implements IRecipeCategory<SaltExtractorEntry> {
        private final Component title = Component.translatable("recipe.SaltExtractor");
        private final IDrawable icon;
        private final IDrawableStatic topPane;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic progressEmpty;
        private final IDrawableAnimated progressAnimated;

        public SaltExtractorCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath("basic_salt_extractor").get());
            this.topPane = guiHelper.drawableBuilder(ClayMachineJeiCategory.NEI_TEXTURE, 5, 11, WIDTH, COMPACT_HEIGHT)
                    .setTextureSize(256, 256).build();
            this.slotBg = guiHelper.drawableBuilder(SLOT_TEXTURE, 0, 0, 18, 18).setTextureSize(256, 256).build();
            this.progressEmpty = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 0, 24, 17)
                    .setTextureSize(256, 256).build();
            IDrawableStatic filled = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 17, 24, 17)
                    .setTextureSize(256, 256).build();
            this.progressAnimated = guiHelper.createAnimatedDrawable(filled, 40, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<SaltExtractorEntry> getRecipeType() {
            return ClayiumJeiRecipeTypes.SALT_EXTRACTOR;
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
            return TALL_HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, SaltExtractorEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.CATALYST, 75, 5).addItemStack(recipe.machine());
            builder.addOutputSlot(98, 21).addItemStack(recipe.result());
        }

        @Override
        public void draw(
                SaltExtractorEntry recipe,
                IRecipeSlotsView recipeSlotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            drawExtendedBackground(this.topPane, this.slotBg, guiGraphics, TALL_HEIGHT);
            this.progressEmpty.draw(guiGraphics, 71, 21);
            this.progressAnimated.draw(guiGraphics, 71, 21);

            Font font = Minecraft.getInstance().font;
            String ratePattern = Component.translatable("recipe.SaltExtractor.efficiency").getString();
            String rateText = String.format(Locale.US, ratePattern, recipe.itemsPerTick());
            guiGraphics.drawString(font, rateText, 6, 43, 0xFF000000, false);

            String energyPattern = Component.translatable("recipe.SaltExtractor.energyConsumption").getString();
            String energyText = String.format(Locale.US, energyPattern, ClayiumFormatting.formatClayEnergy(recipe.energyPerTick()));
            guiGraphics.drawString(font, energyText, 6, 52, 0xFF000000, false);

            guiGraphics.drawWordWrap(font, Component.translatable("recipe.SaltExtractor.description"), 6, 63, 154, 0x404040);
        }
    }

    public static final class QuartzCrucibleCategory implements IRecipeCategory<QuartzCrucibleEntry> {
        private final Component title = Component.translatable("recipe.QuartzCrucible");
        private final IDrawable icon;
        private final IDrawableStatic topPane;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic progressEmpty;
        private final IDrawableAnimated progressAnimated;

        public QuartzCrucibleCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath("quartz_crucible").get());
            this.topPane = guiHelper.drawableBuilder(ClayMachineJeiCategory.NEI_TEXTURE, 5, 11, WIDTH, COMPACT_HEIGHT)
                    .setTextureSize(256, 256).build();
            this.slotBg = guiHelper.drawableBuilder(SLOT_TEXTURE, 0, 0, 18, 18).setTextureSize(256, 256).build();
            this.progressEmpty = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 0, 24, 17)
                    .setTextureSize(256, 256).build();
            IDrawableStatic filled = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 17, 24, 17)
                    .setTextureSize(256, 256).build();
            this.progressAnimated = guiHelper.createAnimatedDrawable(filled, 40, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<QuartzCrucibleEntry> getRecipeType() {
            return ClayiumJeiRecipeTypes.QUARTZ_CRUCIBLE;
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
            return TALL_HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, QuartzCrucibleEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.CATALYST, 75, 5).addItemStack(recipe.crucible());
            builder.addInputSlot(52, 21).addItemStack(recipe.impureSilicon());
            builder.addInputSlot(35, 21).addItemStack(recipe.catalystString());
            builder.addOutputSlot(98, 21).addItemStack(recipe.result());
        }

        @Override
        public void draw(
                QuartzCrucibleEntry recipe,
                IRecipeSlotsView recipeSlotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            drawExtendedBackground(this.topPane, this.slotBg, guiGraphics, TALL_HEIGHT);
            this.progressEmpty.draw(guiGraphics, 71, 21);
            this.progressAnimated.draw(guiGraphics, 71, 21);

            Font font = Minecraft.getInstance().font;
            String timePattern = Component.translatable("recipe.QuartzCrucible.timeToCraft").getString();
            String timeText = String.format(Locale.US, timePattern, recipe.ticks(), recipe.ticks() / 20);
            guiGraphics.drawString(font, timeText, 6, 43, 0xFF000000, false);
            guiGraphics.drawWordWrap(font, Component.translatable("recipe.QuartzCrucible.description"), 6, 54, 154, 0x404040);
        }
    }

    public static final class SolarClayFabricatorCategory implements IRecipeCategory<SolarClayFabricatorEntry> {
        private final Component title = Component.translatable("recipe.SolarClayFabricator");
        private final IDrawable icon;
        private final IDrawableStatic topPane;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic progressEmpty;
        private final IDrawableAnimated progressAnimated;

        public SolarClayFabricatorCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath("solar_clay_fabricator_mk1").get());
            this.topPane = guiHelper.drawableBuilder(ClayMachineJeiCategory.NEI_TEXTURE, 5, 11, WIDTH, COMPACT_HEIGHT)
                    .setTextureSize(256, 256).build();
            this.slotBg = guiHelper.drawableBuilder(SLOT_TEXTURE, 0, 0, 18, 18).setTextureSize(256, 256).build();
            this.progressEmpty = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 0, 24, 17)
                    .setTextureSize(256, 256).build();
            IDrawableStatic filled = guiHelper.drawableBuilder(ClayMachineJeiCategory.PROGRESS_TEXTURE, 0, 17, 24, 17)
                    .setTextureSize(256, 256).build();
            this.progressAnimated = guiHelper.createAnimatedDrawable(filled, 40, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<SolarClayFabricatorEntry> getRecipeType() {
            return ClayiumJeiRecipeTypes.SOLAR_CLAY_FABRICATOR;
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
            return COMPACT_HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, SolarClayFabricatorEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.CATALYST, 75, 5).addItemStack(recipe.machine());
            List<ItemStack> inputs = Arrays.asList(recipe.input().getItems());
            var inputSlot = builder.addInputSlot(52, 21);
            if (!inputs.isEmpty()) {
                inputSlot.addItemStacks(inputs);
            }
            builder.addOutputSlot(98, 21).addItemStack(recipe.result());
        }

        @Override
        public void draw(
                SolarClayFabricatorEntry recipe,
                IRecipeSlotsView recipeSlotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            drawExtendedBackground(this.topPane, this.slotBg, guiGraphics, COMPACT_HEIGHT);
            this.progressEmpty.draw(guiGraphics, 71, 21);
            this.progressAnimated.draw(guiGraphics, 71, 21);

            Font font = Minecraft.getInstance().font;
            String timePattern = Component.translatable("recipe.SolarClayFabricator.timeToCraft").getString();
            long t = Math.max(1L, recipe.timeToCraft());
            String timeText = String.format(
                    Locale.US,
                    timePattern,
                    ClayiumFormatting.formatCraftTime(t),
                    t / 20L,
                    ClayiumFormatting.formatClayEnergy(recipe.totalEnergy() / t)
            );
            guiGraphics.drawString(font, timeText, 6, 43, 0xFF000000, false);
            guiGraphics.drawWordWrap(font, Component.translatable("recipe.SolarClayFabricator.description"), 6, 53, 154, 0x404040);
        }
    }

    public static final class ClayTreeCategory implements IRecipeCategory<ClayTreeEntry> {
        private final Component title = Component.translatable("recipe.ClayTree");
        private final IDrawable icon;
        private final IDrawableStatic tileBack;
        private final IDrawableStatic slotBg;

        public ClayTreeCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ClayiumBlocks.byPath("clay_tree_sapling").get());
            this.tileBack = guiHelper.drawableBuilder(GUI_BACK, 0, 0, 8, 8).setTextureSize(8, 8).build();
            this.slotBg = guiHelper.drawableBuilder(SLOT_TEXTURE, 0, 0, 18, 18).setTextureSize(256, 256).build();
        }

        @Override
        public RecipeType<ClayTreeEntry> getRecipeType() {
            return ClayiumJeiRecipeTypes.CLAY_TREE;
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
            return TALL_HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ClayTreeEntry recipe, IFocusGroup focuses) {
            builder.addOutputSlot(75, 5).addItemStacks(recipe.treeItems());
        }

        @Override
        public void draw(
                ClayTreeEntry recipe,
                IRecipeSlotsView recipeSlotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            guiGraphics.fill(0, 0, WIDTH, TALL_HEIGHT, 0xFFC6C6C6);
            this.tileBack.draw(guiGraphics, 0, 0);
            this.slotBg.draw(guiGraphics, 74, 4);

            Font font = Minecraft.getInstance().font;
            guiGraphics.drawWordWrap(font, Component.translatable("recipe.ClayTree.description"), 6, 26, 154, 0x404040);
        }
    }
}
