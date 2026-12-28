package com.witchatelier.core.magic.spell;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.jspecify.annotations.Nullable;

/**
 * What the ground is made of, counted in grains: a full block holds 16 x 16 x 16 of them. It is only a reference: nothing
 * is taken out of it, and what a spell makes keeps the shares of the mix, however dense it is, see {@link Seal#density()}.
 *
 * @param <M> a kind of matter
 */
public final class Grains<M> {
    public static final int PER_BLOCK = 16 * 16 * 16;

    private final Map<M, Long> found = new LinkedHashMap<>();
    /** Blocks made that look like each matter. */
    private final Map<M, Integer> made = new LinkedHashMap<>();
    private long total;
    private int blocks;

    public void add(M matter, long grains) {
        if (grains > 0) {
            this.found.merge(matter, grains, Long::sum);
            this.total += grains;
        }
    }

    public boolean isEmpty() {
        return this.total == 0;
    }

    /** Share of the mix, from 0 to 1. */
    public double share(M matter) {
        return isEmpty() ? 0.0 : (double) this.found.getOrDefault(matter, 0L) / this.total;
    }

    /** What the next block will be: the matter furthest behind its share. Null if there is nothing in the mix. */
    public @Nullable M next() {
        M next = null;
        double most = Double.NEGATIVE_INFINITY;
        for (M matter : this.found.keySet()) {
            double behind = share(matter) * (this.blocks + 1) - this.made.getOrDefault(matter, 0);
            if (behind > most) {
                most = behind;
                next = matter;
            }
        }
        return next;
    }

    /** A block of it was made. */
    public void made(M matter) {
        this.made.merge(matter, 1, Integer::sum);
        this.blocks++;
    }

    /** One grain of the mix, or null if there is none. @param random from 0 to 1, excluded */
    public @Nullable M pick(double random) {
        double at = random * this.total;
        M last = null;
        for (Map.Entry<M, Long> entry : this.found.entrySet()) {
            last = entry.getKey();
            at -= entry.getValue();
            if (at < 0.0) {
                break;
            }
        }
        return last;
    }

    /** Colour of the mix, or -1 if there is nothing in it. @param color of each matter, as 0xRRGGBB */
    public int color(ToIntFunction<M> color) {
        if (isEmpty()) {
            return -1;
        }
        double r = 0.0;
        double g = 0.0;
        double b = 0.0;
        for (M matter : this.found.keySet()) {
            int c = color.applyAsInt(matter);
            double share = share(matter);
            r += share * (c >> 16 & 0xFF);
            g += share * (c >> 8 & 0xFF);
            b += share * (c & 0xFF);
        }
        return (int) Math.round(r) << 16 | (int) Math.round(g) << 8 | (int) Math.round(b);
    }
}
