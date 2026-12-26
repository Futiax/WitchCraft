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

public final class SymbolShapes {
    public static final int SIZE = 64;
    public static final List<Integer> SCALES = List.of(1, 2, 4);
    private static final String RESOURCE = "/data/witch_atelier/symbols/shapes.txt";
    public static final String MIRRORED_EXPANSION = "expansion_mirrored";
    private static final Map<String, SymbolShapes.Shape> SHAPES = load();

    private SymbolShapes() {
    }

    public static boolean has(String id) {
        return SHAPES.containsKey(id);
    }

    public static boolean isSet(String id, int x, int y) {
        SymbolShapes.Shape shape = SHAPES.get(id);
        return shape != null && shape.stroke().get(y * 64 + x);
    }

    static int[] cells(String id) {
        return SHAPES.get(id).cells();
    }

    public static List<SymbolShapes.Pixels> versions(String id) {
        SymbolShapes.Shape shape = SHAPES.get(id);
        return shape == null ? List.of() : shape.versions();
    }

    private static Map<String, SymbolShapes.Shape> load() {
        Map<String, SymbolShapes.Shape> shapes = new HashMap<>();

        try (InputStream in = SymbolShapes.class.getResourceAsStream("/data/witch_atelier/symbols/shapes.txt")) {
            if (in == null) {
                throw new IllegalStateException("Missing resource /data/witch_atelier/symbols/shapes.txt");
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));

            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] parts = line.split(" ");
                if (parts.length == 2 + SCALES.size()) {
                    shapes.put(
                        parts[0],
                        new SymbolShapes.Shape(
                            bits(parts[1]), bits(parts[1]).stream().toArray(), Arrays.stream(parts).skip(2L).map(SymbolShapes::pixelArt).toList()
                        )
                    );
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        SymbolShapes.Shape expansion = shapes.get("expansion");
        BitSet stroke = shrunk(mirrored(new SymbolShapes.Pixels(64, 64, expansion.stroke())));
        shapes.put(
            "expansion_mirrored", new SymbolShapes.Shape(stroke, stroke.stream().toArray(), expansion.versions().stream().map(SymbolShapes::mirrored).toList())
        );
        return shapes;
    }

    private static SymbolShapes.Pixels mirrored(SymbolShapes.Pixels art) {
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

        int corner = Math.max(lastX - firstX, lastY - firstY) + 1;
        int side = 2 * corner + corner / 2 * 3 + 1;
        BitSet ink = new BitSet(side * side);

        for (int y = firstY; y <= lastY; y++) {
            for (int x = firstX; x <= lastX; x++) {
                if (art.isSet(x, y)) {
                    int farX = lastX - x;
                    int farY = lastY - y;

                    for (int cell : new int[]{
                        farY * side + farX, farY * side + side - 1 - farX, (side - 1 - farY) * side + farX, (side - 1 - farY) * side + side - 1 - farX
                    }) {
                        ink.set(cell);
                    }
                }
            }
        }

        return new SymbolShapes.Pixels(side, side, ink);
    }

    private static BitSet shrunk(SymbolShapes.Pixels art) {
        BitSet ink = new BitSet(4096);
        art.ink().stream().forEach(cell -> ink.set(cell / art.width() * 64 / art.height() * 64 + cell % art.width() * 64 / art.width()));
        return ink;
    }

    private static SymbolShapes.Pixels pixelArt(String text) {
        String[] rows = text.split("/");
        int width = rows[0].length();
        BitSet ink = new BitSet(width * rows.length);

        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < width; x++) {
                ink.set(y * width + x, rows[y].charAt(x) == '1');
            }
        }

        return new SymbolShapes.Pixels(width, rows.length, ink);
    }

    private static BitSet bits(String hex) {
        BitSet bits = new BitSet(hex.length() * 4);

        for (int i = 0; i < hex.length() * 4; i++) {
            if ((Character.digit(hex.charAt(i / 4), 16) >> 3 - i % 4 & 1) != 0) {
                bits.set(i);
            }
        }

        return bits;
    }

    public record Pixels(int width, int height, BitSet ink) {
        public boolean isSet(int x, int y) {
            return x >= 0 && x < this.width && y >= 0 && y < this.height && this.ink.get(y * this.width + x);
        }
    }

    private record Shape(BitSet stroke, int[] cells, List<SymbolShapes.Pixels> versions) {
    }
}
