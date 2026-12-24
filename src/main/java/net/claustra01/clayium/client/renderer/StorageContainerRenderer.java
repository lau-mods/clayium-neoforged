package net.claustra01.clayium.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.claustra01.clayium.blockentity.StorageContainerBlockEntity;
import net.claustra01.clayium.util.ClayiumFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Renders Storage Container & Vacuum Container front item display, stack count, and IO overlays.
 */
public class StorageContainerRenderer extends ClayContainerRenderer<StorageContainerBlockEntity> {
    private final ItemRenderer itemRenderer;

    public StorageContainerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(
            StorageContainerBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        super.render(be, partialTick, poseStack, bufferSource, packedLight, packedOverlay);

        ItemStack displayStack = be.getDisplayStack();
        if (displayStack.isEmpty() || be.getLevel() == null) {
            return;
        }
        Direction front = be.getFrontDirection();
        if (!front.getAxis().isHorizontal()) {
            front = Direction.NORTH;
        }
        int frontLight = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(front));

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        float yRot = switch (front) {
            case NORTH -> 180.0F;
            case SOUTH -> 0.0F;
            case WEST -> 270.0F;
            case EAST -> 90.0F;
            default -> 0.0F;
        };
        poseStack.mulPose(Axis.YP.rotationDegrees(yRot));

        poseStack.pushPose();
        // The 16x16 front sprite has a 6x6 inset at columns 5..10, rows 3..8.
        poseStack.translate(0.0F, 2.0F / 16.0F, 0.515625F);
        poseStack.scale(6.0F / 16.0F, 6.0F / 16.0F, 0.02F);
        this.itemRenderer.renderStatic(
                displayStack.copyWithCount(1),
                ItemDisplayContext.GUI,
                frontLight,
                packedOverlay,
                poseStack,
                bufferSource,
                be.getLevel(),
                0
        );
        poseStack.popPose();

        Font font = Minecraft.getInstance().font;
        if (!be.isVacuumContainer()) {
            String countText = ClayiumFormatting.formatStackSize(be.getStoredCount());
            poseStack.pushPose();
            // Font quads face -Z in GUI coordinates. Flip Y only so the front faces +Z.
            float scale = Math.min(1.6F / 60.0F, 0.875F / Math.max(1, font.width(countText)));
            poseStack.translate(0.0F, -0.15F, 0.53125F);
            poseStack.scale(scale, -scale, scale);
            float cx = -font.width(countText) / 2.0F;
            font.drawInBatch(
                    countText,
                    cx,
                    0.0F,
                    0xDC000000,
                    false,
                    poseStack.last().pose(),
                    bufferSource,
                    Font.DisplayMode.NORMAL,
                    0,
                    frontLight
            );
            poseStack.popPose();
        }

        poseStack.popPose();
    }
}
