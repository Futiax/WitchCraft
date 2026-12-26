package com.witchatelier.core.magic.spell;

public enum SpellElement {
    FIRE("fire"),
    WATER("water"),
    WIND("wind"),
    EARTH("earth"),
    LIGHT("light"),
    ICE("freezing"),
    LIGHTNING("lightning"),
    PURIFICATION("purification"),
    AIR("aeriforms"),
    UPDRAFT("wind_underfoot"),
    WHIRLWIND("whorling_wind"),
    SAND("sand"),
    SMOKE("smoke"),
    FLICKER("flickering_light"),
    CLOUD("billow"),
    SWORD("sword"),
    WAVES("undulation"),
    GUIDANCE("guidance"),
    CALLING("calling"),
    BRIDGE("bridging"),
    DOORWAY("doorways"),
    REPETITION("repetition"),
    SELECTION("selection"),
    FLOWER("flower"),
    WATER_DRAGON_FLOWER("flower_water_dragon"),
    LIGHT_FLOWER("flower_light"),
    WATER_ROSE("flower_water_rose");

    private final String symbolId;

    SpellElement(String symbolId) {
        this.symbolId = symbolId;
    }

    public SpellElement kin() {
        return switch (this) {
            case FIRE, WATER, WIND, EARTH, LIGHT -> this;
            case ICE, WATER_DRAGON_FLOWER, WATER_ROSE -> WATER;
            case LIGHTNING, PURIFICATION, FLICKER, SWORD, GUIDANCE, CALLING, BRIDGE, DOORWAY, REPETITION, SELECTION, FLOWER, LIGHT_FLOWER -> LIGHT;
            case AIR, UPDRAFT, WHIRLWIND, SMOKE, CLOUD, WAVES -> WIND;
            case SAND -> EARTH;
        };
    }

    public boolean isFigure() {
        return this.ordinal() >= FLOWER.ordinal();
    }

    public boolean isSolid() {
        return this.kin() == EARTH || this == BRIDGE;
    }

    public boolean isGround() {
        return this.kin() == EARTH;
    }

    boolean pushes() {
        return this.kin() == WATER || this.kin() == WIND;
    }

    boolean isMatter() {
        return switch (this) {
            case FIRE, WATER, WIND, EARTH, LIGHT, ICE, LIGHTNING, AIR, UPDRAFT, WHIRLWIND, SAND, SMOKE, CLOUD -> true;
            default -> false;
        };
    }

    public String symbolId() {
        return this.symbolId;
    }
}
