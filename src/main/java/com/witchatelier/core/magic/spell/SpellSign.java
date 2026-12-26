package com.witchatelier.core.magic.spell;

import org.jspecify.annotations.Nullable;

/**
 * Signs drawn around the sigil that the engine understands so far. Some say how the element manifests, the others
 * change the spell without giving it a form. The first ones point somewhere; drawn the usual way, at the sigil.
 */
public enum SpellSign {
    /** Beam or jet out of the seal. */
    COLUMN("columns", Role.DIRECTED_FORM, false, true),
    /** The element pours out on all sides. */
    DISPERSION("dispersion", Role.DIRECTED_FORM, false, true),
    /** The element, or whatever stands over the seal, floats. */
    LEVITATION("levitation", Role.DIRECTED_FORM, false, true),
    /** Draws matter in; pushes it away when reversed. */
    PULL("pulling", Role.DIRECTED_FORM, true, false),
    /** Gathers the spell into a point; strengthens other signs. */
    CONVERGENCE("convergence", Role.DIRECTED_FORM, true, false),
    /** Grinds what the seal is drawn on; puts it back together when reversed. */
    CRUSH("crushing", Role.DIRECTED_FORM, true, false),
    /** Throws whoever steps on the seal. */
    LAUNCH("launch", Role.DIRECTED_FORM, false, false),
    /** The element appears far from the seal, with nothing in between. */
    PROJECTION("projection", Role.DIRECTED_FORM, false, false),
    /** The element falls from above. */
    RAIN("rain", Role.FORM),
    /** The element fills a sphere standing on the seal. */
    ORB("orb", Role.FORM),
    /** The element stands as a wall: around the seal, or on the side the signs point to. */
    PARTITION("partition", Role.DIRECTED_FORM, false, false),
    /** The element leaves in bolts, as many as there are of these signs. */
    PIERCING("piercing", Role.FORM),
    /** What is broken around the spell comes back, see {@link Seal#renews()}. Leaves the rest of the spell alone. */
    REPETITION("repetition_sign", Role.MODIFIER),
    /** More power. */
    STRENGTHENING("strengthening", Role.MODIFIER),
    /** The spell covers more ground, or less when its corners are turned to the middle. See {@link Seal#resizing()}. */
    EXPANSION("expansion", Role.MODIFIER),
    /** Halves the heat of fire; water freezes. */
    COOLING("cooling", Role.MODIFIER),
    /** A sigil among the signs lends some of its nature: warmth, or drops. */
    FIRE("fire", Role.MODIFIER),
    WATER("water", Role.MODIFIER),
    /** Holds still whoever the spell touches. */
    IMMOBILITY("immobility", Role.MODIFIER),
    /** Brings the items around to the spell. */
    GATHERING("gathering", Role.MODIFIER),
    /** Same from farther away, experience included, and stores the items in the container the seal is drawn on. */
    COLLECTION("collection", Role.MODIFIER),
    /** The spell cuts. */
    GLAIVES("glaives", Role.MODIFIER),
    /** Collects what is spoiled or useless, and takes it where it points. */
    REFUSE("refuse", Role.MODIFIER),
    /** The spell moves nothing; things without a life of their own hang in it. */
    STILLNESS("stillness", Role.MODIFIER),
    /** What enters the spell does not leave it. */
    HOLDING("holding", Role.MODIFIER),
    /** Loose or liquid matter hardens. */
    SOLIDIFICATION("solidification", Role.MODIFIER),
    /** Adds a gust to any element. */
    WIND("wind_sign", Role.MODIFIER),
    /** Adds a purification to any element. */
    PURIFICATION("purification_sign", Role.MODIFIER),
    /** Narrower and farther, aimed the way it points. */
    SIGHTS("sights_set", Role.MODIFIER, false, false),
    /** Hard matter turns supple: nobody is hurt by falling on it. Does nothing to what has no physical form. */
    COIL("coil", Role.MODIFIER),
    /** The spell only acts over the ring, outside of it when turned around, on the ring itself when they face each other, or on the side they point to. */
    REGIONS("regions", Role.MODIFIER),
    /** Jets, bolts, shots and throws follow the nearest creature, or else the nearest thing. */
    CROSSHAIR("crosshair", Role.MODIFIER),
    /** What leaves the seal narrows down to a point. */
    POINTING("pointing", Role.MODIFIER),
    /** The spell only acts on what bears the seal: the blocks it is drawn on and whoever stands on it. */
    SELECTION("selection", Role.MODIFIER),
    /** The spell only acts on what is in the container the seal is drawn on. */
    DIAMOND("diamond", Role.MODIFIER),
    /** Things fly up and dance around the seal. */
    PUPPETS("dancing_puppets", Role.MODIFIER),
    /** The spell holds a volume of air, even under water. */
    AIR("aeriforms_defined", Role.MODIFIER),
    /** Whoever the spell touches gets tangled up with the others. */
    ENTWINING("entwining", Role.MODIFIER),
    /** What the spell does to a creature jumps to those around. */
    LINK("link", Role.MODIFIER),
    /** Level and steady: nothing falls in the spell. */
    STABILITY("stability_level_planes", Role.MODIFIER),
    /** Draws what is solid, or light, out into a ribbon; other forms go farther, but thinner. Does nothing to liquids, gases and flames. */
    STRETCH("stretch", Role.MODIFIER),
    /** Whoever the spell touches cannot be seen. */
    CONCEALMENT("concealment", Role.MODIFIER),
    /** Sends arrows and other projectiles back. */
    REFLECTION("reflection", Role.MODIFIER),
    /** Things, but not creatures, go through to the next seal that has one. */
    WINDOWS("windows", Role.MODIFIER),
    /** The spell sleeps until someone comes near. */
    DETECTION("detection", Role.MODIFIER),
    /** Packs items into blocks. */
    BINDING("binding", Role.MODIFIER),
    /** Those who stand in the ring are wrapped up: the spell spares and protects them. */
    ENVELOPMENT("envelopment", Role.MODIFIER),
    /** Creatures in the spell move as the caster does. */
    MIMICRY("mimicry", Role.MODIFIER),
    // Decorative sigils drawn with another one, mostly around it: its matter takes their shape
    FLOWER("flower", Role.MODIFIER),
    WATER_DRAGON_FLOWER("flower_water_dragon", Role.MODIFIER),
    LIGHT_FLOWER("flower_light", Role.MODIFIER),
    WATER_ROSE("flower_water_rose", Role.MODIFIER);

    private enum Role {
        /** Gives the spell its form; it matters where the sign points, and that the signs balance each other. */
        DIRECTED_FORM,
        FORM,
        /** Changes the spell some other way. */
        MODIFIER
    }

    private final String symbolId;
    private final Role role;
    private final boolean pointsDown;
    private final boolean stretches;

    SpellSign(String symbolId, Role role) {
        this(symbolId, role, false, false);
    }

    SpellSign(String symbolId, Role role, boolean pointsDown, boolean stretches) {
        this.symbolId = symbolId;
        this.role = role;
        this.pointsDown = pointsDown;
        this.stretches = stretches;
    }

    /** Whether it says how the element manifests, rather than changing the spell some other way. */
    boolean manifests() {
        return this.role != Role.MODIFIER;
    }

    /** Whether it matters where the sign points, and that the signs balance each other. */
    boolean isDirected() {
        return this.role == Role.DIRECTED_FORM;
    }

    /** Id of the sign in {@link com.witchatelier.core.magic.SymbolCatalog}. */
    public String symbolId() {
        return this.symbolId;
    }

    /** Whether the sign points down, rather than up, in its reference drawing. */
    boolean pointsDown() {
        return this.pointsDown;
    }

    /** Whether it is a sigil that found itself among the signs. */
    boolean isSigil() {
        return this == FIRE || this == WATER || figure() != null;
    }

    /** What it gives the shape of, or null. */
    @Nullable SpellElement figure() {
        return switch (this) {
            case FLOWER -> SpellElement.FLOWER;
            case WATER_DRAGON_FLOWER -> SpellElement.WATER_DRAGON_FLOWER;
            case LIGHT_FLOWER -> SpellElement.LIGHT_FLOWER;
            case WATER_ROSE -> SpellElement.WATER_ROSE;
            default -> null;
        };
    }

    /** Whether it may be drawn around the sigil itself. */
    boolean surrounds() {
        return this == STRETCH || this == EXPANSION || this == RAIN || this == HOLDING || this == PUPPETS || figure() != null;
    }

    /** Whether its stem may be drawn longer than the reference: the longer, the farther the spell reaches. */
    boolean stretches() {
        return this.stretches;
    }
}
