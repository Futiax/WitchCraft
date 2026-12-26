package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolMatcher;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.Turn;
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

/**
 * Finds the closed rings of a drawing, round or square, and reads the sigil and signs inside them.
 * Seals inside another ring only work once that one is closed too, and those linked by a stroke strengthen each other.
 */
public final class SealReader {
    /** Smallest ring side, in pixels: anything smaller is a loop of some symbol. */
    private static final int MIN_RING = 12;
    /** Share of its bounding box a ring must enclose: about 0.78 for a circle, 0.5 for a triangle. */
    private static final double MIN_ENCLOSED = 0.6;
    /** Below this, a drawing is not taken for the symbol. */
    private static final double MIN_SCORE = 55.0;
    /** From this score on, there is no doubt about which symbol it is. */
    private static final double SURE_SCORE = 88.0;
    /** No need to look any further. */
    private static final double CERTAIN_SCORE = 97.0;
    /** Same for a copy of the pixel art turned askew. */
    private static final double CERTAIN_COPY = 92.0;
    /** Precision to which a sign is taken to face the center: five degrees. */
    private static final int FACINGS = 72;
    private static final int MIN_ASKEW = Turn.FULL / 36;
    /** Symbols of the codex that do nothing in a seal: they must not be taken for others. */
    private static final List<String> POWERLESS = SymbolCatalog.allIds().stream()
            .filter(id -> SpellElement.DRAWN.stream().noneMatch(e -> e.symbolId().equals(id)))
            .filter(id -> Arrays.stream(SpellSign.values()).noneMatch(s -> s.symbolId().equals(id)))
            .toList();
    /** Distance to the center, relative to the ring: sigils are drawn within the first one, signs beyond the second. */
    private static final double SIGIL_ZONE = 0.16;
    private static final double SIGN_ZONE = 0.14;
    /** Largest gap between two parts of a symbol, and largest symbol, relative to the ring. */
    private static final double MAX_GAP = 0.16;
    private static final double MAX_SYMBOL = 0.7;
    /** More separate parts than any real seal: a scribble. */
    private static final int MAX_PARTS = 160;
    /** Smallest bit of ink against the ring that may be part of a symbol. */
    private static final int MIN_ATTACHED = 4;
    /** Smallest side of a ring inside another one. */
    private static final int MIN_NESTED = 16;
    /** To tell how much of a seal's surroundings an unfinished ring takes: shares of the directions seen from the seal. */
    private static final int DIRECTIONS = 64;
    private static final double MIN_ARC = 0.12;
    private static final double MIN_SURROUNDED = 0.6;
    private static final double SIGN_ADVANTAGE = 5.0;
    private static final int OUTSIDE = 0;
    private static final int INSIDE = -1;

    private SealReader() {
    }

    /** Connected ink and its bounds. */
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

    /** What a group of parts was read as: an element, a sign, or neither for a symbol that does nothing. */
    private record Reading(double score, @Nullable SpellElement element, Seal.@Nullable Sign sign, Part ink) {
    }

    /** Something a drawing may be. A sigil may be turned any way; it matters for a sign. */
    private record Candidate(@Nullable SpellElement element, @Nullable SpellSign sign, int angle, boolean mirrored) {
        private Candidate(@Nullable SpellElement element, @Nullable SpellSign sign, int angle) {
            this(element, sign, angle, false);
        }

        private String symbolId() {
            return this.mirrored ? SymbolShapes.MIRRORED_EXPANSION : this.sign == null ? this.element.symbolId() : this.sign.symbolId();
        }

        private Reading read(Part ink, double score, int width) {
            if (this.sign == null) {
                return new Reading(score, this.element, null, ink);
            }
            // Expansion looks the same however it is turned: what matters is where its corners are
            int way = this.sign == SpellSign.EXPANSION ? this.mirrored ? 2 * Turn.QUARTER : 0 : this.sign.pointsDown() ? this.angle + 2 * Turn.QUARTER : this.angle;
            double dirU = Turn.u(way);
            double dirV = Turn.v(way);
            return new Reading(score, null, new Seal.Sign(this.sign, ink.centerU(), ink.centerV(), dirU, dirV,
                    dirU == 0.0 ? ink.height() : dirV == 0.0 ? ink.width() : length(ink, dirU, dirV, width), score), ink);
        }

        private static double length(Part ink, double dirU, double dirV, int width) {
            double[] along = Arrays.stream(ink.pixels()).mapToDouble(p -> p % width * dirU + p / width * dirV).toArray();
            return Arrays.stream(along).max().orElse(0.0) - Arrays.stream(along).min().orElse(0.0) + 1.0;
        }
    }

    private static final List<Candidate> CANDIDATES = Stream.of(
            SpellElement.DRAWN.stream().flatMap(e -> IntStream.range(0, 4).mapToObj(turns -> new Candidate(e, null, turns * Turn.QUARTER))),
            Arrays.stream(SpellSign.values()).flatMap(s -> IntStream.range(0, 4).mapToObj(turns -> new Candidate(null, s, turns * Turn.QUARTER))),
            Stream.of(new Candidate(null, SpellSign.EXPANSION, 0, true))).flatMap(c -> c).toList();

    /** Signs that may be drawn around the sigil itself. */
    private static final List<Candidate> AROUND = CANDIDATES.stream().filter(c -> c.sign() != null && c.sign().surrounds()).toList();
    /** Parts that a sigil and a sign around it are made of, at most. */
    private static final int MAX_WORN = 13;
    /** Share of the ink that is clearly some symbol, from which on there is nothing left to look for. */
    private static final double CLEAR = 0.8;
    private static final double CLEAR_SCORE = 80.0;
    /** Same as {@link #MIN_SCORE}, for a sign around the sigil: several signs side by side go around it as well. */
    private static final double MIN_WORN = 75.0;

    /** Best way to split a group of parts into symbols; {@code worth} is the ink read, weighted by its score. */
    private record Split(double worth, List<Reading> readings) {
    }

    /**
     * A seal, and what keeps it from working on its own.
     *
     * @param around  other ink it needs whole: closed rings around it, seals it is linked to and the stroke in between
     * @param waiting whether a ring around it is still open
     */
    public record Found(Seal seal, int[] around, boolean waiting) {
    }

    /** A line around something. {@code inner} covers its bounding box: what lies behind the line. */
    private record Ring(Part part, int[] depth, int thickness, boolean[] inner, int area) {
        private static Ring of(Part part, int width) {
            int[] depth = depthFromOutside(part, width);
            int thickness = SealReader.thickness(depth);
            boolean[] inner = new boolean[depth.length];
            int area = 0;
            for (int i = 0; i < depth.length; i++) {
                inner[i] = depth[i] == INSIDE || depth[i] > thickness;
                area += inner[i] ? 1 : 0;
            }
            return new Ring(part, depth, thickness, inner, area);
        }

        /** Whether it is round or square enough, rather than several rings or a ring and something else. */
        private boolean isPlain() {
            return this.area >= MIN_ENCLOSED * this.part.width() * this.part.height();
        }

        /** Whether a pixel of the drawing is part of the line, or behind it. */
        private boolean covers(int pixel, int width) {
            int u = pixel % width - this.part.minU();
            int v = pixel / width - this.part.minV();
            return u >= 0 && v >= 0 && u < this.part.width() && v < this.part.height() && this.depth[v * this.part.width() + u] != OUTSIDE;
        }
    }

    /**
     * The seals that work.
     *
     * @param ink row-major mask, u to the right and v down
     */
    public static List<Seal> read(boolean[] ink, int width, int height) {
        return find(ink, width, height).stream().filter(found -> !found.waiting()).map(Found::seal).toList();
    }

    /** All closed seals, those inside another ring included. A ring that only holds other seals is not one itself. */
    public static List<Found> find(boolean[] ink, int width, int height) {
        List<Part> parts = parts(ink, width, height);
        parts.sort(Comparator.comparingInt((Part p) -> p.width() * p.height()).reversed());
        Map<Part, List<Found>> seals = new LinkedHashMap<>();
        List<Part> loose = new ArrayList<>();
        boolean[] taken = new boolean[ink.length];
        for (Part part : parts) {
            if (taken[part.pixels()[0]]) {
                continue;
            }
            List<Found> found = List.of();
            if (Math.min(part.width(), part.height()) >= MIN_RING) {
                Ring ring = Ring.of(part, width);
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
        List<Found> all = new ArrayList<>();
        seals.forEach((part, found) -> {
            boolean waiting = isSurrounded(part, loose, width);
            found.forEach(f -> all.add(new Found(f.seal(), f.around(), waiting)));
        });
        return all;
    }

    /** What one connected line makes: a ring and all it holds, or several rings linked by strokes. */
    private static List<Found> readLine(Ring line, boolean[] ink, int width) {
        List<Found> linked = readLinked(line, ink, width);
        return linked.stream().filter(f -> f.seal().linked() > 0).count() > 1 || !line.isPlain() ? linked : readRing(line, ink, width);
    }

    /** The seals of a line that goes round several places. Those of the same element strengthen each other. */
    private static List<Found> readLinked(Ring line, boolean[] ink, int width) {
        Part part = line.part();
        List<Ring> rings = new ArrayList<>();
        for (Part hole : holes(line)) {
            if (Math.min(hole.width(), hole.height()) < MIN_NESTED - 2 || rings.stream().anyMatch(r -> r.covers(toDrawing(hole.pixels()[0], part, width), width))) {
                continue;
            }
            Ring ring = Ring.of(edge(hole, line, width), width);
            if (ring.isPlain()) {
                rings.add(ring);
            }
        }
        if (rings.isEmpty() || rings.size() == 1 && line.isPlain()) {
            return List.of();
        }
        List<Found> all = new ArrayList<>();
        for (Ring ring : rings) {
            List<Found> found = readRing(ring, ink, width);
            if (found.stream().anyMatch(f -> f.seal().hasSigil())) {
                all.addAll(found);
            }
        }
        double score = all.stream().mapToDouble(f -> f.seal().sigilScore()).max().orElse(0.0);
        // Large symbols may go round several places too
        if (score == 0.0 || symbolScore(line, ink, width) >= score) {
            return List.of();
        }
        List<Seal> direct = all.stream().filter(f -> f.around().length == 0 && f.seal().hasSigil()).map(Found::seal).toList();
        return all.stream().map(f -> {
            int alike = f.around().length > 0 ? 0 : (int) direct.stream().filter(s -> s.element() == f.seal().element()).count();
            int[] around = direct.size() < 2 ? f.around() : IntStream.concat(Arrays.stream(f.around()), Arrays.stream(part.pixels())).distinct().toArray();
            return new Found(f.seal().linkedTo(alike), around, false);
        }).toList();
    }

    /** The separate places a line goes round, largest first, in coordinates relative to its bounding box. */
    private static List<Part> holes(Ring line) {
        int w = line.part().width();
        int h = line.part().height();
        List<Part> holes = new ArrayList<>();
        boolean[] seen = new boolean[line.depth().length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < seen.length; start++) {
            if (seen[start] || line.depth()[start] != INSIDE) {
                continue;
            }
            List<Integer> cells = new ArrayList<>();
            seen[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int cell = queue.remove();
                cells.add(cell);
                for (int side = 0; side < 4; side++) {
                    int u = cell % w + (side == 0 ? 1 : side == 1 ? -1 : 0);
                    int v = cell / w + (side == 2 ? 1 : side == 3 ? -1 : 0);
                    if (u >= 0 && v >= 0 && u < w && v < h && !seen[v * w + u] && line.depth()[v * w + u] == INSIDE) {
                        seen[v * w + u] = true;
                        queue.add(v * w + u);
                    }
                }
            }
            holes.add(bounded(cells.stream().mapToInt(Integer::intValue).toArray(), w));
        }
        holes.sort(Comparator.comparingInt((Part p) -> p.pixels().length).reversed());
        return holes;
    }

    /** The ink right around a hole, in coordinates of the drawing. */
    private static Part edge(Part hole, Ring line, int width) {
        BitSet edge = new BitSet();
        for (int cell : hole.pixels()) {
            // A hole never touches the bounding box: the line is in between
            for (int i = 0; i < 9; i++) {
                int next = cell + (i / 3 - 1) * line.part().width() + i % 3 - 1;
                // Across a diagonal step of the line, it may be blank
                if (line.depth()[next] > 0) {
                    edge.set(next);
                }
            }
        }
        return bounded(edge.stream().map(cell -> toDrawing(cell, line.part(), width)).toArray(), width);
    }

    private static int toDrawing(int cell, Part frame, int width) {
        return (cell / frame.width() + frame.minV()) * width + cell % frame.width() + frame.minU();
    }

    private static Part bounded(int[] pixels, int width) {
        return new Part(pixels,
                Arrays.stream(pixels).map(p -> p % width).min().orElseThrow(), Arrays.stream(pixels).map(p -> p / width).min().orElseThrow(),
                Arrays.stream(pixels).map(p -> p % width).max().orElseThrow(), Arrays.stream(pixels).map(p -> p / width).max().orElseThrow());
    }

    /** Whether most of a ring, not closed yet, stands around this one. */
    private static boolean isSurrounded(Part ring, List<Part> loose, int width) {
        BitSet seen = new BitSet(DIRECTIONS);
        for (Part part : loose) {
            BitSet directions = new BitSet(DIRECTIONS);
            for (int pixel : part.pixels()) {
                double du = pixel % width + 0.5 - ring.centerU();
                double dv = pixel / width + 0.5 - ring.centerV();
                directions.set(Math.floorMod((int) Math.floor(Math.atan2(dv, du) / (2.0 * Math.PI) * DIRECTIONS), DIRECTIONS));
            }
            // Symbols and scribbles nearby do not count
            if (directions.cardinality() >= MIN_ARC * DIRECTIONS) {
                seen.or(directions);
            }
        }
        return seen.cardinality() >= MIN_SURROUNDED * DIRECTIONS;
    }

    /** The seal of a ring and those nested in it; none if it is only the outline of a symbol. */
    private static List<Found> readRing(Ring ring, boolean[] ink, int width) {
        Part part = ring.part();
        boolean[] content = new boolean[ring.inner().length];
        for (int i = 0; i < content.length; i++) {
            content[i] = ring.inner()[i] && ink[(part.minV() + i / part.width()) * width + part.minU() + i % part.width()];
        }
        List<Found> nested = nested(ring, content, ink, width);
        List<Integer> inside = new ArrayList<>();
        for (int i = 0; i < content.length; i++) {
            if (content[i]) {
                inside.add((part.minV() + i / part.width()) * width + part.minU() + i % part.width());
            }
        }
        List<Part> symbols = parts(content, part.width(), part.height());
        // Bumps left along a hand drawn ring
        symbols.removeIf(symbol -> symbol.pixels().length < MIN_ATTACHED && ring.depth()[symbol.pixels()[0]] > 0);
        Seal seal = readContent(part, ring.thickness(), ring.depth(), symbols, inside.stream().mapToInt(Integer::intValue).toArray(), width, !nested.isEmpty());
        List<Found> all = new ArrayList<>();
        // Some symbols are closed shapes too: alone on a wall, they are practice, not a seal
        if (seal.hasSigil() || nested.isEmpty() && !isPractice(ring, seal, content, ink, width)) {
            all.add(new Found(seal, new int[0], false));
        }
        for (Found found : nested) {
            // Signs around a seal, without a sigil of their own, add to it
            boolean shared = !seal.hasSigil() && !seal.signs().isEmpty() && found.seal().hasSigil();
            all.add(new Found(shared ? found.seal().with(seal) : found.seal(), IntStream.concat(Arrays.stream(seal.ring()), Arrays.stream(found.around())).toArray(), false));
        }
        return all;
    }

    /** Reads the seals drawn inside a ring, and takes them out of its content. */
    private static List<Found> nested(Ring outer, boolean[] content, boolean[] ink, int width) {
        Part frame = outer.part();
        List<Part> parts = new ArrayList<>(parts(content, frame.width(), frame.height()));
        parts.removeIf(p -> Math.min(p.width(), p.height()) < MIN_NESTED);
        parts.sort(Comparator.comparingInt((Part p) -> p.width() * p.height()).reversed());
        List<Found> nested = new ArrayList<>();
        for (Part part : parts) {
            if (!content[part.pixels()[0]]) {
                continue;
            }
            Ring ring = Ring.of(bounded(Arrays.stream(part.pixels()).map(p -> toDrawing(p, frame, width)).toArray(), width), width);
            if (isWorn(ring.part(), width)) {
                continue;
            }
            List<Found> found = readLine(ring, ink, width);
            double score = found.stream().filter(f -> f.seal().hasSigil()).mapToDouble(f -> f.seal().sigilScore()).max().orElse(0.0);
            // Many symbols have a closed outline with something in it
            if (score == 0.0 || symbolScore(ring, ink, width) >= score) {
                continue;
            }
            // Only what stands in the middle may be the heart of a flower
            double off = Math.hypot(part.centerU() - frame.width() / 2.0, part.centerV() - frame.height() / 2.0);
            if (off <= SIGIL_ZONE * frame.width() && figures(content, frame, width)) {
                break;
            }
            nested.addAll(found.stream().filter(f -> f.seal().hasSigil()).toList());
            for (int i = 0; i < content.length; i++) {
                content[i] &= !ring.covers(toDrawing(i, frame, width), width);
            }
        }
        return nested;
    }

    /** Whether a flower goes around the sigil: its heart is a closed line, but no ring. */
    private static boolean figures(boolean[] content, Part ring, int width) {
        List<Part> parts = parts(content, ring.width(), ring.height());
        Part frame = new Part(ring.pixels(), 0, 0, ring.width() - 1, ring.height() - 1);
        Worn worn = parts.size() > MAX_PARTS ? null : worn(outwards(parts, frame, ring.width()), frame, (ring.width() + ring.height()) / 2.0, ring.width());
        return worn != null && worn.sign().sign().type().figure() != null;
    }

    /** Whether a closed line is a sign with the sigil in it, rather than a ring. */
    private static boolean isWorn(Part line, int width) {
        int side = Math.max(line.width(), line.height());
        // A plain ring has less ink than a sign that goes to and fro on its way
        if (line.pixels().length < 1.4 * Math.PI * side) {
            return false;
        }
        SymbolMatcher.Drawing drawing = new SymbolMatcher.Drawing(crop(line, width, side), side);
        return AROUND.stream().anyMatch(c -> drawing.copyScore(c.symbolId(), c.angle() / Turn.QUARTER) >= CERTAIN_COPY
                || drawing.scoreAt(c.symbolId(), c.angle(), MIN_WORN) > MIN_WORN);
    }

    /** How much a ring and its content look like a single symbol. */
    private static double symbolScore(Ring ring, boolean[] ink, int width) {
        Part part = ring.part();
        int side = Math.max(part.width(), part.height());
        boolean[] mask = crop(part, width, side);
        for (int i = 0; i < ring.inner().length; i++) {
            mask[i / part.width() * side + i % part.width()] |= ring.inner()[i] && ink[(part.minV() + i / part.width()) * width + part.minU() + i % part.width()];
        }
        SymbolMatcher.Drawing drawing = new SymbolMatcher.Drawing(mask, side);
        SymbolMatcher.Copy copy = drawing.turnedCopy(SymbolCatalog.allIds(), 0);
        if (copy != null && copy.score() >= CERTAIN_COPY) {
            return copy.score();
        }
        drawing.prepare();
        return SymbolCatalog.allIds().parallelStream()
                .mapToDouble(id -> IntStream.range(0, 4).mapToDouble(turns -> drawing.scoreTurned(id, turns)).max().orElse(0.0)).max().orElse(0.0);
    }

    /** Whether a ring without a sigil is only the outline of a symbol, rather than a ring of clear signs. */
    private static boolean isPractice(Ring ring, Seal seal, boolean[] content, boolean[] ink, int width) {
        if (!looksLikeSymbol(ring.part(), content, width)) {
            return false;
        }
        double clear = seal.element() == null ? 0.0 : seal.signs().stream().mapToDouble(Seal.Sign::score).average().orElse(0.0);
        return symbolScore(ring, ink, width) >= clear;
    }

    private static boolean looksLikeSymbol(Part ring, boolean[] content, int width) {
        int side = Math.max(ring.width(), ring.height());
        boolean[] mask = crop(ring, width, side);
        for (int i = 0; i < content.length; i++) {
            if (content[i]) {
                mask[i / ring.width() * side + i % ring.width()] = true;
            }
        }
        SymbolMatcher.Drawing drawing = new SymbolMatcher.Drawing(mask, side);
        for (SpellElement element : SpellElement.DRAWN) {
            if (drawing.score(element.symbolId()) >= MIN_SCORE) {
                return true;
            }
        }
        SymbolMatcher.Copy copy = drawing.turnedCopy(SymbolCatalog.allIds(), 0);
        return copy != null && copy.score() >= CERTAIN_COPY;
    }

    /**
     * @param content symbols in coordinates relative to the ring's bounding box
     * @param inside  all the ink inside the ring, in coordinates of the drawing
     * @param holds   whether another seal takes the middle, so that the sigil may stand anywhere around it
     */
    private static Seal readContent(Part ring, int thickness, int[] depth, List<Part> content, int[] inside, int width, boolean holds) {
        double side = (ring.width() + ring.height()) / 2.0;
        Part frame = new Part(ring.pixels(), 0, 0, ring.width() - 1, ring.height() - 1);
        List<Reading> readings = content.isEmpty() || content.size() > MAX_PARTS ? List.of() : readAll(content, frame, side, ring.width(), holds);
        Reading sigil = readings.stream().filter(r -> r.element() != null).max(Comparator.comparingDouble(Reading::score)).orElse(null);
        List<Seal.Sign> signs = new ArrayList<>();
        for (Reading reading : readings) {
            Seal.Sign sign = reading.sign();
            if (sign != null) {
                signs.add(new Seal.Sign(sign.type(), sign.u() + ring.minU(), sign.v() + ring.minV(),
                        sign.dirU(), sign.dirV(), sign.length(), sign.score()));
            }
        }
        signs.sort(Comparator.comparingDouble(Seal.Sign::v).thenComparingDouble(Seal.Sign::u));
        int[] ringPixels = Arrays.stream(ring.pixels())
                .filter(p -> depth[(p / width - ring.minV()) * ring.width() + p % width - ring.minU()] <= thickness)
                .toArray();
        // Scribbles in the middle are a failed sigil, not the absence of one
        int read = readings.stream().filter(r -> r.sign() != null).mapToInt(r -> r.ink().pixels().length).sum();
        SpellElement none = read > 0 && read >= CLEAR * content.stream().mapToInt(p -> p.pixels().length).sum() ? SpellElement.BEARER : null;
        return new Seal(ringPixels, inside, ring.centerU(), ring.centerV(), side,
                sigil == null ? none : sigil.element(), sigil == null ? 0.0 : sigil.score(),
                sigil == null ? 0.0 : Math.max(sigil.ink().width(), sigil.ink().height()),
                List.copyOf(signs), content.isEmpty(), 1, ringScore(ringPixels, ring, thickness, width));
    }

    /** How close a line is to a circle or a square, 0..100, whatever its thickness. */
    private static double ringScore(int[] pixels, Part ring, int thickness, int width) {
        double halfU = ring.width() / 2.0;
        double halfV = ring.height() / 2.0;
        double half = (halfU + halfV) / 2.0;
        double inner = 1.0 - (thickness + 1.0) / half;
        double round = 0.0;
        double square = 0.0;
        for (int pixel : pixels) {
            double u = Math.abs(pixel % width + 0.5 - ring.centerU()) / halfU;
            double v = Math.abs(pixel / width + 0.5 - ring.centerV()) / halfV;
            round += Math.max(0.0, inner - Math.hypot(u, v)) + Math.max(0.0, Math.hypot(u, v) - 1.0 - 0.5 / half);
            square += Math.max(0.0, inner - Math.max(u, v));
        }
        double off = Math.min(round, square) / Math.max(1, pixels.length);
        double flattened = Math.max(0.0, Math.abs(halfU - halfV) / half - 0.1);
        return Math.clamp(100.0 - 500.0 * off - 100.0 * flattened, 0.0, 100.0);
    }

    /** Reads what is in a ring, or in the sign that a sigil wears, whichever way more of the ink makes sense. */
    private static List<Reading> readAll(List<Part> parts, Part ring, double side, int width, boolean holds) {
        List<Reading> apart = split(parts, ring, side, width, holds);
        int certain = apart.stream().filter(r -> (r.element() != null || r.sign() != null) && r.score() >= CLEAR_SCORE).mapToInt(r -> r.ink().pixels().length).sum();
        // A flower looks much the same with another sigil in it
        boolean filled = apart.stream().anyMatch(r -> r.element() != null && r.element().isFigure() && r.score() < CERTAIN_COPY);
        if (!filled && certain >= CLEAR * parts.stream().mapToInt(p -> p.pixels().length).sum()) {
            return apart;
        }
        List<Part> outwards = outwards(parts, ring, width);
        Worn worn = worn(outwards, ring, side, width);
        if (worn == null) {
            return apart;
        }
        List<Part> rest = new ArrayList<>(outwards.subList(0, worn.first()));
        rest.addAll(outwards.subList(worn.last(), outwards.size()));
        List<Reading> all = new ArrayList<>(split(rest, ring, side, width, holds));
        all.add(worn.sign());
        return worth(all) > worth(apart) ? all : apart;
    }

    private static List<Part> outwards(List<Part> parts, Part ring, int width) {
        List<Part> outwards = new ArrayList<>(parts);
        outwards.sort(Comparator.comparingInt((Part p) -> fromCenter(p, ring, width)).thenComparingInt(p -> -p.pixels().length));
        return outwards;
    }

    /** A sign around the sigil, and which of the parts it is made of. */
    private record Worn(Reading sign, int first, int last) {
    }

    private static @Nullable Worn worn(List<Part> outwards, Part ring, double side, int width) {
        Reading worn = null;
        int first = 0;
        int last = 0;
        // Comparing strokes takes much longer: only for what is no copy of the pixel art
        for (int i = 0; i < 2 * MAX_WORN && (i < MAX_WORN || worn == null); i++) {
            int from = i % MAX_WORN + 1;
            if (from >= outwards.size()) {
                continue;
            }
            Part sigil = join(outwards.subList(0, from));
            for (int to = from + 1; to <= Math.min(outwards.size(), from + MAX_WORN - 1); to++) {
                Reading sign = readAround(join(outwards.subList(from, to)), sigil, ring, side, width, i < MAX_WORN);
                // A clean symbol, rather than a larger one with bits of others
                if (sign != null && (worn == null || sign.score() * worth(List.of(sign)) > worn.score() * worth(List.of(worn)))) {
                    worn = sign;
                    first = from;
                    last = to;
                }
            }
        }
        return worn == null ? null : new Worn(worn, first, last);
    }

    /** What stands where it has no power counts for nothing. */
    private static double worth(List<Reading> readings) {
        return readings.stream().filter(r -> r.element() != null || r.sign() != null).mapToDouble(r -> r.score() * r.ink().pixels().length).sum();
    }

    private static int fromCenter(Part part, Part ring, int width) {
        return Arrays.stream(part.pixels()).map(p -> (int) Math.max(Math.abs(p % width + 0.5 - ring.centerU()), Math.abs(p / width + 0.5 - ring.centerV()))).min().orElse(0);
    }

    /** A sign that goes around the sigil, or null if this ink is none. */
    private static @Nullable Reading readAround(Part ink, Part sigil, Part ring, double ringSide, int width, boolean copies) {
        int side = Math.max(ink.width(), ink.height());
        if (ink.minU() >= sigil.minU() || ink.minV() > sigil.minV() || ink.maxU() <= sigil.maxU() || side > ringSide || Math.min(ink.width(), ink.height()) < 0.7 * side
                || Math.hypot(ink.centerU() - ring.centerU(), ink.centerV() - ring.centerV()) > SIGIL_ZONE * ringSide) {
            return null;
        }
        SymbolMatcher.Drawing drawing = new SymbolMatcher.Drawing(crop(ink, width, side), side);
        Candidate best = null;
        double bestScore = copies ? CERTAIN_COPY : MIN_WORN;
        for (Candidate candidate : AROUND) {
            double score = copies ? drawing.copyScore(candidate.symbolId(), candidate.angle() / Turn.QUARTER) : drawing.scoreAt(candidate.symbolId(), candidate.angle(), bestScore);
            if (score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best == null ? null : best.read(ink, bestScore, width);
    }

    /**
     * Symbols may be made of several parts, and the gaps depend on the scale. So the closest parts are grouped
     * first, then farther and farther ones, and at each step a group is kept whole if it reads better than its pieces.
     */
    private static List<Reading> split(List<Part> parts, Part ring, double side, int width, boolean holds) {
        int n = parts.size();
        TreeMap<Integer, List<int[]>> gaps = new TreeMap<>();
        int maxGap = (int) Math.ceil(MAX_GAP * side);
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                int gap = gap(parts.get(a), parts.get(b), width, maxGap);
                if (gap <= maxGap) {
                    gaps.computeIfAbsent(gap, k -> new ArrayList<>()).add(new int[]{a, b});
                }
            }
        }
        int[] group = new int[n];
        Part[] inks = new Part[n];
        Split[] best = new Split[n];
        for (int i = 0; i < n; i++) {
            group[i] = i;
            inks[i] = parts.get(i);
            best[i] = better(read(inks[i], ring, side, width, holds), new Split(0.0, List.of()));
        }
        for (List<int[]> pairs : gaps.values()) {
            int[] before = group.clone();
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
                if (members.size() < 2) {
                    continue;
                }
                Part ink = join(members.stream().map(m -> inks[m]).toList());
                double worth = 0.0;
                List<Reading> pieces = new ArrayList<>();
                for (int m : members) {
                    worth += best[m].worth();
                    pieces.addAll(best[m].readings());
                }
                inks[g] = ink;
                best[g] = better(read(ink, ring, side, width, holds), new Split(worth, pieces));
            }
        }
        List<Reading> all = new ArrayList<>();
        for (int g = 0; g < n; g++) {
            if (group[g] == g) {
                all.addAll(best[g].readings());
            }
        }
        return all;
    }

    private static Split better(@Nullable Reading whole, Split pieces) {
        if (whole == null) {
            return pieces;
        }
        double worth = whole.score() * whole.ink().pixels().length;
        return worth >= pieces.worth() ? new Split(worth, List.of(whole)) : pieces;
    }

    private static @Nullable Reading read(Part ink, Part ring, double ringSide, int width, boolean holds) {
        int side = Math.max(ink.width(), ink.height());
        if (side < 3 || side > MAX_SYMBOL * ringSide) {
            return null;
        }
        double distance = Math.hypot(ink.centerU() - ring.centerU(), ink.centerV() - ring.centerV()) / ringSide;
        SymbolMatcher.Drawing drawing = new SymbolMatcher.Drawing(crop(ink, width, side), side);
        List<Candidate> candidates = CANDIDATES.stream().filter(c -> c.sign() == null ? holds || distance <= SIGIL_ZONE
                : distance >= SIGN_ZONE && !(holds && c.sign().isSigil())).toList();
        // Most seals are traced from the codex: then there is no need to compare strokes
        double[] scores = candidates.stream().mapToDouble(c -> drawing.copyScore(c.symbolId(), c.angle() / Turn.QUARTER)).toArray();
        if (Arrays.stream(scores).max().orElse(0.0) < CERTAIN_SCORE) {
            SymbolMatcher.Copy copy = drawing.turnedCopy(candidates.stream().map(Candidate::symbolId).distinct().toList(), awayFromCenter(ink, ring));
            Candidate copied = copy == null ? null : candidates.stream().filter(c -> c.symbolId().equals(copy.symbolId())).findFirst()
                    .map(c -> new Candidate(c.element(), c.sign(), copy.angle(), c.mirrored())).orElseThrow();
            if (copied != null && copy.score() >= CERTAIN_COPY) {
                return copied.read(ink, copy.score(), width);
            }
            Set<String> expected = candidates.stream().map(Candidate::symbolId).collect(Collectors.toSet());
            if (SymbolCatalog.allIds().stream().filter(id -> !expected.contains(id))
                    .anyMatch(id -> IntStream.range(0, 4).anyMatch(turns -> drawing.copyScore(id, turns) >= CERTAIN_SCORE))) {
                // A sigil among the signs, or a sign in the middle: it has no power there, but it is nothing else either
                return new Reading(CERTAIN_SCORE, null, null, ink);
            }
            drawing.prepare();
            candidates = Stream.of(candidates.stream(), facingCenter(ink, ring, ringSide), Stream.ofNullable(copied)).flatMap(c -> c).toList();
            scores = candidates.parallelStream().mapToDouble(c -> {
                double score = c == copied ? copy.score() : drawing.scoreAt(c.symbolId(), c.angle(), MIN_SCORE);
                return c.sign() != null && c.sign().stretches() && score < 90.0 && Turn.isQuarter(c.angle())
                        ? Math.max(score, scoreShortened(ink, width, c.sign(), c.angle() / Turn.QUARTER)) : score;
            }).toArray();
        }
        int best = -1;
        double bestScore = MIN_SCORE;
        for (int i = 0; i < scores.length; i++) {
            // In doubt, what stands off the middle is a sign
            double score = candidates.get(i).sign() == null && distance > SIGIL_ZONE ? scores[i] - SIGN_ADVANTAGE : scores[i];
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        double limit = bestScore;
        double other = limit >= SURE_SCORE ? 0.0 : POWERLESS.stream().mapToDouble(drawing::score).max().orElse(0.0);
        if (other > limit) {
            return new Reading(other, null, null, ink);
        }
        return best < 0 ? null : candidates.get(best).read(ink, limit, width);
    }

    /** To the closest five degrees. */
    private static int awayFromCenter(Part ink, Part ring) {
        double angle = Math.atan2(ink.centerU() - ring.centerU(), ring.centerV() - ink.centerV());
        return Turn.wrap((int) Math.round(angle / (2.0 * Math.PI) * FACINGS) * (Turn.FULL / FACINGS));
    }

    /** Signs that stand askew are mostly turned with the ring: towards the center, away from it, or along the ring. */
    private static Stream<Candidate> facingCenter(Part ink, Part ring, double ringSide) {
        double du = ink.centerU() - ring.centerU();
        double dv = ink.centerV() - ring.centerV();
        int angle = awayFromCenter(ink, ring);
        int askew = angle % Turn.QUARTER;
        if (Math.hypot(du, dv) < SIGN_ZONE * ringSide || Math.min(askew, Turn.QUARTER - askew) < MIN_ASKEW) {
            return Stream.empty();
        }
        return Arrays.stream(SpellSign.values()).filter(s -> !s.isSigil()).flatMap(s -> IntStream.range(0, 4).mapToObj(q -> new Candidate(null, s, Turn.wrap(angle + q * Turn.QUARTER))));
    }

    /** Score of a sign whose stem was lengthened, once the repeated rows (or columns) of the stem are removed. */
    private static double scoreShortened(Part ink, int width, SpellSign sign, int turns) {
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
        // Same height for its width as the reference drawing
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

    private static boolean[] crop(Part ink, int width, int side) {
        boolean[] mask = new boolean[side * side];
        for (int pixel : ink.pixels()) {
            mask[(pixel / width - ink.minV()) * side + pixel % width - ink.minU()] = true;
        }
        return mask;
    }

    private static Part join(List<Part> parts) {
        int[] pixels = parts.stream().flatMapToInt(p -> Arrays.stream(p.pixels())).toArray();
        return new Part(pixels,
                parts.stream().mapToInt(Part::minU).min().orElseThrow(), parts.stream().mapToInt(Part::minV).min().orElseThrow(),
                parts.stream().mapToInt(Part::maxU).max().orElseThrow(), parts.stream().mapToInt(Part::maxV).max().orElseThrow());
    }

    /** Smallest distance between two parts, along the farther axis; anything above {@code limit} may be overestimated. */
    private static int gap(Part a, Part b, int width, int limit) {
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

    /** Ink pixels touching each other, corners included. */
    private static List<Part> parts(boolean[] ink, int width, int height) {
        List<Part> parts = new ArrayList<>();
        boolean[] seen = new boolean[ink.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < ink.length; start++) {
            if (!ink[start] || seen[start]) {
                continue;
            }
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
            parts.add(new Part(pixels.stream().mapToInt(Integer::intValue).toArray(), minU, minV, maxU, maxV));
        }
        return parts;
    }

    /**
     * For each cell of the part's bounding box: 1 for ink touching the outside, 2 for ink behind it, and so on;
     * {@link #OUTSIDE} or {@link #INSIDE} for blank cells, the latter being those that cannot be left without crossing ink.
     */
    private static int[] depthFromOutside(Part part, int width) {
        int w = part.width();
        int h = part.height();
        // One cell of margin, so that the outside is in one piece
        int outerW = w + 2;
        int unknown = -2;
        int[] depth = new int[outerW * (h + 2)];
        Arrays.fill(depth, INSIDE);
        for (int pixel : part.pixels()) {
            depth[(pixel / width - part.minV() + 1) * outerW + pixel % width - part.minU() + 1] = unknown;
        }
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        List<Integer> outside = new ArrayList<>();
        queue.add(0);
        depth[0] = OUTSIDE;
        while (!queue.isEmpty()) {
            int cell = queue.remove();
            outside.add(cell);
            for (int side = 0; side < 4; side++) {
                int nu = cell % outerW + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int nv = cell / outerW + (side == 2 ? 1 : side == 3 ? -1 : 0);
                int next = nv * outerW + nu;
                if (nu >= 0 && nv >= 0 && nu < outerW && nv < h + 2 && depth[next] == INSIDE) {
                    depth[next] = OUTSIDE;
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

    /** Thickness of the ring's line; ink farther in belongs to symbols drawn against it. */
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
}
