package com.witchatelier.core.magic;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A symbol's pixel art as a hand would draw it: pixel after pixel along the strokes, so that it can be traced
 * progressively and left unfinished by a hand that does not know the end yet.
 */
public final class SymbolTrace {
    /** Offset from the middle of the symbol, u to the right and v down. */
    public record Pixel(int u, int v) {
    }

    /** The ring around a spell. Not a symbol to learn: every hand can trace it, at any radius. */
    public static final String CIRCLE = "circle";
    /** In ink pixels. The smallest rings would be taken for a loop of some symbol, the largest spans nine blocks. */
    public static final int MIN_RADIUS = 8;
    public static final int MAX_RADIUS = 143;

    /** Straight on first, then the gentlest bends. */
    private static final int[] BENDS = {0, 1, -1, 2, -2, 3, -3, 4};
    private static final int[] DU = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] DV = {0, 1, 1, 1, 0, -1, -1, -1};

    private SymbolTrace() {
    }

    /**
     * Same as {@link #at}, for a symbol that someone turns before drawing it. Expansion and Rain look the same after each
     * quarter turn: turned around, they are drawn inside out instead.
     */
    public static List<Pixel> chosen(String symbolId, int version, int angle) {
        int turned = Turn.wrap(angle);
        String around = turned > Turn.QUARTER && turned < 3 * Turn.QUARTER ? SymbolShapes.turnedAround(symbolId) : null;
        return around == null ? at(symbolId, version, angle) : at(around, version, turned - 2 * Turn.QUARTER);
    }

    /** @param turns clockwise quarter turns */
    public static List<Pixel> of(String symbolId, int version, int turns) {
        return at(symbolId, version, Math.floorMod(turns, 4) * Turn.QUARTER);
    }

    /**
     * @param version index in {@link SymbolShapes#SCALES}, or the radius of a {@link #CIRCLE}
     * @param angle   see {@link Turn}
     * @return empty if the symbol is unknown
     */
    public static List<Pixel> at(String symbolId, int version, int angle) {
        if (CIRCLE.equals(symbolId)) {
            return circle(version);
        }
        List<SymbolShapes.Pixels> versions = SymbolShapes.versions(symbolId);
        if (version < 0 || version >= versions.size()) {
            return List.of();
        }
        SymbolShapes.Pixels art = versions.get(version);
        if (!Turn.isQuarter(angle)) {
            return turned(art, Turn.radians(angle));
        }
        int quarter = Turn.wrap(angle) / Turn.QUARTER;
        int width = quarter % 2 == 0 ? art.width() : art.height();
        int height = quarter % 2 == 0 ? art.height() : art.width();
        List<Pixel> path = new ArrayList<>();
        for (int[] cell : strokes(art)) {
            int x = cell[0];
            int y = cell[1];
            int u = switch (quarter) {
                case 0 -> x;
                case 1 -> art.height() - 1 - y;
                case 2 -> art.width() - 1 - x;
                default -> y;
            };
            int v = switch (quarter) {
                case 0 -> y;
                case 1 -> x;
                case 2 -> art.height() - 1 - y;
                default -> art.width() - 1 - x;
            };
            path.add(new Pixel(u - width / 2, v - height / 2));
        }
        return path;
    }

    /** Pixels that touched each other are still joined once turned, so that the strokes stay whole. */
    private static List<Pixel> turned(SymbolShapes.Pixels art, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        Set<Pixel> path = new LinkedHashSet<>();
        Pixel[][] placed = new Pixel[art.width()][art.height()];
        for (int[] cell : strokes(art)) {
            double x = cell[0] - (art.width() - 1) / 2.0;
            double y = cell[1] - (art.height() - 1) / 2.0;
            Pixel pixel = new Pixel((int) Math.round(x * cos - y * sin), (int) Math.round(x * sin + y * cos));
            placed[cell[0]][cell[1]] = pixel;
            for (int d = 0; d < 8; d++) {
                int nx = cell[0] + DU[d];
                int ny = cell[1] + DV[d];
                boolean corner = DU[d] != 0 && DV[d] != 0 && (art.isSet(nx, cell[1]) || art.isSet(cell[0], ny));
                if (art.isSet(nx, ny) && placed[nx][ny] != null && !corner) {
                    join(path, placed[nx][ny], pixel);
                }
            }
            path.add(pixel);
        }
        return List.copyOf(path);
    }

    private static void join(Set<Pixel> path, Pixel from, Pixel to) {
        int steps = Math.max(Math.abs(to.u() - from.u()), Math.abs(to.v() - from.v()));
        for (int i = 1; i < steps; i++) {
            path.add(new Pixel((int) Math.round(from.u() + (to.u() - from.u()) * i / (double) steps),
                    (int) Math.round(from.v() + (to.v() - from.v()) * i / (double) steps)));
        }
    }

    /** Clockwise from the top. Every pixel touches the next one, so the ring is closed. */
    private static List<Pixel> circle(int radius) {
        if (radius < MIN_RADIUS || radius > MAX_RADIUS) {
            return List.of();
        }
        // From the top to the diagonal, then mirrored
        List<Pixel> octant = new ArrayList<>();
        for (int u = 0; ; u++) {
            int v = (int) Math.round(Math.sqrt(radius * radius - u * u));
            if (u > v) {
                break;
            }
            octant.add(new Pixel(u, -v));
        }
        Set<Pixel> path = new LinkedHashSet<>(octant);
        for (Pixel pixel : octant.reversed()) {
            path.add(new Pixel(-pixel.v(), -pixel.u()));
        }
        List<Pixel> quarter = List.copyOf(path);
        for (int turn = 1; turn < 4; turn++) {
            for (Pixel pixel : quarter) {
                path.add(switch (turn) {
                    case 1 -> new Pixel(-pixel.v(), pixel.u());
                    case 2 -> new Pixel(-pixel.u(), -pixel.v());
                    default -> new Pixel(pixel.v(), -pixel.u());
                });
            }
        }
        return List.copyOf(path);
    }

    /** Every pixel of a drawing, in the order a hand would follow. */
    public static List<int[]> strokes(SymbolShapes.Pixels art) {
        boolean[][] left = new boolean[art.width()][art.height()];
        int remaining = 0;
        for (int x = 0; x < art.width(); x++) {
            for (int y = 0; y < art.height(); y++) {
                left[x][y] = art.isSet(x, y);
                remaining += left[x][y] ? 1 : 0;
            }
        }
        List<int[]> path = new ArrayList<>(remaining);
        int[] at = null;
        int direction = 0;
        while (path.size() < remaining) {
            int[] next = null;
            if (at != null) {
                for (int bend : BENDS) {
                    int d = Math.floorMod(direction + bend, 8);
                    if (isLeft(left, at[0] + DU[d], at[1] + DV[d])) {
                        next = new int[]{at[0] + DU[d], at[1] + DV[d]};
                        direction = d;
                        break;
                    }
                }
            }
            if (next == null) {
                next = strokeStart(left, at);
            }
            left[next[0]][next[1]] = false;
            path.add(next);
            at = next;
        }
        return path;
    }

    /** Where to put the brush down: preferably at the end of a line, and close to where it was lifted. */
    private static int[] strokeStart(boolean[][] left, int[] from) {
        int[] best = null;
        int bestCost = Integer.MAX_VALUE;
        for (int x = 0; x < left.length; x++) {
            for (int y = 0; y < left[x].length; y++) {
                if (!left[x][y]) {
                    continue;
                }
                int neighbours = 0;
                for (int d = 0; d < 8; d++) {
                    neighbours += isLeft(left, x + DU[d], y + DV[d]) ? 1 : 0;
                }
                int distance = from == null ? x + y : Math.max(Math.abs(x - from[0]), Math.abs(y - from[1]));
                int cost = distance + (neighbours <= 1 ? 0 : left.length + left[x].length);
                if (cost < bestCost) {
                    bestCost = cost;
                    best = new int[]{x, y};
                }
            }
        }
        return best;
    }

    private static boolean isLeft(boolean[][] left, int x, int y) {
        return x >= 0 && x < left.length && y >= 0 && y < left[x].length && left[x][y];
    }
}
