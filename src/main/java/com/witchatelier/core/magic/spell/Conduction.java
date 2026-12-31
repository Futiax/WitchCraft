package com.witchatelier.core.magic.spell;

import java.util.List;

/**
 * How heat, or cold, goes along matter. Nothing is simulated: the temperature of a block follows from how far it is
 * from the source and for how long that has been there, so that it only has to be worked out when something asks.
 */
public final class Conduction {
    /** What a block loses to still air, in millions of watts per degree. */
    public static final double AIR = 0.1;
    /** Difference with the air, in degrees, below which heat goes no further. */
    public static final double LEAST = 1.0;
    /** Part of a block that gets hot where heat does not go any deeper. */
    public static final double SKIN = 0.1;
    /**
     * How many times more than its watts lightning heats: blocks lose their heat far faster than real ones, in seconds and not in
     * hours, and would not get warm otherwise.
     */
    private static final double HASTE = 40.0;
    private static final double TICKS = 20.0;

    private Conduction() {
    }

    /**
     * A block on the way of the heat.
     *
     * @param share  what gets there in the end of the difference between the source and the air
     * @param delay  time constant to warm up, in seconds
     * @param fading same to cool down once the source is gone
     */
    public record Warmth(double share, double delay, double fading) {
        /** @param loss total of {@link #loss} on the way */
        public static Warmth after(double loss, double resistance, double capacity, double ownCapacity, double cooling) {
            // As in a line of resistors and capacitors: twice as far takes four times as long
            return new Warmth(Math.exp(-loss), Math.max(0.05, 0.5 * resistance * capacity), Math.max(0.05, ownCapacity / cooling));
        }

        /** Of a block that is heated from the inside. */
        public static Warmth inside(double share, double capacity, double cooling) {
            double constant = Math.max(0.05, capacity / cooling);
            return new Warmth(share, constant, constant);
        }

        /** How far it is on its way to its share, from 0 to 1. {@code switches}: when the source came, went, came back... */
        public double progress(List<Long> switches, long now) {
            double progress = 0.0;
            for (int i = 0; i < switches.size() && switches.get(i) < now; i++) {
                long until = i + 1 < switches.size() ? Math.min(now, switches.get(i + 1)) : now;
                boolean on = i % 2 == 0;
                double target = on ? 1.0 : 0.0;
                progress = target + (progress - target) * Math.exp(-(until - switches.get(i)) / TICKS / (on ? this.delay : this.fading));
            }
            return progress;
        }

        /** When it gets to some progress if the source stays, or -1 if it never does. */
        public long reaches(double wanted, List<Long> switches, long now) {
            double progress = progress(switches, now);
            if (progress >= wanted) {
                return now;
            }
            return wanted >= 1.0 ? -1 : now + (long) Math.ceil(-this.delay * TICKS * Math.log((1.0 - wanted) / (1.0 - progress)));
        }
    }

    /** Degrees that a block gains in the end from the watts that lightning gives off in it, once it loses as much around. */
    public static double rise(double watts, double cooling) {
        return HASTE * watts / (cooling * 1.0E6);
    }

    /** What is lost through one block, as in a cooling fin: heat is divided by e each time this adds up to 1. */
    public static double loss(double resistance, double cooling) {
        return Math.sqrt(resistance * cooling);
    }
}
