package com.witchatelier.core.magic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class SymbolCatalog {
    private static final Map<String, SymbolCatalog.Entry> BY_ID = new LinkedHashMap<>();
    private static final List<SymbolCatalog.Entry> ALL = Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    private static final List<String> ALL_IDS = Collections.unmodifiableList(new ArrayList<>(BY_ID.keySet()));
    public static final List<String> STARTER_IDS = List.of("fire", "water", "wind", "earth", "light");
    private static final List<String> DISCOVERABLE_IDS = ALL_IDS.stream().filter(id -> !STARTER_IDS.contains(id)).toList();

    private SymbolCatalog() {
    }

    private static void reg(String id, String displayName, SymbolCatalog.Category category, boolean official) {
        BY_ID.put(id, new SymbolCatalog.Entry(id, displayName, category, official));
    }

    public static List<SymbolCatalog.Entry> all() {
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

    public static Optional<SymbolCatalog.Entry> find(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(BY_ID.get(id.toLowerCase(Locale.ROOT)));
    }

    static {
        reg("fire", "Fire", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("light", "Light", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("water", "Water", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("earth", "Earth", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("wind", "Wind", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("aeriforms", "Aeriforms", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("wind_underfoot", "Wind Underfoot", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("whorling_wind", "Whorling Wind", SymbolCatalog.Category.SIGIL_PRIMARY_TETRAD, true);
        reg("repetition", "Repetition", SymbolCatalog.Category.SIGIL_TIME, true);
        reg("guidance", "Guidance", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("calling", "Calling", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("purification", "Purification", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("sword", "Sword", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("bridging", "Bridging", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("sand", "Sand", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("undulation", "Undulation", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("doorways", "Doorways", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("obliviation", "Obliviation", SymbolCatalog.Category.SIGIL_MISC, true);
        reg("bird", "Bird", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("dragon", "Dragon", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("flower", "Flower", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("flower_water_dragon", "Flower (Water Dragon)", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("flower_light", "Flower (Light)", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("flower_water_rose", "Flower (Water Rose)", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("horse", "Horse", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("owlcat", "Owlcat", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("scalewolf", "Scalewolf", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("torchstag", "Torchstag", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("liongoat", "Liongoat", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("fish", "Fish", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("valance_leech", "Valance Leech", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("frillram", "Frillram", SymbolCatalog.Category.SIGIL_DECORATIVE, true);
        reg("freezing", "Freezing", SymbolCatalog.Category.SIGIL_UNOFFICIAL, false);
        reg("smoke", "Smoke", SymbolCatalog.Category.SIGIL_UNOFFICIAL, false);
        reg("flickering_light", "Flickering Light", SymbolCatalog.Category.SIGIL_UNOFFICIAL, false);
        reg("lightning", "Lightning", SymbolCatalog.Category.SIGIL_UNOFFICIAL, false);
        reg("billow", "Billow", SymbolCatalog.Category.SIGIL_UNOFFICIAL, false);
        reg("columns", "Columns", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("levitation", "Levitation", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("pulling", "Pulling", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("regions", "Regions", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("partition", "Partition", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("refuse", "Refuse", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("sights_set", "Sights Set", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("dispersion", "Dispersion", SymbolCatalog.Category.SIGN_DIRECTIONAL, true);
        reg("crosshair", "Crosshair", SymbolCatalog.Category.SIGN_DIRECTIONAL, false);
        reg("projection", "Projection", SymbolCatalog.Category.SIGN_DIRECTIONAL, false);
        reg("launch", "Launch", SymbolCatalog.Category.SIGN_DIRECTIONAL, false);
        reg("crushing", "Crushing", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("convergence", "Convergence", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("dancing_puppets", "Dancing Puppets", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("aeriforms_defined", "Aeriforms Defined", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("entwining", "Entwining", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("immobility", "Immobility", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("glaives", "Glaives", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("cooling", "Cooling", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, true);
        reg("collection", "Collection", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, false);
        reg("expansion", "Expansion", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, false);
        reg("rain", "Rain", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, false);
        reg("link", "Link", SymbolCatalog.Category.SIGN_SEMI_DIRECTIONAL, false);
        reg("stability_level_planes", "Stability and Level Planes", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, true);
        reg("stretch", "Stretch", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, true);
        reg("coil", "Coil", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, true);
        reg("holding", "Holding", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, true);
        reg("pointing", "Pointing", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, true);
        reg("piercing", "Piercing", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, true);
        reg("selection", "Selection", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, false);
        reg("orb", "Orb", SymbolCatalog.Category.SIGN_NON_DIRECTIONAL, false);
        reg("wind_sign", "Wind (Sign)", SymbolCatalog.Category.SIGN_ASYMMETRIC, true);
        reg("purification_sign", "Purification (Sign)", SymbolCatalog.Category.SIGN_ASYMMETRIC, false);
        reg("repetition_sign", "Repetition (Sign)", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("concealment", "Concealment", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("reflection", "Reflection", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("windows", "Windows", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("gathering", "Gathering", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("strengthening", "Strengthening", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("detection", "Detection", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("solidification", "Solidification", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("binding", "Binding", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("envelopment", "Envelopment", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("mimicry", "Mimicry", SymbolCatalog.Category.SIGN_UNCLASSIFIED, true);
        reg("diamond", "Diamond", SymbolCatalog.Category.SIGN_UNCLASSIFIED, false);
        reg("stillness", "Stillness", SymbolCatalog.Category.SIGN_UNCLASSIFIED, false);
    }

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

    public record Entry(String id, String displayName, SymbolCatalog.Category category, boolean official) {
    }
}
