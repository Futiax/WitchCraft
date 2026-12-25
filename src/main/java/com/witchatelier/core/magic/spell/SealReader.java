package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.core.magic.SymbolMatcher.Copy;
import com.witchatelier.core.magic.SymbolMatcher.Drawing;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

public final class SealReader {
    private static final int MIN_RING = 12;
    private static final double MIN_ENCLOSED = 0.6;
    private static final double MIN_SCORE = 55.0;
    private static final double SURE_SCORE = 88.0;
    private static final double CERTAIN_SCORE = 97.0;
    private static final double CERTAIN_COPY = 92.0;
    private static final int FACINGS = 72;
    private static final int MIN_ASKEW = 3080;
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
    private static final int MIN_NESTED = 16;
    private static final int DIRECTIONS = 64;
    private static final double MIN_ARC = 0.12;
    private static final double MIN_SURROUNDED = 0.6;
    private static final double SIGN_ADVANTAGE = 5.0;
    private static final int OUTSIDE = 0;
    private static final int INSIDE = -1;
    private static final List<SealReader.Candidate> CANDIDATES = Stream.concat(
            Arrays.stream(SpellElement.values()).flatMap(e -> IntStream.range(0, 4).mapToObj(turns -> new SealReader.Candidate(e, null, turns * 27720))),
            Arrays.stream(SpellSign.values()).flatMap(s -> IntStream.range(0, 4).mapToObj(turns -> new SealReader.Candidate(null, s, turns * 27720)))
        )
        .toList();

    private SealReader() {
    }

    public static List<Seal> read(boolean[] ink, int width, int height) {
        return find(ink, width, height).stream().filter(found -> !found.waiting()).map(SealReader.Found::seal).toList();
    }

    public static List<SealReader.Found> find(boolean[] ink, int width, int height) {
        List<SealReader.Part> parts = parts(ink, width, height);
        parts.sort(Comparator.<SealReader.Part>comparingInt(p -> p.width() * p.height()).reversed());
        Map<SealReader.Part, List<SealReader.Found>> seals = new LinkedHashMap<>();
        List<SealReader.Part> loose = new ArrayList<>();
        boolean[] taken = new boolean[ink.length];

        for (SealReader.Part part : parts) {
            if (!taken[part.pixels()[0]]) {
                List<SealReader.Found> found = List.of();
                if (Math.min(part.width(), part.height()) >= 12) {
                    SealReader.Ring ring = SealReader.Ring.of(part, width);

                    for (int i = 0; i < ring.inner().length; i++) {
                        taken[(part.minV() + i / part.width()) * width + part.minU() + i % part.width()] |= ring.inner()[i];
                    }

                    found = readLine(ring, ink, width);
                }

                if (found.isEmpty()) {
                    loose.add(part);
                } else {
                    seals.put(part, found);
                }
            }
        }

        List<SealReader.Found> all = new ArrayList<>();
        seals.forEach((partx, foundx) -> {
            boolean waiting = isSurrounded(partx, loose, width);
            foundx.forEach(f -> all.add(new SealReader.Found(f.seal(), f.around(), waiting)));
        });
        return all;
    }

    private static List<SealReader.Found> readLine(SealReader.Ring line, boolean[] ink, int width) {
        List<SealReader.Found> linked = readLinked(line, ink, width);
        return linked.stream().filter(f -> f.seal().linked() > 0).count() <= 1L && line.isPlain() ? readRing(line, ink, width) : linked;
    }

    private static List<SealReader.Found> readLinked(SealReader.Ring line, boolean[] ink, int width) {
        SealReader.Part part = line.part();
        List<SealReader.Ring> rings = new ArrayList<>();

        for (SealReader.Part hole : holes(line)) {
            if (Math.min(hole.width(), hole.height()) >= 14 && !rings.stream().anyMatch(r -> r.covers(toDrawing(hole.pixels()[0], part, width), width))) {
                SealReader.Ring ring = SealReader.Ring.of(edge(hole, line, width), width);
                if (ring.isPlain()) {
                    rings.add(ring);
                }
            }
        }

        if (!rings.isEmpty() && (rings.size() != 1 || !line.isPlain())) {
            List<SealReader.Found> all = new ArrayList<>();

            for (SealReader.Ring ring : rings) {
                List<SealReader.Found> found = readRing(ring, ink, width);
                if (found.stream().anyMatch(f -> f.seal().element() != null)) {
                    all.addAll(found);
                }
            }

            double score = all.stream().mapToDouble(f -> f.seal().sigilScore()).max().orElse(0.0);
            if (score != 0.0 && !(symbolScore(line, ink, width) >= score)) {
                List<Seal> direct = all.stream().filter(f -> f.around().length == 0 && f.seal().element() != null).map(SealReader.Found::seal).toList();
                return all.stream()
                    .map(
                        f -> {
                            int alike = f.around().length > 0 ? 0 : (int)direct.stream().filter(s -> s.element() == f.seal().element()).count();
                            int[] around = direct.size() < 2
                                ? f.around()
                                : IntStream.concat(Arrays.stream(f.around()), Arrays.stream(part.pixels())).distinct().toArray();
                            return new SealReader.Found(f.seal().linkedTo(alike), around, false);
                        }
                    )
                    .toList();
            } else {
                return List.of();
            }
        } else {
            return List.of();
        }
    }

    private static List<SealReader.Part> holes(SealReader.Ring line) {
        int w = line.part().width();
        int h = line.part().height();
        List<SealReader.Part> holes = new ArrayList<>();
        boolean[] seen = new boolean[line.depth().length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int start = 0; start < seen.length; start++) {
            if (!seen[start] && line.depth()[start] == -1) {
                List<Integer> cells = new ArrayList<>();
                seen[start] = true;
                queue.add(start);

                while (!queue.isEmpty()) {
                    int cell = queue.remove();
                    cells.add(cell);

                    for (int side = 0; side < 4; side++) {
                        int u = cell % w + (side == 0 ? 1 : (side == 1 ? -1 : 0));
                        int v = cell / w + (side == 2 ? 1 : (side == 3 ? -1 : 0));
                        if (u >= 0 && v >= 0 && u < w && v < h && !seen[v * w + u] && line.depth()[v * w + u] == -1) {
                            seen[v * w + u] = true;
                            queue.add(v * w + u);
                        }
                    }
                }

                holes.add(bounded(cells.stream().mapToInt(Integer::intValue).toArray(), w));
            }
        }

        holes.sort(Comparator.<SealReader.Part>comparingInt(p -> p.pixels().length).reversed());
        return holes;
    }

    private static SealReader.Part edge(SealReader.Part hole, SealReader.Ring line, int width) {
        BitSet edge = new BitSet();

        for (int cell : hole.pixels()) {
            for (int i = 0; i < 9; i++) {
                int next = cell + (i / 3 - 1) * line.part().width() + i % 3 - 1;
                if (line.depth()[next] > 0) {
                    edge.set(next);
                }
            }
        }

        return bounded(edge.stream().map(cellx -> toDrawing(cellx, line.part(), width)).toArray(), width);
    }

    private static int toDrawing(int cell, SealReader.Part frame, int width) {
        return (cell / frame.width() + frame.minV()) * width + cell % frame.width() + frame.minU();
    }

    private static SealReader.Part bounded(int[] pixels, int width) {
        return new SealReader.Part(
            pixels,
            Arrays.stream(pixels).map(p -> p % width).min().orElseThrow(),
            Arrays.stream(pixels).map(p -> p / width).min().orElseThrow(),
            Arrays.stream(pixels).map(p -> p % width).max().orElseThrow(),
            Arrays.stream(pixels).map(p -> p / width).max().orElseThrow()
        );
    }

    private static boolean isSurrounded(SealReader.Part ring, List<SealReader.Part> loose, int width) {
        BitSet seen = new BitSet(64);

        for (SealReader.Part part : loose) {
            BitSet directions = new BitSet(64);

            for (int pixel : part.pixels()) {
                double du = pixel % width + 0.5 - ring.centerU();
                double dv = pixel / width + 0.5 - ring.centerV();
                directions.set(Math.floorMod((int)Math.floor(Math.atan2(dv, du) / (Math.PI * 2) * 64.0), 64));
            }

            if (directions.cardinality() >= 7.68) {
                seen.or(directions);
            }
        }

        return seen.cardinality() >= 38.4;
    }

    private static List<SealReader.Found> readRing(SealReader.Ring ring, boolean[] ink, int width) {
        SealReader.Part part = ring.part();
        boolean[] content = new boolean[ring.inner().length];

        for (int i = 0; i < content.length; i++) {
            content[i] = ring.inner()[i] && ink[(part.minV() + i / part.width()) * width + part.minU() + i % part.width()];
        }

        List<SealReader.Found> nested = nested(ring, content, ink, width);
        List<Integer> inside = new ArrayList<>();

        for (int i = 0; i < content.length; i++) {
            if (content[i]) {
                inside.add((part.minV() + i / part.width()) * width + part.minU() + i % part.width());
            }
        }

        List<SealReader.Part> symbols = parts(content, part.width(), part.height());
        symbols.removeIf(symbol -> symbol.pixels().length < 4 && ring.depth()[symbol.pixels()[0]] > 0);
        Seal seal = readContent(part, ring.thickness(), ring.depth(), symbols, inside.stream().mapToInt(Integer::intValue).toArray(), width, !nested.isEmpty());
        List<SealReader.Found> all = new ArrayList<>();
        if (seal.element() != null || nested.isEmpty() && !looksLikeSymbol(part, content, width)) {
            all.add(new SealReader.Found(seal, new int[0], false));
        }

        for (SealReader.Found found : nested) {
            boolean shared = seal.element() == null && !seal.signs().isEmpty() && found.seal().element() != null;
            all.add(
                new SealReader.Found(
                    shared ? found.seal().with(seal) : found.seal(),
                    IntStream.concat(Arrays.stream(seal.ring()), Arrays.stream(found.around())).toArray(),
                    false
                )
            );
        }

        return all;
    }

    private static List<SealReader.Found> nested(SealReader.Ring outer, boolean[] content, boolean[] ink, int width) {
        SealReader.Part frame = outer.part();
        List<SealReader.Part> parts = new ArrayList<>(parts(content, frame.width(), frame.height()));
        parts.removeIf(p -> Math.min(p.width(), p.height()) < 16);
        parts.sort(Comparator.<SealReader.Part>comparingInt(p -> p.width() * p.height()).reversed());
        List<SealReader.Found> nested = new ArrayList<>();

        for (SealReader.Part part : parts) {
            if (content[part.pixels()[0]]) {
                SealReader.Ring ring = SealReader.Ring.of(bounded(Arrays.stream(part.pixels()).map(p -> toDrawing(p, frame, width)).toArray(), width), width);
                List<SealReader.Found> found = readLine(ring, ink, width);
                double score = found.stream().filter(f -> f.seal().element() != null).mapToDouble(f -> f.seal().sigilScore()).max().orElse(0.0);
                if (score != 0.0 && !(symbolScore(ring, ink, width) >= score)) {
                    nested.addAll(found.stream().filter(f -> f.seal().element() != null).toList());

                    for (int i = 0; i < content.length; i++) {
                        content[i] &= !ring.covers(toDrawing(i, frame, width), width);
                    }
                }
            }
        }

        return nested;
    }

    private static double symbolScore(SealReader.Ring ring, boolean[] ink, int width) {
        SealReader.Part part = ring.part();
        int side = Math.max(part.width(), part.height());
        boolean[] mask = crop(part, width, side);

        for (int i = 0; i < ring.inner().length; i++) {
            mask[i / part.width() * side + i % part.width()] |= ring.inner()[i]
                && ink[(part.minV() + i / part.width()) * width + part.minU() + i % part.width()];
        }

        Drawing drawing = new Drawing(mask, side);
        Copy copy = drawing.turnedCopy(SymbolCatalog.allIds(), 0);
        if (copy != null && copy.score() >= 92.0) {
            return copy.score();
        }

        drawing.prepare();
        return SymbolCatalog.allIds()
            .parallelStream()
            .mapToDouble(id -> IntStream.range(0, 4).mapToDouble(turns -> drawing.scoreTurned(id, turns)).max().orElse(0.0))
            .max()
            .orElse(0.0);
    }

    private static boolean looksLikeSymbol(SealReader.Part ring, boolean[] content, int width) {
        int side = Math.max(ring.width(), ring.height());
        boolean[] mask = crop(ring, width, side);

        for (int i = 0; i < content.length; i++) {
            if (content[i]) {
                mask[i / ring.width() * side + i % ring.width()] = true;
            }
        }

        Drawing drawing = new Drawing(mask, side);

        for (SpellElement element : SpellElement.values()) {
            if (drawing.score(element.symbolId()) >= 55.0) {
                return true;
            }
        }

        Copy copy = drawing.turnedCopy(SymbolCatalog.allIds(), 0);
        return copy != null && copy.score() >= 92.0;
    }

    private static Seal readContent(SealReader.Part ring, int thickness, int[] depth, List<SealReader.Part> content, int[] inside, int width, boolean holds) {
        double side = (ring.width() + ring.height()) / 2.0;
        SealReader.Part frame = new SealReader.Part(ring.pixels(), 0, 0, ring.width() - 1, ring.height() - 1);
        List<SealReader.Reading> readings = !content.isEmpty() && content.size() <= 160 ? split(content, frame, side, ring.width(), holds) : List.of();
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
            content.isEmpty(),
            1
        );
    }

    private static int scale(SealReader.Reading reading) {
        double size = Math.max(reading.ink().width(), reading.ink().height());
        int scale = 1;
        double closest = Double.MAX_VALUE;
        List<SymbolShapes.Pixels> versions = SymbolShapes.versions(reading.sign().type().symbolId());

        for (int i = 0; i < versions.size(); i++) {
            double difference = Math.abs(Math.log(size / Math.max(versions.get(i).width(), versions.get(i).height())));
            if (difference < closest) {
                closest = difference;
                scale = i + 1;
            }
        }

        return scale;
    }

    private static List<SealReader.Reading> split(List<SealReader.Part> parts, SealReader.Part ring, double side, int width, boolean holds) {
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
            best[i] = better(read(inks[i], ring, side, width, holds), new SealReader.Split(0.0, List.of()));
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
                    best[g] = better(read(ink, ring, side, width, holds), new SealReader.Split(worth, pieces));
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

    private static SealReader.@Nullable Reading read(SealReader.Part ink, SealReader.Part ring, double ringSide, int width, boolean holds) {
        int side = Math.max(ink.width(), ink.height());
        if (side >= 3 && !(side > 0.7 * ringSide)) {
            double distance = Math.hypot(ink.centerU() - ring.centerU(), ink.centerV() - ring.centerV()) / ringSide;
            Drawing drawing = new Drawing(crop(ink, width, side), side);
            List<SealReader.Candidate> candidates = CANDIDATES.stream().filter(c -> c.sign() == null ? holds || distance <= 0.16 : distance >= 0.14).toList();
            double[] scores = candidates.stream().mapToDouble(c -> drawing.copyScore(c.symbolId(), c.angle() / 27720)).toArray();
            if (Arrays.stream(scores).max().orElse(0.0) < 97.0) {
                Copy copy = drawing.turnedCopy(candidates.stream().map(SealReader.Candidate::symbolId).distinct().toList(), awayFromCenter(ink, ring));
                SealReader.Candidate copied = copy == null
                    ? null
                    : candidates.stream()
                        .filter(c -> c.symbolId().equals(copy.symbolId()))
                        .findFirst()
                        .map(c -> new SealReader.Candidate(c.element(), c.sign(), copy.angle()))
                        .orElseThrow();
                if (copied != null && copy.score() >= 92.0) {
                    return copied.read(ink, copy.score(), width);
                }

                Set<String> expected = candidates.stream().map(SealReader.Candidate::symbolId).collect(Collectors.toSet());
                if (SymbolCatalog.allIds()
                    .stream()
                    .filter(id -> !expected.contains(id))
                    .anyMatch(id -> IntStream.range(0, 4).anyMatch(turns -> drawing.copyScore(id, turns) >= 97.0))) {
                    return new SealReader.Reading(97.0, null, null, ink);
                }

                drawing.prepare();
                candidates = Stream.of(candidates.stream(), facingCenter(ink, ring, ringSide), Stream.ofNullable(copied))
                    .flatMap(c -> (Stream<? extends SealReader.Candidate>)c)
                    .toList();
                scores = candidates.parallelStream()
                    .mapToDouble(
                        c -> {
                            double scorex = c == copied ? copy.score() : drawing.scoreAt(c.symbolId(), c.angle(), 55.0);
                            return c.sign() != null && c.sign().stretches() && scorex < 90.0 && Turn.isQuarter(c.angle())
                                ? Math.max(scorex, scoreShortened(ink, width, c.sign(), c.angle() / 27720))
                                : scorex;
                        }
                    )
                    .toArray();
            }

            int best = -1;
            double bestScore = 55.0;

            for (int i = 0; i < scores.length; i++) {
                double score = candidates.get(i).sign() == null && distance > 0.16 ? scores[i] - 5.0 : scores[i];
                if (score > bestScore) {
                    bestScore = score;
                    best = i;
                }
            }

            double limit = bestScore;
            double other = limit >= 88.0 ? 0.0 : POWERLESS.stream().mapToDouble(drawing::score).max().orElse(0.0);
            if (other > limit) {
                return new SealReader.Reading(other, null, null, ink);
            } else {
                return best < 0 ? null : candidates.get(best).read(ink, limit, width);
            }
        } else {
            return null;
        }
    }

    private static int awayFromCenter(SealReader.Part ink, SealReader.Part ring) {
        double angle = Math.atan2(ink.centerU() - ring.centerU(), ring.centerV() - ink.centerV());
        return Turn.wrap((int)Math.round(angle / (Math.PI * 2) * 72.0) * 1540);
    }

    private static Stream<SealReader.Candidate> facingCenter(SealReader.Part ink, SealReader.Part ring, double ringSide) {
        double du = ink.centerU() - ring.centerU();
        double dv = ink.centerV() - ring.centerV();
        int angle = awayFromCenter(ink, ring);
        int askew = angle % 27720;
        return !(Math.hypot(du, dv) < 0.14 * ringSide) && Math.min(askew, 27720 - askew) >= 3080
            ? Arrays.stream(SpellSign.values())
                .flatMap(s -> IntStream.range(0, 4).mapToObj(q -> new SealReader.Candidate(null, s, Turn.wrap(angle + q * 27720))))
            : Stream.empty();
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

        return new Drawing(mask, side).scoreTurned(sign.symbolId(), turns);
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

    private record Candidate(@Nullable SpellElement element, @Nullable SpellSign sign, int angle) {
        private String symbolId() {
            return this.sign == null ? this.element.symbolId() : this.sign.symbolId();
        }

        private SealReader.Reading read(SealReader.Part ink, double score, int width) {
            if (this.sign == null) {
                return new SealReader.Reading(score, this.element, null, ink);
            }

            int way = this.sign.pointsDown() ? this.angle + 55440 : this.angle;
            double dirU = Turn.u(way);
            double dirV = Turn.v(way);
            return new SealReader.Reading(
                score,
                null,
                new Seal.Sign(
                    this.sign,
                    ink.centerU(),
                    ink.centerV(),
                    dirU,
                    dirV,
                    dirU == 0.0 ? ink.height() : (dirV == 0.0 ? ink.width() : length(ink, dirU, dirV, width)),
                    score
                ),
                ink
            );
        }

        private static double length(SealReader.Part ink, double dirU, double dirV, int width) {
            double[] along = Arrays.stream(ink.pixels()).mapToDouble(p -> p % width * dirU + p / width * dirV).toArray();
            return Arrays.stream(along).max().orElse(0.0) - Arrays.stream(along).min().orElse(0.0) + 1.0;
        }
    }

    public record Found(Seal seal, int[] around, boolean waiting) {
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

    private record Ring(SealReader.Part part, int[] depth, int thickness, boolean[] inner, int area) {
        private static SealReader.Ring of(SealReader.Part part, int width) {
            int[] depth = SealReader.depthFromOutside(part, width);
            int thickness = SealReader.thickness(depth);
            boolean[] inner = new boolean[depth.length];
            int area = 0;

            for (int i = 0; i < depth.length; i++) {
                inner[i] = depth[i] == -1 || depth[i] > thickness;
                area += inner[i] ? 1 : 0;
            }

            return new SealReader.Ring(part, depth, thickness, inner, area);
        }

        private boolean isPlain() {
            return this.area >= 0.6 * this.part.width() * this.part.height();
        }

        private boolean covers(int pixel, int width) {
            int u = pixel % width - this.part.minU();
            int v = pixel / width - this.part.minV();
            return u >= 0 && v >= 0 && u < this.part.width() && v < this.part.height() && this.depth[v * this.part.width() + u] != 0;
        }
    }

    private record Split(double worth, List<SealReader.Reading> readings) {
    }
}
