package net.claustra01.clayium.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.claustra01.clayium.block.MetalChestBlock;
import net.claustra01.clayium.material.CMaterial;
import net.claustra01.clayium.material.CMaterials;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Custom item renderer for {@link MetalChestBlock} items so chests render as 3D tinted chests
 * in inventory/hand rather than flat cubes.
 */
public final class MetalChestItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final MetalChestItemRenderer INSTANCE = new MetalChestItemRenderer();

    @Nullable
    private MetalChestRenderer delegate;

    private MetalChestItemRenderer() {
        super(
                Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                Minecraft.getInstance().getEntityModels()
        );
    }

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        this.delegate = new MetalChestRenderer(
                Minecraft.getInstance().getEntityModels().bakeLayer(MetalChestRenderer.LAYER_LOCATION)
        );
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        if (this.delegate == null) {
            this.delegate = new MetalChestRenderer(
                    Minecraft.getInstance().getEntityModels().bakeLayer(MetalChestRenderer.LAYER_LOCATION)
            );
        }
        CMaterial material = stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof MetalChestBlock chest
                ? chest.getMaterial()
                : CMaterials.ALUMINIUM;
        this.delegate.renderChest(
                Direction.SOUTH,
                0.0F,
                material,
                poseStack,
                bufferSource,
                packedLight,
                packedOverlay
        );
    }
}
