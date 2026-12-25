package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolCatalog.Entry;
import com.witchatelier.core.magic.SymbolShapes.Pixels;
import com.witchatelier.core.magic.SymbolTrace.Pixel;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SealSketch.Facing;
import com.witchatelier.core.magic.spell.SealSketch.Placed;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;

public record Recipe(String id, String sigil, List<String> signs, SealSketch sketch, Pixels drawing) {
    public static final List<Recipe> ALL = List.of(
        of("lift", "wind", "levitation", "levitation", "levitation", "levitation"),
        of("oven", "fire", "diamond", "strengthening", "strengthening", "strengthening"),
        of("night_light", "light", "detection", "repetition_sign", "detection", "repetition_sign"),
        of("garden", "flower", "expansion", "repetition_sign", "expansion", "repetition_sign"),
        of("harvester", "sword", "collection", "expansion", "collection", "expansion"),
        of("packer", "light", "binding", "gathering", "binding", "gathering"),
        of("infirmary", "flower", "purification_sign", "repetition_sign", "purification_sign", "repetition_sign"),
        of("doors", "doorways", "repetition_sign", null, "repetition_sign", null),
        of("bubble", "light", "aeriforms_defined", "expansion", "aeriforms_defined", "expansion"),
        of("trap", "lightning", "detection", "selection", "detection", "selection"),
        of("shelter", "light", "reflection", "envelopment", "reflection", "envelopment"),
        of("cannon", "fire", "projection", "pointing", "projection", "pointing")
    );

    private static Recipe of(String id, String sigil, String... around) {
        List<Placed> placed = new ArrayList<>();
        List<String> signs = new ArrayList<>();

        for (int quarter = 0; quarter < around.length; quarter++) {
            if (around[quarter] != null) {
                placed.add(new Placed(around[quarter], 0, quarter, Facing.INWARDS));
                signs.add(around[quarter]);
            }
        }

        int radius = signs.stream().mapToInt(sign -> Demonstrations.radius(sigil, sign)).max().orElseThrow();
        SealSketch sketch = new SealSketch(sigil, 0, radius, List.copyOf(placed), true, 0.0, 0);
        return new Recipe(id, sigil, List.copyOf(signs), sketch, drawn(sketch));
    }

    private static Pixels drawn(SealSketch sketch) {
        int half = sketch.radius() + 1;
        int side = 2 * half + 1;
        BitSet ink = new BitSet(side * side);

        for (Pixel pixel : sketch.trace()) {
            ink.set((pixel.v() + half) * side + pixel.u() + half);
        }

        return new Pixels(side, side, ink);
    }

    SealSketch doubled() {
        return new SealSketch(
            this.sigil,
            1,
            2 * this.sketch.radius(),
            this.sketch.signs().stream().map(sign -> new Placed(sign.id(), 1, sign.quarter(), sign.facing())).toList(),
            true,
            0.0,
            0
        );
    }

    Map<Entry, Integer> symbols() {
        Map<Entry, Integer> symbols = new LinkedHashMap<>();
        SymbolCatalog.find(this.sigil).ifPresent(entry -> symbols.put(entry, 1));
        this.signs.stream().map(SymbolCatalog::find).flatMap(Optional::stream).forEach(entry -> symbols.merge(entry, 1, Integer::sum));
        return symbols;
    }

    int missing(List<Entry> known) {
        return (int)this.symbols().keySet().stream().filter(entry -> !known.contains(entry)).count();
    }

    String key() {
        return "recipes." + this.id;
    }

    Component title() {
        return Component.translatable("codex.witch_atelier." + this.key() + ".title");
    }

    Component text() {
        return Component.translatable("codex.witch_atelier." + this.key());
    }

    Component scene() {
        return Component.translatable("codex.witch_atelier." + this.key() + ".scene");
    }
}
