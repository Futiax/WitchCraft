package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 100% Vulkan-native 3D ink decal & calligraphy guide renderer using Minecraft 26.4.1's
 * per-frame {@link Gizmos} pipeline (zero raw OpenGL, zero textures required).
 */
public final class InkWorldRenderer {
    private static final int RENDER_CHUNK_RADIUS = 4;
    private static final double MAX_FACE_DIST_SQ = 48.0 * 48.0;
    private static final double INK_NORMAL_OFFSET = 0.004;
    private static final double GUIDE_NORMAL_OFFSET = 0.007;

    private record InkQuad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) {
    }

    /** What the next frame shows. */
    private static final List<InkQuad> INK = new ArrayList<>();

    private InkWorldRenderer() {
    }

    /** Not drawn as gizmos, which come after everything else: ink would show through the spells in front of it. */
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        if (INK.isEmpty()) {
            return;
        }
        List<InkQuad> quads = List.copyOf(INK);
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.debugFilledBox(), (pose, buffer) -> {
            for (InkQuad quad : quads) {
                for (Vec3 corner : new Vec3[]{quad.a(), quad.b(), quad.c(), quad.d()}) {
                    buffer.addVertex(pose, (float) (corner.x - camera.x), (float) (corner.y - camera.y), (float) (corner.z - camera.z)).setColor(quad.argb());
                }
            }
        });
    }

    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        FocusModeController.updateCameraState(event.getRenderState().cameraRenderState);

        INK.clear();
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            return;
        }

        boolean holdingPen = isHoldingPen(player);
        boolean revealHidden = holdingPen || FocusModeController.isActive();

        try (Gizmos.TemporaryCollection ignored = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
            renderNearbyInkLayers(level, player, revealHidden, event.getRenderState().worldPartialTicks);

            if (FocusModeController.isActive()) {
                renderFocusGuides();
                if (FocusModeController.getTracePreview() != null) {
                    renderTracePreview(FocusModeController.getTracePreview());
                } else {
                    renderPixelCursor(FocusModeController.getHoverHit(), FocusModeController.isEraserMode());
                }
            } else if (holdingPen && mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                FaceProjection.PlaneHit hover = FaceProjection.projectHit(bhr.getBlockPos(), bhr.getDirection(), bhr.getLocation());
                renderFreehandReticle(hover, player.isShiftKeyDown());
            }
        }
    }

    private static void renderNearbyInkLayers(ClientLevel level, LocalPlayer player, boolean revealHidden, float partialTicks) {
        ChunkPos center = player.chunkPosition();
        Vec3 camPos = player.getEyePosition();

        for (int dx = -RENDER_CHUNK_RADIUS; dx <= RENDER_CHUNK_RADIUS; dx++) {
            for (int dz = -RENDER_CHUNK_RADIUS; dz <= RENDER_CHUNK_RADIUS; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(center.x() + dx, center.z() + dz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
                if (data.isEmpty()) {
                    continue;
                }
                for (Map.Entry<ChunkInkData.FaceKey, InkFaceGrid> entry : data.faces().entrySet()) {
                    BlockPos pos = entry.getKey().pos();
                    if (camPos.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > MAX_FACE_DIST_SQ) {
                        continue;
                    }
                    InkFaceGrid grid = entry.getValue();
                    if (grid.isEmpty()) {
                        continue;
                    }
                    Direction face = entry.getKey().face();
                    Vec3 slide = pistonOffset(level, pos, face, partialTicks);
                    List<InkFaceGrid.InkRun> runs = grid.mergeRuns();
                    for (InkFaceGrid.InkRun run : runs) {
                        int argb = run.ink().renderArgb(revealHidden);
                        if ((argb >>> 24) == 0) {
                            continue;
                        }
                        double u0 = run.u0() / (double) InkFaceGrid.RESOLUTION;
                        double v0 = run.v0() / (double) InkFaceGrid.RESOLUTION;
                        double u1 = run.u1() / (double) InkFaceGrid.RESOLUTION;
                        double v1 = run.v1() / (double) InkFaceGrid.RESOLUTION;

                        Vec3 c0 = FaceProjection.toWorld(pos, face, u0, v0, INK_NORMAL_OFFSET).add(slide);
                        Vec3 c1 = FaceProjection.toWorld(pos, face, u1, v0, INK_NORMAL_OFFSET).add(slide);
                        Vec3 c2 = FaceProjection.toWorld(pos, face, u1, v1, INK_NORMAL_OFFSET).add(slide);
                        Vec3 c3 = FaceProjection.toWorld(pos, face, u0, v1, INK_NORMAL_OFFSET).add(slide);
                        INK.add(new InkQuad(c0, c1, c2, c3, argb));
                    }
                }
            }
        }
    }

    /** Ink is already stored where a moving block will end up: shift it to where the block is drawn. */
    private static Vec3 pistonOffset(ClientLevel level, BlockPos pos, Direction face, float partialTicks) {
        if (level.getBlockState(pos).is(Blocks.MOVING_PISTON) && level.getBlockEntity(pos) instanceof PistonMovingBlockEntity moving
                // Only the front of a piston moves with its head
                && (!moving.isSourcePiston() || face == moving.getDirection())) {
            return new Vec3(moving.getXOff(partialTicks), moving.getYOff(partialTicks), moving.getZOff(partialTicks));
        }
        return Vec3.ZERO;
    }

    private static void renderFocusGuides() {
        int gridSize = FocusModeController.getGridSize();
        if (gridSize <= 0) {
            return;
        }
        BlockPos anchor = FocusModeController.anchorPos();
        Direction face = FocusModeController.anchorFace();

        int half = gridSize / 2;
        double min = -half;
        double max = half + 1.0;

        int outerGold = 0xD8D9B55B;
        int innerSilver = 0x78B8CCE4;
        int centerSub = 0x4888A8CC;

        // Outer square perimeter
        drawPlaneLine(anchor, face, min, min, max, min, outerGold, 2.2F);
        drawPlaneLine(anchor, face, max, min, max, max, outerGold, 2.2F);
        drawPlaneLine(anchor, face, max, max, min, max, outerGold, 2.2F);
        drawPlaneLine(anchor, face, min, max, min, min, outerGold, 2.2F);

        // Block cell grid divisions
        for (int i = -half + 1; i <= half; i++) {
            drawPlaneLine(anchor, face, i, min, i, max, innerSilver, 1.4F);
            drawPlaneLine(anchor, face, min, i, max, i, innerSilver, 1.4F);
        }

        // Subtle center crosshairs inside anchor block for symmetry alignment
        drawPlaneLine(anchor, face, 0.5, min, 0.5, max, centerSub, 1.0F);
        drawPlaneLine(anchor, face, min, 0.5, max, 0.5, centerSub, 1.0F);
    }

    /** The dragged symbol in place: bright where the hand will draw, faint where it does not know the symbol yet. */
    private static void renderTracePreview(FocusModeController.TracePreview preview) {
        BlockPos anchor = FocusModeController.anchorPos();
        Direction face = FocusModeController.anchorFace();
        double step = 1.0 / InkFaceGrid.RESOLUTION;
        for (int i = 0; i < preview.path().size(); i++) {
            double u = (preview.originU() + preview.path().get(i).u()) * step;
            double v = (preview.originV() + preview.path().get(i).v()) * step;
            Gizmos.rect(
                    FaceProjection.toWorld(anchor, face, u, v, GUIDE_NORMAL_OFFSET),
                    FaceProjection.toWorld(anchor, face, u + step, v, GUIDE_NORMAL_OFFSET),
                    FaceProjection.toWorld(anchor, face, u + step, v + step, GUIDE_NORMAL_OFFSET),
                    FaceProjection.toWorld(anchor, face, u, v + step, GUIDE_NORMAL_OFFSET),
                    GizmoStyle.fill(i < preview.drawn() ? 0xC07CE2FF : 0x50FF7A6B));
        }
    }

    private static void renderPixelCursor(FaceProjection.PlaneHit hit, boolean erasing) {
        if (hit == null) {
            return;
        }
        double step = 1.0 / InkFaceGrid.RESOLUTION;
        double u0 = hit.pixelU() * step;
        double v0 = hit.pixelV() * step;
        double u1 = u0 + step;
        double v1 = v0 + step;

        int stroke = erasing ? 0xEEFF5C5C : 0xEE7CE2FF;
        int fill = erasing ? 0x44FF5C5C : 0x447CE2FF;

        Vec3 c0 = FaceProjection.toWorld(hit.pos(), hit.face(), u0, v0, GUIDE_NORMAL_OFFSET);
        Vec3 c1 = FaceProjection.toWorld(hit.pos(), hit.face(), u1, v0, GUIDE_NORMAL_OFFSET);
        Vec3 c2 = FaceProjection.toWorld(hit.pos(), hit.face(), u1, v1, GUIDE_NORMAL_OFFSET);
        Vec3 c3 = FaceProjection.toWorld(hit.pos(), hit.face(), u0, v1, GUIDE_NORMAL_OFFSET);
        Gizmos.rect(c0, c1, c2, c3, GizmoStyle.strokeAndFill(stroke, 2.0F, fill));
    }

    private static void renderFreehandReticle(FaceProjection.PlaneHit hit, boolean erasing) {
        // Subtle 1x1 face outline so the player knows which face is targeted
        int borderColor = erasing ? 0x55FF6B6B : 0x55D9B55B;
        drawPlaneLine(hit.pos(), hit.face(), 0.0, 0.0, 1.0, 0.0, borderColor, 1.2F);
        drawPlaneLine(hit.pos(), hit.face(), 1.0, 0.0, 1.0, 1.0, borderColor, 1.2F);
        drawPlaneLine(hit.pos(), hit.face(), 1.0, 1.0, 0.0, 1.0, borderColor, 1.2F);
        drawPlaneLine(hit.pos(), hit.face(), 0.0, 1.0, 0.0, 0.0, borderColor, 1.2F);
        renderPixelCursor(hit, erasing);
    }

    private static void drawPlaneLine(BlockPos anchor, Direction face, double u0, double v0, double u1, double v1, int argb, float width) {
        Vec3 p0 = FaceProjection.toWorld(anchor, face, u0, v0, GUIDE_NORMAL_OFFSET);
        Vec3 p1 = FaceProjection.toWorld(anchor, face, u1, v1, GUIDE_NORMAL_OFFSET);
        Gizmos.line(p0, p1, argb, width);
    }

    public static boolean isHoldingPen(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof MagicPenItem
                || player.getOffhandItem().getItem() instanceof MagicPenItem;
    }
}
