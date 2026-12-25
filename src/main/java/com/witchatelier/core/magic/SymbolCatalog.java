package com.witchatelier.core.magic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pure-Java catalog of the Witch Hat Atelier symbols of the mod, catalogued in {@code reference/symboles/INDEX.md}.
 */
public final class SymbolCatalog {
    public enum Category {
        SIGIL_PRIMARY_TETRAD("Primary Tetrad"),
        SIGIL_TIME("Time"),
        SIGIL_MISC("Miscellaneous Sigils"),
        SIGIL_DECORATIVE("Decorative Sigils"),
        SIGIL_UNOFFICIAL("Unofficial Sigils"),
        SIGN_DIRECTIONAL("Directional Signs"),
        SIGN_SEMI_DIRECTIONAL("Semi-Directional Signs"),
        SIGN_NON_DIRECTIONAL("Non-Directional Signs"),
        SIGN_ASYMMETRIC("Asymmetric Signs"),
        SIGN_UNCLASSIFIED("Functional / Unclassified Signs");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String label() {
            return this.label;
        }
    }

    public record Entry(String id, String displayName, Category category, boolean official) {
    }

    private static final Map<String, Entry> BY_ID = new LinkedHashMap<>();
    private static final List<Entry> ALL;
    private static final List<String> ALL_IDS;

    /** Symbols every player knows from the start; the others are discovered in tomes. */
    public static final List<String> STARTER_IDS = List.of("fire", "water", "wind", "earth", "light");
    private static final List<String> DISCOVERABLE_IDS;

    static {
        // Sigils — Primary Tetrad (8)
        reg("fire", "Fire", Category.SIGIL_PRIMARY_TETRAD, true);
        reg("light", "Light", Category.SIGIL_PRIMARY_TETRAD, true);
        reg("water", "Water", Category.SIGIL_PRIMARY_TETRAD, true);
        reg("earth", "Earth", Category.SIGIL_PRIMARY_TETRAD, true);
        reg("wind", "Wind", Category.SIGIL_PRIMARY_TETRAD, true);
        reg("aeriforms", "Aeriforms", Category.SIGIL_PRIMARY_TETRAD, true);
        reg("wind_underfoot", "Wind Underfoot", Category.SIGIL_PRIMARY_TETRAD, true);
        reg("whorling_wind", "Whorling Wind", Category.SIGIL_PRIMARY_TETRAD, true);

        // Sigils — Time (1)
        reg("repetition", "Repetition", Category.SIGIL_TIME, true);

        // Sigils — Miscellaneous (9)
        reg("guidance", "Guidance", Category.SIGIL_MISC, true);
        reg("calling", "Calling", Category.SIGIL_MISC, true);
        reg("purification", "Purification", Category.SIGIL_MISC, true);
        reg("sword", "Sword", Category.SIGIL_MISC, true);
        reg("bridging", "Bridging", Category.SIGIL_MISC, true);
        reg("sand", "Sand", Category.SIGIL_MISC, true);
        reg("undulation", "Undulation", Category.SIGIL_MISC, true);
        reg("doorways", "Doorways", Category.SIGIL_MISC, true);
        reg("obliviation", "Obliviation", Category.SIGIL_MISC, true);

        // Sigils — Decorative (4). The animals of the wiki are left out: they serve no purpose there
        reg("flower", "Flower", Category.SIGIL_DECORATIVE, true);
        reg("flower_water_dragon", "Flower (Water Dragon)", Category.SIGIL_DECORATIVE, true);
        reg("flower_light", "Flower (Light)", Category.SIGIL_DECORATIVE, true);
        reg("flower_water_rose", "Flower (Water Rose)", Category.SIGIL_DECORATIVE, true);

        // Sigils — Unofficial (5)
        reg("freezing", "Freezing", Category.SIGIL_UNOFFICIAL, false);
        reg("smoke", "Smoke", Category.SIGIL_UNOFFICIAL, false);
        reg("flickering_light", "Flickering Light", Category.SIGIL_UNOFFICIAL, false);
        reg("lightning", "Lightning", Category.SIGIL_UNOFFICIAL, false);
        reg("billow", "Billow", Category.SIGIL_UNOFFICIAL, false);

        // Signs — Directional (11)
        reg("columns", "Columns", Category.SIGN_DIRECTIONAL, true);
        reg("levitation", "Levitation", Category.SIGN_DIRECTIONAL, true);
        reg("pulling", "Pulling", Category.SIGN_DIRECTIONAL, true);
        reg("regions", "Regions", Category.SIGN_DIRECTIONAL, true);
        reg("partition", "Partition", Category.SIGN_DIRECTIONAL, true);
        reg("refuse", "Refuse", Category.SIGN_DIRECTIONAL, true);
        reg("sights_set", "Sights Set", Category.SIGN_DIRECTIONAL, true);
        reg("dispersion", "Dispersion", Category.SIGN_DIRECTIONAL, true);
        reg("crosshair", "Crosshair", Category.SIGN_DIRECTIONAL, false);
        reg("projection", "Projection", Category.SIGN_DIRECTIONAL, false);
        reg("launch", "Launch", Category.SIGN_DIRECTIONAL, false);

        // Signs — Semi-Directional (12)
        reg("crushing", "Crushing", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("convergence", "Convergence", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("dancing_puppets", "Dancing Puppets", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("aeriforms_defined", "Aeriforms Defined", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("entwining", "Entwining", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("immobility", "Immobility", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("glaives", "Glaives", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("cooling", "Cooling", Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("collection", "Collection", Category.SIGN_SEMI_DIRECTIONAL, false);
        reg("expansion", "Expansion", Category.SIGN_SEMI_DIRECTIONAL, false);
        reg("rain", "Rain", Category.SIGN_SEMI_DIRECTIONAL, false);
        reg("link", "Link", Category.SIGN_SEMI_DIRECTIONAL, false);

        // Signs — Non-Directional (8)
        reg("stability_level_planes", "Stability and Level Planes", Category.SIGN_NON_DIRECTIONAL, true);
        reg("stretch", "Stretch", Category.SIGN_NON_DIRECTIONAL, true);
        reg("coil", "Coil", Category.SIGN_NON_DIRECTIONAL, true);
        reg("holding", "Holding", Category.SIGN_NON_DIRECTIONAL, true);
        reg("pointing", "Pointing", Category.SIGN_NON_DIRECTIONAL, true);
        reg("piercing", "Piercing", Category.SIGN_NON_DIRECTIONAL, true);
        reg("selection", "Selection", Category.SIGN_NON_DIRECTIONAL, false);
        reg("orb", "Orb", Category.SIGN_NON_DIRECTIONAL, false);

        // Signs — Asymmetric (2)
        reg("wind_sign", "Wind (Sign)", Category.SIGN_ASYMMETRIC, true);
        reg("purification_sign", "Purification (Sign)", Category.SIGN_ASYMMETRIC, false);

        // Signs — Functional / Unclassified (13)
        reg("repetition_sign", "Repetition (Sign)", Category.SIGN_UNCLASSIFIED, true);
        reg("concealment", "Concealment", Category.SIGN_UNCLASSIFIED, true);
        reg("reflection", "Reflection", Category.SIGN_UNCLASSIFIED, true);
        reg("windows", "Windows", Category.SIGN_UNCLASSIFIED, true);
        reg("gathering", "Gathering", Category.SIGN_UNCLASSIFIED, true);
        reg("strengthening", "Strengthening", Category.SIGN_UNCLASSIFIED, true);
        reg("detection", "Detection", Category.SIGN_UNCLASSIFIED, true);
        reg("solidification", "Solidification", Category.SIGN_UNCLASSIFIED, true);
        reg("binding", "Binding", Category.SIGN_UNCLASSIFIED, true);
        reg("envelopment", "Envelopment", Category.SIGN_UNCLASSIFIED, true);
        reg("mimicry", "Mimicry", Category.SIGN_UNCLASSIFIED, true);
        reg("diamond", "Diamond", Category.SIGN_UNCLASSIFIED, false);
        reg("stillness", "Stillness", Category.SIGN_UNCLASSIFIED, false);

        ALL = Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
        ALL_IDS = Collections.unmodifiableList(new ArrayList<>(BY_ID.keySet()));
        DISCOVERABLE_IDS = ALL_IDS.stream().filter(id -> !STARTER_IDS.contains(id)).toList();
    }

    private SymbolCatalog() {
    }

    private static void reg(String id, String displayName, Category category, boolean official) {
        BY_ID.put(id, new Entry(id, displayName, category, official));
    }

    public static List<Entry> all() {
        return ALL;
    }

    public static List<String> allIds() {
        return ALL_IDS;
    }

    public static List<String> discoverableIds() {
        return DISCOVERABLE_IDS;
    }

    public static int size() {
        return ALL.size();
    }

    public static boolean contains(String id) {
        return id != null && BY_ID.containsKey(id.toLowerCase(Locale.ROOT));
    }

    public static Optional<Entry> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_ID.get(id.toLowerCase(Locale.ROOT)));
    }
}
