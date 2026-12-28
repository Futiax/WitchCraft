package com.witchatelier.core.magic.spell;

/**
 * What the place and the weather add to a spell. In a mild place, a spell does exactly what its drawing says.
 *
 * @param temperature of the air, in degrees Celsius
 * @param humidity    of the air: 0 in a desert, 1 in a jungle, and below 0 where the air drinks up any water
 * @param rain        water falling on the spell: 0 dry, 1 a downpour, or under water
 * @param gust        what the weather adds to the wind: 0 still, 1 twice as strong
 * @param pool        share of the space around that is water, for spells that gather it
 */
public record Climate(int temperature, double humidity, double rain, double gust, double pool) {
    public static final Climate MILD = new Climate(Influence.AMBIENT, 0.5, 0.0, 0.0);
    /** Moisture that a humid air holds, next to that of a lake. */
    private static final double AIR_HOLDS = 0.5;
    /** Share of water around from which there is as much as a spell can take: that of a shore. */
    private static final double SHORE = 0.125;
    /** Difference from the usual temperature that nobody notices. */
    private static final int MILDNESS = 10;
    /** What is left of the water of a spell in the air of a desert. */
    private static final double DRIEST = 0.6;
    private static final double PER_DEGREE = 0.008;
    private static final double WATER_FOLLOWS = 0.3;
    private static final double DOUSED = 0.4;
    private static final double CONDUCTED = 0.5;

    public Climate(int temperature, double humidity, double rain, double gust) {
        this(temperature, humidity, rain, gust, 0.0);
    }

    public Climate withPool(double pool) {
        return new Climate(this.temperature, this.humidity, this.rain, this.gust, pool);
    }

    /** How much there is to gather: 0 where it is all dry, 1 next to a lake. */
    public double moisture() {
        return Math.clamp(AIR_HOLDS * Math.max(0.0, this.humidity) + AIR_HOLDS * this.rain + this.pool / SHORE, 0.0, 1.0);
    }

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

    /** Dry air only drinks up what is a mere mist, but thirsty air leaves nearly nothing of any water. */
    double humidity(double humidity) {
        return humidity * Math.clamp(DRIEST + this.humidity + this.rain, 0.0, 1.0);
    }

    double charge(double charge) {
        return charge * (1.0 + CONDUCTED * this.rain);
    }

    double wind(double force) {
        return force * (1.0 + this.gust);
    }
}
