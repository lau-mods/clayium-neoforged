package net.claustra01.clayium.client.renderer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.OptionalDouble;
import net.claustra01.clayium.block.ClayMarkerBlock;
import net.claustra01.clayium.blockentity.ClayMarkerBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * Renders 64-block axis guide lines (state 1) and linked blue/red area selection boxes (states 2..4) for Clay Markers.
 */
public class ClayMarkerRenderer implements BlockEntityRenderer<ClayMarkerBlockEntity> {
    // Original box mode 2 draws both the selection and the origin through terrain.
    private static final RenderType OVERLAY_FILL = RenderType.create("clayium_area_fill",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLE_STRIP, 1536,
            overlayState().setShaderState(RenderStateShard.POSITION_COLOR_SHADER).createCompositeState(false));
    private static final RenderType OVERLAY_LINES = RenderType.create("clayium_area_lines",
            DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536,
            overlayState().setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                    .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.empty()))
                    .createCompositeState(false));

    private static RenderType.CompositeState.CompositeStateBuilder overlayState() {
        return RenderType.CompositeState.builder()
                .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                .setCullState(RenderStateShard.NO_CULL);
    }

    public ClayMarkerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            ClayMarkerBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        BlockPos pos = be.getBlockPos();
        if (be.state == 1) {
            renderRangeGuides(poseStack, bufferSource);
            renderBox(poseStack, bufferSource, ClayMarkerBlock.SHAPE.bounds(), 1, true);
        } else if (be.state >= 2 && be.axisAlignedBB != null) {
            int appearance = be.getBoxAppearance();
            if (appearance != 0) {
                AABB relBox = be.axisAlignedBB.move(-pos.getX(), -pos.getY(), -pos.getZ());
                renderBox(poseStack, bufferSource, relBox, appearance, false);
            }
            renderBox(poseStack, bufferSource, ClayMarkerBlock.SHAPE.bounds(), appearance, true);
        }
    }

    static void renderBox(PoseStack poseStack, MultiBufferSource buffers, AABB box, int appearance, boolean origin) {
        float r = origin ? 1.0F : 0.1F;
        float g = origin ? 0.0F : 0.1F;
        float b = origin ? 0.0F : 0.7F;
        VertexConsumer fill = buffers.getBuffer(appearance == 2 ? OVERLAY_FILL : RenderType.debugFilledBox());
        LevelRenderer.addChainedFilledBoxVertices(poseStack, fill,
                box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, r, g, b, 0.3F);
        VertexConsumer lines = buffers.getBuffer(appearance == 2 ? OVERLAY_LINES : RenderType.lines());
        LevelRenderer.renderLineBox(poseStack, lines, box.inflate(0.002), r, g, b, 1.0F);
    }

    private static void renderRangeGuides(PoseStack poseStack, MultiBufferSource bufferSource) {
        VertexConsumer lines = bufferSource.getBuffer(RenderType.lines());
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float[] offs = {-0.1875F, 0.1875F};
        for (float a : offs) {
            for (float b : offs) {
                addLine(lines, mat, pose, -63.0F, 0.5F + a, 0.5F + b, 64.0F, 0.5F + a, 0.5F + b);
                addLine(lines, mat, pose, 0.5F + a, -63.0F, 0.5F + b, 0.5F + a, 64.0F, 0.5F + b);
                addLine(lines, mat, pose, 0.5F + a, 0.5F + b, -63.0F, 0.5F + a, 0.5F + b, 64.0F);
            }
        }
    }

    private static void addLine(
            VertexConsumer vc,
            Matrix4f mat,
            PoseStack.Pose pose,
            float x1,
            float y1,
            float z1,
            float x2,
            float y2,
            float z2) {
        float dx = Math.signum(x2 - x1);
        float dy = Math.signum(y2 - y1);
        float dz = Math.signum(z2 - z1);
        vc.addVertex(mat, x1, y1, z1).setColor(0.2F, 0.7F, 0.3F, 1.0F).setNormal(pose, dx, dy, dz);
        vc.addVertex(mat, x2, y2, z2).setColor(0.2F, 0.7F, 0.3F, 1.0F).setNormal(pose, dx, dy, dz);
    }

    @Override
    public boolean shouldRenderOffScreen(ClayMarkerBlockEntity blockEntity) {
        return blockEntity.state >= 1;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(ClayMarkerBlockEntity blockEntity) {
        if (blockEntity.axisAlignedBB != null) {
            return blockEntity.axisAlignedBB.minmax(new AABB(blockEntity.getBlockPos()));
        }
        return new AABB(blockEntity.getBlockPos()).inflate(64.0);
    }
}
