package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolMatcher;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolShapes.Pixels;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

public final class SealReader {
    private static final int MIN_RING = 12;
    private static final double MIN_ENCLOSED = 0.6;
    private static final double MIN_SCORE = 55.0;
    private static final double SURE_SCORE = 88.0;
    private static final double CERTAIN_SCORE = 97.0;
    private static final List<String> POWERLESS = SymbolCatalog.allIds()
        .stream()
        .filter(id -> Arrays.stream(SpellElement.values()).noneMatch(e -> e.symbolId().equals(id)))
        .filter(id -> !id.equals("repetition") && Arrays.stream(SpellSign.values()).noneMatch(s -> s.symbolId().equals(id)))
        .toList();
    private static final double SIGIL_ZONE = 0.16;
    private static final double SIGN_ZONE = 0.14;
    private static final double MAX_GAP = 0.16;
    private static final double MAX_SYMBOL = 0.7;
    private static final int MAX_PARTS = 160;
    private static final int MIN_ATTACHED = 4;
    private static final int OUTSIDE = 0;
    private static final int INSIDE = -1;
    private static final List<SealReader.Candidate> CANDIDATES = Stream.concat(
            Arrays.stream(SpellElement.values()).flatMap(e -> IntStream.range(0, 4).mapToObj(turns -> new SealReader.Candidate(e, null, turns))),
            Arrays.stream(SpellSign.values()).flatMap(s -> IntStream.range(0, 4).mapToObj(turns -> new SealReader.Candidate(null, s, turns)))
        )
        .toList();

    private SealReader() {
    }

    public static List<Seal> read(boolean[] ink, int width, int height) {
        List<SealReader.Part> parts = parts(ink, width, height);
        parts.sort(Comparator.<SealReader.Part>comparingInt(p -> p.width() * p.height()).reversed());
        List<Seal> seals = new ArrayList<>();
        boolean[] taken = new boolean[ink.length];

        for (SealReader.Part part : parts) {
            if (Math.min(part.width(), part.height()) >= 12 && !taken[part.pixels()[0]]) {
                int[] depth = depthFromOutside(part, width);
                int thickness = thickness(depth);
                boolean[] inner = new boolean[depth.length];
                boolean[] content = new boolean[depth.length];
                List<Integer> inside = new ArrayList<>();
                int area = 0;

                for (int i = 0; i < depth.length; i++) {
                    int pixel = (part.minV() + i / part.width()) * width + part.minU() + i % part.width();
                    inner[i] = depth[i] == -1 || depth[i] > thickness;
                    content[i] = inner[i] && ink[pixel];
                    area += inner[i] ? 1 : 0;
                    if (content[i]) {
                        inside.add(pixel);
                    }

                    taken[pixel] |= inner[i];
                }

                if (!(area < 0.6 * part.width() * part.height())) {
                    List<SealReader.Part> symbols = parts(content, part.width(), part.height());
                    symbols.removeIf(symbol -> symbol.pixels().length < 4 && depth[symbol.pixels()[0]] > 0);
                    Seal seal = readContent(part, thickness, depth, symbols, inside.stream().mapToInt(Integer::intValue).toArray(), width);
                    if (seal.element() != null || !looksLikeSymbol(part, content, width)) {
                        seals.add(seal);
                    }
                }
            }
        }

        return seals;
    }

    private static boolean looksLikeSymbol(SealReader.Part ring, boolean[] content, int width) {
        int side = Math.max(ring.width(), ring.height());
        boolean[] mask = crop(ring, width, side);

        for (int i = 0; i < content.length; i++) {
            if (content[i]) {
                mask[i / ring.width() * side + i % ring.width()] = true;
            }
        }

        SymbolMatcher.Drawing drawing = new SymbolMatcher.Drawing(mask, side);

        for (SpellElement element : SpellElement.values()) {
            if (drawing.score(element.symbolId()) >= 55.0) {
                return true;
            }
        }

        return false;
    }

    private static Seal readContent(SealReader.Part ring, int thickness, int[] depth, List<SealReader.Part> content, int[] inside, int width) {
        double side = (ring.width() + ring.height()) / 2.0;
        SealReader.Part frame = new SealReader.Part(ring.pixels(), 0, 0, ring.width() - 1, ring.height() - 1);
        List<SealReader.Reading> readings = !content.isEmpty() && content.size() <= 160 ? split(content, frame, side, ring.width()) : List.of();
        SealReader.Reading sigil = readings.stream().filter(r -> r.element() != null).max(Comparator.comparingDouble(SealReader.Reading::score)).orElse(null);
        List<Seal.Sign> signs = new ArrayList<>();

        for (SealReader.Reading reading : readings) {
            Seal.Sign sign = reading.sign();
            if (sign != null) {
                signs.add(new Seal.Sign(sign.type(), sign.u() + ring.minU(), sign.v() + ring.minV(), sign.dirU(), sign.dirV(), sign.length(), sign.score()));
            }
        }

        signs.sort(Comparator.comparingDouble(Seal.Sign::v).thenComparingDouble(Seal.Sign::u));
        int[] ringPixels = Arrays.stream(ring.pixels())
            .filter(p -> depth[(p / width - ring.minV()) * ring.width() + p % width - ring.minU()] <= thickness)
            .toArray();
        List<int[]> lasting = new ArrayList<>();

        for (int i = 1; i <= SymbolShapes.SCALES.size(); i++) {
            int scale = i;
            lasting.add(
                readings.stream()
                    .filter(r -> r.sign() != null && r.sign().type() == SpellSign.REPETITION && scale(r) == scale)
                    .flatMapToInt(r -> Arrays.stream(r.ink().pixels()))
                    .map(p -> (p / ring.width() + ring.minV()) * width + p % ring.width() + ring.minU())
                    .toArray()
            );
        }

        return new Seal(
            ringPixels,
            inside,
            lasting,
            ring.centerU(),
            ring.centerV(),
            side,
            sigil == null ? null : sigil.element(),
            sigil == null ? 0.0 : sigil.score(),
            sigil == null ? 0.0 : Math.max(sigil.ink().width(), sigil.ink().height()),
            List.copyOf(signs),
            content.isEmpty()
        );
    }

    private static int scale(SealReader.Reading reading) {
        double size = Math.max(reading.ink().width(), reading.ink().height());
        int scale = 1;
        double closest = Double.MAX_VALUE;
        List<Pixels> versions = SymbolShapes.versions(reading.sign().type().symbolId());

        for (int i = 0; i < versions.size(); i++) {
            double difference = Math.abs(Math.log(size / Math.max(versions.get(i).width(), versions.get(i).height())));
            if (difference < closest) {
                closest = difference;
                scale = i + 1;
            }
        }

        return scale;
    }

    private static List<SealReader.Reading> split(List<SealReader.Part> parts, SealReader.Part ring, double side, int width) {
        int n = parts.size();
        TreeMap<Integer, List<int[]>> gaps = new TreeMap<>();
        int maxGap = (int)Math.ceil(0.16 * side);

        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                int gap = gap(parts.get(a), parts.get(b), width, maxGap);
                if (gap <= maxGap) {
                    gaps.computeIfAbsent(gap, k -> new ArrayList<>()).add(new int[]{a, b});
                }
            }
        }

        int[] group = new int[n];
        SealReader.Part[] inks = new SealReader.Part[n];
        SealReader.Split[] best = new SealReader.Split[n];

        for (int i = 0; i < n; i++) {
            group[i] = i;
            inks[i] = parts.get(i);
            best[i] = better(read(inks[i], ring, side, width), new SealReader.Split(0.0, List.of()));
        }

        for (List<int[]> pairs : gaps.values()) {
            int[] before = (int[])group.clone();

            for (int[] pair : pairs) {
                int from = group[pair[1]];
                int to = group[pair[0]];

                for (int i = 0; i < n && from != to; i++) {
                    if (group[i] == from) {
                        group[i] = to;
                    }
                }
            }

            for (int g = 0; g < n; g++) {
                List<Integer> members = new ArrayList<>();

                for (int old = 0; old < n; old++) {
                    if (before[old] == old && group[old] == g) {
                        members.add(old);
                    }
                }

                if (members.size() >= 2) {
                    SealReader.Part ink = join(members.stream().map(mx -> inks[mx]).toList());
                    double worth = 0.0;
                    List<SealReader.Reading> pieces = new ArrayList<>();

                    for (int m : members) {
                        worth += best[m].worth();
                        pieces.addAll(best[m].readings());
                    }

                    inks[g] = ink;
                    best[g] = better(read(ink, ring, side, width), new SealReader.Split(worth, pieces));
                }
            }
        }

        List<SealReader.Reading> all = new ArrayList<>();

        for (int g = 0; g < n; g++) {
            if (group[g] == g) {
                all.addAll(best[g].readings());
            }
        }

        return all;
    }

    private static SealReader.Split better(SealReader.@Nullable Reading whole, SealReader.Split pieces) {
        if (whole == null) {
            return pieces;
        }

        double worth = whole.score() * whole.ink().pixels().length;
        return worth >= pieces.worth() ? new SealReader.Split(worth, List.of(whole)) : pieces;
    }

    private static SealReader.@Nullable Reading read(SealReader.Part ink, SealReader.Part ring, double ringSide, int width) {
        int side = Math.max(ink.width(), ink.height());
        if (side >= 3 && !(side > 0.7 * ringSide)) {
            double distance = Math.hypot(ink.centerU() - ring.centerU(), ink.centerV() - ring.centerV()) / ringSide;
            SymbolMatcher.Drawing drawing = new SymbolMatcher.Drawing(crop(ink, width, side), side);
            List<SealReader.Candidate> candidates = CANDIDATES.stream().filter(c -> c.sign() == null ? distance <= 0.16 : distance >= 0.14).toList();
            double[] scores = candidates.stream().mapToDouble(c -> drawing.copyScore(c.symbolId(), c.turns())).toArray();
            if (Arrays.stream(scores).max().orElse(0.0) < 97.0) {
                drawing.prepare();
                scores = candidates.parallelStream().mapToDouble(c -> {
                    double score = drawing.scoreTurned(c.symbolId(), c.turns());
                    return c.sign() != null && c.sign().stretches() && score < 90.0 ? Math.max(score, scoreShortened(ink, width, c.sign(), c.turns())) : score;
                }).toArray();
            }

            int best = -1;
            double bestScore = 55.0;

            for (int i = 0; i < scores.length; i++) {
                if (scores[i] > bestScore) {
                    bestScore = scores[i];
                    best = i;
                }
            }

            double limit = bestScore;
            double other = limit >= 88.0 ? 0.0 : POWERLESS.stream().mapToDouble(drawing::score).max().orElse(0.0);
            if (other > limit) {
                return new SealReader.Reading(other, null, null, ink);
            } else {
                return best < 0 ? null : candidates.get(best).read(ink, limit);
            }
        } else {
            return null;
        }
    }

    private static double scoreShortened(SealReader.Part ink, int width, SpellSign sign, int turns) {
        boolean vertical = turns % 2 == 0;
        int length = vertical ? ink.height() : ink.width();
        int across = vertical ? ink.width() : ink.height();
        if (length <= across) {
            return 0.0;
        }

        List<boolean[]> lines = new ArrayList<>();

        for (int i = 0; i < length; i++) {
            lines.add(new boolean[across]);
        }

        for (int pixel : ink.pixels()) {
            int u = pixel % width - ink.minU();
            int v = pixel / width - ink.minV();
            lines.get(vertical ? v : u)[vertical ? u : v] = true;
        }

        int target = sign == SpellSign.DISPERSION ? Math.round(across * 8.0F / 7.0F) : across;

        for (int i = lines.size() - 1; i > 0 && lines.size() > target; i--) {
            if (Arrays.equals(lines.get(i), lines.get(i - 1))) {
                lines.remove(i);
            }
        }

        int side = Math.max(lines.size(), across);
        boolean[] mask = new boolean[side * side];

        for (int i = 0; i < lines.size(); i++) {
            for (int j = 0; j < across; j++) {
                if (lines.get(i)[j]) {
                    mask[vertical ? i * side + j : j * side + i] = true;
                }
            }
        }

        return new SymbolMatcher.Drawing(mask, side).scoreTurned(sign.symbolId(), turns);
    }

    private static boolean[] crop(SealReader.Part ink, int width, int side) {
        boolean[] mask = new boolean[side * side];

        for (int pixel : ink.pixels()) {
            mask[(pixel / width - ink.minV()) * side + pixel % width - ink.minU()] = true;
        }

        return mask;
    }

    private static SealReader.Part join(List<SealReader.Part> parts) {
        int[] pixels = parts.stream().flatMapToInt(p -> Arrays.stream(p.pixels())).toArray();
        return new SealReader.Part(
            pixels,
            parts.stream().mapToInt(SealReader.Part::minU).min().orElseThrow(),
            parts.stream().mapToInt(SealReader.Part::minV).min().orElseThrow(),
            parts.stream().mapToInt(SealReader.Part::maxU).max().orElseThrow(),
            parts.stream().mapToInt(SealReader.Part::maxV).max().orElseThrow()
        );
    }

    private static int gap(SealReader.Part a, SealReader.Part b, int width, int limit) {
        int boxGap = Math.max(Math.max(a.minU() - b.maxU(), b.minU() - a.maxU()), Math.max(a.minV() - b.maxV(), b.minV() - a.maxV()));
        if (boxGap > limit) {
            return boxGap;
        }

        int best = Integer.MAX_VALUE;

        for (int p : a.pixels()) {
            for (int q : b.pixels()) {
                best = Math.min(best, Math.max(Math.abs(p % width - q % width), Math.abs(p / width - q / width)));
            }
        }

        return best;
    }

    private static List<SealReader.Part> parts(boolean[] ink, int width, int height) {
        List<SealReader.Part> parts = new ArrayList<>();
        boolean[] seen = new boolean[ink.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int start = 0; start < ink.length; start++) {
            if (ink[start] && !seen[start]) {
                List<Integer> pixels = new ArrayList<>();
                int minU = width;
                int minV = height;
                int maxU = 0;
                int maxV = 0;
                seen[start] = true;
                queue.add(start);

                while (!queue.isEmpty()) {
                    int pixel = queue.remove();
                    pixels.add(pixel);
                    int u = pixel % width;
                    int v = pixel / width;
                    minU = Math.min(minU, u);
                    maxU = Math.max(maxU, u);
                    minV = Math.min(minV, v);
                    maxV = Math.max(maxV, v);

                    for (int nv = Math.max(0, v - 1); nv <= Math.min(height - 1, v + 1); nv++) {
                        for (int nu = Math.max(0, u - 1); nu <= Math.min(width - 1, u + 1); nu++) {
                            int next = nv * width + nu;
                            if (ink[next] && !seen[next]) {
                                seen[next] = true;
                                queue.add(next);
                            }
                        }
                    }
                }

                parts.add(new SealReader.Part(pixels.stream().mapToInt(Integer::intValue).toArray(), minU, minV, maxU, maxV));
            }
        }

        return parts;
    }

    private static int[] depthFromOutside(SealReader.Part part, int width) {
        int w = part.width();
        int h = part.height();
        int outerW = w + 2;
        int unknown = -2;
        int[] depth = new int[outerW * (h + 2)];
        Arrays.fill(depth, -1);

        for (int pixel : part.pixels()) {
            depth[(pixel / width - part.minV() + 1) * outerW + pixel % width - part.minU() + 1] = unknown;
        }

        ArrayDeque<Integer> queue = new ArrayDeque<>();
        List<Integer> outside = new ArrayList<>();
        queue.add(0);
        depth[0] = 0;

        while (!queue.isEmpty()) {
            int cell = queue.remove();
            outside.add(cell);

            for (int side = 0; side < 4; side++) {
                int nu = cell % outerW + (side == 0 ? 1 : (side == 1 ? -1 : 0));
                int nv = cell / outerW + (side == 2 ? 1 : (side == 3 ? -1 : 0));
                int next = nv * outerW + nu;
                if (nu >= 0 && nv >= 0 && nu < outerW && nv < h + 2 && depth[next] == -1) {
                    depth[next] = 0;
                    queue.add(next);
                }
            }
        }

        queue.addAll(outside);

        while (!queue.isEmpty()) {
            int cell = queue.remove();

            for (int nv = Math.max(0, cell / outerW - 1); nv <= Math.min(h + 1, cell / outerW + 1); nv++) {
                for (int nu = Math.max(0, cell % outerW - 1); nu <= Math.min(outerW - 1, cell % outerW + 1); nu++) {
                    int next = nv * outerW + nu;
                    if (depth[next] == unknown) {
                        depth[next] = Math.max(0, depth[cell]) + 1;
                        queue.add(next);
                    }
                }
            }
        }

        int[] result = new int[w * h];

        for (int v = 0; v < h; v++) {
            System.arraycopy(depth, (v + 1) * outerW + 1, result, v * w, w);
        }

        return result;
    }

    private static int thickness(int[] depth) {
        int[] counts = new int[Arrays.stream(depth).max().orElse(0) + 2];

        for (int d : depth) {
            if (d > 0) {
                counts[d]++;
            }
        }

        int thickness = 1;

        while (counts[thickness + 1] > counts[1] / 2) {
            thickness++;
        }

        return thickness;
    }

    private record Candidate(@Nullable SpellElement element, @Nullable SpellSign sign, int turns) {
        private String symbolId() {
            return this.sign == null ? this.element.symbolId() : this.sign.symbolId();
        }

        private SealReader.Reading read(SealReader.Part ink, double score) {
            if (this.sign == null) {
                return new SealReader.Reading(score, this.element, null, ink);
            }

            int way = this.sign.pointsDown() ? this.turns + 2 : this.turns;
            int dirU = new int[]{0, 1, 0, -1}[way % 4];
            int dirV = new int[]{-1, 0, 1, 0}[way % 4];
            return new SealReader.Reading(
                score, null, new Seal.Sign(this.sign, ink.centerU(), ink.centerV(), dirU, dirV, dirU == 0 ? ink.height() : ink.width(), score), ink
            );
        }
    }

    private record Part(int[] pixels, int minU, int minV, int maxU, int maxV) {
        int width() {
            return this.maxU - this.minU + 1;
        }

        int height() {
            return this.maxV - this.minV + 1;
        }

        double centerU() {
            return (this.minU + this.maxU + 1) / 2.0;
        }

        double centerV() {
            return (this.minV + this.maxV + 1) / 2.0;
        }
    }

    private record Reading(double score, @Nullable SpellElement element, Seal.@Nullable Sign sign, SealReader.Part ink) {
    }

    private record Split(double worth, List<SealReader.Reading> readings) {
    }
}
