package com.witchatelier.core.magic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pure-Java {@value #RESOLUTION}x{@value #RESOLUTION} pixel ink layer residing on a single block face ("paradimension" decal).
 * Stores one byte per pixel ({@link InkType#id()}), average calligraphic precision (0..100),
 * and engraving state (surface ink vs inlaid engraving).
 */
public final class InkFaceGrid {
    public static final int RESOLUTION = 32;
    public static final int PIXEL_COUNT = RESOLUTION * RESOLUTION;

    public record InkRun(int u0, int v0, int u1, int v1, InkType ink) {
    }

    /** Older worlds kept something else in the high bits. */
    private static final int TYPE_MASK = 15;

    private final byte[] pixels;
    private int inkCount;
    private List<InkRun> runs;
    private int precisionScore;
    private boolean engraved;
    private boolean traced;
    private boolean practiced;
    private boolean copied;

    public InkFaceGrid() {
        this.pixels = new byte[PIXEL_COUNT];
        this.inkCount = 0;
        this.precisionScore = 100;
        this.engraved = false;
    }

    private InkFaceGrid(byte[] pixels, int precisionScore, boolean engraved) {
        this.pixels = Arrays.copyOf(pixels, PIXEL_COUNT);
        this.precisionScore = clamp(precisionScore, 0, 100);
        this.engraved = engraved;
        int count = 0;
        for (int i = 0; i < PIXEL_COUNT; i++) {
            this.pixels[i] &= TYPE_MASK;
            if (this.pixels[i] != 0) {
                count++;
            }
        }
        this.inkCount = count;
    }

    public static InkFaceGrid fromRaw(byte[] pixels, int precisionScore, boolean engraved) {
        return new InkFaceGrid(enlarge(pixels), precisionScore, engraved);
    }

    /** Position of a pixel in {@link #rawPixels()}, also used to send pixels over the network. */
    public static int index(int u, int v) {
        return v * RESOLUTION + u;
    }

    /** Drawings saved at a lower resolution (16x16 in older worlds) keep their look: each pixel becomes a square. */
    private static byte[] enlarge(byte[] pixels) {
        int side = (int) Math.round(Math.sqrt(pixels.length));
        if (side <= 0 || side >= RESOLUTION || side * side != pixels.length || RESOLUTION % side != 0) {
            return pixels;
        }
        int scale = RESOLUTION / side;
        byte[] enlarged = new byte[PIXEL_COUNT];
        for (int v = 0; v < RESOLUTION; v++) {
            for (int u = 0; u < RESOLUTION; u++) {
                enlarged[index(u, v)] = pixels[v / scale * side + u / scale];
            }
        }
        return enlarged;
    }

    public InkFaceGrid copy() {
        InkFaceGrid copy = new InkFaceGrid(this.pixels, this.precisionScore, this.engraved);
        copy.traced = this.traced;
        copy.practiced = this.practiced;
        copy.copied = this.copied;
        return copy;
    }

    public byte[] rawPixels() {
        return Arrays.copyOf(this.pixels, PIXEL_COUNT);
    }

    public boolean isEmpty() {
        return this.inkCount <= 0;
    }

    /** False when everything on the face is blank or already used by a spell. */
    public boolean hasFreshInk() {
        for (byte pixel : this.pixels) {
            if (InkType.byId(pixel).fresh()) {
                return true;
            }
        }
        return false;
    }

    public int inkCount() {
        return this.inkCount;
    }

    public int precisionScore() {
        return this.precisionScore;
    }

    public void mergePrecision(int strokePrecision) {
        int clamped = clamp(strokePrecision, 0, 100);
        if (this.inkCount <= 1) {
            this.precisionScore = clamped;
        } else {
            this.precisionScore = Math.round(this.precisionScore * 0.65F + clamped * 0.35F);
        }
    }

    public boolean isEngraved() {
        return this.engraved;
    }

    public void setEngraved(boolean engraved) {
        this.engraved = engraved;
    }

    /** Whether some of this ink was traced from the codex: such a drawing teaches nothing. */
    public boolean isTraced() {
        return this.traced;
    }

    public void setTraced(boolean traced) {
        this.traced = traced;
    }

    /** Whether some of this ink is a whole seal traced or laid from a page, or one that was already counted. Not saved. */
    public boolean isCopied() {
        return this.copied;
    }

    public void setCopied(boolean copied) {
        this.copied = copied;
    }

    /** Whether this drawing was already counted as practice. */
    public boolean isPracticed() {
        return this.practiced;
    }

    public void setPracticed(boolean practiced) {
        this.practiced = practiced;
    }

    public InkType pixelAt(int u, int v) {
        if (u < 0 || u >= RESOLUTION || v < 0 || v >= RESOLUTION) {
            return InkType.EMPTY;
        }
        return InkType.byId(this.pixels[v * RESOLUTION + u]);
    }

    /**
     * Sets a single pixel and returns {@code true} if the pixel actually changed.
     */
    public boolean setPixel(int u, int v, InkType ink) {
        if (u < 0 || u >= RESOLUTION || v < 0 || v >= RESOLUTION) {
            return false;
        }
        int idx = v * RESOLUTION + u;
        byte next = ink.id();
        byte prev = this.pixels[idx];
        if (prev == next) {
            return false;
        }
        this.pixels[idx] = next;
        this.runs = null;
        if (prev == 0 && next != 0) {
            this.inkCount++;
        } else if (prev != 0 && next == 0) {
            this.inkCount--;
        }
        return true;
    }

    /**
     * Draws a Bresenham line between two pixel coordinates on this face, returning the number of newly changed pixels.
     */
    public int drawLine(int u0, int v0, int u1, int v1, InkType ink) {
        int changed = 0;
        int x = clamp(u0, 0, RESOLUTION - 1);
        int y = clamp(v0, 0, RESOLUTION - 1);
        int tx = clamp(u1, 0, RESOLUTION - 1);
        int ty = clamp(v1, 0, RESOLUTION - 1);

        int dx = Math.abs(tx - x);
        int dy = -Math.abs(ty - y);
        int sx = x < tx ? 1 : -1;
        int sy = y < ty ? 1 : -1;
        int err = dx + dy;

        while (true) {
            if (setPixel(x, y, ink)) {
                changed++;
            }
            if (x == tx && y == ty) {
                break;
            }
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y += sy;
            }
        }
        return changed;
    }

    public void clear() {
        Arrays.fill(this.pixels, (byte) 0);
        this.runs = null;
        this.inkCount = 0;
        this.precisionScore = 100;
        this.traced = false;
        this.practiced = false;
        this.copied = false;
    }

    /**
     * Greedy 2D rectangle merger to emit minimal quad geometry for rendering.
     * Turns dense ink strokes into a handful of crisp merged quads instead of one quad per pixel.
     * The result is kept until the ink changes, since it is read every frame.
     */
    public List<InkRun> mergeRuns() {
        if (this.runs == null) {
            this.runs = List.copyOf(computeRuns());
        }
        return this.runs;
    }

    private List<InkRun> computeRuns() {
        List<InkRun> runs = new ArrayList<>();
        if (this.inkCount <= 0) {
            return runs;
        }
        boolean[] visited = new boolean[PIXEL_COUNT];
        for (int v = 0; v < RESOLUTION; v++) {
            for (int u = 0; u < RESOLUTION; u++) {
                int idx = v * RESOLUTION + u;
                byte val = this.pixels[idx];
                if (val == 0 || visited[idx]) {
                    continue;
                }
                int maxU = u + 1;
                while (maxU < RESOLUTION) {
                    int nIdx = v * RESOLUTION + maxU;
                    if (this.pixels[nIdx] != val || visited[nIdx]) {
                        break;
                    }
                    maxU++;
                }
                int maxV = v + 1;
                outer:
                while (maxV < RESOLUTION) {
                    for (int cu = u; cu < maxU; cu++) {
                        int nIdx = maxV * RESOLUTION + cu;
                        if (this.pixels[nIdx] != val || visited[nIdx]) {
                            break outer;
                        }
                    }
                    maxV++;
                }
                for (int cv = v; cv < maxV; cv++) {
                    for (int cu = u; cu < maxU; cu++) {
                        visited[cv * RESOLUTION + cu] = true;
                    }
                }
                runs.add(new InkRun(u, v, maxU, maxV, InkType.byId(val)));
            }
        }
        return runs;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
