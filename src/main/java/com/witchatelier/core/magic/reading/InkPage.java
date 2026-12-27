package com.witchatelier.core.magic.reading;

import static com.witchatelier.core.magic.reading.SymbolStrokes.PIXELS_WIDE;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** Some ink on its own, made smaller if it is large, and how well symbols fit it. */
final class InkPage {
    /** Blank pixels around the ink. */
    private static final int ROOM = 3;
    /** How far ink may be from where it should be: a share of the symbol's size, between two limits in pixels. */
    private static final double REACH = 6.4;
    private static final double MIN_REACH = 1.2;
    private static final double MAX_REACH = 5.0;
    /** Ink this close to where it should be, on a scale from 0 to 1, is explained by the symbol. */
    private static final double EXPLAINED = 0.7;
    /** Pixels around one, closest first. */
    private static final int AROUND = 8;
    private static final int[] NEAR = IntStream.range(0, (2 * AROUND + 1) * (2 * AROUND + 1)).boxed()
            .sorted(Comparator.comparingDouble(InkPage::away)).mapToInt(Integer::intValue).toArray();
    private static final double[] AWAY = Arrays.stream(NEAR).mapToDouble(InkPage::away).toArray();

    final int width;
    final int height;
    final int factor;
    /** Where the corner of this page is on the whole drawing. */
    private final double left;
    private final double top;
    final boolean[] ink;
    /** Every inked pixel. */
    final int count;
    final double[] us;
    final double[] vs;
    /** The ink closest to each pixel, and how far it is. */
    private final float[] distances;
    private final int[] closest;

    private static double away(int near) {
        return Math.hypot(near % (2 * AROUND + 1) - AROUND, near / (2 * AROUND + 1) - AROUND);
    }

    /** @param pixels as {@code v * width + u} of the whole drawing */
    InkPage(int[] pixels, int drawingWidth, int factor) {
        int minU = Integer.MAX_VALUE;
        int minV = Integer.MAX_VALUE;
        int maxU = 0;
        int maxV = 0;
        for (int p : pixels) {
            minU = Math.min(minU, p % drawingWidth);
            maxU = Math.max(maxU, p % drawingWidth);
            minV = Math.min(minV, p / drawingWidth);
            maxV = Math.max(maxV, p / drawingWidth);
        }
        this.factor = factor;
        this.width = (maxU - minU) / factor + 2 * ROOM + 1;
        this.height = (maxV - minV) / factor + 2 * ROOM + 1;
        // From the corner of one pixel to the middle of the other: a page knows its pixels by whole numbers
        this.left = minU + factor / 2.0 - ROOM * factor;
        this.top = minV + factor / 2.0 - ROOM * factor;
        this.ink = new boolean[this.width * this.height];
        for (int p : pixels) {
            this.ink[((p / drawingWidth - minV) / factor + ROOM) * this.width + (p % drawingWidth - minU) / factor + ROOM] = true;
        }
        int[] inked = IntStream.range(0, this.ink.length).filter(i -> this.ink[i]).toArray();
        this.count = inked.length;
        this.us = Arrays.stream(inked).mapToDouble(i -> i % this.width).toArray();
        this.vs = Arrays.stream(inked).mapToDouble(i -> i / this.width).toArray();
        this.distances = new float[this.ink.length];
        this.closest = new int[this.ink.length];
        Arrays.fill(this.distances, Float.MAX_VALUE);
        for (int i = 0; i < this.count; i++) {
            for (int n = 0; n < NEAR.length; n++) {
                int u = (int) this.us[i] + NEAR[n] % (2 * AROUND + 1) - AROUND;
                int v = (int) this.vs[i] + NEAR[n] / (2 * AROUND + 1) - AROUND;
                if (u >= 0 && v >= 0 && u < this.width && v < this.height && AWAY[n] < this.distances[v * this.width + u]) {
                    this.distances[v * this.width + u] = (float) AWAY[n];
                    this.closest[v * this.width + u] = i;
                }
            }
        }
    }

    /** On the whole drawing, what is somewhere on this page. */
    Pose onDrawing(Pose pose) {
        return pose.enlarged(this.factor, this.left, this.top);
    }

    double fromDrawingU(double u) {
        return (u - this.left) / this.factor;
    }

    double fromDrawingV(double v) {
        return (v - this.top) / this.factor;
    }

    /** A hand is off by more on a larger symbol. */
    static double reach(Pose pose) {
        return Math.clamp(REACH * pose.scale(), MIN_REACH, MAX_REACH);
    }

    /** Half a pixel off is what any drawing in pixels has. */
    private static double cost(double distance, double reach) {
        double off = Math.max(0.0, distance - 0.5) / reach;
        return Math.min(1.0, off * off);
    }

    /** Index of the ink closest to a point, or -1 if there is none within reach. */
    private int closest(double u, double v, double reach) {
        int x = (int) Math.round(u);
        int y = (int) Math.round(v);
        if (x >= 0 && y >= 0 && x < this.width && y < this.height) {
            return this.distances[y * this.width + x] <= reach + 0.5 ? this.closest[y * this.width + x] : -1;
        }
        // Off the page, which has room around the ink: only for large symbols
        int nearX = Math.clamp(x, 0, this.width - 1);
        int nearY = Math.clamp(y, 0, this.height - 1);
        int i = this.distances[nearY * this.width + nearX] <= reach + 0.5 ? this.closest[nearY * this.width + nearX] : -1;
        return i >= 0 && Math.hypot(this.us[i] - x, this.vs[i] - y) <= reach + 0.5 ? i : -1;
    }

    /** How much of the ink the symbol leaves unexplained, 0 to 1. Looks at about {@code most} pixels. */
    double unexplained(SymbolStrokes symbol, Pose pose, int most) {
        int step = Math.max(1, this.count / most);
        double reach = reach(pose);
        double sum = 0.0;
        int n = 0;
        for (int i = 0; i < this.count; i += step) {
            sum += cost(symbol.distance(pose, this.us[i], this.vs[i]), reach);
            n++;
        }
        return sum / n;
    }

    /** Pixels that the symbol explains. */
    int explained(SymbolStrokes symbol, Pose pose) {
        double reach = reach(pose);
        int n = 0;
        for (int i = 0; i < this.count; i++) {
            n += cost(symbol.distance(pose, this.us[i], this.vs[i]), reach) < EXPLAINED ? 1 : 0;
        }
        return n;
    }

    /**
     * How much of the symbol has no ink where it should be, 0 to 1.
     *
     * @param enough from there on, the answer may be 1, which is faster
     */
    double missing(SymbolStrokes symbol, Pose pose, int most, double enough) {
        int step = Math.max(1, symbol.xs.length / most);
        int total = Math.ceilDiv(symbol.xs.length, step);
        double reach = reach(pose);
        double sum = 0.0;
        // Far apart first: a wrong symbol is given up after a few looks
        for (int first = 0; first < 4; first++) {
            for (int i = first * step; i < symbol.xs.length; i += 4 * step) {
                double u = pose.toU(symbol.xs[i], symbol.ys[i]);
                double v = pose.toV(symbol.xs[i], symbol.ys[i]);
                int ink = closest(u, v, reach);
                sum += ink < 0 ? 1.0 : cost(Math.hypot(this.us[ink] - u, this.vs[ink] - v), reach);
            }
            if (sum / total > enough) {
                return 1.0;
            }
        }
        return sum / total;
    }

    /**
     * The same symbol moved, turned and resized a little to lie closer to the ink; null if that makes no sense.
     *
     * @param alone whether all of the ink is the symbol's
     */
    private Pose adjusted(SymbolStrokes symbol, Pose pose, boolean alone) {
        // Its own: several symbols are settled at the same time
        Pose.Pairs pairs = new Pose.Pairs();
        double reach = reach(pose);
        for (int i = 0; i < symbol.xs.length; i += Math.max(1, symbol.xs.length / 90)) {
            int ink = closest(pose.toU(symbol.xs[i], symbol.ys[i]), pose.toV(symbol.xs[i], symbol.ys[i]), 1.5 * reach);
            if (ink >= 0) {
                pairs.add(symbol.xs[i], symbol.ys[i], this.us[ink], this.vs[ink]);
            }
        }
        double size = pose.a() * pose.a() + pose.b() * pose.b();
        for (int i = 0; alone && i < this.count; i += Math.max(1, this.count / 90)) {
            double du = this.us[i] - pose.u();
            double dv = this.vs[i] - pose.v();
            int point = symbol.nearest((du * pose.a() + dv * pose.b()) / size, (dv * pose.a() - du * pose.b()) / size);
            double x = symbol.xs[point];
            double y = symbol.ys[point];
            if (Math.hypot(pose.toU(x, y) - this.us[i], pose.toV(x, y) - this.vs[i]) < 2.0 * reach) {
                pairs.add(x, y, this.us[i], this.vs[i]);
            }
        }
        return pairs.fit();
    }

    /** @param bad what is missing, and what is left unexplained if the symbol is {@code alone} */
    record Fit(SymbolStrokes symbol, Pose pose, double bad) {
    }

    /** The best place for a symbol, close to this one. */
    Fit settle(SymbolStrokes symbol, Pose pose, boolean alone) {
        Fit best = null;
        for (int i = 0; i < 5 && pose != null; i++) {
            double bad = missing(symbol, pose, 400, 1.0) + (alone ? unexplained(symbol, pose, 400) : 0.0);
            if (best == null || bad < best.bad()) {
                best = new Fit(symbol, pose, bad);
            }
            pose = adjusted(symbol, pose, alone);
        }
        return best;
    }

    // ------------------------------------------------------------------ all of the ink as one symbol

    /** Symbols compared once the others are ruled out by their fingerprint. */
    private static final int LIKELY = 24;
    /** Angles tried. */
    private static final int TURNS = 36;
    /** Places of each symbol that are looked at closely, then kept, and places of all symbols that are settled. */
    private static final int CLOSER = 30;
    private static final int KEPT = 2;
    /** Cosine of the angle from which a place points elsewhere than the best one. */
    private static final double ELSEWHERE = 0.7;
    private static final int SETTLED = 20;
    /** Smaller than this, in pixels, a symbol would fit on any stroke. */
    private static final double SMALLEST = 5.0;
    /** How much larger or smaller than itself a drawing in pixels may be copied. */
    private static final double MIN_COPY = 0.88;
    private static final double MAX_COPY = 1.14;
    /** Ink allowed for each pixel that a clean trace of the symbol has. */
    private static final double ALLOWANCE = 1.6;

    /** What this ink may be, best first. */
    List<Fit> read() {
        double[] spread = SymbolStrokes.spread(this.us, this.vs, this.count);
        double[] print = SymbolStrokes.print(this.us, this.vs, this.count, spread);
        List<SymbolStrokes> all = SymbolStrokes.ALL.stream()
                .filter(s -> s.pixel == 0.0 || spread[2] / s.spread * s.pixel >= MIN_COPY && spread[2] / s.spread * s.pixel < MAX_COPY)
                .sorted(Comparator.comparingDouble(s -> difference(s.print, print))).toList();
        // As many of each: small drawings all look alike, and would take the room of the others
        return read(Stream.concat(all.stream().filter(s -> s.pixel == 0.0).limit(LIKELY), all.stream().filter(s -> s.pixel > 0.0).limit(LIKELY))
                .sorted(Comparator.comparingInt(all::indexOf)).toList(), spread, Math.PI);
    }

    /**
     * How well this ink fits one symbol, at best; null if it does not at all.
     *
     * @param askew how far from upright it may be turned, in radians
     */
    @Nullable Fit read(String symbolId, double askew) {
        double[] spread = SymbolStrokes.spread(this.us, this.vs, this.count);
        return read(SymbolStrokes.ALL.stream().filter(s -> s.id.equals(symbolId))
                .filter(s -> s.pixel == 0.0 || spread[2] / s.spread * s.pixel >= MIN_COPY && spread[2] / s.spread * s.pixel < MAX_COPY).toList(), spread, askew)
                .stream().findFirst().orElse(null);
    }

    private static double difference(double[] a, double[] b) {
        double sum = 0.0;
        for (int i = 0; i < a.length; i++) {
            sum += (a[i] - b[i]) * (a[i] - b[i]);
        }
        return sum;
    }

    private record Try(double bad, SymbolStrokes symbol, Pose pose) {
    }

    /** Gives each symbol the center and the spread of the ink, tries it at every angle, and settles the best ones. */
    private List<Fit> read(List<SymbolStrokes> symbols, double[] spread, double askew) {
        // Shared between processors, so that a drawing does not hold the game up
        return symbols.parallelStream().flatMap(symbol -> places(symbol, spread, askew).stream()).sorted(Comparator.comparingDouble(Try::bad)).limit(SETTLED).toList()
                .parallelStream().map(t -> {
                    Fit fit = settle(t.symbol(), t.pose(), true);
                    return new Fit(fit.symbol(), fit.pose(), fit.bad() + excess(fit.symbol(), fit.pose()));
                }).sorted(Comparator.comparingDouble(Fit::bad)).toList();
    }

    /** The likeliest places of a symbol. */
    private List<Try> places(SymbolStrokes symbol, double[] spread, double askew) {
        double scale = spread[2] / symbol.spread;
        if (scale * PIXELS_WIDE < SMALLEST || scale * PIXELS_WIDE >= 1.3 * Math.max(this.width, this.height)) {
            return List.of();
        }
        List<Try> own = new ArrayList<>();
        for (int i = 0; i < TURNS; i++) {
            double angle = 2.0 * Math.PI * i / TURNS;
            if (Math.abs(Math.IEEEremainder(angle, 2.0 * Math.PI)) > askew + 1.0E-6) {
                continue;
            }
            Pose pose = Pose.taking(symbol.centerX, symbol.centerY, spread[0], spread[1], Math.cos(angle) * scale, Math.sin(angle) * scale);
            double bad = unexplained(symbol, pose, 40);
            if (bad < 0.8) {
                own.add(new Try(bad, symbol, pose));
            }
        }
        List<Try> closer = own.stream().sorted(Comparator.comparingDouble(Try::bad)).limit(CLOSER)
                .map(t -> new Try(t.bad() + missing(symbol, t.pose(), 40, 0.85), symbol, t.pose()))
                .sorted(Comparator.comparingDouble(Try::bad)).toList();
        if (closer.isEmpty()) {
            return closer;
        }
        // The best ones, and the best of those that point elsewhere: some symbols nearly look the same once turned
        Pose first = closer.getFirst().pose();
        return Stream.concat(closer.stream().limit(KEPT), closer.stream().skip(KEPT)
                .filter(t -> first.a() * t.pose().a() + first.b() * t.pose().b() < ELSEWHERE * first.scale() * t.pose().scale()).limit(1)).toList();
    }

    /** How much more ink there is than the symbol takes, 0 to 1: filling an area covers any symbol. */
    private double excess(SymbolStrokes symbol, Pose pose) {
        BitSet taken = new BitSet();
        int wide = 4 * (this.width + this.height);
        for (int i = 0; i < symbol.xs.length; i++) {
            int u = (int) Math.round(pose.toU(symbol.xs[i], symbol.ys[i])) + wide / 2;
            int v = (int) Math.round(pose.toV(symbol.xs[i], symbol.ys[i])) + wide / 2;
            taken.set(Math.clamp(v, 0, wide - 1) * wide + Math.clamp(u, 0, wide - 1));
        }
        return Math.max(0.0, 1.0 - ALLOWANCE * taken.cardinality() / this.count);
    }
}
