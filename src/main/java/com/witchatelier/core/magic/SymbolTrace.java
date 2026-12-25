package com.witchatelier.core.magic;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class SymbolTrace {
    public static final String CIRCLE = "circle";
    public static final int MIN_RADIUS = 8;
    public static final int MAX_RADIUS = 143;
    private static final int[] BENDS = new int[]{0, 1, -1, 2, -2, 3, -3, 4};
    private static final int[] DU = new int[]{1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] DV = new int[]{0, 1, 1, 1, 0, -1, -1, -1};

    private SymbolTrace() {
    }

    public static List<SymbolTrace.Pixel> of(String symbolId, int version, int turns) {
        if ("circle".equals(symbolId)) {
            return circle(version);
        }

        List<SymbolShapes.Pixels> versions = SymbolShapes.versions(symbolId);
        if (version >= 0 && version < versions.size()) {
            SymbolShapes.Pixels art = versions.get(version);
            int quarter = Math.floorMod(turns, 4);
            int width = quarter % 2 == 0 ? art.width() : art.height();
            int height = quarter % 2 == 0 ? art.height() : art.width();
            List<SymbolTrace.Pixel> path = new ArrayList<>();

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
                path.add(new SymbolTrace.Pixel(u - width / 2, v - height / 2));
            }

            return path;
        } else {
            return List.of();
        }
    }

    private static List<SymbolTrace.Pixel> circle(int radius) {
        if (radius >= 8 && radius <= 143) {
            List<SymbolTrace.Pixel> octant = new ArrayList<>();
            int u = 0;

            while (true) {
                int v = (int)Math.round(Math.sqrt(radius * radius - u * u));
                if (u > v) {
                    Set<SymbolTrace.Pixel> path = new LinkedHashSet<>(octant);

                    for (SymbolTrace.Pixel pixel : octant.reversed()) {
                        path.add(new SymbolTrace.Pixel(-pixel.v(), -pixel.u()));
                    }

                    List<SymbolTrace.Pixel> quarter = List.copyOf(path);

                    for (int turn = 1; turn < 4; turn++) {
                        for (SymbolTrace.Pixel pixel : quarter) {
                            path.add(switch (turn) {
                                case 1 -> new SymbolTrace.Pixel(-pixel.v(), pixel.u());
                                case 2 -> new SymbolTrace.Pixel(-pixel.u(), -pixel.v());
                                default -> new SymbolTrace.Pixel(pixel.v(), -pixel.u());
                            });
                        }
                    }

                    return List.copyOf(path);
                }

                octant.add(new SymbolTrace.Pixel(u, -v));
                u++;
            }
        } else {
            return List.of();
        }
    }

    private static List<int[]> strokes(SymbolShapes.Pixels art) {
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

    private static int[] strokeStart(boolean[][] left, int[] from) {
        int[] best = null;
        int bestCost = Integer.MAX_VALUE;

        for (int x = 0; x < left.length; x++) {
            for (int y = 0; y < left[x].length; y++) {
                if (left[x][y]) {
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
        }

        return best;
    }

    private static boolean isLeft(boolean[][] left, int x, int y) {
        return x >= 0 && x < left.length && y >= 0 && y < left[x].length && left[x][y];
    }

    public record Pixel(int u, int v) {
    }
}
