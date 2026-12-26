package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SealSketch;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/**
 * An example of a seal, with what stands around it to show what it does.
 *
 * @param text   what to look at
 * @param shaky  drawn by a shaking hand
 * @param ground what it is drawn on, or null for the usual floor
 * @param roof   height of a ceiling over the seal, or 0 for none
 */
public record Demonstration(Component label, Component text, SealSketch sketch, boolean shaky,
                            List<Prop> props, List<Mover> movers, @Nullable BlockState ground, int roof) {
    /**
     * A block standing next to the ring.
     *
     * @param after what the spell makes of it
     */
    public record Prop(int dirX, int dirZ, BlockState before, Function<Influence, BlockState> after) {
    }

    /** Whether the seal is drawn under a pair of boots rather than on the ground. */
    public boolean underBoots() {
        return this.movers.stream().anyMatch(mover -> mover.motion() == Motion.WORN);
    }

    /** Something light enough to be moved. Heads stand for creatures. */
    public record Mover(Item item, Item after, Motion motion) {
        public Mover(Item item, Motion motion) {
            this(item, item, motion);
        }
    }

    public enum Motion {
        /** Boots with the seal under them: it is cut in two until they touch, then takes them along. */
        WORN,
        /** Comes to the seal. */
        IN,
        /** Is pushed away. */
        OUT,
        /** Goes round the seal. */
        WHIRL,
        /** Goes up, and comes down gently at the end. */
        LIFT,
        /** Falls, but stops in the middle of the spell. */
        HANG,
        /** Walks by and cannot move any more. */
        PINNED,
        /** Leaves the ground at once, along the aim. */
        THROWN,
        /** Comes near and is turned away. */
        TURNED_AWAY,
        /** Tries to leave and is brought back. */
        HELD,
        /** Stands by, and nothing happens to it. */
        STILL,
        /** Same, in the middle of the ring. */
        SPARED,
        /** Same, and gets larger until the end. */
        GROW,
        /** Same, and gets smaller. */
        SHRINK,
        /** Goes up and down with the swell. */
        BOB,
        /** Walks onto the seal and is somewhere else at once. */
        TELEPORTED,
        /** Turns around in the air. */
        DANCE,
        /** Is drawn to the same place as the others. */
        BUNDLE,
        /** Cannot be seen as long as the spell runs. */
        VANISH,
        /** Takes the same steps as the others. */
        MIMIC
    }
}
