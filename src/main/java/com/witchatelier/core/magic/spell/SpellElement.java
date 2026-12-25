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
    BIRD("bird"),
    DRAGON("dragon"),
    FLOWER("flower"),
    WATER_DRAGON_FLOWER("flower_water_dragon"),
    LIGHT_FLOWER("flower_light"),
    WATER_ROSE("flower_water_rose"),
    HORSE("horse"),
    OWLCAT("owlcat"),
    SCALEWOLF("scalewolf"),
    TORCHSTAG("torchstag"),
    LIONGOAT("liongoat"),
    FISH("fish"),
    VALANCE_LEECH("valance_leech"),
    FRILLRAM("frillram");

    private final String symbolId;

    SpellElement(String symbolId) {
        this.symbolId = symbolId;
    }

    public SpellElement kin() {
        return switch (this) {
            case FIRE, WATER, WIND, EARTH, LIGHT -> this;
            case ICE, WATER_DRAGON_FLOWER, WATER_ROSE, FISH -> WATER;
            case LIGHTNING, PURIFICATION, FLICKER, SWORD, GUIDANCE, CALLING, BRIDGE, DOORWAY, DRAGON, FLOWER, LIGHT_FLOWER, HORSE, OWLCAT, SCALEWOLF, TORCHSTAG, LIONGOAT, FRILLRAM -> LIGHT;
            case AIR, UPDRAFT, WHIRLWIND, SMOKE, CLOUD, WAVES, BIRD, VALANCE_LEECH -> WIND;
            case SAND -> EARTH;
        };
    }

    public boolean isFigure() {
        return this.ordinal() >= BIRD.ordinal();
    }

    public boolean isSolid() {
        return this.kin() == EARTH || this == BRIDGE;
    }

    public String symbolId() {
        return this.symbolId;
    }
}
