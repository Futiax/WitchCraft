package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SealSketch.Facing;
import com.witchatelier.core.magic.spell.SealSketch.Placed;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A seal worth copying, for something useful.
 *
 * @param signs   ids of the symbols around the sigil, from the top, clockwise
 * @param drawing the whole seal
 */
public record Recipe(String id, String sigil, List<String> signs, SealSketch sketch, SymbolShapes.Pixels drawing) {
    public static final List<Recipe> ALL = List.of(
            of("lift", "wind", "levitation", "levitation", "levitation", "levitation"),
            of("oven", "fire", "diamond", "strengthening", "strengthening", "strengthening"),
            of("night_light", "light", "detection", null, "detection", null),
            of("garden", "flower", "expansion", null, "expansion", null),
            of("harvester", "sword", "collection", "expansion", "collection", "expansion"),
            of("packer", "light", "binding", "gathering", "binding", "gathering"),
            of("doors", "doorways"),
            of("bubble", "light", "aeriforms_defined", "expansion", "aeriforms_defined", "expansion"),
            of("trap", "lightning", "detection", "selection", "detection", "selection"),
            of("shelter", "light", "reflection", "envelopment", "reflection", "envelopment"),
            of("cannon", "fire", "projection", "crosshair", "projection", "crosshair"));

    private static Recipe of(String id, String sigil, String... around) {
        List<Placed> placed = new ArrayList<>();
        List<String> signs = new ArrayList<>();
        for (int quarter = 0; quarter < around.length; quarter++) {
            if (around[quarter] != null) {
                placed.add(new Placed(around[quarter], 0, quarter, Facing.INWARDS));
                signs.add(around[quarter]);
            }
        }
        int radius = signs.stream().mapToInt(sign -> Demonstrations.radius(sigil, sign)).max().orElseGet(() -> Demonstrations.radius(sigil, sigil));
        SealSketch sketch = new SealSketch(sigil, 0, radius, List.copyOf(placed), true, 0.0, 0);
        return new Recipe(id, sigil, List.copyOf(signs), sketch, drawn(sketch));
    }

    private static SymbolShapes.Pixels drawn(SealSketch sketch) {
        int half = sketch.radius() + 1;
        int side = 2 * half + 1;
        BitSet ink = new BitSet(side * side);
        for (SymbolTrace.Pixel pixel : sketch.trace()) {
            ink.set((pixel.v() + half) * side + pixel.u() + half);
        }
        return new SymbolShapes.Pixels(side, side, ink);
    }

    /** The same seal, twice as large. */
    SealSketch doubled() {
        return new SealSketch(this.sigil, 1, 2 * this.sketch.radius(),
                this.sketch.signs().stream().map(sign -> new Placed(sign.id(), 1, sign.place(), sign.of(), sign.facing())).toList(), true, 0.0, 0);
    }

    /** What has to be drawn, and how many times: the sigil first. */
    Map<SymbolCatalog.Entry, Integer> symbols() {
        Map<SymbolCatalog.Entry, Integer> symbols = new LinkedHashMap<>();
        SymbolCatalog.find(this.sigil).ifPresent(entry -> symbols.put(entry, 1));
        this.signs.stream().map(SymbolCatalog::find).flatMap(Optional::stream).forEach(entry -> symbols.merge(entry, 1, Integer::sum));
        return symbols;
    }

    /** How many of its symbols the reader has yet to find. */
    int missing(List<SymbolCatalog.Entry> known) {
        return (int) symbols().keySet().stream().filter(entry -> !known.contains(entry)).count();
    }

    String key() {
        return "recipes." + this.id;
    }

    Component title() {
        return Component.translatable("codex.witch_atelier." + key() + ".title");
    }

    Component text() {
        return Component.translatable("codex.witch_atelier." + key());
    }

    Component scene() {
        return Component.translatable("codex.witch_atelier." + key() + ".scene");
    }
}
