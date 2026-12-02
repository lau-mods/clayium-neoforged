package net.claustra01.clayium.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.block.HorizontalClayContainerBlock;
import net.claustra01.clayium.block.MetalChestBlock;
import net.claustra01.clayium.blockentity.MetalChestBlockEntity;
import net.claustra01.clayium.material.CMaterial;
import net.claustra01.clayium.material.CMaterials;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 3-pass tinted chest model renderer matching 1.7.10 {@code ModelChest} UV coordinates and
 * {@code MetalChestRenderer} orientation/tint behavior.
 */
public class MetalChestRenderer implements BlockEntityRenderer<MetalChestBlockEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ClayiumMod.id("metal_chest"), "main");

    private static final ResourceLocation TEX_BASE = ClayiumMod.id("textures/entity/metalchest/base.png");
    private static final ResourceLocation TEX_DARK = ClayiumMod.id("textures/entity/metalchest/dark.png");
    private static final ResourceLocation TEX_LIGHT = ClayiumMod.id("textures/entity/metalchest/light.png");

    private final ChestPassParts[] passes;

    public MetalChestRenderer(BlockEntityRendererProvider.Context context) {
        this(context.bakeLayer(LAYER_LOCATION));
    }

    public MetalChestRenderer(ModelPart root) {
        this.passes = new ChestPassParts[3];
        for (int i = 0; i < 3; i++) {
            this.passes[i] = new ChestPassParts(
                    root.getChild("lid_" + i),
                    root.getChild("lock_" + i),
                    root.getChild("bottom_" + i)
            );
        }
    }

    /**
     * Defines 3 slightly inflated layers matching 1.7.10 {@code ModelChest} 64x64 UV layout so coplanar
     * base/dark/light passes do not Z-fight.
     */
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        float[] inflations = {0.0F, 0.002F, 0.004F};
        for (int i = 0; i < 3; i++) {
            CubeDeformation def = new CubeDeformation(inflations[i]);
            root.addOrReplaceChild(
                    "bottom_" + i,
                    CubeListBuilder.create().texOffs(0, 19).addBox(0.0F, 0.0F, 0.0F, 14.0F, 10.0F, 14.0F, def),
                    PartPose.offset(1.0F, 6.0F, 1.0F)
            );
            root.addOrReplaceChild(
                    "lid_" + i,
                    CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, -5.0F, -14.0F, 14.0F, 5.0F, 14.0F, def),
                    PartPose.offset(1.0F, 7.0F, 15.0F)
            );
            root.addOrReplaceChild(
                    "lock_" + i,
                    CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -2.0F, -15.0F, 2.0F, 4.0F, 1.0F, def),
                    PartPose.offset(8.0F, 7.0F, 15.0F)
            );
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(
            MetalChestBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        BlockState state = be.getBlockState();
        CMaterial material = state.getBlock() instanceof MetalChestBlock chest ? chest.getMaterial() : CMaterials.ALUMINIUM;
        Direction facing = state.hasProperty(HorizontalClayContainerBlock.FACING)
                ? state.getValue(HorizontalClayContainerBlock.FACING)
                : Direction.SOUTH;
        float openness = be.prevLidAngle + (be.lidAngle - be.prevLidAngle) * partialTick;
        renderChest(facing, openness, material, poseStack, bufferSource, packedLight, packedOverlay);
    }

    public void renderChest(
            Direction facing,
            float rawOpenness,
            CMaterial material,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        float inv = 1.0F - rawOpenness;
        float openness = 1.0F - inv * inv * inv;
        float lidXRot = -(openness * ((float) Math.PI / 2.0F));

        for (ChestPassParts pass : this.passes) {
            pass.lid().xRot = lidXRot;
            pass.lock().xRot = lidXRot;
        }

        float rotY = switch (facing) {
            case NORTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };

        poseStack.pushPose();
        // Match 1.7.10 ModelChest Y-down / Z-flipped coordinate space with det = +1 (winding preserved)
        poseStack.translate(0.0F, 1.0F, 1.0F);
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        renderChestParts(
                this.passes[0],
                poseStack,
                bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEX_BASE)),
                packedLight,
                packedOverlay,
                material.opaqueArgbForLayer(0)
        );
        renderChestParts(
                this.passes[1],
                poseStack,
                bufferSource.getBuffer(RenderType.entityTranslucent(TEX_DARK)),
                packedLight,
                packedOverlay,
                material.opaqueArgbForLayer(1)
        );
        renderChestParts(
                this.passes[2],
                poseStack,
                bufferSource.getBuffer(RenderType.entityTranslucent(TEX_LIGHT)),
                packedLight,
                packedOverlay,
                material.opaqueArgbForLayer(2)
        );

        poseStack.popPose();
    }

    private static void renderChestParts(
            ChestPassParts parts,
            PoseStack poseStack,
            VertexConsumer consumer,
            int light,
            int overlay,
            int argb) {
        parts.lid().render(poseStack, consumer, light, overlay, argb);
        parts.lock().render(poseStack, consumer, light, overlay, argb);
        parts.bottom().render(poseStack, consumer, light, overlay, argb);
    }

    private record ChestPassParts(ModelPart lid, ModelPart lock, ModelPart bottom) {}
}
