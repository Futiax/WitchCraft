package com.witchatelier.mc.client.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.witchatelier.mc.block.ApothecaryVialRackBlock;
import com.witchatelier.mc.block.entity.ApothecaryVialRackBlockEntity;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Renders each ink vial stored in an {@link ApothecaryVialRackBlockEntity} inside its
 * corresponding wooden pigeonhole of the 3x3 cabinet grid.
 */
public class ApothecaryVialRackRenderer
        implements BlockEntityRenderer<ApothecaryVialRackBlockEntity, ApothecaryVialRackRenderState> {
    private static final float CELL_SPACING = 5.0F / 16.0F;
    private static final float FRONT_Z_OFFSET = 4.0F / 16.0F;
    private static final float FLOOR_OFFSET_FROM_CELL_CENTER = -2.0F / 16.0F;
    private static final float VIAL_SCALE = 0.24F;

    private final ItemModelResolver itemModelResolver;

    public ApothecaryVialRackRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public ApothecaryVialRackRenderState createRenderState() {
        return new ApothecaryVialRackRenderState();
    }

    @Override
    public void extractRenderState(
            ApothecaryVialRackBlockEntity blockEntity,
            ApothecaryVialRackRenderState state,
            float partialTick,
            Vec3 cameraPos,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPos, breakProgress);
        Direction facing = blockEntity.getBlockState().getValue(ApothecaryVialRackBlock.FACING);
        state.facing = facing;

        Level level = blockEntity.getLevel();
        if (level != null) {
            state.lightCoords = LightCoordsUtil.getLightCoords(level, blockEntity.getBlockPos().relative(facing));
        }

        NonNullList<ItemStack> items = blockEntity.getItems();
        int seedBase = HashCommon.long2int(blockEntity.getBlockPos().asLong());
        for (int i = 0; i < state.items.length; i++) {
            ItemStack stack = i < items.size() ? items.get(i) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                ItemStackRenderState itemState = new ItemStackRenderState();
                this.itemModelResolver.updateForTopItem(
                        itemState,
                        stack,
                        ItemDisplayContext.ON_SHELF,
                        level,
                        blockEntity,
                        seedBase + i
                );
                state.items[i] = itemState;
            } else {
                state.items[i] = null;
            }
        }
    }

    @Override
    public void submit(
            ApothecaryVialRackRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        float yRot = state.facing.getAxis().isHorizontal() ? -state.facing.toYRot() : 180.0F;
        for (int slot = 0; slot < state.items.length; slot++) {
            ItemStackRenderState itemState = state.items[slot];
            if (itemState != null) {
                submitVial(state, itemState, poseStack, collector, slot, yRot);
            }
        }
    }

    private static void submitVial(
            ApothecaryVialRackRenderState state,
            ItemStackRenderState itemState,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int slot,
            float yRot
    ) {
        int row = slot / 3;
        int col = slot % 3;
        float x = (col - 1) * CELL_SPACING;
        float yFloor = (1 - row) * CELL_SPACING + FLOOR_OFFSET_FROM_CELL_CENTER;

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.rotateDegrees(Axis.YP, yRot);
        poseStack.translate(x, yFloor, FRONT_Z_OFFSET);
        poseStack.scale(VIAL_SCALE, VIAL_SCALE, VIAL_SCALE);

        AABB bounds = itemState.getModelBoundingBox();
        poseStack.translate(0.0, -bounds.minY, 0.0);

        itemState.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
