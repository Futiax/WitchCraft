package com.witchatelier.core.magic;

/**
 * Pure-Java registry of all 11 canonical magical ink variants plus EMPTY (0).
 * Palette indices 0..11 fit inside a single signed byte per pixel in {@link InkFaceGrid}.
 */
public enum InkType {
    EMPTY(0, "empty", 0x00000000, false, false),
    SILVERWOOD(1, "magic_ink", 0xEE2F4376, false, false),
    AZUREMOON(2, "azuremoon_ink", 0xEE38BDF8, false, false),
    WATERPROOF(3, "waterproof_ink", 0xEE0D9488, false, false),
    LUMINOUS(4, "luminous_ink", 0xFFFACC15, true, false),
    INVISIBLE(5, "invisible_ink", 0x2AE2E8F0, false, true),
    CRIMSON(6, "crimson_ink", 0xEEDC2626, false, false),
    VERDANT(7, "verdant_ink", 0xEE16A34A, false, false),
    SOMNUS(8, "somnus_ink", 0xEEA855F7, false, false),
    GILDED(9, "gilded_ink", 0xF5EAB308, true, false),
    AMETHYST(10, "amethyst_ink", 0xEE8B5CF6, true, false),
    AMBER_HONEY(11, "amber_honey_ink", 0xEED97706, false, false),
    /** Burnt out by a spell: still visible, but no longer magical. Not the ink of any item. */
    SPENT(12, "spent_ink", 0xC00D0B0A, false, false);

    private static final InkType[] BY_ID = values();

    private final byte id;
    private final String itemPath;
    private final int argb;
    private final boolean luminous;
    private final boolean hidden;

    InkType(int id, String itemPath, int argb, boolean luminous, boolean hidden) {
        this.id = (byte) id;
        this.itemPath = itemPath;
        this.argb = argb;
        this.luminous = luminous;
        this.hidden = hidden;
    }

    public byte id() {
        return this.id;
    }

    public String itemPath() {
        return this.itemPath;
    }

    public int argb() {
        return this.argb;
    }

    /**
     * Render ARGB color, revealing phantom/invisible ink clearly when the caster holds a pen or is in Focus Mode.
     */
    public int renderArgb(boolean revealHidden) {
        if (this.hidden && revealHidden) {
            return 0xBBDBEAFE;
        }
        return this.argb;
    }

    /** Color while a spell uses it up: every ink ends up black. {@code worn} goes from 0 to 1. */
    public int renderArgb(boolean revealHidden, double worn) {
        int from = renderArgb(revealHidden);
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = SPENT.argb >>> shift & 0xFF;
            mixed |= (int) Math.round(a + (b - a) * worn) << shift;
        }
        return mixed;
    }

    /** Whether magic can still use this ink. */
    public boolean fresh() {
        return this != EMPTY && this != SPENT;
    }

    public boolean luminous() {
        return this.luminous;
    }

    public boolean hidden() {
        return this.hidden;
    }

    public static InkType byId(int id) {
        if (id <= 0 || id >= BY_ID.length) {
            return EMPTY;
        }
        return BY_ID[id];
    }

    public static InkType byItemPath(String path) {
        for (InkType type : BY_ID) {
            if (type != SPENT && type.itemPath.equals(path)) {
                return type;
            }
        }
        return SILVERWOOD;
    }
}
