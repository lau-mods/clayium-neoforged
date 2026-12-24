package net.claustra01.clayium.client.screen;

import java.util.function.IntSupplier;
import javax.annotation.Nullable;
import net.claustra01.clayium.blockentity.ClayContainerBlockEntity;
import net.claustra01.clayium.menu.AreaActivatorMenu;
import net.claustra01.clayium.util.ClayiumFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Screen for Activator (T6) and Area Activator (T8) including left work buttons and right target/raytrace/sneak toggles.
 */
public class AreaActivatorScreen extends ClayiumBaseScreen<AreaActivatorMenu> {
    public AreaActivatorScreen(AreaActivatorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        int[] texXs = {16, 32, 64, 48};
        for (int i = 0; i < 4; i++) {
            addRenderableWidget(new ClayPictureButton(
                    i,
                    this.leftPos + 16 + (i % 2) * 18,
                    this.topPos + 16 + (i / 2) * 18,
                    16,
                    16,
                    BUTTON_TEXTURE,
                    texXs[i],
                    0,
                    this::sendGuiButton
            ));
        }
        addModeButton(AreaActivatorMenu.BUTTON_CYCLE_TARGET, 16, () -> 5 + this.menu.getTargetMode());
        addModeButton(AreaActivatorMenu.BUTTON_TOGGLE_RAYTRACE, 34, () -> this.menu.isRayTraceEnabled() ? 9 : 8);
        addModeButton(AreaActivatorMenu.BUTTON_TOGGLE_SNEAK, 52, () -> this.menu.isSneaking() ? 11 : 10);
    }

    private void addModeButton(int id, int y, IntSupplier column) {
        addRenderableWidget(new ClayPictureButton(
                id, this.leftPos + 144, this.topPos + y, 16, 16,
                BUTTON_TEXTURE, () -> 16 * column.getAsInt(), 0, this::sendGuiButton
        ));
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);
        drawClayEnergyText(guiGraphics, this.menu.getClayEnergy());
        guiGraphics.drawString(
                this.font,
                Component.translatable("gui.Common.clayLaser", ClayiumFormatting.formatLaser(this.menu.getLaserEnergy())),
                64,
                this.menu.machineGuiSizeY - 12,
                0x404040,
                false
        );
    }

    @Nullable
    @Override
    protected ClayContainerBlockEntity getEnergyPreviewSource() {
        return this.menu.getActivator();
    }
}
