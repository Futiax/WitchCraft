package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.SymbolTrace.Pixel;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * A whole drawing, copied stroke by stroke: symbols first, then the rings, and last of all what closes them. A copy left
 * unfinished is therefore always an open seal.
 *
 * @param path offsets from the middle of the drawing
 * @param gap  how many pixels, at the end of the path, close the rings
 */
public record SealPattern(List<Pixel> path, int gap) {
    /** Farthest from the middle: as large as the plane one can draw on without moving. */
    public static final int MAX_REACH = 144;
    public static final int MAX_PIXELS = 8192;
    /** Half the width of the opening, not counting its middle. */
    private static final int HALF_GAP = 1;
    /** Written instead of a step to the next pixel, when it is not a neighbour. */
    private static final int JUMP = 9;

    public SealPattern {
        path = List.copyOf(path);
        if (path.isEmpty() || path.size() > MAX_PIXELS || gap < 0 || gap >= path.size()
                || path.stream().anyMatch(p -> Math.abs(p.u()) > MAX_REACH || Math.abs(p.v()) > MAX_REACH)) {
            throw new IllegalArgumentException("Not a seal that can be copied");
        }
    }

    /**
     * @param found all that was read in one drawing
     * @param width of that drawing
     * @return null if it is too large to be copied
     */
    public static SealPattern of(List<SealReader.Found> found, int width) {
        List<BitSet> rings = new ArrayList<>();
        for (SealReader.Found one : found) {
            rings.add(bits(one.seal().ring()));
        }
        for (SealReader.Found one : found) {
            // A ring that only holds other seals is not one of them
            BitSet around = bits(one.around());
            if (!around.isEmpty() && rings.stream().noneMatch(around::intersects)) {
                rings.add(around);
            }
        }
        BitSet lines = new BitSet();
        rings.forEach(lines::or);
        BitSet symbols = new BitSet();
        for (SealReader.Found one : found) {
            symbols.or(bits(one.seal().content()));
            symbols.or(bits(one.around()));
        }
        symbols.andNot(lines);
        BitSet gaps = new BitSet();
        for (BitSet ring : rings) {
            IntSummaryStatistics u = ring.stream().map(i -> i % width).summaryStatistics();
            IntSummaryStatistics v = ring.stream().map(i -> i / width).summaryStatistics();
            int middleU = (u.getMin() + u.getMax()) / 2;
            int middleV = (v.getMin() + v.getMax()) / 2;
            ring.stream().filter(i -> Math.abs(i % width - middleU) <= HALF_GAP && i / width > middleV).forEach(gaps::set);
        }
        lines.andNot(gaps);

        BitSet all = new BitSet();
        all.or(symbols);
        all.or(lines);
        all.or(gaps);
        if (all.isEmpty() || all.cardinality() > MAX_PIXELS) {
            return null;
        }
        int middleU = middle(all, i -> i % width);
        int middleV = middle(all, i -> i / width);
        List<Pixel> path = new ArrayList<>();
        for (BitSet part : List.of(symbols, lines, gaps)) {
            strokes(part, width).forEach(p -> path.add(new Pixel(p.u() - middleU, p.v() - middleV)));
        }
        if (path.stream().anyMatch(p -> Math.abs(p.u()) > MAX_REACH || Math.abs(p.v()) > MAX_REACH)) {
            return null;
        }
        return new SealPattern(path, gaps.cardinality());
    }

    private static BitSet bits(int[] pixels) {
        BitSet bits = new BitSet();
        Arrays.stream(pixels).forEach(bits::set);
        return bits;
    }

    private static int middle(BitSet pixels, ToIntFunction<Integer> axis) {
        IntSummaryStatistics range = pixels.stream().boxed().mapToInt(axis).summaryStatistics();
        return (range.getMin() + range.getMax() + 1) / 2;
    }

    private static List<Pixel> strokes(BitSet part, int width) {
        if (part.isEmpty()) {
            return List.of();
        }
        List<Pixel> pixels = part.stream().mapToObj(i -> new Pixel(i % width, i / width)).toList();
        int left = pixels.stream().mapToInt(Pixel::u).min().orElse(0);
        int top = pixels.stream().mapToInt(Pixel::v).min().orElse(0);
        return SymbolTrace.strokes(picture(pixels)).stream().map(cell -> new Pixel(cell[0] + left, cell[1] + top)).toList();
    }

    /** Just large enough for all the pixels. */
    private static SymbolShapes.Pixels picture(Collection<Pixel> pixels) {
        IntSummaryStatistics u = pixels.stream().mapToInt(Pixel::u).summaryStatistics();
        IntSummaryStatistics v = pixels.stream().mapToInt(Pixel::v).summaryStatistics();
        int width = u.getMax() - u.getMin() + 1;
        BitSet ink = new BitSet();
        pixels.forEach(p -> ink.set((p.v() - v.getMin()) * width + p.u() - u.getMin()));
        return new SymbolShapes.Pixels(width, v.getMax() - v.getMin() + 1, ink);
    }

    /** The whole drawing, shrunk if needed to fit in a square of that many pixels. */
    public SymbolShapes.Pixels picture(int size) {
        int shrink = Math.max(1, Math.ceilDiv(side(), size));
        return picture(shrink == 1 ? this.path : this.path.stream().map(p -> new Pixel(Math.floorDiv(p.u(), shrink), Math.floorDiv(p.v(), shrink))).toList());
    }

    /** The largest of its width and height, in ink pixels. */
    public int side() {
        IntSummaryStatistics u = this.path.stream().mapToInt(Pixel::u).summaryStatistics();
        IntSummaryStatistics v = this.path.stream().mapToInt(Pixel::v).summaryStatistics();
        return Math.max(u.getMax() - u.getMin(), v.getMax() - v.getMin()) + 1;
    }

    /** All but what closes the rings. */
    public List<Pixel> open() {
        return this.path.subList(0, this.path.size() - this.gap);
    }

    /** @param quarters clockwise */
    public SealPattern turned(int quarters) {
        int turns = Math.floorMod(quarters, 4);
        return turns == 0 ? this : new SealPattern(this.path.stream().map(p -> switch (turns) {
            case 1 -> new Pixel(-p.v(), p.u());
            case 2 -> new Pixel(-p.u(), -p.v());
            default -> new Pixel(p.v(), -p.u());
        }).toList(), this.gap);
    }

    /** Almost always one byte per pixel, since each one touches the last. */
    public byte[] encode() {
        ByteArrayOutputStream out = new ByteArrayOutputStream(this.path.size() + 16);
        writeShort(out, this.gap);
        int u = 0;
        int v = 0;
        for (Pixel pixel : this.path) {
            int du = pixel.u() - u;
            int dv = pixel.v() - v;
            if (Math.abs(du) <= 1 && Math.abs(dv) <= 1) {
                out.write((dv + 1) * 3 + du + 1);
            } else {
                out.write(JUMP);
                writeShort(out, du);
                writeShort(out, dv);
            }
            u = pixel.u();
            v = pixel.v();
        }
        return out.toByteArray();
    }

    /** @throws IllegalArgumentException if this is not what {@link #encode} wrote */
    public static SealPattern decode(byte[] bytes) {
        if (bytes.length < 2 || bytes.length > 2 + 5 * MAX_PIXELS) {
            throw new IllegalArgumentException("Not a seal");
        }
        List<Pixel> path = new ArrayList<>();
        int u = 0;
        int v = 0;
        for (int i = 2; i < bytes.length; ) {
            int step = bytes[i++];
            if (step >= 0 && step < JUMP) {
                u += step % 3 - 1;
                v += step / 3 - 1;
            } else if (step == JUMP && i + 4 <= bytes.length) {
                u += readShort(bytes, i);
                v += readShort(bytes, i + 2);
                i += 4;
            } else {
                throw new IllegalArgumentException("Not a seal");
            }
            path.add(new Pixel(u, v));
        }
        return new SealPattern(path, readShort(bytes, 0));
    }

    private static void writeShort(ByteArrayOutputStream out, int value) {
        out.write(value >> 8);
        out.write(value);
    }

    private static int readShort(byte[] bytes, int at) {
        return (short) (bytes[at] << 8 | bytes[at + 1] & 0xFF);
    }
}
