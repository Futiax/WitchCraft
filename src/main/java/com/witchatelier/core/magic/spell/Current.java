package com.witchatelier.core.magic.spell;

/**
 * Lightning that runs through a block. The spell sets the current, the same everywhere on its way, and the matter sets the
 * resistance, always the same for a block: Ohm's law gives the rest.
 *
 * @param amperes what the spell sends
 * @param ohms    resistance of the block
 */
public record Current(double amperes, double ohms) {
    /** Resistance that lightning gets through before it stops, in ohms: that of 12 blocks of water. */
    public static final double MOST = 12.0;
    /** Of the whole spell, over all that resistance, for a charge of 1, that of a one-block seal. It makes 1000 amperes. */
    private static final double WATTS = 12.0E6;

    /**
     * Twice as strong a spell gives twice the power, and so 1.4 times the current and the voltage.
     *
     * @param charge see {@link Influence#charge}
     */
    public static Current of(double charge, double ohms) {
        return new Current(Math.sqrt(WATTS * charge / MOST), ohms);
    }

    /** Between both sides of the block. */
    public double volts() {
        return this.ohms * this.amperes;
    }

    /** That the block takes. */
    public double watts() {
        return volts() * this.amperes;
    }
}
