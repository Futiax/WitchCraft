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
    private static final int APART = 3;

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

    public List<SymbolTrace.Pixel> trace() {
        List<SymbolTrace.Pixel> ink = new ArrayList<>();
        Random hand = new Random(this.seed);
        if (this.sigil != null) {
            this.add(ink, SymbolTrace.of(this.sigil, this.size, 0), 0, 0, hand);
        }

        int distance = (int)(this.radius * 0.64);

        for (SealSketch.Placed sign : this.signs) {
            this.add(ink, placed(sign, distance), 0, 0, hand);
        }

        for (SealSketch.Nested inner : this.nested) {
            inner.sketch().trace().forEach(pixel -> ink.add(new SymbolTrace.Pixel(inner.u() + pixel.u(), inner.v() + pixel.v())));
        }

        if (!this.linked) {
            List<SymbolTrace.Pixel> ring = SymbolTrace.of("circle", this.radius, 0);
            ink.addAll(ring.subList(0, this.closed ? ring.size() : (int)(ring.size() * 0.88)));
            return ink;
        }

        for (int i = 1; i < this.nested.size() && this.closed; i++) {
            SealSketch.Nested from = this.nested.get(i - 1);

            for (int u = from.u() + from.sketch().radius() + 1; u < this.nested.get(i).u() - this.nested.get(i).sketch().radius(); u++) {
                ink.add(new SymbolTrace.Pixel(u, 0));
            }
        }

        return ink;
    }

    private static List<SymbolTrace.Pixel> placed(SealSketch.Placed sign, int distance) {
        int place = Turn.of(sign.place(), sign.of());

        int direction = switch (sign.facing()) {
            case INWARDS -> place + 55440;
            case OUTWARDS -> place;
            case SIDEWAYS -> place + 27720;
            case SLANTED -> place + 41580;
            case TOGETHER -> 27720;
            case UPWARDS -> 0;
        };
        boolean pointsDown = Arrays.stream(SpellSign.values()).anyMatch(s -> s.symbolId().equals(sign.id()) && s.pointsDown());
        int u = (int)Math.round(distance * Turn.u(place));
        int v = (int)Math.round(distance * Turn.v(place));
        return SymbolTrace.at(sign.id(), sign.size(), direction + (pointsDown ? 55440 : 0))
            .stream()
            .map(pixel -> new SymbolTrace.Pixel(u + pixel.u(), v + pixel.v()))
            .toList();
    }

    public SealSketch fitted() {
        int fitting = this.radius;

        while (fitting < 143 && !this.hasRoom(fitting)) {
            fitting++;
        }

        return new SealSketch(this.sigil, this.size, fitting, this.signs, this.closed, this.shake, this.seed, this.nested, this.linked);
    }

    private boolean hasRoom(int radius) {
        List<List<SymbolTrace.Pixel>> symbols = new ArrayList<>();
        if (this.sigil != null) {
            symbols.add(SymbolTrace.of(this.sigil, this.size, 0));
        }

        this.signs.forEach(sign -> symbols.add(placed(sign, (int)(radius * 0.64))));
        Map<SymbolTrace.Pixel, Integer> owners = new HashMap<>();

        for (int i = 0; i < symbols.size(); i++) {
            for (SymbolTrace.Pixel pixel : symbols.get(i)) {
                if (Math.hypot(pixel.u(), pixel.v()) > radius - 3) {
                    return false;
                }

                for (int du = -3; du <= 3; du++) {
                    for (int dv = -3; dv <= 3; dv++) {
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

    public List<Seal> seals() {
        int side = 2 * (this.radius + 4) + 1;
        boolean[] ink = new boolean[side * side];

        for (SymbolTrace.Pixel pixel : this.trace()) {
            int u = pixel.u() + this.radius + 4;
            int v = pixel.v() + this.radius + 4;
            if (u >= 0 && v >= 0 && u < side && v < side) {
                ink[v * side + u] = true;
            }
        }

        return SealReader.read(ink, side, side);
    }

    public @Nullable Seal read() {
        List<Seal> seals = this.seals();
        double middle = (2 * (this.radius + 4) + 1) / 2.0;
        boolean alike = seals.stream().allMatch(s -> s.element() == seals.getFirst().element() && s.reversed() == seals.getFirst().reversed());
        return !seals.isEmpty() && alike
            ? seals.stream().min(Comparator.comparingDouble(s -> Math.hypot(s.centerU() - middle, s.centerV() - middle))).orElseThrow()
            : null;
    }

    public enum Facing {
        INWARDS,
        OUTWARDS,
        SIDEWAYS,
        SLANTED,
        TOGETHER,
        UPWARDS;
    }

    public record Nested(SealSketch sketch, int u, int v) {
    }

    public record Placed(String id, int size, int place, int of, SealSketch.Facing facing) {
        public Placed(String id, int size, int quarter, SealSketch.Facing facing) {
            this(id, size, quarter, 4, facing);
        }
    }
}
