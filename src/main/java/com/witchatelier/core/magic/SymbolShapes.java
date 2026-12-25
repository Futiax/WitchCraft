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

            return shapes;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
