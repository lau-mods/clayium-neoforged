package net.claustra01.clayium.client.screen;

import javax.annotation.Nullable;
import net.claustra01.clayium.blockentity.ClayContainerBlockEntity;
import net.claustra01.clayium.menu.FluidTransferMachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Screen for Advanced Fluid Transfer Machine displaying container slots, CE readout,
 * progress indicator, and internal 16,000 mB fluid tank gauge.
 */
public class FluidTransferMachineScreen extends ClayiumBaseScreen<FluidTransferMachineMenu> {
    private static final int TANK_X = 80;
    private static final int TANK_Y = 16;
    private static final int TANK_W = 16;
    private static final int TANK_H = 38;

    public FluidTransferMachineScreen(FluidTransferMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        int barX = (this.menu.machineGuiSizeX - 24) / 2;
        int barY = 54;
        guiGraphics.blit(PROGRESS_TEXTURE, this.leftPos + barX, this.topPos + barY, 0, 0, 24, 17, 256, 256);
        int progress = this.menu.getCraftProgressScaled(24);
        if (progress > 0) {
            guiGraphics.blit(PROGRESS_TEXTURE, this.leftPos + barX, this.topPos + barY, 0, 17, progress, 17, 256, 256);
        }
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
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);
        drawClayEnergyText(guiGraphics, this.menu.getClayEnergy());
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

    @Nullable
    @Override
    protected ClayContainerBlockEntity getEnergyPreviewSource() {
        return this.menu.getMachine();
    }
}
