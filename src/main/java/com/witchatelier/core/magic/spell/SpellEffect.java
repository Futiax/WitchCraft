package com.witchatelier.core.magic.spell;

import java.util.ArrayList;
import java.util.List;

/** What a spell does to a block, whatever its element: one of the things that a {@link DetectorCondition} can ask for. */
public enum SpellEffect {
    BURNS("burns"),
    WETS("wets"),
    FREEZES("freezes"),
    BLOWS("blows"),
    WHIRLS("whirls"),
    SHOCKS("shocks"),
    SHINES("shines"),
    CUTS("cuts"),
    HARDENS("hardens"),
    PURIFIES("purifies"),
    GROWS("grows"),
    WEIGHS("weighs"),
    BLINDS("blinds"),
    LIFTS("lifts"),
    AIRS("airs"),
    CRUSHES("crushes"),
    /** Crushing, the other way round. */
    REBUILDS("rebuilds"),
    // Where two spells meet
    STEAMS("steams"),
    /** Flames that wind brought. */
    BLAZES("blazes"),
    /** Water that frost sets. */
    SETS("sets"),
    /** Lightning in the water of another spell. */
    CONDUCTS("conducts");

    private static final double WHIRLING = 0.9;

    private final String id;

    SpellEffect(String id) {
        this.id = id;
    }

    /** Not the id of any element. */
    public String id() {
        return this.id;
    }

    /** What the matter of a spell does by itself, without crushing nor any other spell. */
    public static List<SpellEffect> of(Influence influence) {
        List<SpellEffect> effects = new ArrayList<>();
        add(effects, BURNS, influence.isHot(Influence.LIGHTS_FIRES));
        add(effects, WETS, influence.isWet());
        add(effects, FREEZES, influence.isFreezing());
        add(effects, BLOWS, influence.isGale());
        add(effects, WHIRLS, influence.swirl() >= WHIRLING);
        add(effects, SHOCKS, influence.charge() > 0.0);
        add(effects, SHINES, influence.light() > 0.0);
        add(effects, CUTS, influence.edge() > 0.0);
        add(effects, HARDENS, influence.hardness() > 0.0);
        add(effects, PURIFIES, influence.purity() > 0.0);
        add(effects, GROWS, influence.growth() > 0.0);
        add(effects, WEIGHS, influence.slows());
        add(effects, BLINDS, influence.blinds());
        add(effects, LIFTS, influence.lifts());
        add(effects, AIRS, influence.air() > 0.0);
        return effects;
    }

    private static void add(List<SpellEffect> effects, SpellEffect effect, boolean does) {
        if (does) {
            effects.add(effect);
        }
    }
}
