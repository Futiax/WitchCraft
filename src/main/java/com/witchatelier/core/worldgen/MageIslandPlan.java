package com.witchatelier.core.worldgen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

/**
 * Pure-Java deterministic layout planner for the Mage Island City of Kalhn (Carn):
 * 1. Faceted fortified coastal bastion rising conically to a central summit plateau & soaring white spire.
 * 2. Stepped radial avenues (with deep vaulted arches, wall fountains & canvas market stalls) + 3 true circular ring alleys.
 * 3. Sunlit mid-slope flagstone plazas with mossy reflecting basins & blossoming courtyard trees.
 * 4. Discreet stone-and-timber coastal quays (with moored sailboats) + 1-2 verdant offshore rocky islets.
 * 5. Dense wall-to-wall Mediterranean house packing ("croûte de ville") + 2-3 Starry Silverwood Shops + rare civic variants.
 * 6. Smooth organic underwater island skirt blending into vanilla seabed starting 3 blocks below sea level.
 */
public final class MageIslandPlan {
    public enum CellType {
        OCEAN,
        SEAWALL,
        HARBOR,
        TOWER,
        PLAZA,
        ROAD_MAIN,
        ROAD_RING,
        BUILDING,
        SHOP
    }

    public enum Facing {
        NORTH(0, -1),
        SOUTH(0, 1),
        WEST(-1, 0),
        EAST(1, 0);

        public final int dx;
        public final int dz;

        Facing(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }
    }

    public enum PlotKind {
        HOUSE,
        STARRY_SHOP,
        HERBALIST_INFIRMARY,
        TOME_TOWER
    }

    public record ArchSpec(int dx, int dz, boolean alongX, int baseY) {
    }

    public record StallSpec(int dx, int dz, Facing facing, int baseY, int colorVariant) {
    }

    public record PierSpec(Facing direction, int startDist, int length, int deckY, boolean boatOnRight) {
    }

    public record PlazaSpec(int cx, int cz, int halfW, int halfD, int floorY, boolean hasBasin, int treeDx, int treeDz) {
    }

    public record FountainSpec(int dx, int dz, Facing facing, int baseY) {
    }

    public record TreeSpec(int dx, int dz, int baseY, int variant) {
    }

    public record IsletSpec(int cx, int cz, int radius, int height) {
    }

    public record BuildingPlot(
            int minX,
            int minZ,
            int maxX,
            int maxZ,
            int baseY,
            int floors,
            Facing doorFacing,
            PlotKind kind,
            boolean roofRidgeX,
            int wallVariant,
            int doorAt,
            boolean annex
    ) {
        /** Plot with its front door in the middle of the wall. */
        public BuildingPlot(int minX, int minZ, int maxX, int maxZ, int baseY, int floors, Facing doorFacing, PlotKind kind,
                            boolean roofRidgeX, int wallVariant) {
            this(minX, minZ, maxX, maxZ, baseY, floors, doorFacing, kind, roofRidgeX, wallVariant,
                    doorFacing.dx != 0 ? minZ + (maxZ - minZ) / 2 : minX + (maxX - minX) / 2, false);
        }

        /** Same house, entered elsewhere. An annex has no front door: its way in is an opening to the house next to it. */
        BuildingPlot enteredFrom(Facing facing, int at, int baseY, int wallVariant, boolean annex) {
            return new BuildingPlot(this.minX, this.minZ, this.maxX, this.maxZ, baseY, this.floors, facing, this.kind,
                    this.roofRidgeX, wallVariant, at, annex);
        }

        /** Column of the way in, inside the wall. */
        public int doorX() {
            return switch (this.doorFacing) {
                case WEST -> this.minX;
                case EAST -> this.maxX;
                default -> this.doorAt;
            };
        }

        /** Row of the way in, inside the wall. */
        public int doorZ() {
            return switch (this.doorFacing) {
                case NORTH -> this.minZ;
                case SOUTH -> this.maxZ;
                default -> this.doorAt;
            };
        }

        public boolean contains(int x, int z) {
            return x >= this.minX && x <= this.maxX && z >= this.minZ && z <= this.maxZ;
        }

        public int width() {
            return this.maxX - this.minX + 1;
        }

        public int depth() {
            return this.maxZ - this.minZ + 1;
        }

        /** Middle column. */
        public int midX() {
            return this.minX + (this.maxX - this.minX) / 2;
        }

        /** Middle row. */
        public int midZ() {
            return this.minZ + (this.maxZ - this.minZ) / 2;
        }

        public int roofBaseY() {
            if (this.kind == PlotKind.STARRY_SHOP) {
                return this.baseY + 12;
            }
            int floorHeight = (this.kind == PlotKind.HOUSE) ? 4 : 5;
            return this.baseY + this.floors * floorHeight;
        }
    }

    private final long seed;
    private final int seaLevel;
    private final boolean enlarged;
    private final int baseRadius;
    private final int underwaterSkirt;
    private final int gridHalf;
    private final int gridSize;
    private final int avenueHalfWidth;
    private final double summitRadius;
    private final int summitY;
    private final int towerRadius;
    private final int towerHeight;
    private final double phase1;
    private final double phase2;

    private final CellType[][] cells;
    private final int[][] surfaceY;
    private final int[][] crustBottomY;
    private final EnumSet<Facing> harborSides = EnumSet.noneOf(Facing.class);
    private final List<PierSpec> piers = new ArrayList<>();
    private final List<PlazaSpec> midPlazas = new ArrayList<>();
    private final List<FountainSpec> fountains = new ArrayList<>();
    private final List<TreeSpec> trees = new ArrayList<>();
    private final List<IsletSpec> islets = new ArrayList<>();
    private final List<BuildingPlot> plots = new ArrayList<>();
    private final List<ArchSpec> arches = new ArrayList<>();
    private final List<StallSpec> stalls = new ArrayList<>();

    private MageIslandPlan(long seed, int seaLevel, boolean enlarged) {
        this.seed = seed;
        this.seaLevel = seaLevel;
        this.enlarged = enlarged;
        Random rng = new Random(seed ^ 0x5A17C0FFEE1234L);
        if (enlarged) {
            // Grand Carn-scale island: ~192..204 blocks wide (~2.25x surface area), strictly <= 126 half-size
            // so every block fits cleanly inside Minecraft's 8-chunk (128+ block) structure reference radius!
            this.baseRadius = 96 + rng.nextInt(7); // 96..102 blocks radius
            this.underwaterSkirt = 23;
            this.gridHalf = this.baseRadius + this.underwaterSkirt; // 119..125 (100% clip-free!)
            this.avenueHalfWidth = 3; // Grand 7-block wide stepped avenues with furnished curbs!
            this.summitRadius = 15.5;
            this.summitY = seaLevel + 42;
            this.towerRadius = 9;
            this.towerHeight = 62;
        } else {
            this.baseRadius = 64 + rng.nextInt(9); // 64..72 blocks radius
            this.underwaterSkirt = 22;
            this.gridHalf = this.baseRadius + this.underwaterSkirt; // 86..94
            this.avenueHalfWidth = 2; // 5-block wide stepped avenues
            this.summitRadius = 11.5;
            this.summitY = seaLevel + 30;
            this.towerRadius = 7;
            this.towerHeight = 50;
        }
        this.gridSize = this.gridHalf * 2 + 1;
        this.phase1 = rng.nextDouble() * Math.PI * 2.0;
        this.phase2 = rng.nextDouble() * Math.PI * 2.0;

        this.cells = new CellType[this.gridSize][this.gridSize];
        this.surfaceY = new int[this.gridSize][this.gridSize];
        this.crustBottomY = new int[this.gridSize][this.gridSize];

        chooseHarbors(rng);
        buildTerrainAndRoads(rng);
        buildPierSpecs(rng);
        buildIsletSpecs(rng);
        packBuildings(rng);
        placeStreetFountainsAndCourtyardTrees(rng);
        computeCrustBottom();
    }

    public static MageIslandPlan generate(long seed, int seaLevel) {
        return new MageIslandPlan(seed, seaLevel, true);
    }

    public static MageIslandPlan generate(long seed, int seaLevel, boolean enlarged) {
        return new MageIslandPlan(seed, seaLevel, enlarged);
    }

    public boolean enlarged() {
        return this.enlarged;
    }

    public int avenueHalfWidth() {
        return this.avenueHalfWidth;
    }

    public double summitRadius() {
        return this.summitRadius;
    }

    public long seed() {
        return this.seed;
    }

    public int seaLevel() {
        return this.seaLevel;
    }

    public int baseRadius() {
        return this.baseRadius;
    }

    public int gridHalf() {
        return this.gridHalf;
    }

    public int summitY() {
        return this.summitY;
    }

    public int towerRadius() {
        return this.towerRadius;
    }

    public int towerHeight() {
        return this.towerHeight;
    }

    public List<PierSpec> piers() {
        return this.piers;
    }

    public List<PlazaSpec> midPlazas() {
        return this.midPlazas;
    }

    public List<FountainSpec> fountains() {
        return this.fountains;
    }

    public List<TreeSpec> trees() {
        return this.trees;
    }

    public List<IsletSpec> islets() {
        return this.islets;
    }

    public List<BuildingPlot> plots() {
        return this.plots;
    }

    public List<ArchSpec> arches() {
        return this.arches;
    }

    public List<StallSpec> stalls() {
        return this.stalls;
    }

    public boolean inBounds(int dx, int dz) {
        int ix = dx + this.gridHalf;
        int iz = dz + this.gridHalf;
        return ix >= 0 && ix < this.gridSize && iz >= 0 && iz < this.gridSize;
    }

    public CellType cellAt(int dx, int dz) {
        if (!inBounds(dx, dz)) {
            return CellType.OCEAN;
        }
        return this.cells[dx + this.gridHalf][dz + this.gridHalf];
    }

    public int surfaceYAt(int dx, int dz) {
        if (!inBounds(dx, dz)) {
            return this.seaLevel;
        }
        return this.surfaceY[dx + this.gridHalf][dz + this.gridHalf];
    }

    public int crustBottomYAt(int dx, int dz) {
        if (!inBounds(dx, dz)) {
            return this.seaLevel;
        }
        return this.crustBottomY[dx + this.gridHalf][dz + this.gridHalf];
    }

    /**
     * Softly faceted 12-bastion circular coastline matching Carn's fortified stone island silhouette.
     */
    public double localRadius(double angle) {
        double sector = Math.PI * 2.0 / 12.0;
        double rel = ((angle + this.phase1) % sector + sector) % sector - sector * 0.5;
        double bastionFacet = 1.0 / Math.cos(rel * 0.65);
        double organic = 0.945
                + 0.028 * Math.sin(3.0 * angle + this.phase1)
                + 0.016 * Math.cos(5.0 * angle + this.phase2);
        return Math.min(this.baseRadius - 0.5, this.baseRadius * organic * bastionFacet);
    }

    /**
     * Smooth natural island underwater slope factor in [0, 1] for ocean columns outside the seawall.
     */
    public double underwaterSlopeFactor(int dx, int dz) {
        double r = Math.hypot(dx, dz);
        double angle = Math.atan2(dz, dx);
        double maxR = localRadius(angle);
        if (r <= maxR) {
            return 1.0;
        }
        double skirtWidth = 17.5
                + 3.0 * Math.sin(4.0 * angle + this.phase2)
                + 1.5 * Math.cos(7.0 * angle + this.phase1);
        double d = r - maxR;
        if (d >= skirtWidth) {
            return 0.0;
        }
        double t = d / skirtWidth;
        double base = (1.0 - t) * (1.0 - t) * (1.0 + 0.55 * t);
        double organic = 0.94 + 0.06 * Math.sin(dx * 0.17 + this.phase1) * Math.cos(dz * 0.17 + this.phase2);
        return Math.max(0.0, Math.min(1.0, base * organic));
    }

    private void chooseHarbors(Random rng) {
        // Grand islands get 2-3 coastal quays; compact islands get 1-3
        int pierCount;
        if (this.enlarged) {
            pierCount = 2 + (rng.nextInt(3) == 0 ? 1 : 0);
        } else {
            int roll = rng.nextInt(16);
            pierCount = (roll == 0) ? 3 : (roll < 4 ? 2 : 1);
        }

        Facing[] dirs = {Facing.NORTH, Facing.SOUTH, Facing.EAST, Facing.WEST};
        for (int i = dirs.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            Facing tmp = dirs[i];
            dirs[i] = dirs[j];
            dirs[j] = tmp;
        }

        for (int i = 0; i < pierCount; i++) {
            this.harborSides.add(dirs[i]);
        }
    }

    private void buildPierSpecs(Random rng) {
        for (Facing dir : this.harborSides) {
            int harborDist = -1;
            for (int dist = (int) Math.ceil(this.summitRadius); dist <= this.baseRadius + 4; dist++) {
                if (cellAt(dir.dx * dist, dir.dz * dist) == CellType.HARBOR) {
                    harborDist = dist;
                    break;
                }
            }
            int startDist;
            if (harborDist > 0) {
                startDist = harborDist + 1;
            } else {
                double angle = Math.atan2(dir.dz, dir.dx);
                startDist = (int) Math.floor(localRadius(angle));
            }
            // Discreet stone-and-timber coastal quay (9..12 blocks on grand island, 8..10 on compact)
            int quayLength = (this.enlarged ? 9 : 8) + rng.nextInt(3);
            this.piers.add(new PierSpec(dir, startDist, quayLength, this.seaLevel + 1, rng.nextBoolean()));
        }
    }

    private void buildIsletSpecs(Random rng) {
        // 2-3 small verdant rocky satellite islets on grand islands (1-2 on compact), guaranteed inside gridHalf
        int count = this.enlarged ? (2 + (rng.nextBoolean() ? 1 : 0)) : (1 + (rng.nextInt(3) != 0 ? 1 : 0));
        double[] baseAngles = {Math.PI * 0.25, Math.PI * 0.75, Math.PI * 1.25, Math.PI * 1.75};
        for (int i = baseAngles.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            double tmp = baseAngles[i];
            baseAngles[i] = baseAngles[j];
            baseAngles[j] = tmp;
        }
        for (int i = 0; i < count; i++) {
            double ang = baseAngles[i] + (rng.nextDouble() - 0.5) * 0.22;
            int radius = (this.enlarged ? 5 : 4) + rng.nextInt(2);
            double dist = localRadius(ang) + (this.enlarged ? 12.0 : 11.5) + rng.nextDouble() * 3.0;
            int cx = (int) Math.round(Math.cos(ang) * dist);
            int cz = (int) Math.round(Math.sin(ang) * dist);
            if (Math.abs(cx) + radius + 2 < this.gridHalf && Math.abs(cz) + radius + 2 < this.gridHalf) {
                this.islets.add(new IsletSpec(cx, cz, radius, 4 + rng.nextInt(3)));
            }
        }
    }

    private boolean isHarborOpening(int dx, int dz) {
        int aw = this.avenueHalfWidth;
        if (Math.abs(dx) <= aw && dz < 0) {
            return this.harborSides.contains(Facing.NORTH);
        }
        if (Math.abs(dx) <= aw && dz > 0) {
            return this.harborSides.contains(Facing.SOUTH);
        }
        if (Math.abs(dz) <= aw && dx < 0) {
            return this.harborSides.contains(Facing.WEST);
        }
        if (Math.abs(dz) <= aw && dx > 0) {
            return this.harborSides.contains(Facing.EAST);
        }
        return false;
    }

    private void setCell(int dx, int dz, CellType type) {
        if (inBounds(dx, dz)) {
            this.cells[dx + this.gridHalf][dz + this.gridHalf] = type;
        }
    }

    private void setSurfaceY(int dx, int dz, int y) {
        if (inBounds(dx, dz)) {
            this.surfaceY[dx + this.gridHalf][dz + this.gridHalf] = y;
        }
    }

    private void buildTerrainAndRoads(Random rng) {
        int aw = this.avenueHalfWidth;
        double[] rings = this.enlarged
                ? new double[]{this.baseRadius * 0.24, this.baseRadius * 0.48, this.baseRadius * 0.71, this.baseRadius * 0.90}
                : new double[]{this.baseRadius * 0.26, this.baseRadius * 0.63, this.baseRadius * 0.89};
        double ringHalfW = this.enlarged ? 1.65 : 1.25; // 3-4 blocks wide circular boulevards on grand islands!

        for (int dx = -this.gridHalf; dx <= this.gridHalf; dx++) {
            for (int dz = -this.gridHalf; dz <= this.gridHalf; dz++) {
                double r = Math.hypot(dx, dz);
                double angle = Math.atan2(dz, dx);
                double maxR = localRadius(angle);

                if (r > maxR) {
                    setCell(dx, dz, CellType.OCEAN);
                    setSurfaceY(dx, dz, this.seaLevel);
                    continue;
                }

                // Graceful conical hillside elevation from summit down to fortified coastal seawall
                int elev;
                if (r <= this.summitRadius) {
                    elev = this.summitY;
                } else {
                    double t = Math.min(1.0, Math.max(0.0, (r - this.summitRadius) / Math.max(1.0, maxR - this.summitRadius - 2.0)));
                    double curve = Math.pow(1.0 - t, 1.15);
                    double ripple = 0.65 * Math.sin(dx * 0.11 + this.phase1) * Math.cos(dz * 0.11 + this.phase2);
                    elev = this.seaLevel + 4 + (int) Math.round((this.summitY - (this.seaLevel + 4)) * curve + ripple * (1.0 - t));
                }
                setSurfaceY(dx, dz, Math.max(this.seaLevel + 4, elev));

                // Classify base zones with wide cardinal avenues & true circular ring boulevards
                if (r <= this.towerRadius + 0.4) {
                    setCell(dx, dz, CellType.TOWER);
                } else if (r <= this.summitRadius) {
                    setCell(dx, dz, CellType.PLAZA);
                } else if (r > maxR - 2.4) {
                    if (isHarborOpening(dx, dz)) {
                        setCell(dx, dz, CellType.HARBOR);
                        setSurfaceY(dx, dz, this.seaLevel + 1);
                    } else {
                        setCell(dx, dz, CellType.SEAWALL);
                    }
                } else if (Math.abs(dx) <= aw || Math.abs(dz) <= aw) {
                    setCell(dx, dz, CellType.ROAD_MAIN);
                } else {
                    boolean onRing = false;
                    for (int ri = 0; ri < rings.length; ri++) {
                        double hw = (ri == rings.length - 1) ? Math.max(1.15, ringHalfW - 0.35) : ringHalfW;
                        if (Math.abs(r - rings[ri]) <= hw && r < maxR - 3.5) {
                            onRing = true;
                            break;
                        }
                    }
                    setCell(dx, dz, onRing ? CellType.ROAD_RING : CellType.BUILDING);
                }
            }
        }

        // Smooth all 4 radial avenues monotonically outward so stairs step cleanly by at most 1 block
        smoothRadialAvenue(Facing.EAST);
        smoothRadialAvenue(Facing.WEST);
        smoothRadialAvenue(Facing.SOUTH);
        smoothRadialAvenue(Facing.NORTH);

        // Carve sunlit mid-slope flagstone plazas with mossy reflecting basins & blossoming trees
        carveMidSlopePlazas(rng);

        // Ensure every circular ring alley & plaza connector steps smoothly by <= 1 block between neighbors
        smoothRingAlleys();

        // Deep vaulted stone street arches spanning the 4 stepped radial avenues (including paired double-arch vistas)
        int[] archRadii = this.enlarged
                ? new int[]{20, Math.round(this.baseRadius * 0.37F), Math.round(this.baseRadius * 0.58F), Math.round(this.baseRadius * 0.79F)}
                : new int[]{15, Math.round(this.baseRadius * 0.46F), Math.round(this.baseRadius * 0.75F)};
        for (int idx = 0; idx < archRadii.length; idx++) {
            int ar = archRadii[idx];
            if (ar < this.baseRadius - 7) {
                this.arches.add(new ArchSpec(0, -ar, false, surfaceYAt(0, -ar)));
                this.arches.add(new ArchSpec(0, ar, false, surfaceYAt(0, ar)));
                this.arches.add(new ArchSpec(-ar, 0, true, surfaceYAt(-ar, 0)));
                this.arches.add(new ArchSpec(ar, 0, true, surfaceYAt(ar, 0)));
                if (idx == 1 || (this.enlarged && idx == 2)) {
                    int ar2 = ar + 7;
                    if (ar2 < this.baseRadius - 8) {
                        if (rng.nextBoolean()) {
                            this.arches.add(new ArchSpec(0, -ar2, false, surfaceYAt(0, -ar2)));
                        }
                        if (rng.nextBoolean()) {
                            this.arches.add(new ArchSpec(ar2, 0, true, surfaceYAt(ar2, 0)));
                        }
                    }
                }
            }
        }

        // Rich canvas-awning market stalls tucked along the wide avenue curbs
        int[] stallRadii = this.enlarged
                ? new int[]{25, 33, 44, 54, 65, 76, 84}
                : new int[]{21, 31, 45, 52};
        for (int sr : stallRadii) {
            if (sr >= this.baseRadius - 8) {
                continue;
            }
            if (rng.nextInt(3) != 0) {
                this.stalls.add(new StallSpec(aw, -sr, Facing.WEST, surfaceYAt(aw, -sr), rng.nextInt(3)));
            }
            if (rng.nextInt(3) != 0) {
                this.stalls.add(new StallSpec(-aw, sr, Facing.EAST, surfaceYAt(-aw, sr), rng.nextInt(3)));
            }
            if (rng.nextInt(3) != 0) {
                this.stalls.add(new StallSpec(sr, aw, Facing.NORTH, surfaceYAt(sr, aw), rng.nextInt(3)));
            }
            if (rng.nextInt(3) != 0) {
                this.stalls.add(new StallSpec(-sr, -aw, Facing.SOUTH, surfaceYAt(-sr, -aw), rng.nextInt(3)));
            }
        }

        // Blossoming courtyard trees around the outer corners of the summit plaza
        int tc = this.enlarged ? 10 : 7;
        int[][] summitCorners = {{tc, tc}, {-tc, tc}, {tc, -tc}, {-tc, -tc}};
        for (int i = 0; i < summitCorners.length; i++) {
            if (this.enlarged || i < 2 || rng.nextBoolean()) {
                int tx = summitCorners[i][0];
                int tz = summitCorners[i][1];
                this.trees.add(new TreeSpec(tx, tz, this.summitY, i % 3));
            }
        }
    }

    /**
     * Carves sunlit mid-slope flagstone plazas in diagonal quadrants (4 on grand islands, 2-3 on compact),
     * connected cleanly to the circular ring boulevards via wide stepped stone lanes.
     */
    private void carveMidSlopePlazas(Random rng) {
        int[][] quadrants = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}};
        for (int i = quadrants.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int[] tmp = quadrants[i];
            quadrants[i] = quadrants[j];
            quadrants[j] = tmp;
        }

        int plazaCount = this.enlarged ? 4 : (2 + (rng.nextBoolean() ? 1 : 0));
        int centerOffset = this.enlarged
                ? (int) Math.round(this.baseRadius * 0.415)
                : Math.max(22, (int) Math.round(this.baseRadius * 0.345));
        int half = this.enlarged ? 5 : 4; // 11x11 on grand islands, 9x9 on compact

        for (int i = 0; i < plazaCount; i++) {
            int sx = quadrants[i][0];
            int sz = quadrants[i][1];
            int cx = sx * centerOffset;
            int cz = sz * centerOffset;
            int floorY = surfaceYAt(cx, cz);

            for (int dx = cx - half; dx <= cx + half; dx++) {
                for (int dz = cz - half; dz <= cz + half; dz++) {
                    if (cellAt(dx, dz) == CellType.BUILDING || cellAt(dx, dz) == CellType.ROAD_RING) {
                        setCell(dx, dz, CellType.PLAZA);
                        setSurfaceY(dx, dz, floorY);
                    }
                }
            }

            // Connect the plaza cleanly radially inward and outward to adjacent circular boulevards
            for (int step = 1; step <= 18; step++) {
                int inX = cx - sx * (half + step);
                int inZ = cz - sz * (half + step);
                if (cellAt(inX, inZ) == CellType.ROAD_RING || cellAt(inX, inZ) == CellType.ROAD_MAIN) {
                    break;
                }
                for (int w = 0; w <= 1; w++) {
                    int lx = inX + (w == 1 ? sx : 0);
                    int lz = inZ;
                    if (cellAt(lx, lz) == CellType.BUILDING) {
                        setCell(lx, lz, CellType.ROAD_RING);
                    }
                    int lx2 = inX;
                    int lz2 = inZ + (w == 1 ? sz : 0);
                    if (cellAt(lx2, lz2) == CellType.BUILDING) {
                        setCell(lx2, lz2, CellType.ROAD_RING);
                    }
                }
            }
            for (int step = 1; step <= 18; step++) {
                int outX = cx + sx * (half + step);
                int outZ = cz + sz * (half + step);
                if (cellAt(outX, outZ) == CellType.ROAD_RING || cellAt(outX, outZ) == CellType.SEAWALL) {
                    break;
                }
                for (int w = 0; w <= 1; w++) {
                    int lx = outX - (w == 1 ? sx : 0);
                    int lz = outZ;
                    if (cellAt(lx, lz) == CellType.BUILDING) {
                        setCell(lx, lz, CellType.ROAD_RING);
                    }
                    int lx2 = outX;
                    int lz2 = outZ - (w == 1 ? sz : 0);
                    if (cellAt(lx2, lz2) == CellType.BUILDING) {
                        setCell(lx2, lz2, CellType.ROAD_RING);
                    }
                }
            }

            boolean hasBasin = (i % 2 == 0);
            int treeDx = cx - sx * (half - 1);
            int treeDz = cz + sz * (half - 1);
            this.midPlazas.add(new PlazaSpec(cx, cz, half, half, floorY, hasBasin, treeDx, treeDz));
            this.trees.add(new TreeSpec(treeDx, treeDz, floorY, i % 3));
        }
    }

    /**
     * Relaxes ROAD_RING elevations so every adjacent walkable street pair steps by at most 1 block.
     */
    private void smoothRingAlleys() {
        for (int pass = 0; pass < 8; pass++) {
            boolean changed = false;
            for (int dx = -this.baseRadius; dx <= this.baseRadius; dx++) {
                for (int dz = -this.baseRadius; dz <= this.baseRadius; dz++) {
                    if (cellAt(dx, dz) != CellType.ROAD_RING) {
                        continue;
                    }
                    int y = surfaceYAt(dx, dz);
                    int minN = y;
                    int maxN = y;
                    for (Facing f : Facing.values()) {
                        CellType nc = cellAt(dx + f.dx, dz + f.dz);
                        if (isStreet(nc)) {
                            int ny = surfaceYAt(dx + f.dx, dz + f.dz);
                            if (ny < minN) {
                                minN = ny;
                            }
                            if (ny > maxN) {
                                maxN = ny;
                            }
                        }
                    }
                    int target = y;
                    if (y > minN + 1) {
                        target = minN + 1;
                    } else if (y < maxN - 1) {
                        target = maxN - 1;
                    }
                    if (target != y) {
                        setSurfaceY(dx, dz, target);
                        changed = true;
                    }
                }
            }
            if (!changed) {
                break;
            }
        }
    }

    private void smoothRadialAvenue(Facing dir) {
        int aw = this.avenueHalfWidth;
        int startDist = (int) Math.ceil(this.summitRadius);
        boolean hasHarbor = this.harborSides.contains(dir);
        int harborDist = -1;
        if (hasHarbor) {
            for (int dist = startDist; dist <= this.baseRadius + 2; dist++) {
                if (cellAt(dir.dx * dist, dir.dz * dist) == CellType.HARBOR) {
                    harborDist = dist;
                    break;
                }
            }
        }

        int prevY = this.summitY;
        for (int dist = startDist; dist <= this.baseRadius + 2; dist++) {
            int cx = dir.dx * dist;
            int cz = dir.dz * dist;
            CellType centerType = cellAt(cx, cz);
            if (centerType == CellType.OCEAN || centerType == CellType.SEAWALL) {
                break;
            }
            int rawY = surfaceYAt(cx, cz);
            int smoothY = Math.min(prevY, Math.max(prevY - 1, rawY));
            if (hasHarbor && harborDist > 0) {
                if (centerType == CellType.HARBOR || dist >= harborDist) {
                    smoothY = this.seaLevel + 1;
                } else {
                    int stepsToHarbor = harborDist - dist;
                    int maxRampY = (this.seaLevel + 1) + stepsToHarbor;
                    smoothY = Math.min(smoothY, maxRampY);
                    smoothY = Math.max(this.seaLevel + 1, Math.min(prevY, smoothY));
                }
            }
            prevY = smoothY;

            for (int w = -aw; w <= aw; w++) {
                int rx = cx + (dir.dz != 0 ? w : 0);
                int rz = cz + (dir.dx != 0 ? w : 0);
                CellType ct = cellAt(rx, rz);
                if (ct == CellType.ROAD_MAIN || ct == CellType.HARBOR) {
                    setSurfaceY(rx, rz, smoothY);
                }
            }
        }
    }

    private void packBuildings(Random rng) {
        boolean[][] occupied = new boolean[this.gridSize][this.gridSize];
        for (int ix = 0; ix < this.gridSize; ix++) {
            for (int iz = 0; iz < this.gridSize; iz++) {
                occupied[ix][iz] = (this.cells[ix][iz] != CellType.BUILDING);
            }
        }

        int awEdge = this.avenueHalfWidth + 1; // First building column outside the main avenue

        // 1. Reserve grand Starry Silverwood Shop plots (15x15): 3-4 on grand islands, 2-3 on compact
        int shopTarget = this.enlarged ? (3 + (rng.nextInt(3) == 0 ? 1 : 0)) : (2 + (rng.nextInt(3) == 0 ? 1 : 0));
        int shopSpan = 14; // 15x15 footprint
        int r1Band = (int) Math.ceil(this.baseRadius * (this.enlarged ? 0.24 : 0.26)) + 3;
        int r2Band = (int) Math.ceil(this.baseRadius * (this.enlarged ? 0.48 : 0.63)) + 3;
        int r3Band = (int) Math.ceil(this.baseRadius * 0.71) + 3;
        List<int[]> shopCandidatesList = new ArrayList<>();
        int[] bands = this.enlarged ? new int[]{r1Band, r2Band, r3Band} : new int[]{r1Band, r2Band};
        for (int band : bands) {
            shopCandidatesList.add(new int[]{awEdge, band});
            shopCandidatesList.add(new int[]{-awEdge - shopSpan, band});
            shopCandidatesList.add(new int[]{awEdge, -band - shopSpan});
            shopCandidatesList.add(new int[]{-awEdge - shopSpan, -band - shopSpan});
            shopCandidatesList.add(new int[]{band, awEdge});
            shopCandidatesList.add(new int[]{band, -awEdge - shopSpan});
            shopCandidatesList.add(new int[]{-band - shopSpan, awEdge});
            shopCandidatesList.add(new int[]{-band - shopSpan, -awEdge - shopSpan});
        }
        int[][] shopCandidates = shopCandidatesList.toArray(new int[0][]);
        shuffle(shopCandidates, rng);

        int shopsPlaced = 0;
        for (int[] cand : shopCandidates) {
            if (shopsPlaced >= shopTarget) {
                break;
            }
            int x0 = cand[0];
            int z0 = cand[1];
            int x1 = x0 + shopSpan;
            int z1 = z0 + shopSpan;
            if (canReserveRect(occupied, x0, z0, x1, z1)) {
                markOccupied(occupied, x0, z0, x1, z1, CellType.SHOP);
                Facing doorFacing = pickRoadFacing(x0, z0, x1, z1);
                int doorY = computeDoorBaseY(x0, z0, x1, z1, doorFacing);
                this.plots.add(new BuildingPlot(x0, z0, x1, z1, doorY, 3, doorFacing, PlotKind.STARRY_SHOP, (shopsPlaced % 2 == 0), 0));
                shopsPlaced++;
            }
        }

        // 1b. Rare special city building variants (11x11 footprint)
        int rareSpan = 10;
        List<int[]> rareList = new ArrayList<>();
        for (int band : bands) {
            rareList.add(new int[]{awEdge, band});
            rareList.add(new int[]{-awEdge - rareSpan, band});
            rareList.add(new int[]{awEdge, -band - rareSpan});
            rareList.add(new int[]{-awEdge - rareSpan, -band - rareSpan});
            rareList.add(new int[]{band, awEdge});
            rareList.add(new int[]{band, -awEdge - rareSpan});
            rareList.add(new int[]{-band - rareSpan, awEdge});
            rareList.add(new int[]{-band - rareSpan, -awEdge - rareSpan});
        }
        int[][] rareCandidates = rareList.toArray(new int[0][]);
        shuffle(rareCandidates, rng);
        int infirmaryTarget = this.enlarged ? (1 + (rng.nextInt(3) == 0 ? 1 : 0)) : (rng.nextInt(100) < 45 ? 1 : 0);
        int tomeTarget = this.enlarged ? (1 + (rng.nextInt(3) == 0 ? 1 : 0)) : (rng.nextInt(100) < 40 ? 1 : 0);
        for (int[] cand : rareCandidates) {
            if (infirmaryTarget <= 0 && tomeTarget <= 0) {
                break;
            }
            int x0 = cand[0];
            int z0 = cand[1];
            int x1 = x0 + rareSpan;
            int z1 = z0 + rareSpan;
            if (!canReserveRect(occupied, x0, z0, x1, z1)) {
                continue;
            }
            markOccupied(occupied, x0, z0, x1, z1, CellType.SHOP);
            Facing doorFacing = pickRoadFacing(x0, z0, x1, z1);
            int doorY = computeDoorBaseY(x0, z0, x1, z1, doorFacing);
            if (infirmaryTarget > 0) {
                this.plots.add(new BuildingPlot(x0, z0, x1, z1, doorY, 2, doorFacing, PlotKind.HERBALIST_INFIRMARY, rng.nextBoolean(), 0));
                infirmaryTarget--;
            } else {
                this.plots.add(new BuildingPlot(x0, z0, x1, z1, doorY, 4, doorFacing, PlotKind.TOME_TOWER, true, 0));
                tomeTarget--;
            }
        }

        // 2. Pack dense wall-to-wall Mediterranean houses across ALL remaining hillside cells
        for (int dz = -this.baseRadius; dz <= this.baseRadius; dz++) {
            for (int dx = -this.baseRadius; dx <= this.baseRadius; dx++) {
                if (!inBounds(dx, dz) || occupied[dx + this.gridHalf][dz + this.gridHalf]) {
                    continue;
                }
                int targetW = (this.enlarged ? 7 : 6) + rng.nextInt(4); // 7..10 on grand island, 6..9 on compact
                int targetD = (this.enlarged ? 7 : 6) + rng.nextInt(4);

                int maxX = dx;
                while (maxX - dx + 1 < targetW && canReserveRect(occupied, dx, dz, maxX + 1, dz)) {
                    maxX++;
                }
                int maxZ = dz;
                while (maxZ - dz + 1 < targetD && canReserveRect(occupied, dx, dz, maxX, maxZ + 1)) {
                    maxZ++;
                }

                if (maxX - dx + 1 < 3 || maxZ - dz + 1 < 3) {
                    occupied[dx + this.gridHalf][dz + this.gridHalf] = true;
                    setCell(dx, dz, CellType.ROAD_RING);
                    continue;
                }

                markOccupied(occupied, dx, dz, maxX, maxZ, CellType.BUILDING);
                Facing doorFacing = pickRoadFacing(dx, dz, maxX, maxZ);
                int baseY = computeDoorBaseY(dx, dz, maxX, maxZ, doorFacing);
                int floors = (maxX - dx + 1 >= 6 && maxZ - dz + 1 >= 6 && rng.nextInt(3) != 0) ? 3 : 2;
                boolean ridgeX = (maxX - dx) >= (maxZ - dz);
                this.plots.add(new BuildingPlot(dx, dz, maxX, maxZ, baseY, floors, doorFacing, PlotKind.HOUSE, ridgeX, rng.nextInt(3)));
            }
        }

        // Re-smooth any leftover sliver terraces turned into ROAD_RING so walkability stays seamless
        smoothRingAlleys();

        // 3. Now that every alley is known, give every house a way out
        openHouses(rng);

        // 4. Keep vaulted arches clear of doorways (nudge 1-2 blocks along the avenue before giving up)
        int archPillarOffset = this.avenueHalfWidth + 1;
        List<ArchSpec> adjustedArches = new ArrayList<>();
        for (ArchSpec arch : this.arches) {
            ArchSpec placed = null;
            for (int shift : new int[]{0, 1, -1, 2, -2}) {
                int adx = arch.dx() + (arch.alongX() ? shift : 0);
                int adz = arch.dz() + (arch.alongX() ? 0 : shift);
                if (cellAt(adx, adz) != CellType.ROAD_MAIN) {
                    continue;
                }
                boolean blocked = false;
                for (int side : new int[]{-archPillarOffset, archPillarOffset}) {
                    for (int depth = -1; depth <= 1; depth++) {
                        int x = adx + (arch.alongX() ? depth : side);
                        int z = adz + (arch.alongX() ? side : depth);
                        if (isNearAnyDoor(x, z)) {
                            blocked = true;
                            break;
                        }
                    }
                    if (blocked) {
                        break;
                    }
                }
                if (!blocked) {
                    placed = new ArchSpec(adx, adz, arch.alongX(), surfaceYAt(adx, adz));
                    break;
                }
            }
            if (placed != null) {
                adjustedArches.add(placed);
            }
        }
        this.arches.clear();
        this.arches.addAll(adjustedArches);

        // 5. No stall may overlap an arch footprint
        this.stalls.removeIf(stall -> {
            for (ArchSpec arch : this.arches) {
                if (Math.abs(stall.dx() - arch.dx()) <= 3 && Math.abs(stall.dz() - arch.dz()) <= 3) {
                    return true;
                }
            }
            return false;
        });
    }

    /**
     * Places ornate stone-and-copper wall fountains along stepped avenues and blossoming courtyard trees in tucked-away terraces.
     */
    private void placeStreetFountainsAndCourtyardTrees(Random rng) {
        int aw = this.avenueHalfWidth;
        int[] fountainRadii = this.enlarged ? new int[]{28, 46, 63, 79} : new int[]{24, 38, 49};
        for (int fr : fountainRadii) {
            if (fr >= this.baseRadius - 8) {
                continue;
            }
            int[][] candidates = {
                    {-aw, -fr, 3}, // EAST facing into North avenue
                    {aw, fr, 2},   // WEST facing into South avenue
                    {-fr, aw, 0},  // NORTH facing into West avenue
                    {fr, -aw, 1}   // SOUTH facing into East avenue
            };
            shuffle(candidates, rng);
            int placedHere = 0;
            int perBandTarget = this.enlarged ? 2 : 1;
            for (int[] pick : candidates) {
                if (placedHere >= perBandTarget) {
                    break;
                }
                int fx = pick[0];
                int fz = pick[1];
                Facing facing = Facing.values()[pick[2]];
                if (!isNearAnyDoor(fx, fz) && !isNearArchOrStall(fx, fz)) {
                    this.fountains.add(new FountainSpec(fx, fz, facing, surfaceYAt(fx, fz)));
                    placedHere++;
                }
            }
        }

        // Additional blossoming trees tucked into quiet courtyard pockets along wide circular boulevards
        int extraTrees = 0;
        int treeCap = this.enlarged ? 16 : 6;
        int attempts = this.enlarged ? 220 : 90;
        for (int attempt = 0; attempt < attempts && extraTrees < treeCap; attempt++) {
            double ang = rng.nextDouble() * Math.PI * 2.0;
            double dist = (this.summitRadius + 5.0) + rng.nextDouble() * (this.baseRadius - this.summitRadius - 14.0);
            int tx = (int) Math.round(Math.cos(ang) * dist);
            int tz = (int) Math.round(Math.sin(ang) * dist);
            if (cellAt(tx, tz) != CellType.ROAD_RING) {
                continue;
            }
            if (isNearAnyDoor(tx, tz) || isNearArchOrStall(tx, tz)) {
                continue;
            }
            boolean tooClose = false;
            for (TreeSpec existing : this.trees) {
                if (Math.hypot(tx - existing.dx(), tz - existing.dz()) < 12.0) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            int openNeighbors = 0;
            for (Facing f : Facing.values()) {
                if (cellAt(tx + f.dx, tz + f.dz) == CellType.ROAD_RING) {
                    openNeighbors++;
                }
            }
            if (openNeighbors >= 3) {
                this.trees.add(new TreeSpec(tx, tz, surfaceYAt(tx, tz), rng.nextInt(3)));
                extraTrees++;
            }
        }
    }

    private boolean isNearAnyDoor(int x, int z) {
        for (BuildingPlot plot : this.plots) {
            Facing door = plot.doorFacing();
            int along = door.dx != 0 ? z - plot.doorZ() : x - plot.doorX();
            int out = (x - plot.doorX()) * door.dx + (z - plot.doorZ()) * door.dz;
            boolean doorHere = !plot.annex() && (out >= -1 && out <= 2)
                    && (Math.abs(along) <= (plot.kind() == PlotKind.HOUSE ? 1 : 2));
            if (doorHere) {
                return true;
            }
        }
        return false;
    }

    private boolean isNearArchOrStall(int x, int z) {
        for (ArchSpec arch : this.arches) {
            if (Math.abs(x - arch.dx()) <= 3 && Math.abs(z - arch.dz()) <= 3) {
                return true;
            }
        }
        for (StallSpec stall : this.stalls) {
            if (Math.abs(x - stall.dx()) <= 3 && Math.abs(z - stall.dz()) <= 3) {
                return true;
            }
        }
        return false;
    }

    private static void shuffle(int[][] arr, Random rng) {
        for (int i = arr.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int[] tmp = arr[i];
            arr[i] = arr[j];
            arr[j] = tmp;
        }
    }

    private boolean canReserveRect(boolean[][] occupied, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!inBounds(x, z)) {
                    return false;
                }
                if (occupied[x + this.gridHalf][z + this.gridHalf]) {
                    return false;
                }
            }
        }
        return true;
    }

    private void markOccupied(boolean[][] occupied, int x0, int z0, int x1, int z1, CellType type) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                occupied[x + this.gridHalf][z + this.gridHalf] = true;
                setCell(x, z, type);
            }
        }
    }

    private Facing pickRoadFacing(int x0, int z0, int x1, int z1) {
        int midX = x0 + (x1 - x0) / 2;
        int midZ = z0 + (z1 - z0) / 2;
        int[] scores = new int[4];
        Facing[] facings = Facing.values();

        for (int i = 0; i < facings.length; i++) {
            Facing f = facings[i];
            int score = 0;
            for (int step = 1; step <= 4; step++) {
                int tx = (f == Facing.WEST ? x0 - step : (f == Facing.EAST ? x1 + step : midX));
                int tz = (f == Facing.NORTH ? z0 - step : (f == Facing.SOUTH ? z1 + step : midZ));
                CellType ct = cellAt(tx, tz);
                if (ct == CellType.ROAD_MAIN || ct == CellType.PLAZA) {
                    score += (20 - step * 3);
                } else if (ct == CellType.ROAD_RING) {
                    score += (12 - step * 2);
                }
            }
            scores[i] = score;
        }

        int bestIdx = 0;
        for (int i = 1; i < 4; i++) {
            if (scores[i] > scores[bestIdx]) {
                bestIdx = i;
            }
        }
        if (scores[bestIdx] == 0) {
            return Math.abs(midX) >= Math.abs(midZ)
                    ? (midX > 0 ? Facing.WEST : Facing.EAST)
                    : (midZ > 0 ? Facing.NORTH : Facing.SOUTH);
        }
        return facings[bestIdx];
    }

    /**
     * Front doors must open onto streets that lead somewhere. A house without any such street along its walls becomes
     * the annex of a random neighbour: both share the ground floor level and an opening through their walls.
     */
    private void openHouses(Random rng) {
        boolean[][] streets = connectedStreets();
        boolean[] open = new boolean[this.plots.size()];
        for (int i = 0; i < open.length; i++) {
            BuildingPlot plot = this.plots.get(i);
            if (plot.kind() == PlotKind.HOUSE) {
                BuildingPlot turned = withStreetDoor(plot, streets);
                if (turned != null) {
                    this.plots.set(i, turned);
                    open[i] = true;
                }
            }
        }

        boolean progress = true;
        while (progress) {
            progress = false;
            boolean[] hosts = open.clone();
            for (int i = 0; i < open.length; i++) {
                BuildingPlot plot = this.plots.get(i);
                if (open[i] || plot.kind() != PlotKind.HOUSE) {
                    continue;
                }
                BuildingPlot merged = mergedWithNeighbour(plot, hosts, rng);
                if (merged != null) {
                    this.plots.set(i, merged);
                    open[i] = true;
                    progress = true;
                }
            }
        }

        for (int i = open.length - 1; i >= 0; i--) {
            BuildingPlot plot = this.plots.get(i);
            if (open[i] || plot.kind() != PlotKind.HOUSE) {
                continue;
            }
            for (int x = plot.minX(); x <= plot.maxX(); x++) {
                for (int z = plot.minZ(); z <= plot.maxZ(); z++) {
                    setCell(x, z, CellType.ROAD_RING);
                }
            }
            this.plots.remove(i);
        }
    }

    /** Street cells that can be walked to from the summit plaza, one step at a time. */
    private boolean[][] connectedStreets() {
        boolean[][] reached = new boolean[this.gridSize][this.gridSize];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        int start = this.towerRadius + 2;
        reached[start + this.gridHalf][this.gridHalf] = true;
        queue.add(new int[]{start, 0});
        while (!queue.isEmpty()) {
            int[] cell = queue.poll();
            for (Facing f : Facing.values()) {
                int x = cell[0] + f.dx;
                int z = cell[1] + f.dz;
                if (isStreet(cellAt(x, z)) && !reached[x + this.gridHalf][z + this.gridHalf]
                        && Math.abs(surfaceYAt(x, z) - surfaceYAt(cell[0], cell[1])) <= 1) {
                    reached[x + this.gridHalf][z + this.gridHalf] = true;
                    queue.add(new int[]{x, z});
                }
            }
        }
        return reached;
    }

    /** Whether the paving of this street cell carries a stair, up to a neighbouring cell one block higher. */
    public boolean hasStair(int dx, int dz) {
        CellType cell = cellAt(dx, dz);
        int aw = this.avenueHalfWidth;
        boolean gutter = cell == CellType.ROAD_MAIN && (Math.abs(dx) == aw || Math.abs(dz) == aw);
        if (!isStreet(cell) || cell == CellType.PLAZA || gutter) {
            return false;
        }
        for (Facing f : Facing.values()) {
            if (isStreet(cellAt(dx + f.dx, dz + f.dz)) && surfaceYAt(dx + f.dx, dz + f.dz) == surfaceYAt(dx, dz) + 1) {
                return true;
            }
        }
        return false;
    }

    /** Floor level of a door opening onto this cell: from a stair, nobody could get under a lintel at street level. */
    private int thresholdY(int streetX, int streetZ) {
        return surfaceYAt(streetX, streetZ) + (hasStair(streetX, streetZ) ? 1 : 0);
    }

    private static boolean isStreet(CellType cell) {
        return cell == CellType.ROAD_MAIN || cell == CellType.ROAD_RING || cell == CellType.PLAZA || cell == CellType.HARBOR;
    }

    /** The house with its door on a connected street, as close as possible to the wanted wall and to its middle. */
    private BuildingPlot withStreetDoor(BuildingPlot plot, boolean[][] streets) {
        BuildingPlot best = null;
        int bestScore = Integer.MAX_VALUE;
        for (Facing facing : Facing.values()) {
            int from = facing.dx != 0 ? plot.minZ() : plot.minX();
            int to = facing.dx != 0 ? plot.maxZ() : plot.maxX();
            int middle = from + (to - from) / 2;
            for (int at = from + 1; at < to; at++) {
                int score = Math.abs(at - middle) * 2 + (facing == plot.doorFacing() ? 0 : 1);
                if (score >= bestScore) {
                    continue;
                }
                BuildingPlot candidate = plot.enteredFrom(facing, at, plot.baseY(), plot.wallVariant(), false);
                int x = candidate.doorX() + facing.dx;
                int z = candidate.doorZ() + facing.dz;
                if (inBounds(x, z) && streets[x + this.gridHalf][z + this.gridHalf]) {
                    best = plot.enteredFrom(facing, at, thresholdY(x, z), plot.wallVariant(), false);
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private BuildingPlot mergedWithNeighbour(BuildingPlot plot, boolean[] hosts, Random rng) {
        int ground = surfaceYAt(plot.midX(), plot.midZ());
        List<BuildingPlot> near = new ArrayList<>();
        List<BuildingPlot> any = new ArrayList<>();
        for (int i = 0; i < hosts.length; i++) {
            if (!hosts[i]) {
                continue;
            }
            BuildingPlot host = this.plots.get(i);
            for (Facing facing : Facing.values()) {
                boolean touching = switch (facing) {
                    case WEST -> host.maxX() == plot.minX() - 1;
                    case EAST -> host.minX() == plot.maxX() + 1;
                    case NORTH -> host.maxZ() == plot.minZ() - 1;
                    case SOUTH -> host.minZ() == plot.maxZ() + 1;
                };
                int from = 1 + (facing.dx != 0 ? Math.max(host.minZ(), plot.minZ()) : Math.max(host.minX(), plot.minX()));
                int to = -1 + (facing.dx != 0 ? Math.min(host.maxZ(), plot.maxZ()) : Math.min(host.maxX(), plot.maxX()));
                if (!touching || from > to) {
                    continue;
                }
                BuildingPlot merged = plot.enteredFrom(facing, from + (to - from) / 2, host.baseY(), host.wallVariant(), true);
                any.add(merged);
                if (Math.abs(host.baseY() - ground) <= 4) {
                    near.add(merged);
                }
            }
        }
        List<BuildingPlot> choices = near.isEmpty() ? any : near;
        return choices.isEmpty() ? null : choices.get(rng.nextInt(choices.size()));
    }

    /** The annexes entered straight from this house. */
    public List<BuildingPlot> annexesOf(BuildingPlot host) {
        List<BuildingPlot> annexes = new ArrayList<>();
        for (BuildingPlot plot : this.plots) {
            if (plot.annex() && host.contains(plot.doorX() + plot.doorFacing().dx, plot.doorZ() + plot.doorFacing().dz)) {
                annexes.add(plot);
            }
        }
        return annexes;
    }

    /** The house and every annex reached through it. */
    public List<BuildingPlot> household(BuildingPlot house) {
        List<BuildingPlot> all = new ArrayList<>(List.of(house));
        for (int i = 0; i < all.size(); i++) {
            all.addAll(annexesOf(all.get(i)));
        }
        return all;
    }

    private int computeDoorBaseY(int x0, int z0, int x1, int z1, Facing doorFacing) {
        int midX = x0 + (x1 - x0) / 2;
        int midZ = z0 + (z1 - z0) / 2;
        int outsideX = switch (doorFacing) {
            case WEST -> x0 - 1;
            case EAST -> x1 + 1;
            default -> midX;
        };
        int outsideZ = switch (doorFacing) {
            case NORTH -> z0 - 1;
            case SOUTH -> z1 + 1;
            default -> midZ;
        };
        CellType outside = cellAt(outsideX, outsideZ);
        if (outside == CellType.ROAD_MAIN || outside == CellType.ROAD_RING || outside == CellType.PLAZA) {
            return surfaceYAt(outsideX, outsideZ);
        }
        return surfaceYAt(midX, midZ);
    }

    private void computeCrustBottom() {
        for (int ix = 0; ix < this.gridSize; ix++) {
            System.arraycopy(this.surfaceY[ix], 0, this.crustBottomY[ix], 0, this.gridSize);
        }
        for (BuildingPlot plot : this.plots) {
            int bottom = (plot.kind() == PlotKind.STARRY_SHOP) ? plot.baseY() - 7 : plot.baseY();
            for (int x = plot.minX(); x <= plot.maxX(); x++) {
                for (int z = plot.minZ(); z <= plot.maxZ(); z++) {
                    if (inBounds(x, z)) {
                        this.crustBottomY[x + this.gridHalf][z + this.gridHalf] = bottom;
                    }
                }
            }
        }
    }
}
