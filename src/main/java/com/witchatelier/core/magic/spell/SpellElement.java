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
    CLOUD("billow");

    private final String symbolId;

    SpellElement(String symbolId) {
        this.symbolId = symbolId;
    }

    public SpellElement kin() {
        return switch (this) {
            case FIRE, WATER, WIND, EARTH, LIGHT -> this;
            case ICE -> WATER;
            case LIGHTNING, PURIFICATION, FLICKER -> LIGHT;
            case AIR, UPDRAFT, WHIRLWIND, SMOKE, CLOUD -> WIND;
            case SAND -> EARTH;
        };
    }

    public String symbolId() {
        return this.symbolId;
    }
}
