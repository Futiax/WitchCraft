package com.witchatelier.core.worldgen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

/**
 * Pure-Java deterministic layout planner for a conical Mage Island City (Kalhn-inspired):
 * 1. Conical hillside elevation profile rising from coastal seawalls to a central summit plateau.
 * 2. Stepped radial avenues (with arches & market stalls) + 3 concentric ring alleys.
 * 3. Wooden harbor piers (always 1, 1/4 chance for 2, 1/16 chance for 3).
 * 4. Dense wall-to-wall building plot packing ("croûte de ville") + 2-3 reserved Starry Shop plots.
 * 5. Smooth organic underwater island skirt blending into vanilla seabed starting 3 blocks below sea level.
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

    public record PierSpec(Facing direction, int startDist, int length, int deckY) {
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
            int floorHeight = (this.kind == PlotKind.HOUSE) ? 4 : 5;
            return this.baseY + this.floors * floorHeight;
        }
    }

    private final long seed;
    private final int seaLevel;
    private final int baseRadius;
    private final int underwaterSkirt;
    private final int gridHalf;
    private final int gridSize;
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
    private final List<BuildingPlot> plots = new ArrayList<>();
    private final List<ArchSpec> arches = new ArrayList<>();
    private final List<StallSpec> stalls = new ArrayList<>();

    private MageIslandPlan(long seed, int seaLevel) {
        this.seed = seed;
        this.seaLevel = seaLevel;
        Random rng = new Random(seed ^ 0x5A17C0FFEE1234L);
        this.baseRadius = 60 + rng.nextInt(12); // ~30% larger: 60..71 blocks radius (~120-142 diameter)
        this.underwaterSkirt = 22;
        this.gridHalf = this.baseRadius + this.underwaterSkirt; // max 93 (< 128 vanilla 8-chunk structure range)
        this.gridSize = this.gridHalf * 2 + 1;
        this.summitY = seaLevel + 28; // ~91, keeping a graceful conical slope for the larger radius
        this.towerRadius = 7;
        this.towerHeight = 42;
        this.phase1 = rng.nextDouble() * Math.PI * 2.0;
        this.phase2 = rng.nextDouble() * Math.PI * 2.0;

        this.cells = new CellType[this.gridSize][this.gridSize];
        this.surfaceY = new int[this.gridSize][this.gridSize];
        this.crustBottomY = new int[this.gridSize][this.gridSize];

        chooseHarbors(rng);
        buildTerrainAndRoads(rng);
        buildPierSpecs(rng);
        packBuildings(rng);
        computeCrustBottom();
    }

    public static MageIslandPlan generate(long seed, int seaLevel) {
        return new MageIslandPlan(seed, seaLevel);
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

    public double localRadius(double angle) {
        return this.baseRadius * (0.93
                + 0.045 * Math.sin(3.0 * angle + this.phase1)
                + 0.025 * Math.cos(5.0 * angle + this.phase2));
    }

    /**
     * Smooth natural island underwater slope factor in [0, 1] for ocean columns outside the seawall.
     * 1.0 right against the seawall base, curving smoothly to 0.0 over 14..21 blocks into the vanilla seabed.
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
        // Concave coastal shelf curve: starts at 1.0 at seawall and eases smoothly to 0.0 with zero slope at seabed
        double base = (1.0 - t) * (1.0 - t) * (1.0 + 0.55 * t);
        double organic = 0.94 + 0.06 * Math.sin(dx * 0.17 + this.phase1) * Math.cos(dz * 0.17 + this.phase2);
        return Math.max(0.0, Math.min(1.0, base * organic));
    }

    private void chooseHarbors(Random rng) {
        // 100% chance of 1 harbor pier, 1/4 chance of >= 2, 1/16 chance of 3
        int roll = rng.nextInt(16);
        int pierCount = (roll == 0) ? 3 : (roll < 4 ? 2 : 1);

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
            for (int dist = 12; dist <= this.baseRadius + 4; dist++) {
                if (cellAt(dir.dx * dist, dir.dz * dist) == CellType.HARBOR) {
                    harborDist = dist;
                    break;
                }
            }
            int startDist;
            if (harborDist > 0) {
                // Always start the wooden pier 1 block seaward of the innermost HARBOR cell so the
                // HARBOR transition stair at harborDist is NEVER overwritten and steps cleanly (+0.5 block)!
                startDist = harborDist + 1;
            } else {
                double angle = Math.atan2(dir.dz, dir.dx);
                startDist = (int) Math.floor(localRadius(angle));
            }
            int pierLength = 15 + rng.nextInt(5); // 15..19 blocks into the open ocean
            this.piers.add(new PierSpec(dir, startDist, pierLength, this.seaLevel + 1));
        }
    }

    private boolean isHarborOpening(int dx, int dz) {
        if (Math.abs(dx) <= 2 && dz < 0) {
            return this.harborSides.contains(Facing.NORTH);
        }
        if (Math.abs(dx) <= 2 && dz > 0) {
            return this.harborSides.contains(Facing.SOUTH);
        }
        if (Math.abs(dz) <= 2 && dx < 0) {
            return this.harborSides.contains(Facing.WEST);
        }
        if (Math.abs(dz) <= 2 && dx > 0) {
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
        int ring1 = Math.round(this.baseRadius * 0.28F);
        int ring2 = Math.round(this.baseRadius * 0.61F);
        int ring3 = Math.round(this.baseRadius * 0.86F);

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

                // Smooth conical hillside elevation from summit down to seawall
                int elev;
                if (r <= 11.5) {
                    elev = this.summitY;
                } else {
                    double t = Math.min(1.0, Math.max(0.0, (r - 11.5) / Math.max(1.0, maxR - 13.5)));
                    double curve = Math.pow(1.0 - t, 1.18);
                    double ripple = 0.7 * Math.sin(dx * 0.12 + this.phase1) * Math.cos(dz * 0.12 + this.phase2);
                    elev = this.seaLevel + 3 + (int) Math.round((this.summitY - (this.seaLevel + 3)) * curve + ripple * (1.0 - t));
                }
                setSurfaceY(dx, dz, Math.max(this.seaLevel + 3, elev));

                // Classify base zones
                if (r <= this.towerRadius + 0.4) {
                    setCell(dx, dz, CellType.TOWER);
                } else if (r <= 11.5) {
                    setCell(dx, dz, CellType.PLAZA);
                } else if (r > maxR - 2.4) {
                    if (isHarborOpening(dx, dz)) {
                        setCell(dx, dz, CellType.HARBOR);
                        setSurfaceY(dx, dz, this.seaLevel + 1);
                    } else {
                        setCell(dx, dz, CellType.SEAWALL);
                    }
                } else if (Math.abs(dx) <= 2 || Math.abs(dz) <= 2) {
                    setCell(dx, dz, CellType.ROAD_MAIN);
                } else {
                    int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                    boolean onRing1 = Math.abs(cheb - ring1) <= 1 && r < maxR - 4.0;
                    boolean onRing2 = Math.abs(cheb - ring2) <= 1 && r < maxR - 4.0;
                    boolean onRing3 = Math.abs(cheb - ring3) <= 1 && r < maxR - 4.0;
                    if (onRing1 || onRing2 || onRing3) {
                        setCell(dx, dz, CellType.ROAD_RING);
                    } else {
                        setCell(dx, dz, CellType.BUILDING);
                    }
                }
            }
        }

        // Smooth all 4 radial avenues monotonically outward so stairs step cleanly by at most 1 block
        smoothRadialAvenue(Facing.EAST);
        smoothRadialAvenue(Facing.WEST);
        smoothRadialAvenue(Facing.SOUTH);
        smoothRadialAvenue(Facing.NORTH);

        // Stone street arches spanning the 4 stepped radial avenues
        int[] archRadii = {16, Math.round(this.baseRadius * 0.48F), Math.round(this.baseRadius * 0.76F)};
        for (int ar : archRadii) {
            if (ar < this.baseRadius - 7) {
                this.arches.add(new ArchSpec(0, -ar, false, surfaceYAt(0, -ar)));
                this.arches.add(new ArchSpec(0, ar, false, surfaceYAt(0, ar)));
                this.arches.add(new ArchSpec(-ar, 0, true, surfaceYAt(-ar, 0)));
                this.arches.add(new ArchSpec(ar, 0, true, surfaceYAt(ar, 0)));
            }
        }

        // Market stalls tucked along the edges of the stepped avenues
        int[] stallRadii = {19, 27, 37, 47};
        for (int sr : stallRadii) {
            if (sr >= this.baseRadius - 8) {
                continue;
            }
            if (rng.nextBoolean()) {
                this.stalls.add(new StallSpec(2, -sr, Facing.WEST, surfaceYAt(2, -sr), rng.nextInt(3)));
            }
            if (rng.nextBoolean()) {
                this.stalls.add(new StallSpec(-2, sr, Facing.EAST, surfaceYAt(-2, sr), rng.nextInt(3)));
            }
            if (rng.nextBoolean()) {
                this.stalls.add(new StallSpec(sr, 2, Facing.NORTH, surfaceYAt(sr, 2), rng.nextInt(3)));
            }
            if (rng.nextBoolean()) {
                this.stalls.add(new StallSpec(-sr, -2, Facing.SOUTH, surfaceYAt(-sr, -2), rng.nextInt(3)));
            }
        }
    }

    private void smoothRadialAvenue(Facing dir) {
        boolean hasHarbor = this.harborSides.contains(dir);
        int harborDist = -1;
        if (hasHarbor) {
            for (int dist = 12; dist <= this.baseRadius + 2; dist++) {
                if (cellAt(dir.dx * dist, dir.dz * dist) == CellType.HARBOR) {
                    harborDist = dist;
                    break;
                }
            }
        }

        int prevY = this.summitY;
        for (int dist = 12; dist <= this.baseRadius + 2; dist++) {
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
                    // Exact match to wooden pier deckY (seaLevel + 1)
                    smoothY = this.seaLevel + 1;
                } else {
                    // Smoothly ramp down 1 block per step into the harbor quay so there is NEVER a cliff!
                    int stepsToHarbor = harborDist - dist;
                    int maxRampY = (this.seaLevel + 1) + stepsToHarbor;
                    smoothY = Math.min(smoothY, maxRampY);
                    smoothY = Math.max(this.seaLevel + 1, Math.min(prevY, smoothY));
                }
            }
            prevY = smoothY;

            for (int w = -2; w <= 2; w++) {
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

        // 1. Reserve 2-3 grand Starry Shop plots (15x15) cleanly nestled between the concentric rings & main avenues
        int shopTarget = 2 + (rng.nextInt(3) == 0 ? 1 : 0);
        int shopSpan = 14; // 15x15 footprint (x0..x0+14, z0..z0+14)
        int ring1 = Math.round(this.baseRadius * 0.28F);
        int ring2 = Math.round(this.baseRadius * 0.61F);
        int band1 = ring1 + 2;
        int band2 = ring2 + 2;
        int[][] shopCandidates = {
                {3, band1}, {-3 - shopSpan, band1}, {3, -band1 - shopSpan}, {-3 - shopSpan, -band1 - shopSpan},
                {band1, 3}, {band1, -3 - shopSpan}, {-band1 - shopSpan, 3}, {-band1 - shopSpan, -3 - shopSpan},
                {3, band2}, {-3 - shopSpan, band2}, {3, -band2 - shopSpan}, {-3 - shopSpan, -band2 - shopSpan},
                {band2, 3}, {band2, -3 - shopSpan}, {-band2 - shopSpan, 3}, {-band2 - shopSpan, -3 - shopSpan}
        };
        for (int i = shopCandidates.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int[] tmp = shopCandidates[i];
            shopCandidates[i] = shopCandidates[j];
            shopCandidates[j] = tmp;
        }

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

        // 1b. Rare special city building variants (11x11 footprint):
        //     - Kalhn Herbalist Infirmary (~40% chance per island)
        //     - Tower of Tomes (~35% chance per island)
        int rareSpan = 10; // 11x11 footprint
        int[][] rareCandidates = {
                {3, band1}, {-3 - rareSpan, band1}, {3, -band1 - rareSpan}, {-3 - rareSpan, -band1 - rareSpan},
                {band1, 3}, {band1, -3 - rareSpan}, {-band1 - rareSpan, 3}, {-band1 - rareSpan, -3 - rareSpan},
                {3, band2}, {-3 - rareSpan, band2}, {3, -band2 - rareSpan}, {-3 - rareSpan, -band2 - rareSpan},
                {band2, 3}, {band2, -3 - rareSpan}, {-band2 - rareSpan, 3}, {-band2 - rareSpan, -3 - rareSpan}
        };
        for (int i = rareCandidates.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int[] tmp = rareCandidates[i];
            rareCandidates[i] = rareCandidates[j];
            rareCandidates[j] = tmp;
        }
        boolean wantInfirmary = rng.nextInt(100) < 40;
        boolean wantTomeTower = rng.nextInt(100) < 35;
        for (int[] cand : rareCandidates) {
            if (!wantInfirmary && !wantTomeTower) {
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
            if (wantInfirmary) {
                this.plots.add(new BuildingPlot(x0, z0, x1, z1, doorY, 2, doorFacing, PlotKind.HERBALIST_INFIRMARY, rng.nextBoolean(), 0));
                wantInfirmary = false;
            } else {
                this.plots.add(new BuildingPlot(x0, z0, x1, z1, doorY, 4, doorFacing, PlotKind.TOME_TOWER, true, 0));
                wantTomeTower = false;
            }
        }

        // 2. Pack dense wall-to-wall Mediterranean houses across ALL remaining hillside cells
        for (int dz = -this.baseRadius; dz <= this.baseRadius; dz++) {
            for (int dx = -this.baseRadius; dx <= this.baseRadius; dx++) {
                if (!inBounds(dx, dz) || occupied[dx + this.gridHalf][dz + this.gridHalf]) {
                    continue;
                }
                int targetW = 6 + rng.nextInt(4); // 6..9 blocks wide
                int targetD = 6 + rng.nextInt(4); // 6..9 blocks deep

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

        // 3. Now that every alley is known, give every house a way out
        openHouses(rng);

        // 4. No arch may plant its pillars in a doorway, nor right in front of it
        this.arches.removeIf(arch -> {
            for (int side : new int[]{-3, 3}) {
                int x = arch.dx() + (arch.alongX() ? 0 : side);
                int z = arch.dz() + (arch.alongX() ? side : 0);
                for (BuildingPlot plot : this.plots) {
                    Facing door = plot.doorFacing();
                    int along = door.dx != 0 ? z - plot.doorZ() : x - plot.doorX();
                    int out = (x - plot.doorX()) * door.dx + (z - plot.doorZ()) * door.dz;
                    boolean doorHere = !plot.annex() && (out == 0 || out == 1)
                            && (along == 0 || (along == 1 && plot.kind() != PlotKind.HOUSE));
                    if (doorHere) {
                        return true;
                    }
                }
            }
            return false;
        });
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

        // Houses deep in a block may need several rounds: a new annex can welcome the next one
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

        // Walled in by shops and courtyards only: the plot joins the courtyard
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
        boolean gutter = cell == CellType.ROAD_MAIN && (Math.abs(dx) == 2 || Math.abs(dz) == 2);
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
                // The opening leads from room to room, never into a corner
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
