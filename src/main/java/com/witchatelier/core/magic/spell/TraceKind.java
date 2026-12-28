package com.witchatelier.core.magic.spell;

import org.jspecify.annotations.Nullable;

/** What a spell leaves on the blocks it hit, and how that looks. */
public enum TraceKind {
    SCORCHED, FROSTED, CRACKLED, PUDDLE, FLATTENED;

    /** From the faintest to the densest. */
    public static final int STRONGEST = 8;
    /** Side of the picture of one block, in pixels. */
    public static final int SIZE = 16;
    /** Rows of the sheet: one for each kind, and one more for the ash that only lies on top. */
    public static final int ROWS = values().length + 1;
    private static final int ASH_ROW = values().length;
    /** Below that, a mist only makes things damp. */
    private static final double POURS = 0.5;

    /** The mark that such a spell leaves, or null. */
    public static @Nullable TraceKind of(Influence influence, boolean blows) {
        if (influence.isHot(Influence.LIGHTS_FIRES)) {
            return SCORCHED;
        }
        if (influence.isFreezing()) {
            return FROSTED;
        }
        if (influence.charge() > 0.0) {
            return CRACKLED;
        }
        if (influence.isWet() && influence.humidity() >= POURS) {
            return PUDDLE;
        }
        return blows ? FLATTENED : null;
    }

    /** Water and flattened grass only show from above. */
    public boolean onlyOnTop() {
        return this == PUDDLE || this == FLATTENED;
    }

    public int row(boolean top) {
        return this == SCORCHED && top ? ASH_ROW : ordinal();
    }

    /**
     * How strong a mark may get: dense near the seal, faint where the spell ends.
     *
     * @param distance from the seal, 1 where the spell ends
     */
    public static int strength(double power, double distance) {
        double most = STRONGEST * Math.min(1.0, 0.5 + 0.35 * power);
        return (int) Math.clamp(Math.round(most * (1.0 - 0.8 * Math.min(1.0, distance))), 1, STRONGEST);
    }

    /** Chance to fade by one each time, for the climate of the place. Below 0, water freezes instead. */
    public double fading(Climate climate) {
        double warmth = climate.temperature() / 20.0;
        return switch (this) {
            case SCORCHED -> 0.045 * (1.0 + 3.0 * climate.rain());
            case CRACKLED -> 0.045;
            case FLATTENED -> 0.16;
            case FROSTED -> climate.temperature() <= 0 ? 0.0 : Math.min(1.0, 0.13 * warmth);
            case PUDDLE -> climate.rain() > 0.0 ? 0.0 : Math.clamp(0.13 * warmth * (1.5 - climate.humidity()), 0.02, 1.0);
        };
    }

    /** Pixel of the sheet, as ARGB: a column for each strength, a row for each kind. */
    public static int pixel(int sheetX, int sheetY) {
        int strength = sheetX / SIZE + 1;
        int row = sheetY / SIZE;
        int x = sheetX % SIZE;
        int y = sheetY % SIZE;
        double density = strength / (double) STRONGEST;
        double speck = noise(x, y, row);
        // Patches of a few pixels rather than plain noise
        double patch = 0.55 * noise(x / 4, y / 4, row + 20) + 0.3 * noise((x + 2) % SIZE / 2, y / 2, row + 40) + 0.15 * speck;
        if (row == ASH_ROW || row == SCORCHED.ordinal()) {
            if (row == ASH_ROW && speck < 0.16 * density) {
                return argb(200, speck < 0.05 * density ? 0xB9B4AE : 0x8A8580);
            }
            return patch < 0.15 + 0.75 * density ? argb(70 + 130 * density * (0.7 + 0.3 * speck), speck < 0.5 ? 0x17130F : 0x261D16) : 0;
        }
        return switch (values()[row]) {
            case FROSTED -> patch < 0.1 + 0.8 * density ? argb(60 + 120 * density * (0.6 + 0.4 * speck), speck < 0.2 ? 0xFFFFFF : speck < 0.6 ? 0xD6ECF8 : 0xB4D8EE) : 0;
            case CRACKLED -> onCrack(x, y, strength) ? argb(210, 0x1B1A22)
                    : onCrack(x - 1, y, strength) || onCrack(x, y - 1, strength) ? argb(120, 0x5A5570) : speck < 0.06 * density ? argb(190, 0xBFD4FF) : 0;
            case PUDDLE -> {
                double rim = Math.hypot(x - 7.5, y - 7.5) / 11.0 + 0.35 * (patch - 0.5);
                yield density >= 1.0 || rim < 0.25 + 0.75 * density ? argb(speck < 0.08 ? 170 : 125, speck < 0.08 ? 0x9CC4EE : 0x35588E) : 0;
            }
            // Blades lie along the picture. Pale tips would look like snow on the grass
            case FLATTENED -> {
                int along = Math.floorMod(y + 5 * (int) (3.0 * noise(x, 0, 60)), 8);
                yield noise(x, (y + 5 * (int) (3.0 * noise(x, 0, 60))) / 8, 61) < 0.2 + 0.7 * density && along < 6
                        ? argb(along == 0 ? 110 : 95, along == 0 ? 0x86A04E : along < 3 ? 0x5F7F38 : 0x2C4219) : 0;
            }
            default -> 0;
        };
    }

    /** Branches that start from the middle and reach farther with the strength. */
    private static boolean onCrack(int x, int y, int strength) {
        for (int branch = 0; branch < 5; branch++) {
            double angle = branch * 1.257 + 0.7 * noise(branch, 1, 80);
            double px = 7.5;
            double py = 7.5;
            for (int step = 0; step < 2 + strength; step++) {
                if ((int) px == x && (int) py == y) {
                    return true;
                }
                double turn = angle + 1.6 * (noise(branch, step, 81) - 0.5);
                px += Math.cos(turn);
                py += Math.sin(turn);
            }
        }
        return false;
    }

    private static int argb(double alpha, int rgb) {
        return (int) Math.clamp(alpha, 0, 255) << 24 | rgb;
    }

    private static double noise(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        h ^= h >>> 16;
        h *= 0x85EBCA6B;
        return ((h ^ h >>> 13) & 0xFFFF) / 65536.0;
    }
}
