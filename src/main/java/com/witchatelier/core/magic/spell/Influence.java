package com.witchatelier.core.magic.spell;

/**
 * What a spell does to the world, boiled down to a few quantities. The sigil gives their first values, the signs
 * change them, and everything that happens to matter follows from the thresholds below: nothing has to be decided for
 * each combination.
 *
 * @param force       push: 1 for wind, 0 for what has no weight
 * @param temperature in degrees Celsius; {@link #AMBIENT} for a spell that neither heats nor cools
 * @param humidity    0 dry, 1 pouring water
 * @param charge      electricity: about 1 for a one-block seal
 * @param light       0 dark, 1 as bright as day
 * @param weight      how hard it is to move in it: 1 slows down, {@link #PINS_DOWN} holds still
 * @param purity      above 0, cleans matter; magic does not heal the living
 * @param air         above 0, gives breath back
 * @param haze        how much it blinds: {@link #DAZZLES} hides from enemies, {@link #BLINDS} from everyone
 * @param lift        {@link #SOFTENS} falls, or {@link #LIFTS} off the ground
 * @param swirl       same as force, but round and round
 * @param edge        sharpness: about 1 for a one-block seal
 * @param hardness    above 0, loose and liquid matter sets
 * @param softens     what is hard gives way: nobody is hurt by falling
 * @param stills      motionless: things hang in it
 * @param holds       what is in it stays in it
 * @param wave        swell that goes up and down as it runs outwards
 * @param growth      above 0, plants grow
 * @param hides       what is in it cannot be seen
 * @param levels      nothing falls in it
 */
public record Influence(double force, int temperature, double humidity, double charge, double light, double weight, double purity,
                        double air, double haze, double lift, double swirl, double edge, double hardness,
                        boolean softens, boolean stills, boolean holds,
                        double wave, double growth, boolean hides, boolean levels) {
    public static final int AMBIENT = 20;
    public static final int FREEZES = 0;
    public static final int COOKS_FOOD = 150;
    public static final int LIGHTS_FIRES = 250;
    public static final int SETS_ABLAZE = 600;
    /** Sand turns to glass, ore to metal, stone to smooth stone. */
    public static final int SMELTS = 1000;
    public static final int MELTS_STONE = 2500;
    private static final int BOILS = 100;
    private static final int HOTTEST = 5500;
    private static final int COLDEST = -270;
    private static final double WET = 0.3;
    private static final double GALE = 0.9;
    private static final double SLOWS = 1.0;
    private static final double PINS_DOWN = 5.0;
    /** Weight of water that was gathered, for each time there is more of it than usual. It never holds anyone still. */
    private static final double DRAGS = 1.5;
    private static final double HEAVIEST_WATER = 4.9;
    private static final double DAZZLES = 0.5;
    private static final double BLINDS = 1.0;
    private static final double SOFTENS = 0.5;
    private static final double LIFTS = 1.0;
    /** Heat of the flames, and cold of the frost, of a one-block seal. */
    private static final double FLAME = 700.0;
    private static final double FROST = -80.0;
    /** What each cooling sign takes away, once it has halved the heat. */
    private static final double COOLING = 30.0;
    /** Share of the heat that reversed columns let out, when they hold it in. */
    private static final double HELD_IN = 0.03;

    /** What a sigil of fire adds to the spell of another element. */
    private static final double WARMTH = 20.0;

    /** The quantities while they are being worked out. */
    private static final class Mix {
        private double heat;
        private double force;
        private double humidity;
        private double charge;
        private double light;
        private double weight;
        private double purity;
        private double air;
        private double haze;
        private double lift;
        private double swirl;
        private double edge;
        private double wave;
        private double growth;
    }

    /** In a mild place. */
    public static Influence of(Seal seal) {
        return of(seal, Climate.MILD);
    }

    public static Influence of(Seal seal, Climate climate) {
        // Larger seals are stronger; gathering the element concentrates it, spreading it dilutes it
        double strength = seal.intensity() * (1.0 + 0.1 * seal.sights()) * seal.thinning() * switch (seal.form()) {
            case CONVERGENCE -> 1.6;
            case COLUMN, LEVITATION, PROJECTION, PIERCING -> 1.0;
            case DISPERSION, ORB, PARTITION -> 0.8;
            case RAW, RAIN, LAUNCH -> 0.7;
            case PULL, CRUSH -> 0.5;
        };
        Mix mix = new Mix();
        if (seal.element() != null) {
            element(mix, seal.element(), strength);
            if (seal.element().isGround() && seal.density() < 1.0) {
                // The thicker the cloud, the harder it is to walk through
                mix.weight *= seal.density() / Seal.CLOUD_DENSITY;
            }
        }
        if (seal.element() == SpellElement.BEARER && seal.form() != Seal.Form.RAW) {
            // There is no matter to push, only what bears the seal
            mix.force = 0.7;
        }
        if (seal.count(SpellSign.WIND) > 0) {
            mix.force += 0.6;
            mix.swirl += 0.4;
        }
        mix.heat += WARMTH * seal.count(SpellSign.FIRE);
        if (seal.count(SpellSign.WATER) > 0) {
            mix.humidity = Math.max(mix.humidity, 1.0);
        }
        mix.heat = climate.heat(mix.heat, mix.humidity > 0.0);
        // Moisture is only gathered where there is some
        double gathered = (seal.gathered() - 1.0) * climate.moisture();
        mix.humidity = climate.humidity(mix.humidity) * (1.0 + gathered);
        if (seal.element() == SpellElement.ICE) {
            // Frost has none of its own: it falls as snow
            mix.humidity += gathered;
        } else if (seal.element() == SpellElement.WATER && mix.humidity > 1.0) {
            mix.weight += Math.min(DRAGS * mix.humidity, HEAVIEST_WATER);
        }
        mix.charge = climate.charge(mix.charge);
        if (seal.element() != null && seal.element() != SpellElement.BEARER && seal.element().kin() == SpellElement.WIND) {
            mix.force = climate.wind(mix.force);
        }
        if (seal.form() != Seal.Form.PULL && seal.form() != Seal.Form.LEVITATION) {
            // Slanted signs twist what they push; pulling has a whirl of its own
            mix.swirl += Math.abs(seal.spin());
        }
        if (seal.count(SpellSign.IMMOBILITY) > 0) {
            mix.weight += PINS_DOWN;
        }
        if (seal.count(SpellSign.PURIFICATION) > 0) {
            mix.purity += 1.0;
        }
        if (seal.count(SpellSign.ENTWINING) > 0) {
            mix.weight += SLOWS;
        }
        if (seal.count(SpellSign.AIR) > 0) {
            mix.air += 1.0;
        }
        if (seal.count(SpellSign.GLAIVES) > 0) {
            mix.edge += strength;
        }
        boolean stills = seal.count(SpellSign.STILLNESS) > 0;
        boolean heldIn = seal.overflow() == Seal.Overflow.HELD;
        if (seal.count(SpellSign.BINDING) > 0 && !heldIn && seal.element() != null && seal.element().sticks()) {
            // It stays where it is, and so does what is caught in it
            mix.weight += SLOWS;
            mix.force = 0.0;
        }
        if (stills || heldIn) {
            mix.force = 0.0;
            mix.swirl = 0.0;
            mix.wave = 0.0;
        }
        int cooling = seal.count(SpellSign.COOLING);
        double heat = mix.heat > 0.0 ? mix.heat * Math.pow(0.5, cooling) : mix.heat;
        if (heldIn) {
            heat *= HELD_IN;
            mix.charge = 0.0;
            mix.edge = 0.0;
        }
        return new Influence(mix.force, (int) Math.clamp(AMBIENT + heat - COOLING * cooling, COLDEST, HOTTEST), mix.humidity, mix.charge, mix.light,
                mix.weight, mix.purity, mix.air, mix.haze, mix.lift, mix.swirl,
                mix.edge, seal.count(SpellSign.SOLIDIFICATION) > 0 ? 1.0 : 0.0,
                seal.count(SpellSign.COIL) > 0 && seal.element() != null && seal.element().hasBody(), stills, seal.count(SpellSign.HOLDING) > 0,
                mix.wave, mix.growth, seal.count(SpellSign.CONCEALMENT) > 0 || seal.element() == SpellElement.CONCEALMENT, seal.count(SpellSign.STABILITY) > 0);
    }

    private static void element(Mix mix, SpellElement element, double strength) {
        switch (element) {
            case FIRE -> mix.heat = FLAME * strength;
            case WATER -> {
                mix.force = 0.7;
                mix.heat = -10.0;
                mix.humidity = 1.0;
            }
            case WIND -> mix.force = 1.0;
            case ICE -> mix.heat = FROST * strength - AMBIENT;
            case EARTH -> mix.weight = SLOWS;
            case LIGHT -> mix.light = 1.0;
            case LIGHTNING -> mix.charge = strength;
            case PURIFICATION -> mix.purity = 1.0;
            case AIR -> {
                mix.force = 0.5;
                mix.air = 1.0;
            }
            case UPDRAFT -> {
                mix.force = 0.5;
                mix.lift = LIFTS;
            }
            case WHIRLWIND -> {
                mix.force = 0.3;
                mix.swirl = 1.0;
            }
            case SAND -> {
                mix.force = 0.4;
                mix.weight = SLOWS;
                mix.haze = BLINDS;
            }
            case SMOKE -> mix.haze = BLINDS;
            case FLICKER -> {
                mix.light = 0.7;
                mix.haze = DAZZLES;
            }
            case CLOUD -> {
                mix.force = 0.3;
                mix.humidity = WET;
                mix.lift = SOFTENS;
            }
            case SWORD -> mix.edge = strength;
            case WAVES -> mix.wave = 1.0;
            case FLOWER -> mix.growth = 1.0;
            case LIGHT_FLOWER -> {
                mix.growth = 1.0;
                mix.light = 1.0;
            }
            case WATER_DRAGON_FLOWER -> {
                mix.growth = 1.0;
                mix.humidity = 1.0;
            }
            case WATER_ROSE -> {
                mix.growth = 1.0;
                mix.humidity = 1.0;
            }
            case GUIDANCE, CALLING, BRIDGE, DOORWAY, REPETITION, SELECTION, SHELTER, CONCEALMENT, BEARER -> {
                // What they do is no quantity
            }
        }
    }

    // ------------------------------------------------------------------ consequences

    public boolean isHot(int threshold) {
        return this.temperature >= threshold;
    }

    public boolean isFreezing() {
        return this.temperature <= FREEZES;
    }

    /** Liquid water: it waters, fills and washes. */
    public boolean isWet() {
        return this.humidity >= WET && !isFreezing() && this.temperature < BOILS;
    }

    /** Water smothers flames, cold kills them, and a gale blows out the small ones. */
    public boolean smothersFire() {
        return isWet() || isFreezing();
    }

    public boolean isGale() {
        return this.force >= GALE;
    }

    public boolean slows() {
        return this.weight >= SLOWS;
    }

    /** Level of slowness, from 0. */
    public int slowness() {
        return pinsDown() ? 6 : (int) Math.clamp(this.weight / SLOWS - 1.0, 0.0, 5.0);
    }

    public boolean pinsDown() {
        return this.weight >= PINS_DOWN;
    }

    public boolean dazzles() {
        return this.haze >= DAZZLES;
    }

    public boolean blinds() {
        return this.haze >= BLINDS;
    }

    public boolean softensFalls() {
        return this.lift >= SOFTENS || isGale();
    }

    public boolean lifts() {
        return this.lift >= LIFTS;
    }

    /** Damage every half second of being cut. */
    public double cut() {
        return this.edge <= 0.0 ? 0.0 : Math.min(8.0, 2.0 + this.edge);
    }

    /** Whether blocks can feel it at all. */
    public boolean changesBlocks() {
        return this.temperature > AMBIENT || smothersFire() || isGale() || this.charge > 0.0
                || this.edge > 0.0 || this.hardness > 0.0 || this.growth > 0.0 || this.purity > 0.0;
    }

    /** Damage every half second to someone standing in the heat. */
    public double burn() {
        return burn(this.temperature);
    }

    public static double burn(int temperature) {
        return temperature >= COOKS_FOOD ? 1.0 + temperature / 700.0 : 0.0;
    }

    /** Same for someone frozen to the bone. */
    public double frostbite() {
        return frostbite(this.temperature);
    }

    public static double frostbite(int temperature) {
        return temperature <= FREEZES ? 1.0 - temperature / 100.0 : 0.0;
    }

    /** Same for electricity, which water and metal conduct. */
    public double shock(boolean conducted) {
        return this.charge <= 0.0 ? 0.0 : Math.min(8.0, 2.0 + this.charge) * (conducted ? 1.5 : 1.0);
    }

    /** Temperature at which armor gives way. {@code material} is the name of its equipment asset. */
    public static int meltingPoint(String material) {
        return switch (material) {
            case "leather" -> 200;
            case "turtle_scute", "armadillo_scute" -> 400;
            case "gold" -> 1064;
            case "copper" -> 1085;
            case "chainmail", "iron" -> 1538;
            case "diamond" -> 3500;
            case "netherite" -> 4500;
            default -> 1500;
        };
    }

    /** Share of its durability that armor loses every half second. */
    public double melting(int meltingPoint) {
        return this.temperature < meltingPoint ? 0.0 : Math.min(0.25, 0.04 + 0.12 * (this.temperature / (double) meltingPoint - 1.0));
    }
}
