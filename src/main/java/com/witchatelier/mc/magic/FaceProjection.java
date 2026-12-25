package com.witchatelier.mc.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class FaceProjection {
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

    public static Vec3 toWorld(BlockPos pos, Direction face, double u, double v, double normalOffset) {
        Vec3 o = faceOrigin(pos, face);
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        Vec3 n = normal(face);
        return new Vec3(
            o.x + ua.x * u + va.x * v + n.x * normalOffset, o.y + ua.y * u + va.y * v + n.y * normalOffset, o.z + ua.z * u + va.z * v + n.z * normalOffset
        );
    }

    public static BlockPos cell(BlockPos anchor, Direction face, int cellU, int cellV) {
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        return anchor.offset(
            (int)Math.round(ua.x * cellU + va.x * cellV), (int)Math.round(ua.y * cellU + va.y * cellV), (int)Math.round(ua.z * cellU + va.z * cellV)
        );
    }

    public static FaceProjection.PlaneHit projectHit(BlockPos pos, Direction face, Vec3 worldPoint) {
        Vec3 rel = worldPoint.subtract(faceOrigin(pos, face));
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        double u = rel.dot(ua);
        double v = rel.dot(va);
        double clampedU = Math.max(0.0, Math.min(0.99999, u));
        double clampedV = Math.max(0.0, Math.min(0.99999, v));
        int pu = Math.max(0, Math.min(31, (int)Math.floor(clampedU * 32.0)));
        int pv = Math.max(0, Math.min(31, (int)Math.floor(clampedV * 32.0)));
        return new FaceProjection.PlaneHit(pos, face, clampedU, clampedV, pu, pv, u, v);
    }

    public static FaceProjection.PlaneHit projectOntoAnchorPlane(BlockPos anchorPos, Direction face, Vec3 worldPoint) {
        Vec3 rel = worldPoint.subtract(faceOrigin(anchorPos, face));
        Vec3 ua = uAxis(face);
        Vec3 va = vAxis(face);
        double planeU = rel.dot(ua);
        double planeV = rel.dot(va);
        int cellU = (int)Math.floor(planeU);
        int cellV = (int)Math.floor(planeV);
        double localU = planeU - cellU;
        double localV = planeV - cellV;
        BlockPos targetPos = cell(anchorPos, face, cellU, cellV);
        int pu = Math.max(0, Math.min(31, (int)Math.floor(localU * 32.0)));
        int pv = Math.max(0, Math.min(31, (int)Math.floor(localV * 32.0)));
        return new FaceProjection.PlaneHit(targetPos, face, localU, localV, pu, pv, planeU, planeV);
    }

    public static float idealCameraYaw(Direction face, float playerFallbackYaw) {
        return switch (face) {
            case UP, DOWN -> snapCardinalYaw(playerFallbackYaw);
            case NORTH -> 0.0F;
            case SOUTH -> 180.0F;
            case WEST -> -90.0F;
            case EAST -> 90.0F;
        };
    }

    public static float idealCameraPitch(Direction face) {
        return switch (face) {
            case UP -> 90.0F;
            case DOWN -> -90.0F;
            case NORTH, SOUTH, WEST, EAST -> 0.0F;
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

    public record PlaneHit(BlockPos pos, Direction face, double localU, double localV, int pixelU, int pixelV, double planeU, double planeV) {
    }
}
