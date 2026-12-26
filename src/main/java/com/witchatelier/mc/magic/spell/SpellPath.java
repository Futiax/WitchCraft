package com.witchatelier.mc.magic.spell;

import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** How far a jet goes. Computed the same way by the server, for the effects, and by clients, for the drawing. */
public final class SpellPath {

    private SpellPath() {
    }

    /** How far it goes before something solid stops it. */
    public static double length(Level level, Vec3 from, Vec3 aim, double longest) {
        HitResult hit = level.clip(new ClipContext(from, from.add(aim.scale(longest)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? longest : hit.getLocation().distanceTo(from);
    }
}
