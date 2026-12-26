package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolShapes;

/** Element given by the sigil drawn at the center of a seal. */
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
    /** Blades of light. */
    SWORD("sword"),
    /** Swell that lifts and drops what it meets. */
    WAVES("undulation"),
    /** Shows the way. */
    GUIDANCE("guidance"),
    /** Creatures come to it. */
    CALLING("calling"),
    BRIDGE("bridging"),
    /** Whoever steps on it comes out of the next one. */
    DOORWAY("doorways"),
    /** Everything around goes back to what it was. Drawn like its sign. */
    REPETITION("repetition"),
    /** Whoever stands in it is singled out. Drawn like its sign. */
    SELECTION("selection"),
    /** No rain gets in. Drawn like the sign of Rain, the other way round. */
    SHELTER(SymbolShapes.FLIPPED_RAIN),
    // Decorative sigils: their drawing comes alive, harmless, and lends something of what it stands for
    FLOWER("flower"),
    WATER_DRAGON_FLOWER("flower_water_dragon"),
    LIGHT_FLOWER("flower_light"),
    WATER_ROSE("flower_water_rose");

    private final String symbolId;

    SpellElement(String symbolId) {
        this.symbolId = symbolId;
    }

    /** Which of the five basic elements it moves and looks like. */
    public SpellElement kin() {
        return switch (this) {
            case FIRE, WATER, WIND, EARTH, LIGHT -> this;
            case ICE, WATER_DRAGON_FLOWER, WATER_ROSE -> WATER;
            case AIR, UPDRAFT, WHIRLWIND, SMOKE, CLOUD, WAVES -> WIND;
            case SAND -> EARTH;
            case LIGHTNING, PURIFICATION, FLICKER, SWORD, GUIDANCE, CALLING, BRIDGE, DOORWAY, REPETITION, SELECTION, SHELTER, FLOWER, LIGHT_FLOWER -> LIGHT;
        };
    }

    /** Whether it is one of the decorative sigils. */
    public boolean isFigure() {
        return ordinal() >= FLOWER.ordinal();
    }

    /** Whether its platforms and pillars can be walked on. */
    public boolean isSolid() {
        return kin() == EARTH || this == BRIDGE;
    }

    /** Solid ground: a spell does not create any, it takes hold of what is there. */
    public boolean isGround() {
        return kin() == EARTH;
    }

    /** Whether it pushes what it meets, rather than only shining or burning. */
    boolean pushes() {
        return kin() == WATER || kin() == WIND;
    }

    /** Whether it has a physical form, that signs can make supple. */
    boolean hasBody() {
        return isSolid() || this == ICE;
    }

    /** Whether it can be drawn out into a ribbon: what has a physical form, and light, of which threads are made. */
    boolean stretches() {
        return isGround() || this == ICE || this == LIGHT;
    }

    /** Id of the sigil in {@link com.witchatelier.core.magic.SymbolCatalog}. */
    public String symbolId() {
        return this.symbolId;
    }
}
