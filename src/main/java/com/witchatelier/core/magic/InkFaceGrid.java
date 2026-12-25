package com.witchatelier.core.magic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class InkFaceGrid {
    public static final int RESOLUTION = 32;
    public static final int PIXEL_COUNT = 1024;
    public static final int MAX_WEAR = 15;
    private static final int TYPE_BITS = 4;
    private static final int TYPE_MASK = 15;
    private final byte[] pixels;
    private int inkCount;
    private List<InkFaceGrid.InkRun> runs;
    private int precisionScore;
    private boolean engraved;
    private boolean traced;
    private boolean practiced;

    public InkFaceGrid() {
        this.pixels = new byte[1024];
        this.inkCount = 0;
        this.precisionScore = 100;
        this.engraved = false;
    }

    private InkFaceGrid(byte[] pixels, int precisionScore, boolean engraved) {
        this.pixels = Arrays.copyOf(pixels, 1024);
        this.precisionScore = clamp(precisionScore, 0, 100);
        this.engraved = engraved;
        int count = 0;

        for (byte b : this.pixels) {
            if (b != 0) {
                count++;
            }
        }

        this.inkCount = count;
    }

    public static InkFaceGrid fromRaw(byte[] pixels, int precisionScore, boolean engraved) {
        return new InkFaceGrid(enlarge(pixels), precisionScore, engraved);
    }

    public static int index(int u, int v) {
        return v * 32 + u;
    }

    private static byte[] enlarge(byte[] pixels) {
        int side = (int)Math.round(Math.sqrt(pixels.length));
        if (side > 0 && side < 32 && side * side == pixels.length && 32 % side == 0) {
            int scale = 32 / side;
            byte[] enlarged = new byte[1024];

            for (int v = 0; v < 32; v++) {
                for (int u = 0; u < 32; u++) {
                    enlarged[index(u, v)] = pixels[v / scale * side + u / scale];
                }
            }

            return enlarged;
        } else {
            return pixels;
        }
    }

    public InkFaceGrid copy() {
        InkFaceGrid copy = new InkFaceGrid(this.pixels, this.precisionScore, this.engraved);
        copy.traced = this.traced;
        copy.practiced = this.practiced;
        return copy;
    }

    public byte[] rawPixels() {
        return Arrays.copyOf(this.pixels, 1024);
    }

    public boolean isEmpty() {
        return this.inkCount <= 0;
    }

    public boolean hasFreshInk() {
        for (byte pixel : this.pixels) {
            if (InkType.byId(pixel & 15).fresh()) {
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

    public boolean isTraced() {
        return this.traced;
    }

    public void setTraced(boolean traced) {
        this.traced = traced;
    }

    public boolean isPracticed() {
        return this.practiced;
    }

    public void setPracticed(boolean practiced) {
        this.practiced = practiced;
    }

    public InkType pixelAt(int u, int v) {
        return u >= 0 && u < 32 && v >= 0 && v < 32 ? InkType.byId(this.pixels[v * 32 + u] & 15) : InkType.EMPTY;
    }

    public int wearAt(int u, int v) {
        return u >= 0 && u < 32 && v >= 0 && v < 32 ? (this.pixels[index(u, v)] & 0xFF) >> 4 : 0;
    }

    public void setWear(int u, int v, int wear) {
        InkType ink = this.pixelAt(u, v);
        if (ink.fresh()) {
            this.pixels[index(u, v)] = (byte)(clamp(wear, 0, 15) << 4 | ink.id());
            this.runs = null;
        }
    }

    public boolean setPixel(int u, int v, InkType ink) {
        if (u >= 0 && u < 32 && v >= 0 && v < 32) {
            int idx = v * 32 + u;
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
        } else {
            return false;
        }
    }

    public int drawLine(int u0, int v0, int u1, int v1, InkType ink) {
        int changed = 0;
        int x = clamp(u0, 0, 31);
        int y = clamp(v0, 0, 31);
        int tx = clamp(u1, 0, 31);
        int ty = clamp(v1, 0, 31);
        int dx = Math.abs(tx - x);
        int dy = -Math.abs(ty - y);
        int sx = x < tx ? 1 : -1;
        int sy = y < ty ? 1 : -1;
        int err = dx + dy;

        while (true) {
            if (this.setPixel(x, y, ink)) {
                changed++;
            }

            if (x == tx && y == ty) {
                return changed;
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
    }

    public void clear() {
        Arrays.fill(this.pixels, (byte)0);
        this.runs = null;
        this.inkCount = 0;
        this.precisionScore = 100;
        this.traced = false;
        this.practiced = false;
    }

    public List<InkFaceGrid.InkRun> mergeRuns() {
        if (this.runs == null) {
            this.runs = List.copyOf(this.computeRuns());
        }

        return this.runs;
    }

    private List<InkFaceGrid.InkRun> computeRuns() {
        List<InkFaceGrid.InkRun> runs = new ArrayList<>();
        if (this.inkCount <= 0) {
            return runs;
        }

        boolean[] visited = new boolean[1024];

        for (int v = 0; v < 32; v++) {
            for (int u = 0; u < 32; u++) {
                int idx = v * 32 + u;
                byte val = this.pixels[idx];
                if (val != 0 && !visited[idx]) {
                    int maxU;
                    for (maxU = u + 1; maxU < 32; maxU++) {
                        int nIdx = v * 32 + maxU;
                        if (this.pixels[nIdx] != val || visited[nIdx]) {
                            break;
                        }
                    }

                    int maxV;
                    label71:
                    for (maxV = v + 1; maxV < 32; maxV++) {
                        for (int cu = u; cu < maxU; cu++) {
                            int nIdx = maxV * 32 + cu;
                            if (this.pixels[nIdx] != val || visited[nIdx]) {
                                break label71;
                            }
                        }
                    }

                    for (int cv = v; cv < maxV; cv++) {
                        for (int cu = u; cu < maxU; cu++) {
                            visited[cv * 32 + cu] = true;
                        }
                    }

                    runs.add(new InkFaceGrid.InkRun(u, v, maxU, maxV, InkType.byId(val & 15), (val & 255) >> 4));
                }
            }
        }

        return runs;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    public record InkRun(int u0, int v0, int u1, int v1, InkType ink, int wear) {
    }
}
