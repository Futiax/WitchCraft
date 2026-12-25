package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.SymbolTrace.Pixel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import org.jspecify.annotations.Nullable;

public record SealSketch(
    @Nullable String sigil,
    int size,
    int radius,
    List<SealSketch.Placed> signs,
    boolean closed,
    double shake,
    int seed,
    List<SealSketch.Nested> nested,
    boolean linked
) {
    private static final int ATTEMPTS = 40;
    private static final int MARGIN = 4;
    private static final double SIGN_DISTANCE = 0.64;
    private static final double GAP = 0.12;
    private static final int[] DU = new int[]{0, 1, 0, -1};
    private static final int[] DV = new int[]{-1, 0, 1, 0};

    public SealSketch(@Nullable String sigil, int size, int radius, List<SealSketch.Placed> signs, boolean closed, double shake, int seed) {
        this(sigil, size, radius, signs, closed, shake, seed, List.of(), false);
    }

    public static SealSketch around(int radius, boolean closed, SealSketch.Nested... nested) {
        return new SealSketch(null, 0, radius, List.of(), closed, 0.0, 0, List.of(nested), false);
    }

    public static SealSketch row(SealSketch seal, int count, boolean linked) {
        int step = 2 * seal.radius + 6;
        List<SealSketch.Nested> all = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            all.add(new SealSketch.Nested(seal, i * step - (count - 1) * step / 2, 0));
        }

        return new SealSketch(null, 0, (count - 1) * step / 2 + seal.radius, List.of(), linked, 0.0, 0, List.copyOf(all), true);
    }

    public List<Pixel> trace() {
        List<Pixel> ink = new ArrayList<>();
        Random hand = new Random(this.seed);
        if (this.sigil != null) {
            this.add(ink, SymbolTrace.of(this.sigil, this.size, 0), 0, 0, hand);
        }

        int distance = (int)(this.radius * 0.64);

        for (SealSketch.Placed sign : this.signs) {
            int direction = switch (sign.facing()) {
                case INWARDS -> sign.quarter() + 2;
                case OUTWARDS -> sign.quarter();
                case SIDEWAYS -> sign.quarter() + 1;
                case TOGETHER -> 1;
            };
            boolean pointsDown = Arrays.stream(SpellSign.values()).anyMatch(s -> s.symbolId().equals(sign.id()) && s.pointsDown());
            this.add(
                ink,
                SymbolTrace.of(sign.id(), sign.size(), direction + (pointsDown ? 2 : 0)),
                distance * DU[sign.quarter()],
                distance * DV[sign.quarter()],
                hand
            );
        }

        for (SealSketch.Nested inner : this.nested) {
            inner.sketch().trace().forEach(pixel -> ink.add(new Pixel(inner.u() + pixel.u(), inner.v() + pixel.v())));
        }

        if (!this.linked) {
            List<Pixel> ring = SymbolTrace.of("circle", this.radius, 0);
            ink.addAll(ring.subList(0, this.closed ? ring.size() : (int)(ring.size() * 0.88)));
            return ink;
        }

        for (int i = 1; i < this.nested.size() && this.closed; i++) {
            SealSketch.Nested from = this.nested.get(i - 1);

            for (int u = from.u() + from.sketch().radius() + 1; u < this.nested.get(i).u() - this.nested.get(i).sketch().radius(); u++) {
                ink.add(new Pixel(u, 0));
            }
        }

        return ink;
    }

    private void add(List<Pixel> ink, List<Pixel> symbol, int u, int v, Random hand) {
        for (Pixel pixel : symbol) {
            boolean slips = hand.nextDouble() < this.shake;
            int du = slips ? hand.nextInt(3) - 1 : 0;
            int dv = slips ? hand.nextInt(3) - 1 : 0;
            ink.add(new Pixel(u + pixel.u() + du, v + pixel.v() + dv));
        }
    }

    public SealSketch shaky(double shake) {
        for (int i = 0; i < 40; i++) {
            SealSketch sketch = new SealSketch(this.sigil, this.size, this.radius, this.signs, this.closed, shake, i, this.nested, this.linked);
            Seal seal = sketch.read();
            if (seal != null && seal.element() != null && seal.element().symbolId().equals(this.sigil) && seal.signs().size() == this.signs.size()) {
                return sketch;
            }
        }

        return this;
    }

    public @Nullable Seal read() {
        int side = 2 * (this.radius + 4) + 1;
        boolean[] ink = new boolean[side * side];

        for (Pixel pixel : this.trace()) {
            int u = pixel.u() + this.radius + 4;
            int v = pixel.v() + this.radius + 4;
            if (u >= 0 && v >= 0 && u < side && v < side) {
                ink[v * side + u] = true;
            }
        }

        List<Seal> seals = SealReader.read(ink, side, side);
        double middle = side / 2.0;
        boolean alike = seals.stream().allMatch(s -> s.element() == seals.getFirst().element() && s.reversed() == seals.getFirst().reversed());
        return !seals.isEmpty() && alike
            ? seals.stream().min(Comparator.comparingDouble(s -> Math.hypot(s.centerU() - middle, s.centerV() - middle))).orElseThrow()
            : null;
    }

    public enum Facing {
        INWARDS,
        OUTWARDS,
        SIDEWAYS,
        TOGETHER;
    }

    public record Nested(SealSketch sketch, int u, int v) {
    }

    public record Placed(String id, int size, int quarter, SealSketch.Facing facing) {
    }
}
