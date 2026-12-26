package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Shared orthonormal 3D <-> 2D coordinate projection for every block face.
 * Ensures that raycasting, continuous stroke evaluation, multi-block Focus Mode grids,
 * and 3D decal rendering share the exact same (u = right, v = down, normal = outward) convention.
 */
public final class FaceProjection {
    public record PlaneHit(BlockPos pos, Direction face, double localU, double localV, int pixelU, int pixelV, double planeU, double planeV) {
    }

    private FaceProjection() {
    }

    public static Vec3 faceOrigin(BlockPos pos, Direction face) {
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        return switch (face) {
            case UP -> new Vec3(x, y + 1.0, z);
            case DOWN -> new Vec3(x, y, z + 1.0);
            case NORTH -> new Vec3(x + 1.0, y + 1.0, z);
            case SOUTH -> new Vec3(x, y + 1.0, z + 1.0);
            case WEST -> new Vec3(x, y + 1.0, z);
            case EAST -> new Vec3(x + 1.0, y + 1.0, z + 1.0);
        };
    }

    public static Vec3 uAxis(Direction face) {
        return switch (face) {
            case UP, DOWN, SOUTH -> new Vec3(1.0, 0.0, 0.0);
            case NORTH -> new Vec3(-1.0, 0.0, 0.0);
            case WEST -> new Vec3(0.0, 0.0, 1.0);
            case EAST -> new Vec3(0.0, 0.0, -1.0);
        };
    }

    public static Vec3 vAxis(Direction face) {
        return switch (face) {
            case UP -> new Vec3(0.0, 0.0, 1.0);
            case DOWN -> new Vec3(0.0, 0.0, -1.0);
            case NORTH, SOUTH, WEST, EAST -> new Vec3(0.0, -1.0, 0.0);
        };
    }

    public static Vec3 normal(Direction face) {
        return new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
    }

    /**
     * Converts a face-local (u, v) coordinate in [0..1] (or multi-block offsets) to a 3D world point
     * lifted slightly along the outward normal by {@code normalOffset}.
     */
    public static Vec3 toWorld(BlockPos pos, Direction face, double u, double v, double normalOffset) {
        Vec3 o = faceOrigin(pos, face);
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        Vec3 n = normal(face);
        return new Vec3(
                o.x + ua.x * u + va.x * v + n.x * normalOffset,
                o.y + ua.y * u + va.y * v + n.y * normalOffset,
                o.z + ua.z * u + va.z * v + n.z * normalOffset
        );
    }

    /** Block of the anchor's plane, that many blocks to the right and down. */
    public static BlockPos cell(BlockPos anchor, Direction face, int cellU, int cellV) {
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        return anchor.offset(
                (int) Math.round(ua.x * cellU + va.x * cellV),
                (int) Math.round(ua.y * cellU + va.y * cellV),
                (int) Math.round(ua.z * cellU + va.z * cellV)
        );
    }

    /**
     * Projects a world hit point onto a specific block face's [0..1] UV space.
     */
    public static PlaneHit projectHit(BlockPos pos, Direction face, Vec3 worldPoint) {
        Vec3 rel = worldPoint.subtract(faceOrigin(pos, face));
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        double u = rel.dot(ua);
        double v = rel.dot(va);
        double clampedU = Math.max(0.0, Math.min(0.99999, u));
        double clampedV = Math.max(0.0, Math.min(0.99999, v));
        int pu = Math.max(0, Math.min(InkFaceGrid.RESOLUTION - 1, (int) Math.floor(clampedU * InkFaceGrid.RESOLUTION)));
        int pv = Math.max(0, Math.min(InkFaceGrid.RESOLUTION - 1, (int) Math.floor(clampedV * InkFaceGrid.RESOLUTION)));
        return new PlaneHit(pos, face, clampedU, clampedV, pu, pv, u, v);
    }

    /**
     * Projects any 3D point lying on the infinite plane of {@code (anchorPos, face)} into the specific
     * block position on that plane + local [0..1] pixel coordinates + continuous anchor-relative (planeU, planeV).
     */
    public static PlaneHit projectOntoAnchorPlane(BlockPos anchorPos, Direction face, Vec3 worldPoint) {
        Vec3 rel = worldPoint.subtract(faceOrigin(anchorPos, face));
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        double planeU = rel.dot(ua);
        double planeV = rel.dot(va);
        int cellU = (int) Math.floor(planeU);
        int cellV = (int) Math.floor(planeV);
        double localU = planeU - cellU;
        double localV = planeV - cellV;

        BlockPos targetPos = cell(anchorPos, face, cellU, cellV);
        int pu = Math.max(0, Math.min(InkFaceGrid.RESOLUTION - 1, (int) Math.floor(localU * InkFaceGrid.RESOLUTION)));
        int pv = Math.max(0, Math.min(InkFaceGrid.RESOLUTION - 1, (int) Math.floor(localV * InkFaceGrid.RESOLUTION)));
        return new PlaneHit(targetPos, face, localU, localV, pu, pv, planeU, planeV);
    }

    /**
     * Ideal camera yaw (degrees) to look straight perpendicularly into the given block face.
     */
    public static float idealCameraYaw(Direction face, float playerFallbackYaw) {
        return switch (face) {
            case NORTH -> 0.0F;     // look +Z into north face
            case SOUTH -> 180.0F;   // look -Z into south face
            case WEST -> -90.0F;    // look +X into west face
            case EAST -> 90.0F;     // look -X into east face
            case UP, DOWN -> snapCardinalYaw(playerFallbackYaw);
        };
    }

    /**
     * Ideal camera pitch (degrees) to look straight perpendicularly into the given block face.
     */
    public static float idealCameraPitch(Direction face) {
        return switch (face) {
            case UP -> 90.0F;       // straight down at the floor
            case DOWN -> -90.0F;    // straight up at the ceiling
            case NORTH, SOUTH, EAST, WEST -> 0.0F;
        };
    }

    /** Quarter turns that make a drawing look upright: floors and ceilings are seen from the player's side. */
    public static int uprightTurns(Direction face, float playerYaw) {
        int turns = Math.round((idealCameraYaw(face, playerYaw) - 180.0F) / 90.0F);
        return switch (face) {
            case UP -> Math.floorMod(turns, 4);
            case DOWN -> Math.floorMod(-turns, 4);
            default -> 0;
        };
    }

    private static float snapCardinalYaw(float yaw) {
        float snapped = Math.round(yaw / 90.0F) * 90.0F;
        while (snapped > 180.0F) {
            snapped -= 360.0F;
        }
        while (snapped <= -180.0F) {
            snapped += 360.0F;
        }
        return snapped;
    }
}
