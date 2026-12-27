package com.witchatelier.core.magic.reading;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/**
 * Recognizes symbols by their angles and the ratios between their lengths, at any size and any angle: each one is
 * moved, turned and resized as a whole to lie on the ink, then everything it predicts is compared with what is drawn.
 * README.md explains how. Any change must be tried in {@code recognition-bench} first.
 */
public final class SymbolReader {
    /** Score of what is only just taken for a symbol, 100 being perfect. */
    private static final double LEAST = 55.0;
    /** How far from upright a symbol may be drawn when its angle matters. */
    private static final double MAX_ASKEW = Math.toRadians(25.0);
    /** How fast the score of a practice drawing falls. The stages of mastery rely on it. */
    private static final double STRICTNESS = 3.5;
    private static final double STRICTNESS_CURVE = 0.8;

    /**
     * @param symbolId as in {@link com.witchatelier.core.magic.SymbolCatalog}, or one of the two that {@link com.witchatelier.core.magic.SymbolShapes}
     *                 adds; the sigil for those drawn exactly like a sign
     * @param pixels   its ink
     * @param angle    how far it is turned clockwise from its reference drawing, in radians
     * @param size     about its largest side when it stands upright
     * @param score    0 to 100
     */
    public record Read(String symbolId, int[] pixels, double angle, double size, double score) {
        private Read(RingReader.Found found) {
            this(found.symbol().id, found.pixels(), found.pose().angle(), SymbolStrokes.PIXELS_WIDE * found.pose().scale(), LEAST + (100.0 - LEAST) * found.good());
        }
    }

    private SymbolReader() {
    }

    /** Does ahead of time what the first drawing would have to wait for. */
    public static void prepare() {
        SymbolStrokes.ALL.size();
    }

    /**
     * The symbols inside a ring.
     *
     * @param pixels the ink in the ring but not the ring itself, as {@code v * width + u}
     */
    public static List<Read> inRing(int[] pixels, int width, int height, double centerU, double centerV, double radius) {
        return pixels.length == 0 ? List.of() : new RingReader(width, height, centerU, centerV, radius).read(pixels).stream().map(Read::new).toList();
    }

    /** All of this ink as a single symbol, or null if it is none. */
    public static @Nullable Read alone(int[] pixels, int width) {
        RingReader.Found found = RingReader.whole(pixels, width, 0.0);
        return found == null ? null : new Read(found);
    }

    /**
     * How well a drawing reproduces a given symbol, 0 to 100, wherever it is and whatever its size.
     *
     * @param ink          row-major {@code side * side} mask, u to the right and v down
     * @param anyDirection whether it may be turned: floors and ceilings have no fixed "up"
     */
    public static double score(boolean[] ink, int side, String symbolId, boolean anyDirection) {
        int[] pixels = IntStream.range(0, ink.length).filter(i -> ink[i]).toArray();
        if (pixels.length < 5) {
            return 0.0;
        }
        int width = Arrays.stream(pixels).map(p -> p % side).max().orElseThrow() - Arrays.stream(pixels).map(p -> p % side).min().orElseThrow();
        int height = Arrays.stream(pixels).map(p -> p / side).max().orElseThrow() - Arrays.stream(pixels).map(p -> p / side).min().orElseThrow();
        InkPage page = new InkPage(pixels, side, Math.max(1, (Math.max(width, height) + 1) / 40));
        InkPage.Fit fit = page.read(SymbolStrokes.known(symbolId), anyDirection ? Math.PI : MAX_ASKEW);
        return fit == null ? 0.0 : 100.0 * Math.exp(-STRICTNESS * Math.pow(fit.bad(), STRICTNESS_CURVE));
    }
}
