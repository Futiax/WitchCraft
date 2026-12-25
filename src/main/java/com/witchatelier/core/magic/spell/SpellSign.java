package com.witchatelier.core.magic.spell;

public enum SpellSign {
    COLUMN("columns", SpellSign.Role.DIRECTED_FORM, false, true),
    DISPERSION("dispersion", SpellSign.Role.DIRECTED_FORM, false, true),
    LEVITATION("levitation", SpellSign.Role.DIRECTED_FORM, false, true),
    PULL("pulling", SpellSign.Role.DIRECTED_FORM, true, false),
    CONVERGENCE("convergence", SpellSign.Role.DIRECTED_FORM, true, false),
    CRUSH("crushing", SpellSign.Role.DIRECTED_FORM, true, false),
    REFUSE("refuse", SpellSign.Role.DIRECTED_FORM, false, false),
    LAUNCH("launch", SpellSign.Role.DIRECTED_FORM, false, false),
    PROJECTION("projection", SpellSign.Role.DIRECTED_FORM, false, false),
    RAIN("rain", SpellSign.Role.FORM),
    ORB("orb", SpellSign.Role.FORM),
    PARTITION("partition", SpellSign.Role.DIRECTED_FORM, false, false),
    REPETITION("repetition_sign", SpellSign.Role.MODIFIER),
    STRENGTHENING("strengthening", SpellSign.Role.MODIFIER),
    EXPANSION("expansion", SpellSign.Role.MODIFIER),
    COOLING("cooling", SpellSign.Role.MODIFIER),
    IMMOBILITY("immobility", SpellSign.Role.MODIFIER),
    GATHERING("gathering", SpellSign.Role.MODIFIER),
    COLLECTION("collection", SpellSign.Role.MODIFIER),
    GLAIVES("glaives", SpellSign.Role.MODIFIER),
    PIERCING("piercing", SpellSign.Role.MODIFIER),
    STILLNESS("stillness", SpellSign.Role.MODIFIER),
    HOLDING("holding", SpellSign.Role.MODIFIER),
    SOLIDIFICATION("solidification", SpellSign.Role.MODIFIER),
    WIND("wind_sign", SpellSign.Role.MODIFIER),
    PURIFICATION("purification_sign", SpellSign.Role.MODIFIER),
    SIGHTS("sights_set", SpellSign.Role.MODIFIER, false, false),
    COIL("coil", SpellSign.Role.MODIFIER),
    REGIONS("regions", SpellSign.Role.MODIFIER),
    CROSSHAIR("crosshair", SpellSign.Role.MODIFIER),
    POINTING("pointing", SpellSign.Role.MODIFIER),
    SELECTION("selection", SpellSign.Role.MODIFIER),
    DIAMOND("diamond", SpellSign.Role.MODIFIER),
    PUPPETS("dancing_puppets", SpellSign.Role.MODIFIER),
    AIR("aeriforms_defined", SpellSign.Role.MODIFIER),
    ENTWINING("entwining", SpellSign.Role.MODIFIER),
    LINK("link", SpellSign.Role.MODIFIER),
    STABILITY("stability_level_planes", SpellSign.Role.MODIFIER),
    STRETCH("stretch", SpellSign.Role.MODIFIER),
    CONCEALMENT("concealment", SpellSign.Role.MODIFIER),
    REFLECTION("reflection", SpellSign.Role.MODIFIER),
    WINDOWS("windows", SpellSign.Role.MODIFIER),
    DETECTION("detection", SpellSign.Role.MODIFIER),
    BINDING("binding", SpellSign.Role.MODIFIER),
    ENVELOPMENT("envelopment", SpellSign.Role.MODIFIER),
    MIMICRY("mimicry", SpellSign.Role.MODIFIER);

    private final String symbolId;
    private final SpellSign.Role role;
    private final boolean pointsDown;
    private final boolean stretches;

    SpellSign(String symbolId, SpellSign.Role role) {
        this(symbolId, role, false, false);
    }

    SpellSign(String symbolId, SpellSign.Role role, boolean pointsDown, boolean stretches) {
        this.symbolId = symbolId;
        this.role = role;
        this.pointsDown = pointsDown;
        this.stretches = stretches;
    }

    boolean manifests() {
        return this.role != SpellSign.Role.MODIFIER;
    }

    boolean isDirected() {
        return this.role == SpellSign.Role.DIRECTED_FORM;
    }

    public String symbolId() {
        return this.symbolId;
    }

    boolean pointsDown() {
        return this.pointsDown;
    }

    boolean stretches() {
        return this.stretches;
    }

    private enum Role {
        DIRECTED_FORM,
        FORM,
        MODIFIER;
    }
}
