package com.witchatelier.mc.magic.spell;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/** Where the smoke of spells is thick enough to matter: it puts bees to sleep, and monsters do not see who is in it. */
public final class Smoke {
    /** A spell comes back sooner than that, in ticks. */
    private static final int LASTS = 30;
    /** Share of the usual distance at which someone hidden in smoke is noticed. */
    private static final double SEEN = 0.15;
    private static final double SEARCHED = 24.0;

    private static final Map<Level, Map<BlockPos, Long>> HIVES = new HashMap<>();
    private static final Map<UUID, Long> HIDDEN = new HashMap<>();

    private Smoke() {
    }

    static void fill(ServerLevel level, BlockPos hive) {
        HIVES.computeIfAbsent(level, k -> new HashMap<>()).put(hive.immutable(), level.getGameTime() + LASTS);
    }

    /** Whether a spell keeps that hive calm, as a campfire would. */
    public static boolean isIn(Level level, BlockPos pos) {
        Map<BlockPos, Long> hives = HIVES.get(level);
        return hives != null && hives.getOrDefault(pos, -1L) >= level.getGameTime();
    }

    /** Those who were after that one lose it from sight. */
    static void hide(ServerLevel level, LivingEntity living) {
        if (HIDDEN.put(living.getUUID(), level.getGameTime() + LASTS) == null) {
            HIDDEN.values().removeIf(until -> until < level.getGameTime() - LASTS);
        }
        ActiveSeal.near(level, living.getBoundingBox().inflate(SEARCHED), e -> e instanceof Mob mob && mob.getTarget() == living).forEach(e -> ((Mob) e).setTarget(null));
    }

    static boolean hides(LivingEntity living) {
        return HIDDEN.getOrDefault(living.getUUID(), -1L) >= living.level().getGameTime();
    }

    public static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (!HIDDEN.isEmpty() && event.getEntity() instanceof LivingEntity living && hides(living)) {
            event.modifyVisibility(SEEN);
        }
    }

    static void clear() {
        HIVES.clear();
        HIDDEN.clear();
    }
}
