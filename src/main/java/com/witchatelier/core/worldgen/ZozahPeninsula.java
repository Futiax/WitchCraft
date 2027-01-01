package com.witchatelier.core.worldgen;

/**
 * Pure procedural geography of the Zozah Peninsula (Witch Hat Atelier),
 * at full 1:1 playable scale (~2650×2830-block peninsula centered on {@code (0, 0)})
 * with an automatic 3600×3600 World Border surrounded by open ocean.
 * <p>
 * Macro regions (in world blocks around origin, after centering):
 * <ul>
 *   <li><b>Dadah Range (North)</b>: {@code (x ≈ -96, z ≈ -1120)} — unique alpine floating-sphere landmark</li>
 *   <li><b>Great Hall / Argentgard Bay (West)</b>: {@code (x ≈ -885, z ≈ -400)} — circular bay with central spire island &amp; barrier islets</li>
 *   <li><b>Cape Romonon (North-East)</b>: {@code (x ≈ +950..+1365, z ≈ -1160..-750)} — curving eastern headland</li>
 *   <li><b>Kalhn Estuary Basin (South-Center)</b>: {@code (x ≈ +32, z ≈ +544)} — open ocean-biome lagoon hosting the unique {@code witch_atelier:mage_town}</li>
 *   <li><b>Qifrey's Atelier &amp; Coco's Village Peninsula (South-East)</b>: {@code (x ≈ +220..+985, z ≈ +340..+800)}</li>
 *   <li><b>Southern Mass &amp; River (South-West / South)</b>: SW mountain range &amp; NW–SE river</li>
 * </ul>
 */
public final class ZozahPeninsula {
    /** Full 1:1 world scale relative to the reference map coordinates. */
    public static final float SCALE = 1.0F;
    /** Vertical shift (blocks) applied so the peninsula is centered on (0, 0). */
    public static final float Z_SHIFT = -225.0F;

    /** Automatic Minecraft World Border diameter (blocks) centered on (0, 0) for Witch Hat worlds. */
    public static final double WORLD_BORDER_SIZE = 3600.0;

    /** Grid spacing (chunks) used by {@code dadah_ranges.json}. */
    public static final int DADAH_GRID_SPACING = 8;
    /** Unique RandomSpread cell for the Dadah Range in a Witch Hat world: x in [-120..-72], z in [-1144..-1096]. */
    public static final int DADAH_CELL_X = -1;
    public static final int DADAH_CELL_Z = -9;

    /** Grid spacing (chunks) used by {@code mage_towns.json}. */
    public static final int KALHN_GRID_SPACING = 8;
    /** Unique RandomSpread cell for Kalhn ({@code mage_town}) in a Witch Hat world: x in [8..56], z in [520..568]. */
    public static final int KALHN_CELL_X = 0;
    public static final int KALHN_CELL_Z = 4;

    /** World coordinates of the Kalhn estuary lagoon center (matching cell (0, 4) midpoint). */
    public static final float KALHN_CENTER_X = 32.0F;
    public static final float KALHN_CENTER_Z = 544.0F;
    private static final float KALHN_BASIN_RADIUS = 152.0F;

    /** Keep pure open ocean well past the 3600×3600 border; only blend back to Overworld far outside if border is expanded. */
    private static final float BLEND_INNER_RADIUS = 2800.0F;
    private static final float BLEND_OUTER_RADIUS = 3800.0F;

    /**
     * Clockwise main coastline polygon of the Zozah Peninsula in raw reference coordinates
     * (automatically scaled by {@link #SCALE} and shifted by {@link #Z_SHIFT} in the static initializer).
     */
    private static final float[] RAW_POLY_X = {
            // Far North / Dadah Range coast
            -560, -460, -320, -180, -40, 140, 310, 470, 590, 540, 560, 430, 360, 430, 580,
            // Cape Romonon (curving eastern neck & broad jagged headland)
            670, 790, 950, 1140, 1310, 1250, 1365, 1200, 1125, 1020, 935, 920, 810, 725,
            // Eastern lobe below Cape Romonon
            845, 750, 610, 545,
            // Central-east jagged coast
            595, 520, 455, 560, 545, 605, 495, 465,
            // SE Peninsula (Qifrey's Atelier & Coco's Village)
            610, 735, 900, 985, 875, 750, 645, 535, 360, 215, 95, -5,
            // Deep Kalhn strait / river mouth indentation
            15, -55, -75,
            // West bank of Kalhn strait -> Massive Southern landmass
            5, 115, 245, 385, 435, 385, 520, 445, 285, 155, 25, -45, -135, -295, -475, -695, -925, -1055, -925, -745,
            // Western SW bay & river inlet
            -580, -475, -575, -735, -845, -785, -740, -555, -520, -570, -535,
            // Great Hall / Argentgard enclosed circular bay & horseshoe western arm
            -670, -635, -695, -835, -995, -1095, -1105, -1035, -935, -1050, -1225, -1285, -1285, -1155, -975, -800, -665,
            // NW jagged headlands
            -560, -720, -800, -740, -670, -530, -640, -580, -655
    };

    private static final float[] RAW_POLY_Z = {
            // Far North / Dadah Range coast
            -1040, -1120, -1190, -1180, -1090, -1010, -960, -1020, -960, -840, -750, -690, -620, -560, -620,
            // Cape Romonon
            -730, -830, -885, -935, -850, -765, -700, -605, -525, -615, -670, -745, -720, -605,
            // Eastern lobe below Cape Romonon
            -490, -400, -430, -350,
            // Central-east jagged coast
            -240, -160, -115, 0, 115, 220, 320, 440,
            // SE Peninsula
            565, 725, 800, 905, 985, 1020, 950, 1015, 945, 945, 835, 715,
            // Kalhn strait indentation
            625, 645, 735,
            // Massive Southern landmass
            885, 1015, 1115, 1255, 1365, 1465, 1535, 1620, 1640, 1580, 1600, 1540, 1610, 1580, 1480, 1310, 1045, 845, 730, 700,
            // Western SW bay & river inlet
            675, 625, 595, 655, 605, 480, 355, 290, 155, 40, -50,
            // Great Hall / Argentgard circular bay & western arm
            -85, -175, -275, -325, -315, -230, -115, -45, -30, 25, -75, -195, -295, -415, -505, -575, -620,
            // NW jagged headlands
            -695, -675, -725, -785, -865, -865, -945, -985, -1045
    };

    private static final int POLY_COUNT = RAW_POLY_X.length;
    private static final float[] POLY_X = new float[POLY_COUNT];
    private static final float[] POLY_Z = new float[POLY_COUNT];
    private static final float[] EDGE_DX = new float[POLY_COUNT];
    private static final float[] EDGE_DZ = new float[POLY_COUNT];
    private static final float[] EDGE_INV_LEN2 = new float[POLY_COUNT];
    private static final float POLY_MIN_X = sx(-1320.0F);
    private static final float POLY_MAX_X = sx(1400.0F);
    private static final float POLY_MIN_Z = sz(-1220.0F);
    private static final float POLY_MAX_Z = sz(1670.0F);

    /** Offshore & bay islands in raw reference coordinates: {cx, cz, rx, rz}. */
    private static final float[][] RAW_ISLANDS = {
            // Great Hall spire island right inside the enclosed western bay
            {-885, -175, 72, 80},
            // Barrier islands at the southern mouth of the Great Hall bay
            {-990, 62, 106, 56},
            {-775, 62, 68, 48},
            {-680, 82, 52, 40},
            // NW coastal islets
            {-800, -1050, 58, 52},
            {-955, -640, 44, 44},
            // East coast narrow island & islet
            {655, -170, 46, 100},
            {645, 130, 40, 46},
            // SE archipelago off Coco's Village
            {840, 1140, 58, 96},
            {955, 1085, 48, 48},
            {1025, 945, 62, 58},
            {680, 1075, 42, 42},
            // SW archipelago
            {-1160, 595, 98, 60},
            {-1030, 665, 52, 50},
            {-1110, 845, 48, 48}
    };

    private static final float[][] ISLANDS = new float[RAW_ISLANDS.length][4];

    /** Canon river polylines in raw reference coordinates: {ax, az, bx, bz}. */
    private static final float[][] RAW_RIVER_SEGMENTS = {
            // Kalhn river flowing SSW from central hills straight into the Kalhn estuary bay
            {230, 310, 160, 435},
            {160, 435, 65, 580},
            // Western SW inlet river
            {-480, 490, -580, 580},
            {-580, 580, -735, 660},
            // Long southern landmass river (NW -> SE coast)
            {-330, 1110, -120, 1210},
            {-120, 1210, 85, 1315},
            {85, 1315, 290, 1440},
            {290, 1440, 450, 1505}
    };

    private static final float[][] RIVER_SEGMENTS = new float[RAW_RIVER_SEGMENTS.length][4];

    static {
        for (int i = 0; i < POLY_COUNT; i++) {
            POLY_X[i] = sx(RAW_POLY_X[i]);
            POLY_Z[i] = sz(RAW_POLY_Z[i]);
        }
        for (int i = 0; i < POLY_COUNT; i++) {
            int j = (i == 0) ? POLY_COUNT - 1 : i - 1;
            float dx = POLY_X[i] - POLY_X[j];
            float dz = POLY_Z[i] - POLY_Z[j];
            EDGE_DX[i] = dx;
            EDGE_DZ[i] = dz;
            float len2 = dx * dx + dz * dz;
            EDGE_INV_LEN2[i] = len2 > 1e-6F ? 1.0F / len2 : 0.0F;
        }
        for (int i = 0; i < RAW_ISLANDS.length; i++) {
            ISLANDS[i][0] = sx(RAW_ISLANDS[i][0]);
            ISLANDS[i][1] = sz(RAW_ISLANDS[i][1]);
            ISLANDS[i][2] = RAW_ISLANDS[i][2] * SCALE;
            ISLANDS[i][3] = RAW_ISLANDS[i][3] * SCALE;
        }
        for (int i = 0; i < RAW_RIVER_SEGMENTS.length; i++) {
            RIVER_SEGMENTS[i][0] = sx(RAW_RIVER_SEGMENTS[i][0]);
            RIVER_SEGMENTS[i][1] = sz(RAW_RIVER_SEGMENTS[i][1]);
            RIVER_SEGMENTS[i][2] = sx(RAW_RIVER_SEGMENTS[i][2]);
            RIVER_SEGMENTS[i][3] = sz(RAW_RIVER_SEGMENTS[i][3]);
        }
    }

    private static float sx(float rawX) {
        return rawX * SCALE;
    }

    private static float sz(float rawZ) {
        return rawZ * SCALE + Z_SHIFT;
    }

    public enum Channel {
        CONTINENTS("continents"),
        EROSION("erosion"),
        RIDGES("ridges"),
        TEMPERATURE("temperature"),
        VEGETATION("vegetation");

        private final String id;

        Channel(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public static Channel byId(String id) {
            for (Channel c : values()) {
                if (c.id.equals(id)) {
                    return c;
                }
            }
            throw new IllegalArgumentException("Unknown Zozah channel: " + id);
        }
    }

    private ZozahPeninsula() {
    }

    /**
     * Computes a warped Zozah value blended with the vanilla Overworld noise value.
     *
     * @param channel      which climate/terrain channel to shape
     * @param blockX       world block X
     * @param blockZ       world block Z
     * @param vanillaValue vanilla Overworld density function value at {@code (blockX, blockZ)}
     * @param warpX        per-seed macro domain warp X (roughly in [-1, 1])
     * @param warpZ        per-seed macro domain warp Z (roughly in [-1, 1])
     * @param detail       per-seed coastal/regional detail noise (roughly in [-1, 1])
     */
    public static float sample(
            Channel channel,
            int blockX,
            int blockZ,
            float vanillaValue,
            float warpX,
            float warpZ,
            float detail
    ) {
        float distFromCenter = (float) Math.hypot(blockX, blockZ);
        if (distFromCenter >= BLEND_OUTER_RADIUS) {
            return vanillaValue;
        }
        float blend = 1.0F - smoothstep(BLEND_INNER_RADIUS, BLEND_OUTER_RADIUS, distFromCenter);

        // Moderate per-seed domain warp at full 1:1 peninsula scale:
        // gives every seed unique, organic coastlines while keeping bays, necks & Kalhn basin crisp.
        float wx = blockX + warpX * 28.0F + detail * 17.0F;
        float wz = blockZ + warpZ * 28.0F - detail * 17.0F;

        float target = switch (channel) {
            case CONTINENTS -> continents(wx, wz, blockX, blockZ, vanillaValue, detail);
            case EROSION -> erosion(wx, wz, vanillaValue, detail);
            case RIDGES -> ridges(wx, wz, blockX, blockZ, vanillaValue, detail);
            case TEMPERATURE -> temperature(wx, wz, vanillaValue, detail);
            case VEGETATION -> vegetation(wx, wz, vanillaValue, detail);
        };

        return lerp(vanillaValue, target, blend);
    }

    private static float continents(float x, float z, int rawBlockX, int rawBlockZ, float vanilla, float detail) {
        // Fast bounding-box outer sea check before running the coastline polygon SDF
        float d;
        if (x < POLY_MIN_X - 240.0F || x > POLY_MAX_X + 240.0F
                || z < POLY_MIN_Z - 240.0F || z > POLY_MAX_Z + 240.0F) {
            float dx = Math.max(0.0F, Math.max(POLY_MIN_X - x, x - POLY_MAX_X));
            float dz = Math.max(0.0F, Math.max(POLY_MIN_Z - z, z - POLY_MAX_Z));
            d = (float) Math.hypot(dx, dz);
        } else {
            d = sdMainPolygon(x, z);
            for (float[] isl : ISLANDS) {
                float id = sdEllipse(x - isl[0], z - isl[1], isl[2], isl[3]);
                if (id < d) {
                    d = id;
                }
            }
        }

        // Carve an organic estuary bay around (KALHN_CENTER_X, KALHN_CENTER_Z) using warped coordinates
        // elongated gently along the strait so the coastline looks completely natural, while leaving
        // ample open ocean water around Kalhn (mage_town).
        float rawKalhnDist = (float) Math.hypot(rawBlockX - KALHN_CENTER_X, rawBlockZ - KALHN_CENTER_Z);
        float warpedKalhnDist = (float) Math.hypot(x - KALHN_CENTER_X, z - KALHN_CENTER_Z);
        float kalhnLagoonSdf = warpedKalhnDist - KALHN_BASIN_RADIUS;
        d = smoothMax(d, -kalhnLagoonSdf, 65.0F);
        // Smooth widening funnel connecting the Kalhn bay into the SE strait
        float outletDist = sdSegment(x, z, KALHN_CENTER_X + 24.0F, KALHN_CENTER_Z + 65.0F, sx(225.0F), sz(1030.0F)) - 68.0F;
        d = smoothMax(d, -outletDist, 55.0F);

        // Map signed distance d (negative = land, 0 = exact coastline, positive = ocean)
        // directly around vanilla Minecraft's real sea-level crossing at continents = -0.160.
        float baseContinent;
        if (d < 0.0F) {
            float near = smoothstep(0.0F, 55.0F, -d);
            float deep = smoothstep(55.0F, 420.0F, -d);
            baseContinent = -0.153F + near * 0.22F + deep * 0.56F;
        } else {
            float near = smoothstep(0.0F, 45.0F, d);
            float deep = smoothstep(45.0F, 360.0F, d);
            baseContinent = -0.167F - near * 0.24F - deep * 0.48F;
        }

        // Keep Dadah Range (north) reliably solid highland for the unique structure placement at (-96, -1120)
        float dadahGuard = 1.0F - smoothstep(120.0F, 260.0F, (float) Math.hypot(rawBlockX + 96.0F, rawBlockZ + 1120.0F));
        baseContinent = Math.max(baseContinent, lerp(-0.85F, 0.46F, dadahGuard));

        // Guarantee Kalhn's spawn area (cell (0, 4): x in [8..56], z in [520..568]) is strictly ocean biome
        float kalhnOceanGuard = 1.0F - smoothstep(80.0F, 135.0F, rawKalhnDist);
        baseContinent = Math.min(baseContinent, lerp(0.95F, -0.40F, kalhnOceanGuard));

        // Subtle coastal noise so narrow bays & straits stay open, richer variation inland & in open sea
        float awayFromCoast = smoothstep(40.0F, 220.0F, Math.abs(d));
        float shaped = baseContinent
                + detail * lerp(0.018F, 0.050F, awayFromCoast)
                + vanilla * lerp(0.020F, 0.095F, awayFromCoast);
        return clamp(shaped, -0.95F, 0.95F);
    }

    private static float erosion(float x, float z, float vanilla, float detail) {
        float target = 0.30F;

        // 1. Dadah Range (Far North alpine peaks)
        float dadah = 1.0F - smoothstep(130.0F, 400.0F, (float) Math.hypot(x - sx(-150.0F), z - sz(-940.0F)));
        target = lerp(target, -0.62F, dadah);

        // 2. Central-East Mountain Spine running north-south from Dadah down toward central Zozah
        float spine = 1.0F - smoothstep(100.0F, 310.0F, sdSegment(x, z, sx(110.0F), sz(-880.0F), sx(140.0F), sz(90.0F)));
        target = lerp(target, -0.52F, spine * 0.90F);

        // 3. Western peaks north-east of the Great Hall
        float westPeaks = 1.0F - smoothstep(110.0F, 285.0F, (float) Math.hypot(x - sx(-330.0F), z - sz(-490.0F)));
        target = lerp(target, -0.44F, westPeaks * 0.85F);

        // 4. Southwestern Mountain Range running along the west side of the Kalhn strait
        float swRange = 1.0F - smoothstep(110.0F, 330.0F, sdSegment(x, z, sx(-260.0F), sz(500.0F), sx(-470.0F), sz(1180.0F)));
        target = lerp(target, -0.50F, swRange * 0.90F);

        // 5. Great Hall central rocky spire island inside the western bay
        float greatHallSpire = 1.0F - smoothstep(25.0F, 80.0F, (float) Math.hypot(x - sx(-885.0F), z - sz(-175.0F)));
        target = lerp(target, -0.54F, greatHallSpire);

        // 6. Cape Romonon coastal highlands
        float romonon = 1.0F - smoothstep(110.0F, 280.0F, (float) Math.hypot(x - sx(1140.0F), z - sz(-760.0F)));
        target = lerp(target, -0.18F, romonon * 0.70F);

        // 7. Central heartland valley around origin (0, 0) -> friendly spawn & meadows
        float centralValley = 1.0F - smoothstep(130.0F, 310.0F, (float) Math.hypot(x + 60.0F, z + 90.0F));
        target = lerp(target, 0.38F, centralValley * 0.80F);

        // 8. SE Peninsula (Qifrey's Atelier & Coco's Village): gentle hills & meadows
        float sePeninsula = 1.0F - smoothstep(160.0F, 390.0F, (float) Math.hypot(x - sx(480.0F), z - sz(740.0F)));
        target = lerp(target, 0.42F, sePeninsula * 0.85F);

        return clamp(target + detail * 0.11F + vanilla * 0.20F, -0.95F, 0.95F);
    }

    private static float ridges(float x, float z, int rawBlockX, int rawBlockZ, float vanilla, float detail) {
        float minRiverDist = 9999.0F;
        for (float[] seg : RIVER_SEGMENTS) {
            float d = sdSegment(x, z, seg[0], seg[1], seg[2], seg[3]);
            if (d < minRiverDist) {
                minRiverDist = d;
            }
        }
        float riverMask = 1.0F - smoothstep(18.0F, 52.0F, minRiverDist);

        // Suppress river biome inside the Kalhn lagoon so the spawn area stays 100% #minecraft:is_ocean!
        float kalhnDist = (float) Math.hypot(rawBlockX - KALHN_CENTER_X, rawBlockZ - KALHN_CENTER_Z);
        riverMask *= smoothstep(KALHN_BASIN_RADIUS - 15.0F, KALHN_BASIN_RADIUS + 40.0F, kalhnDist);

        // Outside canon rivers, keep ridges gently away from 0.0 so random vanilla rivers don't slice
        // through Cape Romonon, the Great Hall arm, or small islands.
        float sign = vanilla >= 0.0F ? 1.0F : -1.0F;
        float absV = Math.abs(vanilla);
        float lifted = sign * (0.22F + absV * 0.68F);
        float baseRidge = clamp(lifted + detail * 0.08F, -0.95F, 0.95F);

        return lerp(baseRidge, 0.0F, riverMask * 0.96F);
    }

    private static float temperature(float x, float z, float vanilla, float detail) {
        float lat = clamp((z + 1420.0F) / 2840.0F, 0.0F, 1.0F);
        float baseTemp = lerp(-0.50F, 0.30F, lat);

        // Forest of Thristas / northern-west woodland: cool misty taiga & dark woods
        float thristas = 1.0F - smoothstep(130.0F, 340.0F, (float) Math.hypot(x - sx(-250.0F), z - sz(-380.0F)));
        baseTemp = lerp(baseTemp, -0.20F, thristas * 0.65F);

        // SE Peninsula (Qifrey's Atelier & Coco's Village): idyllic temperate green hills
        float sePeninsula = 1.0F - smoothstep(180.0F, 440.0F, (float) Math.hypot(x - sx(480.0F), z - sz(740.0F)));
        baseTemp = lerp(baseTemp, 0.10F, sePeninsula * 0.75F);

        return clamp(baseTemp + detail * 0.09F + vanilla * 0.22F, -0.95F, 0.95F);
    }

    private static float vegetation(float x, float z, float vanilla, float detail) {
        float baseVeg = 0.08F;

        // Forest of Thristas: dense dark/taiga woodland
        float thristas = 1.0F - smoothstep(140.0F, 360.0F, (float) Math.hypot(x - sx(-250.0F), z - sz(-380.0F)));
        baseVeg = lerp(baseVeg, 0.66F, thristas);

        // Marshwoods valley north of Kalhn: lush humid forests & groves
        float marshwoods = 1.0F - smoothstep(130.0F, 360.0F, (float) Math.hypot(x - sx(60.0F), z - sz(410.0F)));
        baseVeg = lerp(baseVeg, 0.45F, marshwoods * 0.80F);

        // SE Peninsula (Qifrey's Atelier & Coco's Village): breezy meadows, plains & scattered groves
        float sePeninsula = 1.0F - smoothstep(155.0F, 400.0F, (float) Math.hypot(x - sx(480.0F), z - sz(760.0F)));
        baseVeg = lerp(baseVeg, -0.18F, sePeninsula * 0.75F);

        return clamp(baseVeg + detail * 0.14F + vanilla * 0.26F, -0.95F, 0.95F);
    }

    private static float sdMainPolygon(float px, float pz) {
        boolean inside = false;
        float minD2 = Float.MAX_VALUE;
        int j = POLY_COUNT - 1;
        for (int i = 0; i < POLY_COUNT; i++) {
            float ax = POLY_X[j];
            float az = POLY_Z[j];
            float bz = POLY_Z[i];
            if ((az > pz) != (bz > pz)) {
                float intersectX = (POLY_X[i] - ax) * (pz - az) / (bz - az) + ax;
                if (px < intersectX) {
                    inside = !inside;
                }
            }
            float pax = px - ax;
            float paz = pz - az;
            float bax = EDGE_DX[i];
            float baz = EDGE_DZ[i];
            float h = clamp((pax * bax + paz * baz) * EDGE_INV_LEN2[i], 0.0F, 1.0F);
            float dx = pax - bax * h;
            float dz = paz - baz * h;
            float d2 = dx * dx + dz * dz;
            if (d2 < minD2) {
                minD2 = d2;
            }
            j = i;
        }
        float d = (float) Math.sqrt(minD2);
        return inside ? -d : d;
    }

    private static float sdEllipse(float x, float z, float rx, float rz) {
        float nx = x / rx;
        float nz = z / rz;
        return ((float) Math.hypot(nx, nz) - 1.0F) * Math.min(rx, rz);
    }

    private static float sdSegment(float px, float pz, float ax, float az, float bx, float bz) {
        float pax = px - ax;
        float paz = pz - az;
        float bax = bx - ax;
        float baz = bz - az;
        float denom = bax * bax + baz * baz;
        float h = denom <= 1e-6F ? 0.0F : clamp((pax * bax + paz * baz) / denom, 0.0F, 1.0F);
        float dx = pax - bax * h;
        float dz = paz - baz * h;
        return (float) Math.hypot(dx, dz);
    }

    private static float smoothMin(float a, float b, float k) {
        float h = clamp(0.5F + 0.5F * (b - a) / k, 0.0F, 1.0F);
        return lerp(b, a, h) - k * h * (1.0F - h);
    }

    private static float smoothMax(float a, float b, float k) {
        return -smoothMin(-a, -b, k);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
