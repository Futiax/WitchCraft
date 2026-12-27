package com.witchatelier.core.magic.reading;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Follows ink pixel by pixel and cuts it into lines, arcs and circles. One of them is enough to place a symbol:
 * everything else is then predicted.
 */
final class InkStrokes {
    private static final int[] DU = {0, 1, 1, 1, 0, -1, -1, -1};
    private static final int[] DV = {-1, -1, 0, 1, 1, 1, 0, -1};
    /** How far a line or an arc may be from the ink, in pixels. */
    private static final double TOLERANCE = 0.9;

    enum Shape { LINE, ARC, CIRCLE }

    record Mark(Shape shape, List<double[]> points) {
        double length() {
            double length = 0.0;
            for (int i = 1; i < this.points.size(); i++) {
                length += distance(this.points.get(i - 1), this.points.get(i));
            }
            return length;
        }
    }

    private final int width;
    private final boolean[] ink;

    private InkStrokes(InkPage page) {
        this.width = page.width;
        this.ink = page.ink.clone();
    }

    /** All strokes of a page, longest first. */
    static List<Mark> of(InkPage page) {
        InkStrokes strokes = new InkStrokes(page);
        strokes.thin();
        List<Mark> all = new ArrayList<>();
        for (List<Integer> piece : strokes.pieces()) {
            List<Mark> cut = new ArrayList<>();
            strokes.paths(piece).forEach(path -> cut.addAll(cut(path)));
            all.addAll(joined(cut));
        }
        all.sort(Comparator.comparingDouble(Mark::length).reversed());
        return all;
    }

    /** The page has blank pixels all around, so neighbors are never off it. */
    private int next(int pixel, int way) {
        return pixel + DV[way] * this.width + DU[way];
    }

    // ------------------------------------------------------------------ one pixel wide

    private boolean[] around(int pixel) {
        boolean[] around = new boolean[8];
        for (int way = 0; way < 8; way++) {
            around[way] = this.ink[next(pixel, way)];
        }
        return around;
    }

    /** Zhang and Suen's thinning: lines gone over twice become one pixel wide again. */
    private void thin() {
        int[] all = pixels();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int pass = 0; pass < 2; pass++) {
                List<Integer> gone = new ArrayList<>();
                for (int pixel : all) {
                    if (this.ink[pixel] && isEdge(around(pixel), pass)) {
                        gone.add(pixel);
                    }
                }
                gone.forEach(pixel -> this.ink[pixel] = false);
                changed |= !gone.isEmpty();
            }
        }
        // What is left of staircases: a pixel whose neighbors touch each other without it
        for (int pixel : columnwise(pixels())) {
            boolean[] n = around(pixel);
            for (int i = 0; i < 8; i += 2) {
                if (n[i] && n[(i + 2) % 8] && !n[(i + 5) % 8] && !n[(i + 4) % 8] && !n[(i + 6) % 8]) {
                    this.ink[pixel] = false;
                }
            }
        }
    }

    private static boolean isEdge(boolean[] n, int pass) {
        int count = 0;
        int turns = 0;
        for (int i = 0; i < 8; i++) {
            count += n[i] ? 1 : 0;
            turns += !n[i] && n[(i + 1) % 8] ? 1 : 0;
        }
        return count >= 2 && count <= 6 && turns == 1
                && (pass == 0 ? !(n[0] && n[2] && n[4]) && !(n[2] && n[4] && n[6]) : !(n[0] && n[2] && n[6]) && !(n[0] && n[4] && n[6]));
    }

    private int[] pixels() {
        return java.util.stream.IntStream.range(0, this.ink.length).filter(i -> this.ink[i]).toArray();
    }

    private int[] columnwise(int[] pixels) {
        return Arrays.stream(pixels).boxed().sorted(Comparator.comparingInt((Integer p) -> p % this.width).thenComparingInt(p -> p / this.width)).mapToInt(Integer::intValue).toArray();
    }

    private List<List<Integer>> pieces() {
        List<List<Integer>> pieces = new ArrayList<>();
        boolean[] seen = new boolean[this.ink.length];
        for (int start : pixels()) {
            if (seen[start]) {
                continue;
            }
            List<Integer> piece = new ArrayList<>();
            ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(start));
            seen[start] = true;
            while (!queue.isEmpty()) {
                int pixel = queue.remove();
                piece.add(pixel);
                for (int way = 0; way < 8; way++) {
                    int other = next(pixel, way);
                    if (this.ink[other] && !seen[other]) {
                        seen[other] = true;
                        queue.add(other);
                    }
                }
            }
            pieces.add(piece);
        }
        return pieces;
    }

    // ------------------------------------------------------------------ paths between ends and crossings

    private List<Integer> neighbors(int pixel, boolean[] among) {
        List<Integer> found = new ArrayList<>();
        for (int way = 0; way < 8; way++) {
            if (among[next(pixel, way)]) {
                found.add(next(pixel, way));
            }
        }
        return found;
    }

    private double[] point(int pixel) {
        return new double[]{pixel % this.width, pixel / this.width};
    }

    private List<List<double[]>> paths(List<Integer> piece) {
        int[] order = columnwise(piece.stream().mapToInt(Integer::intValue).toArray());
        boolean[] knots = new boolean[this.ink.length];
        boolean[] free = new boolean[this.ink.length];
        for (int pixel : order) {
            knots[pixel] = neighbors(pixel, this.ink).size() >= 3;
            free[pixel] = !knots[pixel];
        }
        // Pixels of the same crossing count as one point
        Map<Integer, double[]> centers = new HashMap<>();
        for (int pixel : order) {
            if (!knots[pixel] || centers.containsKey(pixel)) {
                continue;
            }
            List<Integer> group = new ArrayList<>(List.of(pixel));
            for (int i = 0; i < group.size(); i++) {
                neighbors(group.get(i), knots).stream().filter(q -> !group.contains(q)).forEach(group::add);
            }
            double[] center = {group.stream().mapToInt(p -> p % this.width).average().orElseThrow(), group.stream().mapToInt(p -> p / this.width).average().orElseThrow()};
            group.forEach(p -> centers.put(p, center));
        }
        List<List<double[]>> paths = new ArrayList<>();
        // Closed loops have no end to start from: they wait for the second round
        for (int round = 0; round < 2; round++) {
            for (int start : order) {
                if (free[start] && (round == 1 || neighbors(start, free).size() <= 1)) {
                    List<double[]> path = follow(start, free, knots, centers, round == 1);
                    if (path.size() > 1) {
                        paths.add(path);
                    }
                }
            }
        }
        return paths;
    }

    private List<double[]> follow(int start, boolean[] free, boolean[] knots, Map<Integer, double[]> centers, boolean loop) {
        List<Integer> path = new ArrayList<>(List.of(start));
        free[start] = false;
        while (true) {
            int last = path.getLast();
            Integer next = neighbors(last, free).stream().min(Comparator.comparingInt(q -> steps(last, q))).orElse(null);
            if (next == null) {
                break;
            }
            free[next] = false;
            path.add(next);
        }
        List<double[]> points = new ArrayList<>(path.stream().map(this::point).toList());
        List<Integer> atEnd = neighbors(path.getLast(), knots);
        List<Integer> atStart = neighbors(start, knots);
        if (!atEnd.isEmpty()) {
            points.add(centers.get(atEnd.getFirst()));
        }
        if (!atStart.isEmpty() && (path.size() > 1 || atStart.size() == 1 && points.size() == 1)) {
            points.addFirst(centers.get(atStart.getFirst()));
        }
        int last = path.getLast();
        if (loop && path.size() > 3 && Math.max(Math.abs(start % this.width - last % this.width), Math.abs(start / this.width - last / this.width)) == 1) {
            points.add(points.getFirst());
        }
        return points;
    }

    private int steps(int a, int b) {
        return Math.abs(a % this.width - b % this.width) + Math.abs(a / this.width - b / this.width);
    }

    // ------------------------------------------------------------------ lines, arcs and circles

    static double distance(double[] a, double[] b) {
        return Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    /** Circle closest to some points, {x, y, radius}, or null if they are on a line. */
    static double[] circle(List<double[]> points) {
        double mx = 0.0;
        double my = 0.0;
        int n = points.size();
        for (double[] p : points) {
            mx += p[0] / n;
            my += p[1] / n;
        }
        double uu = 0.0;
        double vv = 0.0;
        double uv = 0.0;
        double a = 0.0;
        double b = 0.0;
        for (double[] p : points) {
            double u = p[0] - mx;
            double v = p[1] - my;
            uu += u * u;
            vv += v * v;
            uv += u * v;
            a += u * (u * u + v * v) / 2.0;
            b += v * (u * u + v * v) / 2.0;
        }
        double det = uu * vv - uv * uv;
        if (Math.abs(det) < 1.0E-6 * (uu + vv) * (uu + vv)) {
            return null;
        }
        double x = (a * vv - b * uv) / det;
        double y = (b * uu - a * uv) / det;
        return new double[]{x + mx, y + my, Math.sqrt(x * x + y * y + (uu + vv) / n)};
    }

    private static double lineError(List<double[]> points) {
        double[] a = points.getFirst();
        double du = points.getLast()[0] - a[0];
        double dv = points.getLast()[1] - a[1];
        double length = Math.hypot(du, dv);
        if (length < 1.0E-9) {
            return Double.MAX_VALUE;
        }
        double worst = 0.0;
        for (double[] p : points) {
            worst = Math.max(worst, Math.abs((p[0] - a[0]) * dv - (p[1] - a[1]) * du) / length);
        }
        return worst;
    }

    private static double turnAround(List<double[]> points, double[] center) {
        double turn = 0.0;
        for (int i = 1; i < points.size(); i++) {
            double u1 = points.get(i - 1)[0] - center[0];
            double v1 = points.get(i - 1)[1] - center[1];
            double u2 = points.get(i)[0] - center[0];
            double v2 = points.get(i)[1] - center[1];
            turn += Math.atan2(u1 * v2 - v1 * u2, u1 * u2 + v1 * v2);
        }
        return Math.abs(turn);
    }

    private static double arcError(List<double[]> points) {
        double[] circle = points.size() > 3 ? circle(points) : null;
        if (circle == null || turnAround(points, circle) > 6.6) {
            return Double.MAX_VALUE;
        }
        double worst = 0.0;
        for (double[] p : points) {
            worst = Math.max(worst, Math.abs(distance(p, circle) - circle[2]));
        }
        return worst;
    }

    private record Cost(double cost, Shape shape) {
    }

    /** What these points are, or null for neither a line nor an arc. */
    private static Cost cost(List<double[]> points) {
        double line = lineError(points);
        if (line <= TOLERANCE) {
            return new Cost(1.0 + 0.2 * line, Shape.LINE);
        }
        double arc = arcError(points);
        return arc <= TOLERANCE ? new Cost(1.3 + 0.2 * arc, Shape.ARC) : null;
    }

    /** The fewest lines and arcs that stay on a path. */
    private static List<Mark> cut(List<double[]> path) {
        int step = Math.max(1, Math.ceilDiv(path.size(), 48));
        List<Integer> at = new ArrayList<>();
        for (int i = 0; i < path.size(); i += step) {
            at.add(i);
        }
        if (at.getLast() != path.size() - 1) {
            at.add(path.size() - 1);
        }
        double[] costs = new double[at.size()];
        int[] from = new int[at.size()];
        Shape[] shapes = new Shape[at.size()];
        Arrays.fill(costs, 1, costs.length, Double.MAX_VALUE);
        for (int j = 1; j < costs.length; j++) {
            for (int i = 0; i < j; i++) {
                Cost cost = cost(path.subList(at.get(i), at.get(j) + 1));
                if (cost != null && costs[i] + cost.cost() < costs[j]) {
                    costs[j] = costs[i] + cost.cost();
                    from[j] = i;
                    shapes[j] = cost.shape();
                }
            }
        }
        List<Mark> marks = new ArrayList<>();
        for (int j = costs.length - 1; j > 0; j = from[j]) {
            marks.add(new Mark(shapes[j] == null ? Shape.LINE : shapes[j], path.subList(at.get(from[j]), at.get(j) + 1)));
        }
        return marks;
    }

    /** Strokes that go on in the same way across a crossing are one stroke. */
    private static List<Mark> joined(List<Mark> marks) {
        while (true) {
            Mark best = null;
            double cheapest = Double.MAX_VALUE;
            int first = 0;
            int second = 0;
            for (int i = 0; i < marks.size(); i++) {
                for (int j = 0; j < i; j++) {
                    for (int turn = 0; turn < 4; turn++) {
                        List<double[]> p = (turn & 1) == 1 ? marks.get(i).points().reversed() : marks.get(i).points();
                        List<double[]> q = (turn & 2) == 2 ? marks.get(j).points().reversed() : marks.get(j).points();
                        if (distance(p.getLast(), q.getFirst()) > 2.3 || !goesOn(p, q)) {
                            continue;
                        }
                        List<double[]> both = new ArrayList<>(p);
                        both.addAll(q);
                        Cost cost = cost(both);
                        if (cost != null && cost.cost() < cheapest) {
                            cheapest = cost.cost();
                            best = new Mark(cost.shape(), both);
                            first = i;
                            second = j;
                        }
                    }
                }
            }
            if (best == null) {
                break;
            }
            marks.remove(first);
            marks.remove(second);
            marks.add(best);
        }
        marks.replaceAll(m -> isCircle(m) ? new Mark(Shape.CIRCLE, m.points()) : m);
        return marks;
    }

    private static boolean goesOn(List<double[]> p, List<double[]> q) {
        double[] a = p.get(Math.max(0, p.size() - 5));
        double[] b = p.getLast();
        double[] c = q.getFirst();
        double[] d = q.get(Math.min(4, q.size() - 1));
        return (b[0] - a[0]) * (d[0] - c[0]) + (b[1] - a[1]) * (d[1] - c[1]) >= 0.75 * distance(a, b) * distance(c, d);
    }

    private static boolean isCircle(Mark mark) {
        double[] circle = mark.shape() == Shape.ARC && distance(mark.points().getFirst(), mark.points().getLast()) < 3.0 ? circle(mark.points()) : null;
        return circle != null && circle[2] > 1.5 && turnAround(mark.points(), circle) > 5.0;
    }

    // ------------------------------------------------------------------ what a stroke says of a symbol

    /** Every place of a symbol that puts one of its strokes on this one. */
    static void places(Mark mark, SymbolStrokes symbol, List<Pose> places) {
        double[] middle = mark.points().get(mark.points().size() / 2);
        if (mark.shape() == Shape.CIRCLE) {
            double[] circle = circle(mark.points());
            if (circle == null) {
                return;
            }
            boolean only = symbol.strokes.stream().allMatch(s -> s.kind() == SymbolStrokes.Kind.CIRCLE);
            for (SymbolStrokes.Stroke stroke : symbol.strokes) {
                if (stroke.kind() == SymbolStrokes.Kind.CIRCLE) {
                    int half = stroke.xs().length / 2;
                    double x = (stroke.xs()[0] + stroke.xs()[half]) / 2.0;
                    double y = (stroke.ys()[0] + stroke.ys()[half]) / 2.0;
                    double scale = circle[2] / Math.hypot(stroke.xs()[0] - x, stroke.ys()[0] - y);
                    for (int i = 0; i < (only ? 1 : 48); i++) {
                        double angle = 2.0 * Math.PI * i / 48.0;
                        places.add(Pose.taking(x, y, circle[0], circle[1], Math.cos(angle) * scale, Math.sin(angle) * scale));
                    }
                }
            }
            return;
        }
        double[] a = mark.points().getFirst();
        double[] b = mark.points().getLast();
        double length = distance(a, b);
        if (length < 2.0) {
            return;
        }
        for (SymbolStrokes.Stroke stroke : symbol.strokes) {
            int last = stroke.xs().length - 1;
            if (stroke.kind() == SymbolStrokes.Kind.CIRCLE || Math.hypot(stroke.xs()[last] - stroke.xs()[0], stroke.ys()[last] - stroke.ys()[0]) < 2.0) {
                continue;
            }
            double x = last > 1 ? stroke.xs()[(last + 1) / 2] : (stroke.xs()[0] + stroke.xs()[last]) / 2.0;
            double y = last > 1 ? stroke.ys()[(last + 1) / 2] : (stroke.ys()[0] + stroke.ys()[last]) / 2.0;
            for (int from : new int[]{0, last}) {
                double dx = stroke.xs()[last - from] - stroke.xs()[from];
                double dy = stroke.ys()[last - from] - stroke.ys()[from];
                double du = b[0] - a[0];
                double dv = b[1] - a[1];
                double size = dx * dx + dy * dy;
                Pose pose = Pose.taking(stroke.xs()[from], stroke.ys()[from], a[0], a[1], (du * dx + dv * dy) / size, (dv * dx - du * dy) / size);
                if (Math.hypot(pose.toU(x, y) - middle[0], pose.toV(x, y) - middle[1]) < 1.6 + 0.08 * length) {
                    places.add(pose);
                }
            }
        }
    }
}
