package net.claustra01.clayium.client.screen;

import net.claustra01.clayium.menu.FluidBufferMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Screen for Tier 4..13 Fluid Buffers displaying input/output container slots and the internal fluid tank gauge.
 */
public class FluidBufferScreen extends ClayiumBaseScreen<FluidBufferMenu> {
    private static final int TANK_X = 80;
    private static final int TANK_Y = 16;
    private static final int TANK_W = 16;
    private static final int TANK_H = 42;

    public FluidBufferScreen(FluidBufferMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        FluidTankGuiHelper.renderFluidTank(
                guiGraphics,
                this.leftPos + TANK_X,
                this.topPos + TANK_Y,
                TANK_W,
                TANK_H,
                this.menu.getTankFluid(),
                this.menu.getTankCapacity()
        );
    }

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (!FluidTankGuiHelper.renderTankTooltipIfHovered(
                guiGraphics,
                this.font,
                mouseX,
                mouseY,
                this.leftPos + TANK_X,
                this.topPos + TANK_Y,
                TANK_W,
                TANK_H,
                this.menu.getTankFluid(),
                this.menu.getTankCapacity())) {
            super.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }
}
