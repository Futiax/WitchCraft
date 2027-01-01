package com.witchatelier.core.magic.reading;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * What a symbol looks like, on a page 100 units wide: its exact strokes, or one of its drawings in pixels. The latter
 * leave out details when they are small, so they are looked for as well, but only at their own size. The resource is generated from
 * {@code reference/symboles/strokes.json} by the {@code strokes} job of {@code tools}.
 */
final class SymbolStrokes {
    private static final String RESOURCE = "/data/witch_atelier/symbols/strokes.txt";
    /** Drawn exactly like the sigil: where it stands tells which one it is. */
    private static final String SAME_AS_SIGIL = "repetition_sign";
    /** Side of {@link #nearest}, and what it leaves around the page. */
    private static final int SIDE = 144;
    private static final double MARGIN = 22.0;
    /** Distances told apart by {@link #print}, and turns looked for. */
    private static final int FAR = 10;
    private static final int TURNS = 6;
    /** Side of a symbol on its page, about: some room is left around it. */
    static final double PIXELS_WIDE = 80.0;

    static final List<SymbolStrokes> ALL = load();

    enum Kind { LINE, ARC, CIRCLE }

    /** @param xs its points from one end to the other */
    record Stroke(Kind kind, double[] xs, double[] ys) {
    }

    final String id;
    /** For a drawing in pixels, the side of one; 0 for strokes, which may have any size. */
    final double pixel;
    /** Those that can be recognized on their own; none for what only exists as pixels. */
    final List<Stroke> strokes;
    /** All of the ink, as points about one unit apart. */
    final double[] xs;
    final double[] ys;
    final double centerX;
    final double centerY;
    final double spread;
    /** Middle of the box around it. */
    final double middleX;
    final double middleY;
    final double[] print;
    /** For each cell of the page, the point of the symbol closest to it. */
    private final short[] nearest = new short[SIDE * SIDE];

    private SymbolStrokes(String id, double pixel, List<Stroke> strokes, List<double[]> points) {
        this.id = known(id);
        this.pixel = pixel;
        this.strokes = strokes;
        this.xs = points.stream().mapToDouble(p -> p[0]).toArray();
        this.ys = points.stream().mapToDouble(p -> p[1]).toArray();
        double[] spread = spread(this.xs, this.ys, this.xs.length);
        this.centerX = spread[0];
        this.centerY = spread[1];
        this.spread = spread[2];
        this.print = print(this.xs, this.ys, this.xs.length, spread);
        double[] box = box(this.xs, this.ys);
        this.middleX = (box[0] + box[2]) / 2.0;
        this.middleY = (box[1] + box[3]) / 2.0;
        for (int cell = 0; cell < this.nearest.length; cell++) {
            double x = cell % SIDE + 0.5 - MARGIN;
            double y = cell / SIDE + 0.5 - MARGIN;
            double closest = Double.MAX_VALUE;
            for (int i = 0; i < this.xs.length; i++) {
                double away = (this.xs[i] - x) * (this.xs[i] - x) + (this.ys[i] - y) * (this.ys[i] - y);
                if (away < closest) {
                    closest = away;
                    this.nearest[cell] = (short) i;
                }
            }
        }
    }

    /** The name under which a symbol is recognized. */
    static String known(String id) {
        return SAME_AS_SIGIL.equals(id) ? "repetition" : id;
    }

    /** Index of the point of the symbol closest to a point of its page. */
    int nearest(double x, double y) {
        int column = (int) Math.clamp(x + MARGIN, 0.0, SIDE - 1.0);
        int row = (int) Math.clamp(y + MARGIN, 0.0, SIDE - 1.0);
        return this.nearest[row * SIDE + column];
    }

    /** How far a pixel of the drawing is from the ink of the symbol. */
    double distance(Pose pose, double u, double v) {
        double size = pose.a() * pose.a() + pose.b() * pose.b();
        double du = u - pose.u();
        double dv = v - pose.v();
        int i = nearest((du * pose.a() + dv * pose.b()) / size, (dv * pose.a() - du * pose.b()) / size);
        return Math.hypot(pose.toU(this.xs[i], this.ys[i]) - u, pose.toV(this.xs[i], this.ys[i]) - v);
    }

    /** Middle of the box around the symbol once it is on the drawing. */
    double[] middle(Pose pose) {
        double minU = Double.MAX_VALUE;
        double minV = Double.MAX_VALUE;
        double maxU = -Double.MAX_VALUE;
        double maxV = -Double.MAX_VALUE;
        for (int i = 0; i < this.xs.length; i++) {
            double u = pose.toU(this.xs[i], this.ys[i]);
            double v = pose.toV(this.xs[i], this.ys[i]);
            minU = Math.min(minU, u);
            minV = Math.min(minV, v);
            maxU = Math.max(maxU, u);
            maxV = Math.max(maxV, v);
        }
        return new double[]{(minU + maxU) / 2.0, (minV + maxV) / 2.0};
    }

    /** Center of the first {@code n} points, and how far from it they are on average. */
    static double[] spread(double[] xs, double[] ys, int n) {
        double x = 0.0;
        double y = 0.0;
        for (int i = 0; i < n; i++) {
            x += xs[i];
            y += ys[i];
        }
        x /= n;
        y /= n;
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            sum += (xs[i] - x) * (xs[i] - x) + (ys[i] - y) * (ys[i] - y);
        }
        return new double[]{x, y, Math.sqrt(sum / n)};
    }

    /**
     * The fingerprint of some ink: how much of it is at each distance from the center, and how strongly it repeats 1 to
     * 6 times around it. Neither depends on where it is, its size or its angle.
     */
    static double[] print(double[] xs, double[] ys, int n, double[] spread) {
        double[] print = new double[FAR + TURNS];
        double[] cos = new double[TURNS];
        double[] sin = new double[TURNS];
        double unit = Math.max(spread[2], 1.0E-6);
        for (int i = 0; i < n; i++) {
            double x = (xs[i] - spread[0]) / unit;
            double y = (ys[i] - spread[1]) / unit;
            double far = Math.hypot(x, y);
            double at = Math.min(far * 4.5, FAR - 1.001);
            print[(int) at] += (1.0 - at % 1.0) / n;
            print[(int) at + 1] += at % 1.0 / n;
            if (far > 1.0E-6) {
                double c = x / far;
                double s = y / far;
                double turnC = c;
                double turnS = s;
                for (int t = 0; t < TURNS; t++) {
                    cos[t] += turnC * far / n;
                    sin[t] += turnS * far / n;
                    double next = turnC * c - turnS * s;
                    turnS = turnC * s + turnS * c;
                    turnC = next;
                }
            }
        }
        for (int t = 0; t < TURNS; t++) {
            print[FAR + t] = 0.5 * Math.hypot(cos[t], sin[t]);
        }
        return print;
    }

    private static double[] box(double[] xs, double[] ys) {
        double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i < xs.length; i++) {
            box[0] = Math.min(box[0], xs[i]);
            box[1] = Math.min(box[1], ys[i]);
            box[2] = Math.max(box[2], xs[i]);
            box[3] = Math.max(box[3], ys[i]);
        }
        return box;
    }

    // ------------------------------------------------------------------ reading the resource

    private static List<SymbolStrokes> load() {
        try (InputStream in = SymbolStrokes.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + RESOURCE);
            }
            List<String> lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList();
            List<SymbolStrokes> all = new ArrayList<>(lines.stream().filter(line -> !line.startsWith(SAME_AS_SIGIL + " ")).map(SymbolStrokes::parse).toList());
            // Drawn by the mod itself, pixel by pixel
            List<String> own = List.of(SymbolShapes.MIRRORED_EXPANSION, SymbolShapes.FLIPPED_RAIN);
            own.forEach(id -> all.add(ofPixels(id, SymbolShapes.SIZE, SymbolShapes.SIZE, (x, y) -> SymbolShapes.isSet(id, x, y), false)));
            Stream.concat(SymbolCatalog.allIds().stream(), own.stream()).forEach(id -> SymbolShapes.versions(id)
                    .forEach(art -> all.add(ofPixels(id, art.width(), art.height(), art::isSet, true))));
            return List.copyOf(all);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private interface Pixels {
        boolean isSet(int x, int y);
    }

    private static SymbolStrokes ofPixels(String id, int width, int height, Pixels pixels, boolean sized) {
        List<double[]> points = new ArrayList<>();
        double unit = PIXELS_WIDE / Math.max(width, height);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (pixels.isSet(x, y)) {
                    points.add(new double[]{50.0 + (x + 0.5 - width / 2.0) * unit, 50.0 + (y + 0.5 - height / 2.0) * unit});
                }
            }
        }
        return new SymbolStrokes(id, sized ? unit : 0.0, List.of(), points);
    }

    private static SymbolStrokes parse(String line) {
        String[] words = line.split(" ");
        List<Stroke> strokes = new ArrayList<>();
        List<double[]> points = new ArrayList<>();
        int at = 1;
        while (at < words.length) {
            String kind = words[at++];
            int size = switch (kind) {
                case "line" -> 4;
                case "arc" -> 5;
                case "circle", "disc" -> 3;
                case "path" -> 1 + 2 * Integer.parseInt(words[at]);
                default -> 2;
            };
            double[] n = new double[size];
            for (int i = 0; i < size; i++) {
                n[i] = Double.parseDouble(words[at++]);
            }
            switch (kind) {
                case "line" -> add(strokes, points, new Stroke(Kind.LINE, new double[]{n[0], n[2]}, new double[]{n[1], n[3]}));
                case "arc" -> add(strokes, points, around(Kind.ARC, n[0], n[1], n[2], Math.toRadians(n[3]), Math.toRadians(n[4]), 48));
                case "circle" -> add(strokes, points, around(Kind.CIRCLE, n[0], n[1], n[2], 0.0, 2.0 * Math.PI, 72));
                case "disc" -> {
                    strokes.add(around(Kind.CIRCLE, n[0], n[1], n[2], 0.0, 2.0 * Math.PI, 72));
                    double step = 1.5;
                    int reach = (int) Math.ceil(n[2] / step);
                    for (int y = -reach; y <= reach; y++) {
                        for (int x = -reach; x <= reach; x++) {
                            if (Math.hypot(x, y) * step <= n[2]) {
                                points.add(new double[]{n[0] + x * step, n[1] + y * step});
                            }
                        }
                    }
                }
                case "path" -> {
                    double[] xs = new double[(int) n[0]];
                    double[] ys = new double[xs.length];
                    for (int i = 0; i < xs.length; i++) {
                        xs[i] = n[1 + 2 * i];
                        ys[i] = n[2 + 2 * i];
                    }
                    points.addAll(resampled(xs, ys));
                }
                default -> points.add(new double[]{n[0], n[1]});
            }
        }
        return new SymbolStrokes(words[0], 0.0, List.copyOf(strokes), points);
    }

    private static void add(List<Stroke> strokes, List<double[]> points, Stroke stroke) {
        strokes.add(stroke);
        points.addAll(resampled(stroke.xs(), stroke.ys()));
    }

    private static Stroke around(Kind kind, double x, double y, double radius, double from, double sweep, int parts) {
        double[] xs = new double[parts + 1];
        double[] ys = new double[parts + 1];
        for (int i = 0; i <= parts; i++) {
            xs[i] = x + radius * Math.cos(from + sweep * i / parts);
            ys[i] = y + radius * Math.sin(from + sweep * i / parts);
        }
        return new Stroke(kind, xs, ys);
    }

    /** Points one unit apart along a line. */
    private static List<double[]> resampled(double[] xs, double[] ys) {
        double total = 0.0;
        for (int i = 1; i < xs.length; i++) {
            total += Math.hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]);
        }
        int n = (int) Math.max(1, Math.round(total));
        List<double[]> points = new ArrayList<>();
        double before = 0.0;
        int from = 0;
        for (int i = 0; i <= n; i++) {
            double wanted = total * i / n;
            double length = Math.hypot(xs[from + 1] - xs[from], ys[from + 1] - ys[from]);
            while (from + 2 < xs.length && before + length < wanted) {
                before += length;
                from++;
                length = Math.hypot(xs[from + 1] - xs[from], ys[from + 1] - ys[from]);
            }
            double t = length > 0.0 ? Math.clamp((wanted - before) / length, 0.0, 1.0) : 0.0;
            points.add(new double[]{xs[from] + t * (xs[from + 1] - xs[from]), ys[from] + t * (ys[from + 1] - ys[from])});
        }
        return points;
    }
}
