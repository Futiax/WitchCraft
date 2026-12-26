package com.diorama.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class DioramaPipRenderer extends PictureInPictureRenderer<DioramaPipRenderState> {
    private static final int FULL_BRIGHT = 15728880;
    private static final int[] NO_TINTS = new int[0];

    private final List<BlockStateModelPart> partBuffer = new ArrayList<>();
    private final ItemStackRenderState itemRenderState = new ItemStackRenderState();

    @Override
    public Class<DioramaPipRenderState> getRenderStateClass() {
        return DioramaPipRenderState.class;
    }

    @Override
    protected void renderToTexture(DioramaPipRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);

        poseStack.pushPose();
        // PictureInPictureRenderer pre-scales by (s, s, -s); apply (1, -1, -1) like OversizedItemRenderer
        // so +Y is up, +Z is toward the camera, and right-handed triangle winding/depth culling stay valid.
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.rotateDegrees(Axis.XP, state.pitch());
        poseStack.rotateDegrees(Axis.YP, state.yaw());
        poseStack.translate(-state.centerX(), -state.centerY(), -state.centerZ());

        BlockStateModelSet modelSet = mc.getModelManager().getBlockStateModelSet();
        BlockColors blockColors = mc.getBlockColors();
        RandomSource random = RandomSource.create(42L);

        // 1. Render all blocks in the diorama scene
        for (DioramaScenePlayer.BlockEntry entry : state.blocks()) {
            BlockState blockState = entry.state();
            BlockStateModel model = modelSet.get(blockState);
            this.partBuffer.clear();
            random.setSeed(entry.pos().asLong());
            model.collectParts(random, this.partBuffer);
            if (this.partBuffer.isEmpty()) {
                continue;
            }

            List<BlockTintSource> tintSources = blockColors.getTintSources(blockState);
            int[] tints = NO_TINTS;
            if (!tintSources.isEmpty()) {
                tints = new int[tintSources.size()];
                for (int i = 0; i < tintSources.size(); i++) {
                    tints[i] = tintSources.get(i).color(blockState);
                }
            }
            RenderType renderType = pickBlockRenderType(blockState);

            poseStack.pushPose();
            poseStack.translate(
                    entry.pos().getX() + 0.5F,
                    entry.pos().getY() + 0.5F + entry.yOffset(),
                    entry.pos().getZ() + 0.5F
            );
            float s = entry.scale();
            if (s != 1.0F) {
                poseStack.scale(s, s, s);
            }
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            collector.submitBlockModel(
                    poseStack,
                    renderType,
                    List.copyOf(this.partBuffer),
                    tints,
                    FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    0
            );
            poseStack.popPose();
        }

        // 2. Render floating 3D items
        ItemModelResolver itemResolver = mc.getItemModelResolver();
        for (DioramaScenePlayer.ItemEntry itemEntry : state.items()) {
            this.itemRenderState.clear();
            itemResolver.updateForTopItem(
                    this.itemRenderState,
                    itemEntry.stack(),
                    ItemDisplayContext.GROUND,
                    mc.level,
                    null,
                    0
            );
            poseStack.pushPose();
            poseStack.translate(itemEntry.x(), itemEntry.y(), itemEntry.z());
            poseStack.rotateDegrees(Axis.YP, itemEntry.spinDegrees());
            poseStack.scale(itemEntry.scale(), itemEntry.scale(), itemEntry.scale());
            this.itemRenderState.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        // 3. Render 3D highlight outlines
        for (DioramaScenePlayer.HighlightEntry highlight : state.highlights()) {
            VoxelShape box = Shapes.create(
                    highlight.min().getX() - 0.02,
                    highlight.min().getY() - 0.02,
                    highlight.min().getZ() - 0.02,
                    highlight.max().getX() + 1.02,
                    highlight.max().getY() + 1.02,
                    highlight.max().getZ() + 1.02
            );
            collector.submitShapeOutline(poseStack, box, RenderTypes.lines(), highlight.argbColor(), 2.5F, false);
        }

        // 4. Whatever the mod that owns the scene adds to it
        if (state.painter() != null) {
            Vector3f toViewer = new Vector3f(0.0F, 0.0F, 1.0F)
                    .rotateX((float) Math.toRadians(-state.pitch()))
                    .rotateY((float) Math.toRadians(-state.yaw()));
            state.painter().paint(poseStack, collector, state.time(), toViewer);
        }

        poseStack.popPose();
    }

    private static RenderType pickBlockRenderType(BlockState state) {
        // Use cutout for all opaque/cutout blocks (including GRASS_BLOCK whose side overlay has alpha=0
        // over the dirt pixels — solidMovingBlock() does not discard alpha=0 and punches holes into the PiP RGBA buffer!).
        if (state.getBlock().getDescriptionId().contains("glass")
                || state.getBlock().getDescriptionId().contains("flask")
                || state.getBlock().getDescriptionId().contains("ice")
                || state.getBlock().getDescriptionId().contains("slime")
                || state.getBlock().getDescriptionId().contains("honey")) {
            return RenderTypes.translucentMovingBlock();
        }
        return RenderTypes.cutoutMovingBlock();
    }

    @Override
    protected boolean textureIsReadyToBlit(DioramaPipRenderState renderState) {
        return false;
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "diorama_scene";
    }
}
