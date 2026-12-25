package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class FocusModeController {
    private static final float DEFAULT_FOCUS_FOV = 46.0F;
    private static final float MIN_FOCUS_FOV = 20.0F;
    private static final float MAX_FOCUS_FOV = 100.0F;
    private static final double CAMERA_CLEARANCE = 0.2;
    private static final double MIN_CAMERA_DISTANCE = 0.4;
    private static final int[] GRID_PRESETS = new int[]{0, 1, 3, 5};
    private static boolean active = false;
    private static BlockPos anchorPos = BlockPos.ZERO;
    private static Direction anchorFace = Direction.UP;
    private static float targetYaw = 0.0F;
    private static float targetPitch = 0.0F;
    private static float currentYaw = 0.0F;
    private static float currentPitch = 0.0F;
    private static Vec3 currentCamPos = null;
    private static double cameraDistance = 2.2;
    private static long lastCameraNanos = 0L;
    private static float targetFov = 46.0F;
    private static float currentFov = 46.0F;
    private static boolean eraserMode = false;
    private static int gridPresetIndex = 1;
    private static String selectedSymbolId = "";
    private static int lastPrecisionScore = 100;
    private static FaceProjection.PlaneHit hoverHit = null;
    private static FocusModeController.TracePreview tracePreview = null;
    private static Vec3 cachedCamPos = Vec3.ZERO;
    private static final Matrix4f cachedProj = new Matrix4f();
    private static final Matrix4f cachedViewRot = new Matrix4f();
    private static boolean hasCameraState = false;
    private static final float ZOOM_STEP = 2.0F;

    private FocusModeController() {
    }

    public static void enter(BlockPos pos, Direction face, LocalPlayer player) {
        active = true;
        anchorPos = pos.immutable();
        anchorFace = face;
        eraserMode = false;
        hoverHit = null;
        tracePreview = null;
        targetYaw = FaceProjection.idealCameraYaw(face, player.getYRot());
        targetPitch = FaceProjection.idealCameraPitch(face);
        currentCamPos = null;
        frameGrid();
        currentFov = Minecraft.getInstance().options.fov().get().intValue();
    }

    private static void frameGrid() {
        int grid = getGridSize();
        double distance = grid >= 5 ? 4.5 : (grid >= 3 ? 3.4 : 2.2);
        double visibleBlocks = grid >= 5 ? 6.6 : (grid >= 3 ? 4.2 : 2.0);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            Vec3 from = FaceProjection.toWorld(anchorPos, anchorFace, 0.5, 0.5, 0.02);
            Vec3 to = FaceProjection.toWorld(anchorPos, anchorFace, 0.5, 0.5, distance + 0.2);
            HitResult hit = mc.level.clip(new ClipContext(from, to, Block.VISUAL, Fluid.NONE, mc.player));
            if (hit.getType() != Type.MISS) {
                distance = Math.max(0.4, hit.getLocation().distanceTo(from) - 0.2);
            }
        }

        cameraDistance = distance;
        targetFov = Math.clamp((float)Math.toDegrees(2.0 * Math.atan(visibleBlocks / (2.0 * distance))), 20.0F, 100.0F);
    }

    public static void exit() {
        active = false;
        hoverHit = null;
        tracePreview = null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof FocusCalligraphyScreen) {
            mc.gui.setScreen(null);
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static BlockPos anchorPos() {
        return anchorPos;
    }

    public static Direction anchorFace() {
        return anchorFace;
    }

    public static boolean isEraserMode() {
        return eraserMode;
    }

    public static void toggleEraserMode() {
        eraserMode = !eraserMode;
    }

    public static void setEraserMode(boolean erase) {
        eraserMode = erase;
    }

    public static int getGridSize() {
        return GRID_PRESETS[gridPresetIndex];
    }

    public static void cycleGridSize() {
        gridPresetIndex = (gridPresetIndex + 1) % GRID_PRESETS.length;
        frameGrid();
    }

    public static void adjustZoom(double scrollDeltaY) {
        targetFov = Math.clamp(targetFov - (float)Math.clamp(scrollDeltaY, -1.0, 1.0) * 2.0F, 20.0F, 100.0F);
    }

    public static SymbolCatalog.Entry getSelectedSymbol() {
        return SymbolCatalog.find(selectedSymbolId).orElse(null);
    }

    public static void toggleSelectedSymbol(String symbolId) {
        selectedSymbolId = selectedSymbolId.equals(symbolId) ? "" : symbolId;
    }

    public static List<SymbolCatalog.Entry> knownSymbols() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? List.of() : ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).known();
    }

    public static void cycleSelectedSymbol(int step) {
        List<SymbolCatalog.Entry> known = knownSymbols();
        int current = known.indexOf(getSelectedSymbol());
        int next = Math.floorMod(current + 1 + step, known.size() + 1) - 1;
        selectedSymbolId = next < 0 ? "" : known.get(next).id();
    }

    public static int drawingSize() {
        return Math.max(1, getGridSize());
    }

    public static int getLastPrecisionScore() {
        return lastPrecisionScore;
    }

    public static void setLastPrecisionScore(int score) {
        lastPrecisionScore = Math.max(0, Math.min(100, score));
    }

    public static FaceProjection.PlaneHit getHoverHit() {
        return hoverHit;
    }

    public static void setHoverHit(FaceProjection.PlaneHit hit) {
        hoverHit = hit;
    }

    public static FocusModeController.TracePreview getTracePreview() {
        return tracePreview;
    }

    public static void setTracePreview(FocusModeController.TracePreview preview) {
        tracePreview = preview;
    }

    public static int uprightTurns() {
        int turns = Math.round((targetYaw - 180.0F) / 90.0F);

        return switch (anchorFace) {
            case UP -> Math.floorMod(turns, 4);
            case DOWN -> Math.floorMod(-turns, 4);
            default -> 0;
        };
    }

    public static boolean shouldKneel(LocalPlayer player) {
        return active && anchorFace == Direction.UP && anchorPos.getY() <= player.blockPosition().getY();
    }

    public static void updateCameraState(CameraRenderState camState) {
        if (camState != null && camState.initialized) {
            cachedCamPos = camState.pos;
            cachedProj.set(camState.projectionMatrix);
            cachedViewRot.set(camState.viewRotationMatrix);
            hasCameraState = true;
        }
    }

    public static FaceProjection.PlaneHit screenToPlaneHit(double mouseX, double mouseY, int screenW, int screenH) {
        if (active && hasCameraState && screenW > 0 && screenH > 0) {
            float m00 = cachedProj.m00();
            float m11 = cachedProj.m11();
            if (!(Math.abs(m00) < 1.0E-5F) && !(Math.abs(m11) < 1.0E-5F)) {
                float ndcX = (float)(2.0 * mouseX / screenW - 1.0);
                float ndcY = (float)(1.0 - 2.0 * mouseY / screenH);
                Vector3f viewRay = new Vector3f(ndcX / m00, ndcY / m11, -1.0F).normalize();
                Matrix4f invView = new Matrix4f(cachedViewRot).invert();
                Vector4f worldRay4 = invView.transform(new Vector4f(viewRay.x, viewRay.y, viewRay.z, 0.0F));
                Vec3 rayDir = new Vec3(worldRay4.x, worldRay4.y, worldRay4.z).normalize();
                Vec3 planeOrigin = FaceProjection.faceOrigin(anchorPos, anchorFace);
                Vec3 planeNormal = FaceProjection.normal(anchorFace);
                double denom = rayDir.dot(planeNormal);
                if (denom >= -1.0E-4) {
                    return null;
                } else {
                    double t = planeOrigin.subtract(cachedCamPos).dot(planeNormal) / denom;
                    if (!(t <= 0.05) && !(t > 14.0)) {
                        Vec3 hitPoint = cachedCamPos.add(rayDir.scale(t));
                        FaceProjection.PlaneHit hit = FaceProjection.projectOntoAnchorPlane(anchorPos, anchorFace, hitPoint);
                        return Math.abs(hit.pos().getX() - anchorPos.getX()) <= 4
                                && Math.abs(hit.pos().getY() - anchorPos.getY()) <= 4
                                && Math.abs(hit.pos().getZ() - anchorPos.getZ()) <= 4
                            ? hit
                            : null;
                    } else {
                        return null;
                    }
                }
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    public static FocusModeController.CameraPose updateCameraPose(Vec3 vanillaPos, float vanillaYaw, float vanillaPitch) {
        if (!active) {
            return null;
        }

        long now = System.nanoTime();
        if (currentCamPos == null) {
            currentCamPos = vanillaPos;
            currentYaw = vanillaYaw;
            currentPitch = vanillaPitch;
        } else {
            float alpha = (float)(1.0 - Math.exp(-(now - lastCameraNanos) / 1.0E9 * 12.0));
            Vec3 target = FaceProjection.toWorld(anchorPos, anchorFace, 0.5, 0.5, cameraDistance);
            currentCamPos = currentCamPos.lerp(target, alpha);
            currentYaw = lerpAngle(currentYaw, targetYaw, alpha);
            currentPitch = Mth.lerp(alpha, currentPitch, targetPitch);
        }

        lastCameraNanos = now;
        return new FocusModeController.CameraPose(currentCamPos, currentYaw, currentPitch);
    }

    public static void onComputeFov(ComputeFov event) {
        if (active) {
            currentFov = Mth.lerp(0.22F, currentFov, targetFov);
            event.setFOV(currentFov);
        }
    }

    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        if (active) {
            boolean kneel = event.getEntity() instanceof LocalPlayer player && shouldKneel(player);
            event.getInput().keyPresses = kneel ? new Input(false, false, false, false, false, true, false) : Input.EMPTY;
        }
    }

    private static float lerpAngle(float from, float to, float alpha) {
        float diff = Mth.wrapDegrees(to - from);
        return from + diff * alpha;
    }

    public record CameraPose(Vec3 position, float yaw, float pitch) {
    }

    public record TracePreview(List<SymbolTrace.Pixel> path, int drawn, int size, int originU, int originV) {
    }
}
