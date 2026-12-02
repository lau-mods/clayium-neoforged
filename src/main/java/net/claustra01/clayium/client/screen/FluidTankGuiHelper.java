package net.claustra01.clayium.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Shared client GUI renderer for vertical fluid tank gauges and hover tooltips.
 */
final class FluidTankGuiHelper {
    private FluidTankGuiHelper() {}

    static void renderFluidTank(
            GuiGraphics guiGraphics,
            int x,
            int y,
            int width,
            int height,
            FluidStack fluidStack,
            int capacity) {
        // Dark tank border and inner recess
        guiGraphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF373737);
        guiGraphics.fill(x, y, x + width, y + height, 0xFF8B8B8B);

        if (fluidStack.isEmpty() || capacity <= 0) {
            return;
        }

        int filledHeight = Math.max(1, (int) Math.min(height, (long) fluidStack.getAmount() * height / capacity));
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluidStack.getFluid());
        ResourceLocation stillTexture = ext.getStillTexture(fluidStack);
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(stillTexture);
        int argb = ext.getTintColor(fluidStack);
        float a = ((argb >> 24) & 0xFF) / 255.0F;
        if (a <= 0.0F) {
            a = 1.0F;
        }
        float r = ((argb >> 16) & 0xFF) / 255.0F;
        float g = ((argb >> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;

        int remaining = filledHeight;
        int bottomY = y + height;
        while (remaining > 0) {
            int sliceH = Math.min(16, remaining);
            guiGraphics.blit(x, bottomY - sliceH, 0, width, sliceH, sprite, r, g, b, a);
            bottomY -= sliceH;
            remaining -= sliceH;
        }

        // Subtle glass gauge tick marks
        for (int ty = y + height / 4; ty < y + height; ty += Math.max(8, height / 4)) {
            guiGraphics.fill(x, ty, x + Math.max(3, width / 3), ty + 1, 0x80FFFFFF);
        }
    }

    static boolean renderTankTooltipIfHovered(
            GuiGraphics guiGraphics,
            Font font,
            int mouseX,
            int mouseY,
            int tankX,
            int tankY,
            int width,
            int height,
            FluidStack fluidStack,
            int capacity) {
        if (mouseX < tankX || mouseX >= tankX + width || mouseY < tankY || mouseY >= tankY + height) {
            return false;
        }
        Component line = fluidStack.isEmpty()
                ? Component.translatable("gui.FluidTank.empty", capacity)
                : Component.translatable(
                        "gui.FluidTank.amount",
                        fluidStack.getHoverName(),
                        fluidStack.getAmount(),
                        capacity
                );
        guiGraphics.renderTooltip(font, line, mouseX, mouseY);
        return true;
    }
}
