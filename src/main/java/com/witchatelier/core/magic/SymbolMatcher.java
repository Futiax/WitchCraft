package com.witchatelier.core.magic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Scores how closely a drawing reproduces a symbol (0..100). Position and size do not matter: the symbol is
 * laid over the drawing's bounding box, then every inked pixel must be near a stroke of the symbol running in
 * the same direction, and every part of the symbol near such ink. Scribbling over the whole area is penalized.
 * A pixel by pixel copy of the symbol's pixel art, in any of its sizes and at any whole scale, is accepted as well; the best result counts.
 */
public final class SymbolMatcher {
    /** Smaller drawings, or ones smaller than the symbol's pixel art, cannot show its strokes. */
    private static final int MIN_SIDE = 8;
    /** Pixels by which a copy of the pixel art may be too wide or too tall (strays) or too small (gaps). */
    private static final int SIZE_TOLERANCE = 4;
    /** Larger drawings are halved before comparing strokes. */
    private static final int MAX_EXTENT = 80;
    /** Distances are relative to the drawing's size: full credit up to the first one, none from the second one. */
    private static final double FULL_CREDIT = 0.02;
    private static final double NO_CREDIT = 0.09;
    /** Same for the angle between the two strokes, in radians. */
    private static final double FULL_ANGLE = Math.toRadians(20.0);
    private static final double NO_ANGLE = Math.toRadians(60.0);
    /** Credit when only one of the two strokes has a direction: scribbles have none, clean lines do. */
    private static final double ONE_UNDIRECTED = 0.6;
    /** Neighborhood used to measure a stroke's direction, relative to the drawing's size. */
    private static final double DIRECTION_RADIUS = 0.07;
    /** Ink allowed relative to a clean 1px trace before the drawing counts as a scribble. */
    private static final double INK_ALLOWANCE = 1.5;

    private static final int MAX_REFERENCES = 4096;
    /** Share of a turned copy that may be missing or too much, and by how many pixels it may be too wide or too narrow. */
    private static final double MAX_MISSED = 0.35;
    private static final int TURNED_TOLERANCE = 2;
    /** Points that the likely angle is worth at most. */
    private static final double MAX_DOUBT = 4.0;

    /** @param angle direction of the stroke in [0, PI), or NaN where it has none (dot, crossing, tight corner) */
    private record Point(int x, int y, double angle) {
    }

    private SymbolMatcher() {
    }

    /** A drawing, with what is needed to compare it to any symbol. Faster than starting over for each one. */
    public static final class Drawing {
        private final boolean[] ink;
        private final int side;
        private final List<int[]> drawn = new ArrayList<>();
        private int minX;
        private int minY;
        private int maxX = -1;
        private int maxY = -1;
        private List<Point> strokes;
        private double solidShare;
        private Drawing half;

        /** @param ink row-major {@code side * side} mask, u to the right and v down; not to be changed afterwards */
        public Drawing(boolean[] ink, int side) {
            this.ink = ink;
            this.side = side;
            this.minX = side;
            this.minY = side;
            for (int y = 0; y < side; y++) {
                for (int x = 0; x < side; x++) {
                    if (ink[y * side + x]) {
                        this.drawn.add(new int[]{x, y});
                        this.minX = Math.min(this.minX, x);
                        this.maxX = Math.max(this.maxX, x);
                        this.minY = Math.min(this.minY, y);
                        this.maxY = Math.max(this.maxY, y);
                    }
                }
            }
        }

        private int extent() {
            return Math.max(this.maxX - this.minX, this.maxY - this.minY) + 1;
        }

        /** Corner of the square around the drawing: a whole number of pixels, or half a pixel off. */
        private double originX() {
            return (this.minX + this.maxX + 1 - extent()) / 2.0;
        }

        private double originY() {
            return (this.minY + this.maxY + 1 - extent()) / 2.0;
        }

        /** Relative to the corner, rounded down, so that symbols are compared the same way wherever the drawing is. */
        private List<Point> strokes() {
            if (this.strokes == null) {
                int left = (int) Math.floor(originX());
                int top = (int) Math.floor(originY());
                this.strokes = withDirections(this.drawn.stream().map(p -> new int[]{p[0] - left, p[1] - top}).toList(), extent());
                this.solidShare = solidShare(this.ink, this.side, this.drawn);
            }
            return this.strokes;
        }

        private Drawing half() {
            if (this.half == null) {
                int size = (this.side + 1) / 2;
                boolean[] smaller = new boolean[size * size];
                for (int[] p : this.drawn) {
                    smaller[p[1] / 2 * size + p[0] / 2] = true;
                }
                this.half = new Drawing(smaller, size);
            }
            return this.half;
        }

        /** Works out what is shared by all comparisons, after which they can be made by several threads. */
        public void prepare() {
            if (extent() > MAX_EXTENT) {
                half().prepare();
            } else {
                strokes();
            }
        }

        /** Same as {@link #scoreTurned}, but only for copies of the pixel art, which is much faster. */
        public double copyScore(String symbolId, int turns) {
            return SymbolShapes.has(symbolId) && !this.drawn.isEmpty() ? SymbolMatcher.copyScore(this, symbolId, turns, turns + 1) : 0.0;
        }

        /** Score for the symbol turned clockwise by exactly {@code turns} quarter turns. */
        public double scoreTurned(String symbolId, int turns) {
            return SymbolMatcher.score(this, symbolId, turns, turns + 1);
        }

        /**
         * Best of all copies of the pixel art turned by anything but a quarter turn, or null if there is none.
         *
         * @param symbolIds the symbols it may be
         * @param likely    small copies look the same at several angles: then the closest to this one, give or take quarter turns
         */
        public @Nullable Copy turnedCopy(Collection<String> symbolIds, int likely) {
            if (this.drawn.isEmpty()) {
                return null;
            }
            int width = this.maxX - this.minX + 1;
            int height = this.maxY - this.minY + 1;
            Copy best = null;
            double bestWorth = 0.0;
            for (String id : symbolIds) {
                for (Turned box : TurnedCopies.ALL.getOrDefault(id, List.of())) {
                    int wider = width - box.width();
                    int taller = height - box.height();
                    if (Math.abs(wider) > TURNED_TOLERANCE || Math.abs(taller) > TURNED_TOLERANCE
                            || Math.abs(box.ink() - this.drawn.size()) > MAX_MISSED * box.ink()) {
                        continue;
                    }
                    int hits = 0;
                    for (int du = Math.min(0, wider); du <= Math.max(0, wider); du++) {
                        for (int dv = Math.min(0, taller); dv <= Math.max(0, taller); dv++) {
                            hits = Math.max(hits, hits(box, this.minX + du, this.minY + dv));
                        }
                    }
                    double score = 100.0 * hits / box.ink() * hits / this.drawn.size();
                    int askew = Turn.wrap(box.angle() - likely) % Turn.QUARTER;
                    double worth = score - MAX_DOUBT * Math.min(askew, Turn.QUARTER - askew) / Turn.QUARTER;
                    if (best == null || worth > bestWorth) {
                        bestWorth = worth;
                        best = new Copy(id, box.angle(), score);
                    }
                }
            }
            return best;
        }

        private int hits(Turned box, int left, int top) {
            int hits = 0;
            int misses = 0;
            for (int i = 0; i < box.ink() && misses <= MAX_MISSED * box.ink(); i++) {
                int x = left + box.us()[i];
                int y = top + box.vs()[i];
                hits += x >= 0 && y >= 0 && x < this.side && y < this.side && this.ink[y * this.side + x] ? 1 : 0;
                misses = i + 1 - hits;
            }
            return hits;
        }

        /**
         * Score for the symbol turned by any {@link Turn}, comparing strokes.
         *
         * @param enough lower scores may be given as 0, which is faster
         */
        public double scoreAt(String symbolId, int angle, double enough) {
            return Turn.isQuarter(angle) ? scoreTurned(symbolId, Turn.wrap(angle) / Turn.QUARTER) : SymbolMatcher.strokeScore(this, symbolId, Turn.wrap(angle), enough);
        }

        /** Best score among all quarter turns. */
        public double score(String symbolId) {
            return SymbolMatcher.score(this, symbolId, 0, 4);
        }
    }

    /** Does ahead of time what the first drawing that stands askew would have to wait for. */
    public static void prepare() {
        TurnedCopies.ALL.size();
    }

    /** What a drawing is a copy of. */
    public record Copy(String symbolId, int angle, double score) {
    }

    /** A symbol at some angle: {@code us} are the columns of its pixels and {@code vs} their rows, from its corner. */
    private record Turned(int angle, int width, int height, short[] us, short[] vs) {
        private int ink() {
            return this.us.length;
        }
    }

    /**
     * Every symbol at every angle but the quarter turns, ready to be compared. Measured by several threads, which
     * must not need this very class: they would wait for it forever.
     */
    private static final class TurnedCopies {
        private static final Map<String, List<Turned>> ALL = SymbolCatalog.allIds().parallelStream()
                .collect(Collectors.toConcurrentMap(Function.identity(), SymbolMatcher::measureTurned));
    }

    private static List<Turned> measureTurned(String symbolId) {
        List<Turned> boxes = new ArrayList<>();
        for (int version = 0; version < SymbolShapes.versions(symbolId).size(); version++) {
            for (int angle : Turn.all()) {
                if (Turn.isQuarter(angle)) {
                    continue;
                }
                List<SymbolTrace.Pixel> path = SymbolTrace.at(symbolId, version, angle);
                int minU = path.stream().mapToInt(SymbolTrace.Pixel::u).min().orElse(0);
                int minV = path.stream().mapToInt(SymbolTrace.Pixel::v).min().orElse(0);
                short[] us = new short[path.size()];
                short[] vs = new short[path.size()];
                int width = 0;
                int height = 0;
                for (int i = 0; i < us.length; i++) {
                    us[i] = (short) (path.get(i).u() - minU);
                    vs[i] = (short) (path.get(i).v() - minV);
                    width = Math.max(width, us[i] + 1);
                    height = Math.max(height, vs[i] + 1);
                }
                boxes.add(new Turned(angle, width, height, us, vs));
            }
        }
        return List.copyOf(boxes);
    }

    /**
     * @param ink          row-major {@code side * side} mask, u to the right and v down
     * @param anyDirection also accept quarter turns (floors and ceilings have no fixed "up")
     */
    public static double score(boolean[] ink, int side, String symbolId, boolean anyDirection) {
        return score(new Drawing(ink, side), symbolId, 0, anyDirection ? 4 : 1);
    }

    private static double score(Drawing drawing, String symbolId, int firstTurn, int endTurn) {
        if (!SymbolShapes.has(symbolId) || drawing.drawn.isEmpty()) {
            return 0.0;
        }
        int extent = drawing.extent();
        double pixelScore = copyScore(drawing, symbolId, firstTurn, endTurn);
        SymbolShapes.Pixels smallest = SymbolShapes.versions(symbolId).getFirst();
        if (extent < Math.max(MIN_SIDE, Math.max(smallest.width(), smallest.height()))) {
            return pixelScore;
        }
        if (extent > MAX_EXTENT) {
            // Stroke comparison is quadratic in the ink, and its tolerances are tuned for this scale
            return Math.max(pixelScore, score(drawing.half(), symbolId, firstTurn, endTurn));
        }
        double best = 0.0;
        for (int turns = firstTurn; turns < endTurn; turns++) {
            best = Math.max(best, strokeScore(drawing, symbolId, turns * Turn.QUARTER, 0.0));
        }
        return Math.max(best, pixelScore);
    }

    private static double strokeScore(Drawing drawing, String symbolId, int angle, double enough) {
        int extent = drawing.extent();
        if (!SymbolShapes.has(symbolId) || drawing.drawn.isEmpty() || extent < MIN_SIDE) {
            return 0.0;
        }
        if (extent > MAX_EXTENT) {
            return strokeScore(drawing.half(), symbolId, angle, enough);
        }
        List<Point> strokes = drawing.strokes();
        // Beyond the mask's own resolution the rasterized reference has gaps, so it counts for less than its length
        double allowance = INK_ALLOWANCE * Math.max(1.0, extent / (double) SymbolShapes.SIZE);
        List<Point> reference = reference(new Reference(symbolId, angle, extent, drawing.originX() - Math.floor(drawing.originX()), drawing.originY() - Math.floor(drawing.originY())));
        double cleanliness = meanCredit(strokes, reference, extent)
                * Math.min(1.0, allowance * reference.size() / strokes.size());
        if (200.0 * cleanliness / (cleanliness + 1.0) < enough) {
            return 0.0;
        }
        double coverage = meanCredit(reference, strokes, extent);
        return cleanliness + coverage > 0.0 ? 2.0 * cleanliness * coverage / (cleanliness + coverage) * 100.0 * (1.0 - drawing.solidShare) : 0.0;
    }

    private static double copyScore(Drawing drawing, String symbolId, int firstTurn, int endTurn) {
        double best = 0.0;
        for (SymbolShapes.Pixels art : SymbolShapes.versions(symbolId)) {
            best = Math.max(best, 100.0 * pixelArtScore(drawing.ink, drawing.side, drawing.drawn.size(),
                    drawing.minX, drawing.minY, drawing.maxX, drawing.maxY, art, firstTurn, endTurn));
        }
        return best;
    }

    private record Reference(String symbolId, int angle, int extent, double originX, double originY) {
    }

    /** Symbols compared lately: the same few sizes keep coming back. */
    private static final Map<Reference, List<Point>> REFERENCES = Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Reference, List<Point>> eldest) {
            return size() > MAX_REFERENCES;
        }
    });

    private static List<Point> reference(Reference key) {
        List<Point> points = REFERENCES.get(key);
        if (points == null) {
            points = withDirections(rasterize(key.symbolId(), key.angle(), key.extent(), key.originX(), key.originY()), key.extent());
            REFERENCES.put(key, points);
        }
        return points;
    }

    /** Share of the ink that is surrounded by ink: none in pen strokes, most of it in filled areas. */
    private static double solidShare(boolean[] ink, int side, List<int[]> drawn) {
        int solid = 0;
        for (int[] p : drawn) {
            boolean surrounded = p[0] > 0 && p[1] > 0 && p[0] < side - 1 && p[1] < side - 1;
            for (int i = 0; i < 9 && surrounded; i++) {
                surrounded = ink[(p[1] - 1 + i / 3) * side + p[0] - 1 + i % 3];
            }
            if (surrounded) {
                solid++;
            }
        }
        return solid / (double) drawn.size();
    }

    /** Share of matching pixels (0..1) between the drawing and the symbol's pixel art enlarged to about the same size. */
    private static double pixelArtScore(boolean[] ink, int side, int drawn, int minX, int minY, int maxX, int maxY,
                                        SymbolShapes.Pixels art, int firstTurn, int endTurn) {
        int artExtent = Math.max(art.width(), art.height());
        int scale = Math.max(1, Math.round((Math.max(maxX - minX, maxY - minY) + 1) / (float) artExtent));
        double best = 0.0;
        for (int turns = firstTurn; turns < endTurn; turns++) {
            int width = (turns % 2 == 0 ? art.width() : art.height()) * scale;
            int height = (turns % 2 == 0 ? art.height() : art.width()) * scale;
            if (Math.abs(width - (maxX + 1 - minX)) > SIZE_TOLERANCE || Math.abs(height - (maxY + 1 - minY)) > SIZE_TOLERANCE) {
                continue; // not a copy of this version
            }
            int[] set = new int[width * height];
            int expected = 0;
            for (int i = 0; i < set.length; i++) {
                if (isArtSet(art, turns, i % width / scale, i / width / scale)) {
                    set[expected++] = i;
                }
            }
            // A missing or stray pixel on the edge shifts the drawing's bounds, so try both sides and one pixel around
            for (int top = Math.min(minY, maxY + 1 - height) - 1; top <= Math.max(minY, maxY + 1 - height) + 1; top++) {
                for (int left = Math.min(minX, maxX + 1 - width) - 1; left <= Math.max(minX, maxX + 1 - width) + 1; left++) {
                    int hits = 0;
                    for (int i = 0; i < expected; i++) {
                        int px = left + set[i] % width;
                        int py = top + set[i] / width;
                        if (px >= 0 && px < side && py >= 0 && py < side && ink[py * side + px]) {
                            hits++;
                        }
                    }
                    double scribble = Math.min(1.0, INK_ALLOWANCE * expected / drawn);
                    best = Math.max(best, (double) hits / expected * hits / drawn * scribble);
                }
            }
        }
        return best;
    }

    private static boolean isArtSet(SymbolShapes.Pixels art, int turns, int x, int y) {
        return switch (turns) {
            case 0 -> art.isSet(x, y);
            case 1 -> art.isSet(y, art.height() - 1 - x);
            case 2 -> art.isSet(art.width() - 1 - x, art.height() - 1 - y);
            default -> art.isSet(art.width() - 1 - y, x);
        };
    }

    /** The symbol's stroke in the drawing's own pixels, so a perfect trace is reachable at any size. */
    private static List<int[]> rasterize(String symbolId, int angle, int extent, double originX, double originY) {
        int n = SymbolShapes.SIZE;
        int turns = Turn.isQuarter(angle) ? angle / Turn.QUARTER : 0;
        double cos = Turn.isQuarter(angle) ? 1.0 : Math.cos(Turn.radians(angle));
        double sin = Turn.isQuarter(angle) ? 0.0 : Math.sin(Turn.radians(angle));
        double[] box = Turn.isQuarter(angle) ? new double[]{0.0, 0.0, n} : turnedBox(symbolId, cos, sin);
        List<int[]> pixels = new ArrayList<>();
        boolean[] seen = new boolean[(extent + 2) * (extent + 2)];
        int baseX = (int) Math.floor(originX);
        int baseY = (int) Math.floor(originY);
        for (int cell : SymbolShapes.cells(symbolId)) {
            int rx = cell % n;
            int ry = cell / n;
            for (int t = 0; t < turns; t++) {
                int previous = rx;
                rx = n - 1 - ry;
                ry = previous;
            }
            double px = (rx + 0.5) * cos - (ry + 0.5) * sin - box[0];
            double py = (rx + 0.5) * sin + (ry + 0.5) * cos - box[1];
            int x = (int) Math.floor(originX + px * extent / box[2]);
            int y = (int) Math.floor(originY + py * extent / box[2]);
            int key = (y - baseY) * (extent + 2) + (x - baseX);
            if (!seen[key]) {
                seen[key] = true;
                pixels.add(new int[]{x, y});
            }
        }
        return pixels;
    }

    /** Smallest square around a symbol once turned: its corner and its side. */
    private static double[] turnedBox(String symbolId, double cos, double sin) {
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (int cell : SymbolShapes.cells(symbolId)) {
            double x = cell % SymbolShapes.SIZE + 0.5;
            double y = cell / SymbolShapes.SIZE + 0.5;
            minX = Math.min(minX, x * cos - y * sin);
            maxX = Math.max(maxX, x * cos - y * sin);
            minY = Math.min(minY, x * sin + y * cos);
            maxY = Math.max(maxY, x * sin + y * cos);
        }
        double side = Math.max(maxX - minX, maxY - minY) + 1.0;
        return new double[]{(minX + maxX - side) / 2.0, (minY + maxY - side) / 2.0, side};
    }

    /** Principal axis of the pixels around each pixel. */
    private static List<Point> withDirections(List<int[]> pixels, int extent) {
        double radius = Math.max(2.0, DIRECTION_RADIUS * extent);
        double radiusSq = radius * radius;
        List<Point> points = new ArrayList<>(pixels.size());
        for (int[] p : pixels) {
            int n = 0;
            double sx = 0.0;
            double sy = 0.0;
            double sxx = 0.0;
            double syy = 0.0;
            double sxy = 0.0;
            for (int[] q : pixels) {
                int dx = q[0] - p[0];
                int dy = q[1] - p[1];
                if (dx * dx + dy * dy <= radiusSq) {
                    n++;
                    sx += dx;
                    sy += dy;
                    sxx += dx * dx;
                    syy += dy * dy;
                    sxy += dx * dy;
                }
            }
            double vxx = sxx / n - sx / n * (sx / n);
            double vyy = syy / n - sy / n * (sy / n);
            double vxy = sxy / n - sx / n * (sy / n);
            double spread = Math.hypot(vxx - vyy, 2.0 * vxy);
            boolean directed = n >= 3 && spread > 0.6 * (vxx + vyy);
            points.add(new Point(p[0], p[1], directed ? 0.5 * Math.atan2(2.0 * vxy, vxx - vyy) : Double.NaN));
        }
        return points;
    }

    /** Average, over {@code from}, of the best match found in {@code to}. */
    private static double meanCredit(List<Point> from, List<Point> to, int extent) {
        double reach = NO_CREDIT * extent;
        double reachSq = reach * reach;
        double sum = 0.0;
        for (Point a : from) {
            double best = 0.0;
            for (Point b : to) {
                int dx = a.x() - b.x();
                int dy = a.y() - b.y();
                int distanceSq = dx * dx + dy * dy;
                if (distanceSq < reachSq) {
                    double near = falloff(Math.sqrt(distanceSq) / extent, FULL_CREDIT, NO_CREDIT);
                    if (near > best) {
                        best = Math.max(best, near * sameDirection(a.angle(), b.angle()));
                        if (best >= 1.0) {
                            break;
                        }
                    }
                }
            }
            sum += best;
        }
        return sum / from.size();
    }

    private static double sameDirection(double a, double b) {
        if (Double.isNaN(a) || Double.isNaN(b)) {
            return Double.isNaN(a) && Double.isNaN(b) ? 1.0 : ONE_UNDIRECTED;
        }
        double difference = Math.abs(a - b) % Math.PI;
        return falloff(Math.min(difference, Math.PI - difference), FULL_ANGLE, NO_ANGLE);
    }

    private static double falloff(double value, double full, double none) {
        return Math.clamp((none - value) / (none - full), 0.0, 1.0);
    }
}
