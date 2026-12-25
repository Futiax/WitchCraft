package com.witchatelier.core.magic.spell;

public record Influence(
    double force,
    int temperature,
    double humidity,
    double charge,
    double light,
    double weight,
    double purity,
    double air,
    double haze,
    double lift,
    double swirl,
    double edge,
    double hardness,
    boolean pierces,
    boolean stills,
    boolean holds
) {
    public static final int AMBIENT = 20;
    public static final int FREEZES = 0;
    public static final int COOKS_FOOD = 150;
    public static final int LIGHTS_FIRES = 250;
    public static final int SETS_ABLAZE = 600;
    public static final int SMELTS = 1000;
    public static final int MELTS_STONE = 2500;
    private static final int BOILS = 100;
    private static final int HOTTEST = 5500;
    private static final int COLDEST = -270;
    private static final double WET = 0.3;
    private static final double GALE = 0.9;
    private static final double SLOWS = 1.0;
    private static final double PINS_DOWN = 5.0;
    private static final double DAZZLES = 0.5;
    private static final double BLINDS = 1.0;
    private static final double SOFTENS = 0.5;
    private static final double LIFTS = 1.0;
    private static final double FLAME = 700.0;
    private static final double FROST = -80.0;
    private static final double COOLING = 30.0;
    private static final double HELD_IN = 0.03;

    public static Influence of(Seal seal) {
        double strength = seal.power() * (1.0 + 0.1 * seal.sights()) * switch (seal.form()) {
            case CONVERGENCE -> 1.6;
            case COLUMN, LEVITATION, PROJECTION -> 1.0;
            case DISPERSION, ORB -> 0.8;
            case RAW, RAIN, LAUNCH -> 0.7;
            case PULL, CRUSH, REFUSE -> 0.5;
        };
        Influence.Mix mix = new Influence.Mix();
        if (seal.element() != null) {
            element(mix, seal.element(), strength);
        }

        if (seal.count(SpellSign.WIND) > 0) {
            mix.force += 0.6;
            mix.swirl += 0.4;
        }

        if (seal.count(SpellSign.COIL) > 0) {
            mix.swirl++;
        }

        if (seal.count(SpellSign.IMMOBILITY) > 0) {
            mix.weight += 5.0;
        }

        if (seal.count(SpellSign.PURIFICATION) > 0) {
            mix.purity++;
        }

        boolean stills = seal.count(SpellSign.STILLNESS) > 0;
        boolean heldIn = seal.form() == Seal.Form.COLUMN && seal.reversed();
        if (stills || heldIn) {
            mix.force = 0.0;
            mix.swirl = 0.0;
        }

        int cooling = seal.count(SpellSign.COOLING);
        double heat = mix.heat > 0.0 ? mix.heat * Math.pow(0.5, cooling) : mix.heat;
        if (heldIn) {
            heat *= 0.03;
            mix.charge = 0.0;
        }

        return new Influence(
            mix.force,
            (int)Math.clamp(20.0 + heat - 30.0 * cooling, -270.0, 5500.0),
            mix.humidity,
            mix.charge,
            mix.light,
            mix.weight,
            mix.purity,
            mix.air,
            mix.haze,
            mix.lift,
            mix.swirl,
            seal.count(SpellSign.GLAIVES) > 0 && !heldIn ? strength : 0.0,
            seal.count(SpellSign.SOLIDIFICATION) > 0 ? 1.0 : 0.0,
            seal.count(SpellSign.PIERCING) > 0,
            stills,
            seal.count(SpellSign.HOLDING) > 0
        );
    }

    private static void element(Influence.Mix mix, SpellElement element, double strength) {
        switch (element) {
            case FIRE:
                mix.heat = 700.0 * strength;
                break;
            case WATER:
                mix.force = 0.7;
                mix.heat = -10.0;
                mix.humidity = 1.0;
                break;
            case WIND:
                mix.force = 1.0;
                break;
            case ICE:
                mix.heat = -80.0 * strength - 20.0;
                break;
            case EARTH:
                mix.weight = 1.0;
                break;
            case LIGHT:
                mix.light = 1.0;
                break;
            case LIGHTNING:
                mix.charge = strength;
                break;
            case PURIFICATION:
                mix.purity = 1.0;
                break;
            case AIR:
                mix.force = 0.5;
                mix.air = 1.0;
                break;
            case UPDRAFT:
                mix.force = 0.5;
                mix.lift = 1.0;
                break;
            case WHIRLWIND:
                mix.force = 0.3;
                mix.swirl = 1.0;
                break;
            case SAND:
                mix.force = 0.4;
                mix.weight = 1.0;
                mix.haze = 1.0;
                break;
            case SMOKE:
                mix.haze = 1.0;
                break;
            case FLICKER:
                mix.light = 0.7;
                mix.haze = 0.5;
                break;
            case CLOUD:
                mix.force = 0.3;
                mix.humidity = 0.3;
                mix.lift = 0.5;
        }
    }

    public boolean isHot(int threshold) {
        return this.temperature >= threshold;
    }

    public boolean isFreezing() {
        return this.temperature <= 0;
    }

    public boolean isWet() {
        return this.humidity >= 0.3 && !this.isFreezing() && this.temperature < 100;
    }

    public boolean smothersFire() {
        return this.isWet() || this.isFreezing();
    }

    public boolean isGale() {
        return this.force >= 0.9;
    }

    public boolean slows() {
        return this.weight >= 1.0;
    }

    public boolean pinsDown() {
        return this.weight >= 5.0;
    }

    public boolean dazzles() {
        return this.haze >= 0.5;
    }

    public boolean blinds() {
        return this.haze >= 1.0;
    }

    public boolean softensFalls() {
        return this.lift >= 0.5 || this.isGale();
    }

    public boolean lifts() {
        return this.lift >= 1.0;
    }

    public double cut() {
        return this.edge <= 0.0 ? 0.0 : Math.min(8.0, 2.0 + this.edge);
    }

    public boolean changesBlocks() {
        return this.temperature > 20 || this.smothersFire() || this.isGale() || this.charge > 0.0 || this.edge > 0.0 || this.hardness > 0.0;
    }

    public double burn() {
        return this.isHot(150) ? 1.0 + this.temperature / 700.0 : 0.0;
    }

    public double frostbite() {
        return this.isFreezing() ? 1.0 - this.temperature / 100.0 : 0.0;
    }

    public double shock(boolean conducted) {
        return this.charge <= 0.0 ? 0.0 : Math.min(8.0, 2.0 + this.charge) * (conducted ? 1.5 : 1.0);
    }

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

    public double melting(int meltingPoint) {
        return this.temperature < meltingPoint ? 0.0 : Math.min(0.25, 0.04 + 0.12 * ((double)this.temperature / meltingPoint - 1.0));
    }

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
    }
}
