package com.witchatelier.core.magic;

import com.witchatelier.core.magic.SymbolShapes.Pixels;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class SymbolMatcher {
    private static final int MIN_SIDE = 8;
    private static final int SIZE_TOLERANCE = 4;
    private static final int MAX_EXTENT = 80;
    private static final double FULL_CREDIT = 0.02;
    private static final double NO_CREDIT = 0.09;
    private static final double FULL_ANGLE = Math.toRadians(20.0);
    private static final double NO_ANGLE = Math.toRadians(60.0);
    private static final double ONE_UNDIRECTED = 0.6;
    private static final double DIRECTION_RADIUS = 0.07;
    private static final double INK_ALLOWANCE = 1.5;
    private static final int MAX_REFERENCES = 2048;
    private static final Map<SymbolMatcher.Reference, List<SymbolMatcher.Point>> REFERENCES = Collections.synchronizedMap(
        new LinkedHashMap<SymbolMatcher.Reference, List<SymbolMatcher.Point>>(256, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Entry<SymbolMatcher.Reference, List<SymbolMatcher.Point>> eldest) {
                return this.size() > 2048;
            }
        }
    );

    private SymbolMatcher() {
    }

    public static double score(boolean[] ink, int side, String symbolId, boolean anyDirection) {
        return score(new SymbolMatcher.Drawing(ink, side), symbolId, 0, anyDirection ? 4 : 1);
    }

    private static double score(SymbolMatcher.Drawing drawing, String symbolId, int firstTurn, int endTurn) {
        if (SymbolShapes.has(symbolId) && !drawing.drawn.isEmpty()) {
            int extent = drawing.extent();
            double pixelScore = copyScore(drawing, symbolId, firstTurn, endTurn);
            Pixels smallest = SymbolShapes.versions(symbolId).getFirst();
            if (extent < Math.max(8, Math.max(smallest.width(), smallest.height()))) {
                return pixelScore;
            }

            if (extent > 80) {
                return Math.max(pixelScore, score(drawing.half(), symbolId, firstTurn, endTurn));
            }

            double originX = (drawing.minX + drawing.maxX + 1 - extent) / 2.0;
            double originY = (drawing.minY + drawing.maxY + 1 - extent) / 2.0;
            List<SymbolMatcher.Point> strokes = drawing.strokes();
            double allowance = 1.5 * Math.max(1.0, extent / 64.0);
            double best = 0.0;

            for (int turns = firstTurn; turns < endTurn; turns++) {
                List<SymbolMatcher.Point> reference = reference(new SymbolMatcher.Reference(symbolId, turns, extent, originX, originY));
                double cleanliness = meanCredit(strokes, reference, extent) * Math.min(1.0, allowance * reference.size() / strokes.size());
                double coverage = meanCredit(reference, strokes, extent);
                if (cleanliness + coverage > 0.0) {
                    best = Math.max(best, 2.0 * cleanliness * coverage / (cleanliness + coverage));
                }
            }

            return Math.max(best * 100.0 * (1.0 - drawing.solidShare), pixelScore);
        } else {
            return 0.0;
        }
    }

    private static double copyScore(SymbolMatcher.Drawing drawing, String symbolId, int firstTurn, int endTurn) {
        double best = 0.0;

        for (Pixels art : SymbolShapes.versions(symbolId)) {
            best = Math.max(
                best,
                100.0
                    * pixelArtScore(
                        drawing.ink, drawing.side, drawing.drawn.size(), drawing.minX, drawing.minY, drawing.maxX, drawing.maxY, art, firstTurn, endTurn
                    )
            );
        }

        return best;
    }

    private static List<SymbolMatcher.Point> reference(SymbolMatcher.Reference key) {
        List<SymbolMatcher.Point> points = REFERENCES.get(key);
        if (points == null) {
            points = withDirections(rasterize(key.symbolId(), key.turns(), key.extent(), key.originX(), key.originY()), key.extent());
            REFERENCES.put(key, points);
        }

        return points;
    }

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

        return (double)solid / drawn.size();
    }

    private static double pixelArtScore(boolean[] ink, int side, int drawn, int minX, int minY, int maxX, int maxY, Pixels art, int firstTurn, int endTurn) {
        int artExtent = Math.max(art.width(), art.height());
        int scale = Math.max(1, Math.round((float)(Math.max(maxX - minX, maxY - minY) + 1) / artExtent));
        double best = 0.0;

        for (int turns = firstTurn; turns < endTurn; turns++) {
            int width = (turns % 2 == 0 ? art.width() : art.height()) * scale;
            int height = (turns % 2 == 0 ? art.height() : art.width()) * scale;
            if (Math.abs(width - (maxX + 1 - minX)) <= 4 && Math.abs(height - (maxY + 1 - minY)) <= 4) {
                for (int top = Math.min(minY, maxY + 1 - height) - 1; top <= Math.max(minY, maxY + 1 - height) + 1; top++) {
                    for (int left = Math.min(minX, maxX + 1 - width) - 1; left <= Math.max(minX, maxX + 1 - width) + 1; left++) {
                        int hits = 0;
                        int expected = 0;

                        for (int y = 0; y < height; y++) {
                            for (int x = 0; x < width; x++) {
                                if (isArtSet(art, turns, x / scale, y / scale)) {
                                    expected++;
                                    int px = left + x;
                                    int py = top + y;
                                    if (px >= 0 && px < side && py >= 0 && py < side && ink[py * side + px]) {
                                        hits++;
                                    }
                                }
                            }
                        }

                        double scribble = Math.min(1.0, 1.5 * expected / drawn);
                        best = Math.max(best, (double)hits / expected * hits / drawn * scribble);
                    }
                }
            }
        }

        return best;
    }

    private static boolean isArtSet(Pixels art, int turns, int x, int y) {
        return switch (turns) {
            case 0 -> art.isSet(x, y);
            case 1 -> art.isSet(y, art.height() - 1 - x);
            case 2 -> art.isSet(art.width() - 1 - x, art.height() - 1 - y);
            default -> art.isSet(art.width() - 1 - y, x);
        };
    }

    private static List<int[]> rasterize(String symbolId, int turns, int extent, double originX, double originY) {
        int n = 64;
        List<int[]> pixels = new ArrayList<>();
        boolean[] seen = new boolean[(extent + 2) * (extent + 2)];
        int baseX = (int)Math.floor(originX);
        int baseY = (int)Math.floor(originY);

        for (int sy = 0; sy < n; sy++) {
            for (int sx = 0; sx < n; sx++) {
                if (SymbolShapes.isSet(symbolId, sx, sy)) {
                    int rx = sx;
                    int ry = sy;

                    for (int t = 0; t < turns; t++) {
                        int previous = rx;
                        rx = n - 1 - ry;
                        ry = previous;
                    }

                    int x = (int)Math.floor(originX + (rx + 0.5) * extent / n);
                    int y = (int)Math.floor(originY + (ry + 0.5) * extent / n);
                    int key = (y - baseY) * (extent + 2) + (x - baseX);
                    if (!seen[key]) {
                        seen[key] = true;
                        pixels.add(new int[]{x, y});
                    }
                }
            }
        }

        return pixels;
    }

    private static List<SymbolMatcher.Point> withDirections(List<int[]> pixels, int extent) {
        double radius = Math.max(2.0, 0.07 * extent);
        double radiusSq = radius * radius;
        List<SymbolMatcher.Point> points = new ArrayList<>(pixels.size());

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
            points.add(new SymbolMatcher.Point(p[0], p[1], directed ? 0.5 * Math.atan2(2.0 * vxy, vxx - vyy) : Double.NaN));
        }

        return points;
    }

    private static double meanCredit(List<SymbolMatcher.Point> from, List<SymbolMatcher.Point> to, int extent) {
        double reach = 0.09 * extent;
        double reachSq = reach * reach;
        double sum = 0.0;

        for (SymbolMatcher.Point a : from) {
            double best = 0.0;

            for (SymbolMatcher.Point b : to) {
                int dx = a.x() - b.x();
                int dy = a.y() - b.y();
                int distanceSq = dx * dx + dy * dy;
                if (distanceSq < reachSq && best < 1.0) {
                    double near = falloff(Math.sqrt(distanceSq) / extent, 0.02, 0.09);
                    if (near > best) {
                        best = Math.max(best, near * sameDirection(a.angle(), b.angle()));
                    }
                }
            }

            sum += best;
        }

        return sum / from.size();
    }

    private static double sameDirection(double a, double b) {
        if (!Double.isNaN(a) && !Double.isNaN(b)) {
            double difference = Math.abs(a - b) % Math.PI;
            return falloff(Math.min(difference, Math.PI - difference), FULL_ANGLE, NO_ANGLE);
        } else {
            return Double.isNaN(a) && Double.isNaN(b) ? 1.0 : 0.6;
        }
    }

    private static double falloff(double value, double full, double none) {
        return Math.clamp((none - value) / (none - full), 0.0, 1.0);
    }

    public static final class Drawing {
        private final boolean[] ink;
        private final int side;
        private final List<int[]> drawn = new ArrayList<>();
        private int minX;
        private int minY;
        private int maxX = -1;
        private int maxY = -1;
        private List<SymbolMatcher.Point> strokes;
        private double solidShare;
        private SymbolMatcher.Drawing half;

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

        private List<SymbolMatcher.Point> strokes() {
            if (this.strokes == null) {
                this.strokes = SymbolMatcher.withDirections(this.drawn, this.extent());
                this.solidShare = SymbolMatcher.solidShare(this.ink, this.side, this.drawn);
            }

            return this.strokes;
        }

        private SymbolMatcher.Drawing half() {
            if (this.half == null) {
                int size = (this.side + 1) / 2;
                boolean[] smaller = new boolean[size * size];

                for (int[] p : this.drawn) {
                    smaller[p[1] / 2 * size + p[0] / 2] = true;
                }

                this.half = new SymbolMatcher.Drawing(smaller, size);
            }

            return this.half;
        }

        public void prepare() {
            if (this.extent() > 80) {
                this.half().prepare();
            } else {
                this.strokes();
            }
        }

        public double copyScore(String symbolId, int turns) {
            return SymbolShapes.has(symbolId) && !this.drawn.isEmpty() ? SymbolMatcher.copyScore(this, symbolId, turns, turns + 1) : 0.0;
        }

        public double scoreTurned(String symbolId, int turns) {
            return SymbolMatcher.score(this, symbolId, turns, turns + 1);
        }

        public double score(String symbolId) {
            return SymbolMatcher.score(this, symbolId, 0, 4);
        }
    }

    private record Point(int x, int y, double angle) {
    }

    private record Reference(String symbolId, int turns, int extent, double originX, double originY) {
    }
}
