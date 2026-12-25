package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.ChunkInkData.FaceKey;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.Gizmos.TemporaryCollection;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

public final class InkWorldRenderer {
    private static final int RENDER_CHUNK_RADIUS = 4;
    private static final double MAX_FACE_DIST_SQ = 2304.0;
    private static final double INK_NORMAL_OFFSET = 0.004;
    private static final double GUIDE_NORMAL_OFFSET = 0.007;
    private static final List<InkWorldRenderer.InkQuad> INK = new ArrayList<>();

    private InkWorldRenderer() {
    }

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        if (!INK.isEmpty()) {
            List<InkWorldRenderer.InkQuad> quads = List.copyOf(INK);
            Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
            event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.debugFilledBox(), (pose, buffer) -> {
                for (InkWorldRenderer.InkQuad quad : quads) {
                    for (Vec3 corner : new Vec3[]{quad.a(), quad.b(), quad.c(), quad.d()}) {
                        buffer.addVertex(pose, (float)(corner.x - camera.x), (float)(corner.y - camera.y), (float)(corner.z - camera.z)).setColor(quad.argb());
                    }
                }
            });
        }
    }

    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        FocusModeController.updateCameraState(event.getRenderState().cameraRenderState);
        INK.clear();
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level != null && player != null) {
            boolean holdingPen = isHoldingPen(player);
            boolean revealHidden = holdingPen || FocusModeController.isActive();

            try (TemporaryCollection ignored = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
                renderNearbyInkLayers(level, player, revealHidden, event.getRenderState().worldPartialTicks);
                if (FocusModeController.isActive()) {
                    renderFocusGuides();
                    if (FocusModeController.getTracePreview() != null) {
                        renderTracePreview(FocusModeController.getTracePreview());
                    } else {
                        renderPixelCursor(FocusModeController.getHoverHit(), FocusModeController.isEraserMode());
                    }
                } else if (holdingPen && mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == Type.BLOCK) {
                    FaceProjection.PlaneHit hover = FaceProjection.projectHit(bhr.getBlockPos(), bhr.getDirection(), bhr.getLocation());
                    renderFreehandReticle(hover, player.isShiftKeyDown());
                }
            }
        }
    }

    private static void renderNearbyInkLayers(ClientLevel level, LocalPlayer player, boolean revealHidden, float partialTicks) {
        ChunkPos center = player.chunkPosition();
        Vec3 camPos = player.getEyePosition();

        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(center.x() + dx, center.z() + dz, ChunkStatus.FULL, false);
                if (chunk != null) {
                    ChunkInkData data = (ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK);
                    if (!data.isEmpty()) {
                        for (Entry<FaceKey, InkFaceGrid> entry : data.faces().entrySet()) {
                            BlockPos pos = entry.getKey().pos();
                            if (!(camPos.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 2304.0)) {
                                InkFaceGrid grid = entry.getValue();
                                if (!grid.isEmpty()) {
                                    Direction face = entry.getKey().face();
                                    Vec3 slide = pistonOffset(level, pos, face, partialTicks);

                                    for (InkFaceGrid.InkRun run : grid.mergeRuns()) {
                                        int argb = run.ink().renderArgb(revealHidden, run.wear() / 15.0);
                                        if (argb >>> 24 != 0) {
                                            double u0 = run.u0() / 32.0;
                                            double v0 = run.v0() / 32.0;
                                            double u1 = run.u1() / 32.0;
                                            double v1 = run.v1() / 32.0;
                                            Vec3 c0 = FaceProjection.toWorld(pos, face, u0, v0, 0.004).add(slide);
                                            Vec3 c1 = FaceProjection.toWorld(pos, face, u1, v0, 0.004).add(slide);
                                            Vec3 c2 = FaceProjection.toWorld(pos, face, u1, v1, 0.004).add(slide);
                                            Vec3 c3 = FaceProjection.toWorld(pos, face, u0, v1, 0.004).add(slide);
                                            INK.add(new InkWorldRenderer.InkQuad(c0, c1, c2, c3, argb));
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static Vec3 pistonOffset(ClientLevel level, BlockPos pos, Direction face, float partialTicks) {
        return !level.getBlockState(pos).is(Blocks.MOVING_PISTON)
                || !(level.getBlockEntity(pos) instanceof PistonMovingBlockEntity moving && (!moving.isSourcePiston() || face == moving.getDirection()))
            ? Vec3.ZERO
            : new Vec3(moving.getXOff(partialTicks), moving.getYOff(partialTicks), moving.getZOff(partialTicks));
    }

    private static void renderFocusGuides() {
        int gridSize = FocusModeController.getGridSize();
        if (gridSize > 0) {
            BlockPos anchor = FocusModeController.anchorPos();
            Direction face = FocusModeController.anchorFace();
            int half = gridSize / 2;
            double min = -half;
            double max = half + 1.0;
            int outerGold = -656820901;
            int innerSilver = 2025376996;
            int centerSub = 1216915660;
            drawPlaneLine(anchor, face, min, min, max, min, outerGold, 2.2F);
            drawPlaneLine(anchor, face, max, min, max, max, outerGold, 2.2F);
            drawPlaneLine(anchor, face, max, max, min, max, outerGold, 2.2F);
            drawPlaneLine(anchor, face, min, max, min, min, outerGold, 2.2F);

            for (int i = -half + 1; i <= half; i++) {
                drawPlaneLine(anchor, face, i, min, i, max, innerSilver, 1.4F);
                drawPlaneLine(anchor, face, min, i, max, i, innerSilver, 1.4F);
            }

            drawPlaneLine(anchor, face, 0.5, min, 0.5, max, centerSub, 1.0F);
            drawPlaneLine(anchor, face, min, 0.5, max, 0.5, centerSub, 1.0F);
        }
    }

    private static void renderTracePreview(FocusModeController.TracePreview preview) {
        BlockPos anchor = FocusModeController.anchorPos();
        Direction face = FocusModeController.anchorFace();
        double step = 0.03125;

        for (int i = 0; i < preview.path().size(); i++) {
            double u = (preview.originU() + preview.path().get(i).u()) * step;
            double v = (preview.originV() + preview.path().get(i).v()) * step;
            Gizmos.rect(
                FaceProjection.toWorld(anchor, face, u, v, 0.007),
                FaceProjection.toWorld(anchor, face, u + step, v, 0.007),
                FaceProjection.toWorld(anchor, face, u + step, v + step, 0.007),
                FaceProjection.toWorld(anchor, face, u, v + step, 0.007),
                GizmoStyle.fill(i < preview.drawn() ? -1065557249 : 1358920299)
            );
        }
    }

    private static void renderPixelCursor(FaceProjection.PlaneHit hit, boolean erasing) {
        if (hit != null) {
            double step = 0.03125;
            double u0 = hit.pixelU() * step;
            double v0 = hit.pixelV() * step;
            double u1 = u0 + step;
            double v1 = v0 + step;
            int stroke = erasing ? -285254564 : -293805313;
            int fill = erasing ? 1157586012 : 1149035263;
            Vec3 c0 = FaceProjection.toWorld(hit.pos(), hit.face(), u0, v0, 0.007);
            Vec3 c1 = FaceProjection.toWorld(hit.pos(), hit.face(), u1, v0, 0.007);
            Vec3 c2 = FaceProjection.toWorld(hit.pos(), hit.face(), u1, v1, 0.007);
            Vec3 c3 = FaceProjection.toWorld(hit.pos(), hit.face(), u0, v1, 0.007);
            Gizmos.rect(c0, c1, c2, c3, GizmoStyle.strokeAndFill(stroke, 2.0F, fill));
        }
    }

    private static void renderFreehandReticle(FaceProjection.PlaneHit hit, boolean erasing) {
        int borderColor = erasing ? 1442802539 : 1440331099;
        drawPlaneLine(hit.pos(), hit.face(), 0.0, 0.0, 1.0, 0.0, borderColor, 1.2F);
        drawPlaneLine(hit.pos(), hit.face(), 1.0, 0.0, 1.0, 1.0, borderColor, 1.2F);
        drawPlaneLine(hit.pos(), hit.face(), 1.0, 1.0, 0.0, 1.0, borderColor, 1.2F);
        drawPlaneLine(hit.pos(), hit.face(), 0.0, 1.0, 0.0, 0.0, borderColor, 1.2F);
        renderPixelCursor(hit, erasing);
    }

    private static void drawPlaneLine(BlockPos anchor, Direction face, double u0, double v0, double u1, double v1, int argb, float width) {
        Vec3 p0 = FaceProjection.toWorld(anchor, face, u0, v0, 0.007);
        Vec3 p1 = FaceProjection.toWorld(anchor, face, u1, v1, 0.007);
        Gizmos.line(p0, p1, argb, width);
    }

    public static boolean isHoldingPen(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof MagicPenItem || player.getOffhandItem().getItem() instanceof MagicPenItem;
    }

    private record InkQuad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) {
    }
}
