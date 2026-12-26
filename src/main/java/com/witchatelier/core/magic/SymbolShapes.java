package com.witchatelier.core.magic;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Reference drawing of every catalogued symbol: a {@value #SIZE}x{@value #SIZE} mask of 1px center lines, and a
 * pixel art in several sizes, shown in the codex: 8x8 at most for simple symbols, then twice and four times larger
 * with more detail, for bigger spells. Drawings may reproduce any of them.
 * The resource is generated from {@code reference/symboles} by {@code tools/bake_symbols.py}.
 */
public final class SymbolShapes {
    public static final int SIZE = 64;
    /** Sizes of the pixel art versions, relative to the first one. */
    public static final List<Integer> SCALES = List.of(1, 2, 4);
    private static final String RESOURCE = "/data/witch_atelier/symbols/shapes.txt";
    /** Expansion with its corners turned to the middle: no symbol of its own, but the same one the other way round. */
    public static final String MIRRORED_EXPANSION = "expansion_mirrored";
    /** Rain with its strokes inside: no symbol of its own either. */
    public static final String FLIPPED_RAIN = "rain_flipped";
    private static final Map<String, Shape> SHAPES = load();

    /** Pixel art of a symbol, cropped to its ink. */
    public record Pixels(int width, int height, BitSet ink) {
        public boolean isSet(int x, int y) {
            return x >= 0 && x < this.width && y >= 0 && y < this.height && this.ink.get(y * this.width + x);
        }
    }

    /** @param cells the ink of {@code stroke}, row by row */
    private record Shape(BitSet stroke, int[] cells, List<Pixels> versions) {
    }

    private SymbolShapes() {
    }

    public static boolean has(String id) {
        return SHAPES.containsKey(id);
    }

    public static boolean isSet(String id, int x, int y) {
        Shape shape = SHAPES.get(id);
        return shape != null && shape.stroke().get(y * SIZE + x);
    }

    /** Every {@code y * SIZE + x} that {@link #isSet} accepts. */
    static int[] cells(String id) {
        return SHAPES.get(id).cells();
    }

    /** Pixel art of a symbol, one per entry of {@link #SCALES}; empty if the symbol is unknown. */
    public static List<Pixels> versions(String id) {
        Shape shape = SHAPES.get(id);
        return shape == null ? List.of() : shape.versions();
    }

    private static Map<String, Shape> load() {
        Map<String, Shape> shapes = new HashMap<>();
        try (InputStream in = SymbolShapes.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + RESOURCE);
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] parts = line.split(" ");
                if (parts.length == 2 + SCALES.size()) {
                    shapes.put(parts[0], new Shape(bits(parts[1]), bits(parts[1]).stream().toArray(), Arrays.stream(parts).skip(2).map(SymbolShapes::pixelArt).toList()));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Shape expansion = shapes.get("expansion");
        BitSet stroke = shrunk(mirrored(new Pixels(SIZE, SIZE, expansion.stroke())));
        shapes.put(MIRRORED_EXPANSION, new Shape(stroke, stroke.stream().toArray(), expansion.versions().stream().map(SymbolShapes::mirrored).toList()));
        shapes.put(FLIPPED_RAIN, flippedRain(shapes.get("rain")));
        return shapes;
    }

    /** What a symbol becomes when it is turned around and looks the same after each quarter turn, or null for the others. */
    static @Nullable String turnedAround(String id) {
        return switch (id) {
            case "expansion" -> MIRRORED_EXPANSION;
            case "rain" -> FLIPPED_RAIN;
            default -> null;
        };
    }

    /** In the same sizes as Rain. */
    private static Shape flippedRain(Shape rain) {
        BitSet stroke = flippedRain(SIZE).ink();
        return new Shape(stroke, stroke.stream().toArray(), rain.versions().stream().map(art -> flippedRain(Math.max(art.width(), art.height()))).toList());
    }

    /** Four sides that sag between their corners, each with three strokes to the middle. */
    private static Pixels flippedRain(int side) {
        BitSet ink = new BitSet(side * side);
        int last = side - 1;
        int apart = Math.max(2, Math.round(last * 0.12F));
        for (int along = 0; along <= last / 2; along++) {
            int fromMiddle = last / 2 - along;
            int depth = sag(along, last);
            // Up to that of the next pixel, or the sides would have holes
            int end = Math.max(depth, sag(Math.max(0, along - 1), last));
            if (fromMiddle == 0 || fromMiddle == apart) {
                end = Math.round(last * (fromMiddle == 0 ? 0.36F : 0.28F));
            }
            for (int in = Math.min(depth, sag(Math.max(0, along - 1), last)); in <= end; in++) {
                for (int u : new int[]{along, last - along}) {
                    ink.set(in * side + u);
                    ink.set((last - in) * side + u);
                    ink.set(u * side + in);
                    ink.set(u * side + last - in);
                }
            }
        }
        return new Pixels(side, side, ink);
    }

    private static int sag(int along, int last) {
        double t = (double) along / last;
        return (int) Math.round(0.11 * last * 4.0 * t * (1.0 - t));
    }

    /** Each corner of a symbol turned around, where it stands. */
    private static Pixels mirrored(Pixels art) {
        int firstX = art.width();
        int firstY = art.height();
        int lastX = 0;
        int lastY = 0;
        for (int y = 0; y < (art.height() + 1) / 2; y++) {
            for (int x = 0; x < (art.width() + 1) / 2; x++) {
                if (art.isSet(x, y)) {
                    firstX = Math.min(firstX, x);
                    firstY = Math.min(firstY, y);
                    lastX = Math.max(lastX, x);
                    lastY = Math.max(lastY, y);
                }
            }
        }
        // Farther apart than they were, or there would be no room for a sigil between them
        int corner = Math.max(lastX - firstX, lastY - firstY) + 1;
        int side = 2 * corner + corner / 2 * 3 + 1;
        BitSet ink = new BitSet(side * side);
        for (int y = firstY; y <= lastY; y++) {
            for (int x = firstX; x <= lastX; x++) {
                if (art.isSet(x, y)) {
                    int farX = lastX - x;
                    int farY = lastY - y;
                    for (int cell : new int[]{farY * side + farX, farY * side + side - 1 - farX, (side - 1 - farY) * side + farX, (side - 1 - farY) * side + side - 1 - farX}) {
                        ink.set(cell);
                    }
                }
            }
        }
        return new Pixels(side, side, ink);
    }

    /** The same drawing in the size of a stroke mask. */
    private static BitSet shrunk(Pixels art) {
        BitSet ink = new BitSet(SIZE * SIZE);
        art.ink().stream().forEach(cell -> ink.set(cell / art.width() * SIZE / art.height() * SIZE + cell % art.width() * SIZE / art.width()));
        return ink;
    }

    /** Rows of 0 and 1 separated by slashes. */
    private static Pixels pixelArt(String text) {
        String[] rows = text.split("/");
        int width = rows[0].length();
        BitSet ink = new BitSet(width * rows.length);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < width; x++) {
                ink.set(y * width + x, rows[y].charAt(x) == '1');
            }
        }
        return new Pixels(width, rows.length, ink);
    }

    /** Hex digits to bits, highest bit of each digit first. */
    private static BitSet bits(String hex) {
        BitSet bits = new BitSet(hex.length() * 4);
        for (int i = 0; i < hex.length() * 4; i++) {
            if ((Character.digit(hex.charAt(i / 4), 16) >> (3 - i % 4) & 1) != 0) {
                bits.set(i);
            }
        }
        return bits;
    }
}
