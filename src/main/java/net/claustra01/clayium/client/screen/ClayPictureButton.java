package net.claustra01.clayium.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Custom textured GUI button matching 1.7.10 {@code GuiPictureButton} sprite layout:
 * disabled at {@code (u, v)}, normal/enabled at {@code (u, v + height)}, hovered at {@code (u, v + 2*height)}.
 */
public class ClayPictureButton extends AbstractButton {
    private final ResourceLocation texture;
    private final IntSupplier u;
    private final int v;
    private final int buttonId;
    private final IntConsumer onClick;

    public ClayPictureButton(
            int buttonId,
            int x,
            int y,
            int width,
            int height,
            ResourceLocation texture,
            int u,
            int v,
            IntConsumer onClick) {
        this(buttonId, x, y, width, height, texture, () -> u, v, onClick);
    }

    ClayPictureButton(
            int buttonId,
            int x,
            int y,
            int width,
            int height,
            ResourceLocation texture,
            IntSupplier u,
            int v,
            IntConsumer onClick) {
        super(x, y, width, height, Component.empty());
        this.buttonId = buttonId;
        this.texture = texture;
        this.u = u;
        this.v = v;
        this.onClick = onClick;
    }

    @Override
    public void onPress() {
        if (this.active) {
            this.onClick.accept(this.buttonId);
        }
    }

    protected int textureV() {
        // Clicking keeps keyboard focus after the mouse leaves. Only the pointer selects the yellow row.
        int row = !this.active ? 0 : (isHovered() ? 2 : 1);
        return this.v + row * this.height;
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        guiGraphics.blit(
                this.texture,
                getX(),
                getY(),
                this.u.getAsInt(),
                textureV(),
                this.width,
                this.height,
                256,
                256
        );
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {
        defaultButtonNarrationText(narration);
    }
}
