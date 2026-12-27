package com.witchatelier.mc.magic;

import com.witchatelier.mc.registry.ModTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.FakePlayer;

/** What the advancements of the mod reward. */
public final class Deeds {
    public static final String SEAL = "seal";
    /** Followed by the symbol of an element. */
    public static final String ELEMENT = "element/";
    public static final String BURST = "burst";
    public static final String NESTED = "nested";
    public static final String LINKED = "linked";
    public static final String NETHER = "nether";
    public static final String STORM = "storm";
    public static final String SOLES = "soles";
    public static final String FLIGHT = "flight";
    public static final String HIDDEN = "hidden";
    public static final String DOORWAY = "doorway";
    public static final String TAKE_APART = "take_apart";
    public static final String GRIND = "grind";
    public static final String DISCOVERY = "discovery";
    public static final String PRACTICE = "practice";
    public static final String MASTERY = "mastery";
    public static final String CAUGHT = "caught";

    private Deeds() {
    }

    /** Does nothing if it is not a player. */
    public static void done(Entity entity, String deed) {
        if (entity instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            ModTriggers.DEED.get().trigger(player, deed);
        }
    }
}
