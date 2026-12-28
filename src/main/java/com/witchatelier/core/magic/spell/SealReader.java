package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.core.magic.reading.SymbolReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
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
    /** From this score on, a closed line is a sign with the sigil in it. */
    private static final double MIN_WORN = 75.0;
    /** To the closest direction that means something: a hand is never exact. */
    private static final int SNAP = Turn.FULL / 45;
    /** Precision to which a sign is taken to face the center: five degrees. */
    private static final int FACINGS = 72;
    /** Distance to the center, relative to the ring: sigils are drawn within the first one, signs beyond the second. */
    private static final double SIGIL_ZONE = 0.16;
    private static final double SIGN_ZONE = 0.14;
    /** How much longer than wide a sign is once its stem was drawn longer, and how clear it must be then. */
    private static final double LENGTHENED = 1.25;
    private static final double MIN_LENGTHENED = 80.0;
    /** Share of the ink that is clearly some sign, from which on a missing sigil was left out on purpose. */
    private static final double CLEAR = 0.8;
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
    private record Reading(double score, @Nullable SpellElement element, Seal.@Nullable Sign sign, Part ink, double angle) {
    }

    /**
     * A seal, and what keeps it from working on its own.
     *
     * @param around  other ink it needs whole: closed rings around it, seals it is linked to and the stroke in between
     * @param waiting whether a ring around it is still open
     * @param reach   half the side of the widest ring around it, or of its own
     * @param group   the same for all those that a ring holds together, or strokes link
     */
    public record Found(Seal seal, int[] around, boolean waiting, double reach, int group) {
        private Found(Seal seal, int[] around, double reach) {
            this(seal, around, false, reach, 0);
        }

        /** Whether a closed ring goes around it, and it is not merely linked to another seal: that line holds its own ring. */
        public boolean isNested() {
            return this.around.length > 0 && Arrays.stream(this.around).noneMatch(pixel -> pixel == this.seal.ring()[0]);
        }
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
        int[] groups = {0};
        seals.forEach((part, found) -> {
            boolean waiting = isSurrounded(part, loose, width);
            int group = groups[0]++;
            found.forEach(f -> all.add(new Found(f.seal(), f.around(), waiting, f.reach(), group)));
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
            return new Found(f.seal().linkedTo(alike), around, f.reach());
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
        if (seal.hasSigil() || nested.isEmpty() && !isPractice(ring, seal, ink, width)) {
            all.add(new Found(seal, new int[0], seal.side() / 2.0));
        }
        boolean chained = Seal.workTogether(nested.stream().map(Found::seal).toList());
        for (Found found : nested) {
            // Signs around a seal, without a sigil of their own, add to it. Where one works on what the others give, they act on the result only
            boolean shared = !seal.hasSigil() && !seal.signs().isEmpty() && found.seal().hasSigil() && !(chained && found.seal().givesMatter());
            all.add(new Found(shared ? found.seal().with(seal) : found.seal(), IntStream.concat(Arrays.stream(seal.ring()), Arrays.stream(found.around())).toArray(), Math.max(found.reach(), seal.side() / 2.0)));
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
        return parts.size() <= MAX_PARTS && readAll(parts, frame, false).stream().anyMatch(r -> r.sign() != null && r.sign().type().figure() != null);
    }

    /** Whether a closed line is a sign with the sigil in it, rather than a ring. */
    private static boolean isWorn(Part line, int width) {
        int side = Math.max(line.width(), line.height());
        // A plain ring has less ink than a sign that goes to and fro on its way
        if (line.pixels().length < 1.4 * Math.PI * side) {
            return false;
        }
        SymbolReader.Read read = SymbolReader.alone(line.pixels(), width);
        SpellSign sign = read == null || read.score() < MIN_WORN ? null : sign(read.symbolId());
        return sign != null && sign.surrounds();
    }

    /** How much a ring and its content look like a single symbol. */
    private static double symbolScore(Ring ring, boolean[] ink, int width) {
        Part part = ring.part();
        IntStream inside = IntStream.range(0, ring.inner().length).filter(i -> ring.inner()[i]).map(i -> toDrawing(i, part, width)).filter(i -> ink[i]);
        SymbolReader.Read read = SymbolReader.alone(IntStream.concat(Arrays.stream(part.pixels()), inside).distinct().toArray(), width);
        return read == null ? 0.0 : read.score();
    }

    /** Whether a ring without a sigil is only the outline of a symbol, rather than a ring of clear signs. */
    private static boolean isPractice(Ring ring, Seal seal, boolean[] ink, int width) {
        double score = symbolScore(ring, ink, width);
        return score > 0.0 && score >= (seal.element() == null ? 0.0 : seal.signs().stream().mapToDouble(Seal.Sign::score).average().orElse(0.0));
    }

    /**
     * @param content symbols in coordinates relative to the ring's bounding box
     * @param inside  all the ink inside the ring, in coordinates of the drawing
     * @param holds   whether another seal takes the middle, so that the sigil may stand anywhere around it
     */
    private static Seal readContent(Part ring, int thickness, int[] depth, List<Part> content, int[] inside, int width, boolean holds) {
        double side = (ring.width() + ring.height()) / 2.0;
        Part frame = new Part(ring.pixels(), 0, 0, ring.width() - 1, ring.height() - 1);
        List<Reading> readings = content.isEmpty() || content.size() > MAX_PARTS ? List.of() : readAll(content, frame, holds);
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
                sigil == null ? 0.0 : Math.max(sigil.ink().width(), sigil.ink().height()), sigil == null ? 0.0 : sigil.angle(),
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

    /** Reads what is in a ring. Everything is relative to the box around it. */
    private static List<Reading> readAll(List<Part> parts, Part ring, boolean holds) {
        int width = ring.width();
        List<Reading> readings = new ArrayList<>();
        List<Part> rest = new ArrayList<>();
        for (Part part : parts) {
            Reading lengthened = readLengthened(part, ring, width);
            if (lengthened == null) {
                rest.add(part);
            } else {
                readings.add(lengthened);
            }
        }
        int[] pixels = rest.stream().flatMapToInt(p -> Arrays.stream(p.pixels())).toArray();
        List<SymbolReader.Read> all = SymbolReader.inRing(pixels, width, ring.height(), ring.centerU(), ring.centerV(), (ring.width() + ring.height()) / 4.0);
        for (SymbolReader.Read read : all) {
            Part ink = bounded(read.pixels(), width);
            double distance = fromCenter(ink, ring);
            SpellElement element = SpellElement.DRAWN.stream().filter(e -> e.symbolId().equals(read.symbolId())).findFirst().orElse(null);
            SpellSign sign = sign(read.symbolId());
            boolean worn = distance <= SIGIL_ZONE && sign != null && sign.surrounds() && all.stream().anyMatch(r -> r != read && isInside(bounded(r.pixels(), width), ink));
            if (sign != null && (distance < SIGN_ZONE && !worn || holds && sign.isSigil() && !worn)) {
                sign = null;
            }
            // What may be either is a sigil in the middle, and a sign anywhere else
            if (element != null && !worn && (distance <= SIGIL_ZONE || holds && sign == null)) {
                readings.add(new Reading(read.score(), element, null, ink, read.angle()));
            } else if (sign != null) {
                int angle = snapped((int) Math.round(read.angle() / (2.0 * Math.PI) * Turn.FULL), ink, ring);
                // Expansion looks the same however it is turned: what matters is where its corners are
                angle = sign != SpellSign.EXPANSION ? angle : read.symbolId().equals(SymbolShapes.MIRRORED_EXPANSION) ? 2 * Turn.QUARTER : 0;
                readings.add(reading(sign, angle, read.score(), ink, width));
            } else {
                // A sigil among the signs, or a sign in the middle: it has no power there, but it is nothing else either
                readings.add(new Reading(read.score(), null, null, ink, 0.0));
            }
        }
        return readings;
    }

    private static @Nullable SpellSign sign(String symbolId) {
        // Drawn exactly like its sigil
        String id = symbolId.equals(SpellElement.REPETITION.symbolId()) ? SpellSign.REPETITION.symbolId() : symbolId.equals(SymbolShapes.MIRRORED_EXPANSION) ? SpellSign.EXPANSION.symbolId() : symbolId;
        return Arrays.stream(SpellSign.values()).filter(s -> s.symbolId().equals(id)).findFirst().orElse(null);
    }

    private static boolean isInside(Part inner, Part outer) {
        return inner.minU() > outer.minU() && inner.minV() > outer.minV() && inner.maxU() < outer.maxU() && inner.maxV() < outer.maxV();
    }

    /** Distance between the middle of some ink and that of the ring, relative to the latter's side. */
    private static double fromCenter(Part ink, Part ring) {
        return Math.hypot(ink.centerU() - ring.centerU(), ink.centerV() - ring.centerV()) / ((ring.width() + ring.height()) / 2.0);
    }

    private static Reading reading(SpellSign sign, int angle, double score, Part ink, int width) {
        int way = Turn.wrap(sign.pointsDown() ? angle + 2 * Turn.QUARTER : angle);
        double dirU = Turn.u(way);
        double dirV = Turn.v(way);
        double length = dirU == 0.0 ? ink.height() : dirV == 0.0 ? ink.width() : length(ink, dirU, dirV, width);
        return new Reading(score, null, new Seal.Sign(sign, ink.centerU(), ink.centerV(), dirU, dirV, length, score), ink, 0.0);
    }

    private static double length(Part ink, double dirU, double dirV, int width) {
        double[] along = Arrays.stream(ink.pixels()).mapToDouble(p -> p % width * dirU + p / width * dirV).toArray();
        return Arrays.stream(along).max().orElse(0.0) - Arrays.stream(along).min().orElse(0.0) + 1.0;
    }

    /** Signs are mostly drawn upright, or turned with the ring: towards the center, away from it, or along the ring. */
    private static int snapped(int angle, Part ink, Part ring) {
        double away = Math.atan2(ink.centerU() - ring.centerU(), ring.centerV() - ink.centerV());
        int facing = Turn.wrap((int) Math.round(away / (2.0 * Math.PI) * FACINGS) * (Turn.FULL / FACINGS));
        int closest = SNAP + 1;
        int best = Turn.wrap(angle);
        for (int first : new int[]{0, facing}) {
            for (int quarter = 0; quarter < 4; quarter++) {
                int candidate = Turn.wrap(first + quarter * Turn.QUARTER);
                int off = Turn.wrap(candidate - angle);
                if (Math.min(off, Turn.FULL - off) < closest) {
                    closest = Math.min(off, Turn.FULL - off);
                    best = candidate;
                }
            }
        }
        return best;
    }

    /** A sign whose stem was drawn longer, once the repeated rows (or columns) of the stem are removed; null if this is none. */
    private static @Nullable Reading readLengthened(Part ink, Part ring, int width) {
        boolean vertical = ink.height() >= ink.width();
        int length = vertical ? ink.height() : ink.width();
        int across = vertical ? ink.width() : ink.height();
        if (length < LENGTHENED * across || across < 4 || fromCenter(ink, ring) < SIGN_ZONE) {
            return null;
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
        for (int i = length - 1; i > 0 && lines.size() > across; i--) {
            if (Arrays.equals(lines.get(i), lines.get(i - 1))) {
                lines.remove(i);
            }
        }
        if (lines.size() == length) {
            return null;
        }
        int side = Math.max(lines.size(), across);
        int[] shortened = IntStream.range(0, lines.size() * across).filter(i -> lines.get(i / across)[i % across])
                .map(i -> vertical ? i / across * side + i % across : i % across * side + i / across).toArray();
        SymbolReader.Read read = SymbolReader.alone(shortened, side);
        SpellSign sign = read == null || read.score() < MIN_LENGTHENED ? null : sign(read.symbolId());
        if (sign == null || !sign.stretches()) {
            return null;
        }
        SymbolReader.Read whole = SymbolReader.alone(ink.pixels(), width);
        int angle = Turn.wrap((int) Math.round(read.angle() / (2.0 * Math.PI) * 4.0) * Turn.QUARTER);
        return whole != null && whole.score() >= read.score() ? null : reading(sign, angle, read.score(), ink, width);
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
