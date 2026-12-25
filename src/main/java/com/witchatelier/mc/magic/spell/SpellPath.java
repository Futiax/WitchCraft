package com.witchatelier.mc.magic.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class SpellPath {
    private static final double STEP = 0.1;

    private SpellPath() {
    }

    public static double length(Level level, Vec3 from, Vec3 aim, double longest, int pierced) {
        if (pierced <= 0) {
            HitResult hit = level.clip(new ClipContext(from, from.add(aim.scale(longest)), Block.COLLIDER, Fluid.NONE, CollisionContext.empty()));
            return hit.getType() == Type.MISS ? longest : hit.getLocation().distanceTo(from);
        }

        int left = pierced;
        BlockPos last = BlockPos.containing(from);

        for (double d = 0.1; d < longest; d += 0.1) {
            BlockPos pos = BlockPos.containing(from.add(aim.scale(d)));
            if (!pos.equals(last)) {
                last = pos;
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && left-- == 0) {
                    return d;
                }
            }
        }

        return longest;
    }
}
