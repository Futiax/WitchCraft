package com.witchatelier.core.magic.spell;

/**
 * What the place and the weather add to a spell. In a mild place, a spell does exactly what its drawing says.
 *
 * @param temperature of the air, in degrees Celsius
 * @param humidity    of the air: 0 in a desert, 1 in a jungle
 * @param rain        water falling on the spell: 0 dry, 1 a downpour, or under water
 * @param gust        what the weather adds to the wind: 0 still, 1 twice as strong
 */
public record Climate(int temperature, double humidity, double rain, double gust) {
    public static final Climate MILD = new Climate(Influence.AMBIENT, 0.5, 0.0, 0.0);
    /** Difference from the usual temperature that nobody notices. */
    private static final int MILDNESS = 10;
    private static final int BOILS = 100;
    /** What is left of the water of a spell where it boils, and in the driest air. */
    private static final double STEAM = 0.2;
    private static final double DRIEST = 0.6;
    private static final double PER_DEGREE = 0.008;
    private static final double WATER_FOLLOWS = 0.3;
    private static final double DOUSED = 0.4;
    private static final double CONDUCTED = 0.5;

    /** From the temperature of a biome, as the game gives it: it snows below 0.15, plains have 0.8 and deserts 2. */
    public static int degrees(double biome) {
        return (int) Math.round(biome < 0.8 ? Influence.AMBIENT - (0.8 - biome) * 20.0 / 0.65 : Influence.AMBIENT + (biome - 0.8) * 20.0 / 1.2);
    }

    /** Degrees above, or below, what is still mild. */
    private double excess() {
        int off = this.temperature - Influence.AMBIENT;
        return Math.signum(off) * Math.max(0, Math.abs(off) - MILDNESS);
    }

    /**
     * What becomes of the heat of a spell, or of its cold if below 0. Flames burn hotter in a hot place, and rain
     * puts part of them out. Frost is the other way round.
     */
    double heat(double heat, boolean water) {
        if (water && heat < 0.0) {
            // Water is as warm as the place, but does not get hot by itself
            return Math.min(0.0, heat + WATER_FOLLOWS * excess());
        }
        return heat > 0.0 ? heat * (1.0 + PER_DEGREE * excess()) * (1.0 - DOUSED * this.rain) : heat * (1.0 - PER_DEGREE * excess());
    }

    /** Dry air only drinks up what is a mere mist, but no water stays where it boils. */
    double humidity(double humidity) {
        return humidity * Math.min(1.0, DRIEST + this.humidity + this.rain) * (this.temperature >= BOILS ? STEAM : 1.0);
    }

    double charge(double charge) {
        return charge * (1.0 + CONDUCTED * this.rain);
    }

    double wind(double force) {
        return force * (1.0 + this.gust);
    }
}
