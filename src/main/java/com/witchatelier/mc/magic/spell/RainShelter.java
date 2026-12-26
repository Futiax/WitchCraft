package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.SpellElement;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where {@link SpellElement#SHELTER} keeps the rain out: over a disc around the seal, from the ground to the sky. */
public final class RainShelter {
    /** Same question on the client, that only knows the spells it draws. */
    public static Predicate<BlockPos> onClient = pos -> false;

    private RainShelter() {
    }

    public static boolean covers(Level level, BlockPos pos) {
        return level instanceof ServerLevel serverLevel ? SealManager.shelters(serverLevel, pos) : level.isClientSide() && onClient.test(pos);
    }

    public static boolean covers(Vec3 center, double reach, BlockPos pos) {
        double x = pos.getX() + 0.5 - center.x;
        double z = pos.getZ() + 0.5 - center.z;
        return x * x + z * z <= reach * reach && pos.getY() > center.y - 2.0;
    }
}
