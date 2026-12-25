package com.witchatelier.core.magic;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Angles of the symbols, clockwise and in whole units, so that a third or a seventh of a turn is as exact as a quarter.
 */
public final class Turn {
    /** Divides evenly by everything from 2 to 12, and by four times as much. */
    public static final int FULL = 4 * 27720;
    public static final int QUARTER = FULL / 4;
    /** A turn may be cut in this many parts. */
    public static final int MIN_PARTS = 3;
    public static final int MAX_PARTS = 12;

    /** Every angle within reach: some parts of a turn away from any quarter turn. Quarter turns come first. */
    private static final List<Integer> ALL = IntStream.concat(IntStream.range(0, 4).map(quarter -> quarter * QUARTER),
            IntStream.rangeClosed(MIN_PARTS, MAX_PARTS).flatMap(parts -> IntStream.range(0, parts)
                    .flatMap(part -> IntStream.range(0, 4).map(quarter -> wrap(quarter * QUARTER + of(part, parts))))).sorted())
            .distinct().boxed().toList();

    private Turn() {
    }

    public static List<Integer> all() {
        return ALL;
    }

    /** {@code part} times one part of a turn cut in {@code parts}. */
    public static int of(int part, int parts) {
        return (int) ((long) FULL * part / parts);
    }

    public static int wrap(int angle) {
        return Math.floorMod(angle, FULL);
    }

    public static boolean isQuarter(int angle) {
        return angle % QUARTER == 0;
    }

    public static double radians(int angle) {
        return 2.0 * Math.PI * angle / FULL;
    }

    public static double degrees(int angle) {
        return 360.0 * angle / FULL;
    }

    /** To the right on the drawing, for something that points up before it is turned. */
    public static double u(int angle) {
        return isQuarter(angle) ? new int[]{0, 1, 0, -1}[wrap(angle) / QUARTER] : Math.sin(radians(angle));
    }

    /** Down on the drawing, likewise. */
    public static double v(int angle) {
        return isQuarter(angle) ? new int[]{-1, 0, 1, 0}[wrap(angle) / QUARTER] : -Math.cos(radians(angle));
    }

    /** Closest angle that is a whole number of parts away from a quarter turn. */
    public static int snap(int angle, int parts) {
        int best = 0;
        int closest = FULL;
        for (int part = 0; part < parts; part++) {
            for (int quarter = 0; quarter < 4; quarter++) {
                int candidate = wrap(quarter * QUARTER + of(part, parts));
                int away = wrap(candidate - angle);
                if (Math.min(away, FULL - away) < closest) {
                    closest = Math.min(away, FULL - away);
                    best = candidate;
                }
            }
        }
        return best;
    }
}
