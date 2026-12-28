package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.jspecify.annotations.Nullable;

/**
 * A seal to draw as an example: it goes through the same {@link SealReader} as the ink in the world, so what is shown
 * about it is what it really does.
 *
 * @param sigil   id of the symbol in the middle, or null for an empty ring
 * @param size    version of the sigil, see {@link com.witchatelier.core.magic.SymbolShapes#SCALES}
 * @param radius  of the ring, in ink pixels
 * @param closed  whether the ring is finished
 * @param shake   share of the symbols' pixels that miss their place, 0 for a perfect drawing
 * @param seed    which pixels do
 * @param nested  other seals inside the ring
 * @param linked  whether there is no ring at all, only a stroke from each of the others to the next
 * @param strokes other strokes, from one seal or ring to another
 */
public record SealSketch(@Nullable String sigil, int size, int radius, List<Placed> signs, boolean closed, double shake, int seed, List<Nested> nested, boolean linked, List<Stroke> strokes) {
    /** A straight one between two places, in ink pixels from the center. */
    public record Stroke(int fromU, int fromV, int toU, int toV) {
        private void draw(List<SymbolTrace.Pixel> ink) {
            int steps = Math.max(Math.abs(this.toU - this.fromU), Math.abs(this.toV - this.fromV));
            for (int i = 0; i <= steps; i++) {
                ink.add(new SymbolTrace.Pixel(this.fromU + Math.round((float) i * (this.toU - this.fromU) / steps), this.fromV + Math.round((float) i * (this.toV - this.fromV) / steps)));
            }
        }
    }

    /** Another seal inside this one, {@code u} and {@code v} ink pixels away from its center. */
    public record Nested(SealSketch sketch, int u, int v) {
    }

    public SealSketch(@Nullable String sigil, int size, int radius, List<Placed> signs, boolean closed, double shake, int seed) {
        this(sigil, size, radius, signs, closed, shake, seed, List.of(), false);
    }

    public SealSketch(@Nullable String sigil, int size, int radius, List<Placed> signs, boolean closed, double shake, int seed, List<Nested> nested, boolean linked) {
        this(sigil, size, radius, signs, closed, shake, seed, nested, linked, List.of());
    }

    /** A ring with nothing of its own but other seals. */
    public static SealSketch around(int radius, boolean closed, Nested... nested) {
        return new SealSketch(null, 0, radius, List.of(), closed, 0.0, 0, List.of(nested), false);
    }

    /** The same seal several times, side by side. */
    public static SealSketch row(SealSketch seal, int count, boolean linked) {
        int step = 2 * seal.radius + 6;
        List<Nested> all = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            all.add(new Nested(seal, i * step - (count - 1) * step / 2, 0));
        }
        return new SealSketch(null, 0, (count - 1) * step / 2 + seal.radius, List.of(), linked, 0.0, 0, List.copyOf(all), true);
    }

    /** How a sign is turned. */
    public enum Facing {
        INWARDS, OUTWARDS,
        /** Along the ring. */
        SIDEWAYS,
        /** Between inwards and sideways. */
        SLANTED,
        /** To the right of the drawing, wherever the sign stands. */
        TOGETHER,
        /** To the top of the drawing. */
        UPWARDS, DOWNWARDS
    }

    /**
     * @param place where it stands around the sigil: 0 at the top, then clockwise
     * @param of    how many places there are
     * @param far   how far from the middle, as a share of the ring; 0 for what is drawn around the sigil itself
     */
    public record Placed(String id, int size, int place, int of, Facing facing, double far) {
        public Placed(String id, int size, int place, int of, Facing facing) {
            this(id, size, place, of, facing, SIGN_DISTANCE);
        }

        public Placed(String id, int size, int quarter, Facing facing) {
            this(id, size, quarter, 4, facing);
        }
    }

    /** Shaky drawings tried before giving up. */
    private static final int ATTEMPTS = 40;
    private static final int MARGIN = 4;
    /** Where the signs stand between the center and the ring. */
    private static final double SIGN_DISTANCE = 0.64;
    private static final double GAP = 0.12;
    /** Pixels between two symbols, or between one and the ring. */
    private static final int APART = 3;

    /** Ink pixels from the center of the ring, in the order they are drawn: sigil, signs, and the ring at last. */
    public List<SymbolTrace.Pixel> trace() {
        List<SymbolTrace.Pixel> ink = new ArrayList<>();
        Random hand = new Random(this.seed);
        if (this.sigil != null) {
            add(ink, SymbolTrace.of(this.sigil, this.size, 0), 0, 0, hand);
        }
        for (Placed sign : this.signs) {
            add(ink, placed(sign, this.radius), 0, 0, hand);
        }
        for (Nested inner : this.nested) {
            inner.sketch().trace().forEach(pixel -> ink.add(new SymbolTrace.Pixel(inner.u() + pixel.u(), inner.v() + pixel.v())));
        }
        this.strokes.forEach(stroke -> stroke.draw(ink));
        if (this.linked) {
            for (int i = 1; i < this.nested.size() && this.closed; i++) {
                Nested from = this.nested.get(i - 1);
                for (int u = from.u() + from.sketch().radius() + 1; u < this.nested.get(i).u() - this.nested.get(i).sketch().radius(); u++) {
                    ink.add(new SymbolTrace.Pixel(u, 0));
                }
            }
            return ink;
        }
        List<SymbolTrace.Pixel> ring = SymbolTrace.of(SymbolTrace.CIRCLE, this.radius, 0);
        ink.addAll(ring.subList(0, this.closed ? ring.size() : (int) (ring.size() * (1.0 - GAP))));
        return ink;
    }

    private static List<SymbolTrace.Pixel> placed(Placed sign, int radius) {
        int distance = (int) (radius * sign.far());
        int place = Turn.of(sign.place(), sign.of());
        int direction = switch (sign.facing()) {
            case INWARDS -> place + 2 * Turn.QUARTER;
            case OUTWARDS -> place;
            case SIDEWAYS -> place + Turn.QUARTER;
            case SLANTED -> place + 3 * Turn.QUARTER / 2;
            case TOGETHER -> Turn.QUARTER;
            case UPWARDS -> 0;
            case DOWNWARDS -> 2 * Turn.QUARTER;
        };
        boolean pointsDown = Arrays.stream(SpellSign.values()).anyMatch(s -> s.symbolId().equals(sign.id()) && s.pointsDown());
        int u = (int) Math.round(distance * Turn.u(place));
        int v = (int) Math.round(distance * Turn.v(place));
        return SymbolTrace.at(sign.id(), sign.size(), direction + (pointsDown ? 2 * Turn.QUARTER : 0)).stream()
                .map(pixel -> new SymbolTrace.Pixel(u + pixel.u(), v + pixel.v())).toList();
    }

    /** The same seal in a ring just large enough for its symbols to stay apart, no smaller than this one. */
    public SealSketch fitted() {
        int fitting = this.radius;
        while (fitting < SymbolTrace.MAX_RADIUS && !hasRoom(fitting)) {
            fitting++;
        }
        return new SealSketch(this.sigil, this.size, fitting, this.signs, this.closed, this.shake, this.seed, this.nested, this.linked, this.strokes);
    }

    private boolean hasRoom(int radius) {
        List<List<SymbolTrace.Pixel>> symbols = new ArrayList<>();
        if (this.sigil != null) {
            symbols.add(SymbolTrace.of(this.sigil, this.size, 0));
        }
        this.signs.forEach(sign -> symbols.add(placed(sign, radius)));
        int first = symbols.size() - this.signs.size();
        Map<SymbolTrace.Pixel, Integer> owners = new HashMap<>();
        for (int i = 0; i < symbols.size(); i++) {
            // A sign drawn around the sigil stays as close to it in any ring
            boolean surrounds = i >= first && this.signs.get(i - first).far() == 0.0;
            for (SymbolTrace.Pixel pixel : symbols.get(i)) {
                if (Math.hypot(pixel.u(), pixel.v()) > radius - APART) {
                    return false;
                }
                for (int du = -APART; du <= APART && !surrounds; du++) {
                    for (int dv = -APART; dv <= APART; dv++) {
                        if (owners.getOrDefault(new SymbolTrace.Pixel(pixel.u() + du, pixel.v() + dv), i) != i) {
                            return false;
                        }
                    }
                }
                owners.put(pixel, i);
            }
        }
        return true;
    }

    private void add(List<SymbolTrace.Pixel> ink, List<SymbolTrace.Pixel> symbol, int u, int v, Random hand) {
        for (SymbolTrace.Pixel pixel : symbol) {
            boolean slips = hand.nextDouble() < this.shake;
            int du = slips ? hand.nextInt(3) - 1 : 0;
            int dv = slips ? hand.nextInt(3) - 1 : 0;
            ink.add(new SymbolTrace.Pixel(u + pixel.u() + du, v + pixel.v() + dv));
        }
    }

    /** The same seal by a shaking hand, but still legible: the symbols must be recognized. */
    public SealSketch shaky(double shake) {
        for (int i = 0; i < ATTEMPTS; i++) {
            SealSketch sketch = new SealSketch(this.sigil, this.size, this.radius, this.signs, this.closed, shake, i, this.nested, this.linked, this.strokes);
            Seal seal = sketch.read();
            if (seal != null && seal.element() != null && (this.sigil == null ? !seal.hasSigil() : seal.element().symbolId().equals(this.sigil)) && seal.signs().size() == this.signs.size()) {
                return sketch;
            }
        }
        return this;
    }

    /** The seals that work in it. */
    public List<Seal> seals() {
        int side = 2 * (this.radius + MARGIN) + 1;
        boolean[] ink = new boolean[side * side];
        for (SymbolTrace.Pixel pixel : trace()) {
            int u = pixel.u() + this.radius + MARGIN;
            int v = pixel.v() + this.radius + MARGIN;
            if (u >= 0 && v >= 0 && u < side && v < side) {
                ink[v * side + u] = true;
            }
        }
        return SealReader.read(ink, side, side);
    }

    /** @return the only seal that works in it, or the middle one of several alike; null if there is none or they differ */
    public @Nullable Seal read() {
        List<Seal> seals = seals();
        double middle = (2 * (this.radius + MARGIN) + 1) / 2.0;
        boolean alike = seals.stream().allMatch(s -> s.element() == seals.getFirst().element() && s.reversed() == seals.getFirst().reversed());
        return seals.isEmpty() || !alike ? null
                : seals.stream().min(Comparator.comparingDouble(s -> Math.hypot(s.centerU() - middle, s.centerV() - middle))).orElseThrow();
    }
}
