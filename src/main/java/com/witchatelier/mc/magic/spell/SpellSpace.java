package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.SpellGrains;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.magic.FaceProjection;
import java.util.Comparator;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * The blocks that stop the grains of a spell.
 *
 * @param open blocks that let them through all the same, such as those the spell made itself
 */
public record SpellSpace(Level level, Predicate<BlockPos> open) implements SpellGrains.Space {
    /** How many blocks of its own a spell goes through in a row. */
    private static final int THROUGH = 4;
    /** How far from the ring someone is still wrapped, in blocks. */
    static final double WRAPS = 2.5;

    @Override
    public SpellGrains.@Nullable Hit cast(SpellVisual.Point from, SpellVisual.Point to) {
        Vec3 start = vec(from);
        Vec3 end = vec(to);
        if (!this.level.isLoaded(BlockPos.containing(end))) {
            return new SpellGrains.Hit(from, new SpellVisual.Point(0.0, 1.0, 0.0));
        }
        Vec3 way = end.subtract(start).normalize();
        for (int i = 0; i < THROUGH; i++) {
            BlockHitResult hit = clip(this.level, start, end);
            if (hit.getType() == HitResult.Type.MISS) {
                return null;
            }
            if (!this.open.test(hit.getBlockPos())) {
                return new SpellGrains.Hit(point(hit.getLocation()), point(hit.getDirection().getUnitVec3()));
            }
            Vec3 at = hit.getLocation();
            // Out of that block by the other side
            AABB block = new AABB(hit.getBlockPos());
            double left = Math.min(leaves(at.x, way.x, block.minX, block.maxX), Math.min(leaves(at.y, way.y, block.minY, block.maxY), leaves(at.z, way.z, block.minZ, block.maxZ)));
            start = at.add(way.scale(left + 1.0E-3));
            if (start.subtract(end).dot(way) >= 0.0) {
                return null;
            }
        }
        return null;
    }

    private static double leaves(double at, double way, double min, double max) {
        return Math.abs(way) < 1.0E-9 ? Double.MAX_VALUE : Math.max(0.0, ((way > 0.0 ? max : min) - at) / way);
    }

    private static BlockHitResult clip(Level level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /** Whether nothing stands between the two. */
    public static boolean sees(Level level, Vec3 from, Vec3 to) {
        return clip(level, from, to).getType() == HitResult.Type.MISS;
    }

    /** Whether some part of someone is in sight from there. */
    static boolean sees(Level level, Vec3 from, Entity entity) {
        AABB box = entity.getBoundingBox();
        Vec3 middle = box.getCenter();
        return sees(level, from, middle) || sees(level, from, new Vec3(middle.x, box.maxY - 0.05, middle.z)) || sees(level, from, new Vec3(middle.x, box.minY + 0.05, middle.z));
    }

    /** Whether grains fly where that one stands. */
    static boolean meets(SpellGrains grains, Level level, Entity entity, int now) {
        AABB box = entity.getBoundingBox();
        Vec3 middle = box.getCenter();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (grains.passes(pos.getX(), pos.getY(), pos.getZ(), now)) {
                return true;
            }
            if (grains.strikes(pos.getX(), pos.getY(), pos.getZ(), now)) {
                // On a slab or a carpet, but not behind a door
                for (Direction side : Direction.values()) {
                    BlockPos next = pos.relative(side);
                    if (grains.passes(next.getX(), next.getY(), next.getZ(), now) && sees(level, Vec3.atCenterOf(next), middle)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** @param lift how far from the surface grains leave; under someone's feet, there is hardly any room */
    public static SpellGrains.Frame frame(Vec3 center, Direction face, boolean worn, double column, double focus, SpellGrains.@Nullable Box target) {
        return new SpellGrains.Frame(point(center), point(FaceProjection.uAxis(face)), point(FaceProjection.normal(face)), point(FaceProjection.vAxis(face)),
                worn ? 0.02 : 0.15, column, focus, target);
    }

    /** Who the spell wraps: the closest one to the middle of the ring, if it wraps anyone. */
    public static SpellGrains.@Nullable Box target(Level level, Vec3 center, Direction face, SpellVisual.Shape shape) {
        if (shape.hold() != SpellVisual.Hold.WRAPPED) {
            return null;
        }
        Vec3 out = face.getUnitVec3();
        double r = 0.7 * shape.ring();
        AABB over = new AABB(center, center).inflate(r * (1.0 - Math.abs(out.x)), r * (1.0 - Math.abs(out.y)), r * (1.0 - Math.abs(out.z))).expandTowards(out.scale(WRAPS));
        return level.getEntitiesOfClass(LivingEntity.class, over, e -> e.isAlive() && !e.isSpectator()).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(center)))
                .map(e -> e.getBoundingBox().inflate(0.1)).map(box -> new SpellGrains.Box(point(box.getMinPosition()), point(box.getMaxPosition()))).orElse(null);
    }

    public static SpellVisual.Point point(Vec3 at) {
        return new SpellVisual.Point(at.x, at.y, at.z);
    }

    private static Vec3 vec(SpellVisual.Point at) {
        return new Vec3(at.x(), at.y(), at.z());
    }
}
