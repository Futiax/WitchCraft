package com.witchatelier.core.magic.spell;

import java.util.Arrays;

/** Blocks of space, each with the span of time during which something is there. */
final class CellTimes {
    interface Visitor {
        void visit(int x, int y, int z);
    }

    private static final long NONE = Long.MIN_VALUE;

    private long[] keys = new long[256];
    private int[] since = new int[256];
    private int[] until = new int[256];
    private int count;

    CellTimes() {
        Arrays.fill(this.keys, NONE);
    }

    private static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
    }

    private int slot(long key) {
        int mask = this.keys.length - 1;
        int slot = (int) (key * 0x9E3779B97F4A7C15L >>> 40) & mask;
        while (this.keys[slot] != NONE && this.keys[slot] != key) {
            slot = slot + 1 & mask;
        }
        return slot;
    }

    void add(int x, int y, int z, int from, int to) {
        put(key(x, y, z), from, to);
    }

    private void put(long key, int from, int to) {
        int slot = slot(key);
        if (this.keys[slot] == NONE) {
            if (2 * ++this.count > this.keys.length) {
                rebuild(this.keys.length * 2, Integer.MIN_VALUE);
                slot = slot(key);
                this.count++;
            }
            this.keys[slot] = key;
            this.since[slot] = from;
            this.until[slot] = to;
        } else if (from <= this.until[slot]) {
            this.since[slot] = Math.min(this.since[slot], from);
            this.until[slot] = Math.max(this.until[slot], to);
        } else {
            this.since[slot] = from;
            this.until[slot] = to;
        }
    }

    boolean has(int x, int y, int z, int now) {
        int slot = slot(key(x, y, z));
        return this.keys[slot] != NONE && this.since[slot] <= now && now < this.until[slot];
    }

    void forEach(int now, Visitor visitor) {
        for (int i = 0; i < this.keys.length; i++) {
            if (this.keys[i] != NONE && this.since[i] <= now && now < this.until[i]) {
                long key = this.keys[i];
                visitor.visit((int) (key >> 38), (int) (key << 52 >> 52), (int) (key << 26 >> 38));
            }
        }
    }

    /** Forgets what is over. */
    void prune(int now) {
        rebuild(this.keys.length, now);
    }

    void clear() {
        Arrays.fill(this.keys, NONE);
        this.count = 0;
    }

    private void rebuild(int size, int now) {
        long[] oldKeys = this.keys;
        int[] oldSince = this.since;
        int[] oldUntil = this.until;
        this.keys = new long[size];
        Arrays.fill(this.keys, NONE);
        this.since = new int[size];
        this.until = new int[size];
        this.count = 0;
        for (int i = 0; i < oldKeys.length; i++) {
            if (oldKeys[i] != NONE && oldUntil[i] > now) {
                put(oldKeys[i], oldSince[i], oldUntil[i]);
            }
        }
    }
}
