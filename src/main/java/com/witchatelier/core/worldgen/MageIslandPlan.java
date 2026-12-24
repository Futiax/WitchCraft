package com.witchatelier.core.worldgen;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

public final class MageIslandPlan {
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
    private final MageIslandPlan.CellType[][] cells;
    private final int[][] surfaceY;
    private final int[][] crustBottomY;
    private final EnumSet<MageIslandPlan.Facing> harborSides = EnumSet.noneOf(MageIslandPlan.Facing.class);
    private final List<MageIslandPlan.PierSpec> piers = new ArrayList<>();
    private final List<MageIslandPlan.BuildingPlot> plots = new ArrayList<>();
    private final List<MageIslandPlan.ArchSpec> arches = new ArrayList<>();
    private final List<MageIslandPlan.StallSpec> stalls = new ArrayList<>();

    private MageIslandPlan(long seed, int seaLevel) {
        this.seed = seed;
        this.seaLevel = seaLevel;
        Random rng = new Random(seed ^ 25358865598911028L);
        this.baseRadius = 60 + rng.nextInt(12);
        this.underwaterSkirt = 22;
        this.gridHalf = this.baseRadius + this.underwaterSkirt;
        this.gridSize = this.gridHalf * 2 + 1;
        this.summitY = seaLevel + 28;
        this.towerRadius = 7;
        this.towerHeight = 42;
        this.phase1 = rng.nextDouble() * Math.PI * 2.0;
        this.phase2 = rng.nextDouble() * Math.PI * 2.0;
        this.cells = new MageIslandPlan.CellType[this.gridSize][this.gridSize];
        this.surfaceY = new int[this.gridSize][this.gridSize];
        this.crustBottomY = new int[this.gridSize][this.gridSize];
        this.chooseHarbors(rng);
        this.buildTerrainAndRoads(rng);
        this.buildPierSpecs(rng);
        this.packBuildings(rng);
        this.computeCrustBottom();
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

    public List<MageIslandPlan.PierSpec> piers() {
        return this.piers;
    }

    public List<MageIslandPlan.BuildingPlot> plots() {
        return this.plots;
    }

    public List<MageIslandPlan.ArchSpec> arches() {
        return this.arches;
    }

    public List<MageIslandPlan.StallSpec> stalls() {
        return this.stalls;
    }

    public boolean inBounds(int dx, int dz) {
        int ix = dx + this.gridHalf;
        int iz = dz + this.gridHalf;
        return ix >= 0 && ix < this.gridSize && iz >= 0 && iz < this.gridSize;
    }

    public MageIslandPlan.CellType cellAt(int dx, int dz) {
        return !this.inBounds(dx, dz) ? MageIslandPlan.CellType.OCEAN : this.cells[dx + this.gridHalf][dz + this.gridHalf];
    }

    public int surfaceYAt(int dx, int dz) {
        return !this.inBounds(dx, dz) ? this.seaLevel : this.surfaceY[dx + this.gridHalf][dz + this.gridHalf];
    }

    public int crustBottomYAt(int dx, int dz) {
        return !this.inBounds(dx, dz) ? this.seaLevel : this.crustBottomY[dx + this.gridHalf][dz + this.gridHalf];
    }

    public double localRadius(double angle) {
        return this.baseRadius * (0.93 + 0.045 * Math.sin(3.0 * angle + this.phase1) + 0.025 * Math.cos(5.0 * angle + this.phase2));
    }

    public double underwaterSlopeFactor(int dx, int dz) {
        double r = Math.hypot(dx, dz);
        double angle = Math.atan2(dz, dx);
        double maxR = this.localRadius(angle);
        if (r <= maxR) {
            return 1.0;
        }

        double skirtWidth = 17.5 + 3.0 * Math.sin(4.0 * angle + this.phase2) + 1.5 * Math.cos(7.0 * angle + this.phase1);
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
        int roll = rng.nextInt(16);
        int pierCount = roll == 0 ? 3 : (roll < 4 ? 2 : 1);
        MageIslandPlan.Facing[] dirs = new MageIslandPlan.Facing[]{
            MageIslandPlan.Facing.NORTH, MageIslandPlan.Facing.SOUTH, MageIslandPlan.Facing.EAST, MageIslandPlan.Facing.WEST
        };

        for (int i = dirs.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            MageIslandPlan.Facing tmp = dirs[i];
            dirs[i] = dirs[j];
            dirs[j] = tmp;
        }

        for (int i = 0; i < pierCount; i++) {
            this.harborSides.add(dirs[i]);
        }
    }

    private void buildPierSpecs(Random rng) {
        for (MageIslandPlan.Facing dir : this.harborSides) {
            int harborDist = -1;

            for (int dist = 12; dist <= this.baseRadius + 4; dist++) {
                if (this.cellAt(dir.dx * dist, dir.dz * dist) == MageIslandPlan.CellType.HARBOR) {
                    harborDist = dist;
                    break;
                }
            }

            int startDist;
            if (harborDist > 0) {
                startDist = harborDist + 1;
            } else {
                double angle = Math.atan2(dir.dz, dir.dx);
                startDist = (int)Math.floor(this.localRadius(angle));
            }

            int pierLength = 15 + rng.nextInt(5);
            this.piers.add(new MageIslandPlan.PierSpec(dir, startDist, pierLength, this.seaLevel + 1));
        }
    }

    private boolean isHarborOpening(int dx, int dz) {
        if (Math.abs(dx) <= 2 && dz < 0) {
            return this.harborSides.contains(MageIslandPlan.Facing.NORTH);
        } else if (Math.abs(dx) <= 2 && dz > 0) {
            return this.harborSides.contains(MageIslandPlan.Facing.SOUTH);
        } else if (Math.abs(dz) <= 2 && dx < 0) {
            return this.harborSides.contains(MageIslandPlan.Facing.WEST);
        } else {
            return Math.abs(dz) <= 2 && dx > 0 ? this.harborSides.contains(MageIslandPlan.Facing.EAST) : false;
        }
    }

    private void setCell(int dx, int dz, MageIslandPlan.CellType type) {
        if (this.inBounds(dx, dz)) {
            this.cells[dx + this.gridHalf][dz + this.gridHalf] = type;
        }
    }

    private void setSurfaceY(int dx, int dz, int y) {
        if (this.inBounds(dx, dz)) {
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
                double maxR = this.localRadius(angle);
                if (r > maxR) {
                    this.setCell(dx, dz, MageIslandPlan.CellType.OCEAN);
                    this.setSurfaceY(dx, dz, this.seaLevel);
                } else {
                    int elev;
                    if (r <= 11.5) {
                        elev = this.summitY;
                    } else {
                        double t = Math.min(1.0, Math.max(0.0, (r - 11.5) / Math.max(1.0, maxR - 13.5)));
                        double curve = Math.pow(1.0 - t, 1.18);
                        double ripple = 0.7 * Math.sin(dx * 0.12 + this.phase1) * Math.cos(dz * 0.12 + this.phase2);
                        elev = this.seaLevel + 3 + (int)Math.round((this.summitY - (this.seaLevel + 3)) * curve + ripple * (1.0 - t));
                    }

                    this.setSurfaceY(dx, dz, Math.max(this.seaLevel + 3, elev));
                    if (r <= this.towerRadius + 0.4) {
                        this.setCell(dx, dz, MageIslandPlan.CellType.TOWER);
                    } else if (r <= 11.5) {
                        this.setCell(dx, dz, MageIslandPlan.CellType.PLAZA);
                    } else if (r > maxR - 2.4) {
                        if (this.isHarborOpening(dx, dz)) {
                            this.setCell(dx, dz, MageIslandPlan.CellType.HARBOR);
                            this.setSurfaceY(dx, dz, this.seaLevel + 1);
                        } else {
                            this.setCell(dx, dz, MageIslandPlan.CellType.SEAWALL);
                        }
                    } else if (Math.abs(dx) > 2 && Math.abs(dz) > 2) {
                        int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                        boolean onRing1 = Math.abs(cheb - ring1) <= 1 && r < maxR - 4.0;
                        boolean onRing2 = Math.abs(cheb - ring2) <= 1 && r < maxR - 4.0;
                        boolean onRing3 = Math.abs(cheb - ring3) <= 1 && r < maxR - 4.0;
                        if (!onRing1 && !onRing2 && !onRing3) {
                            this.setCell(dx, dz, MageIslandPlan.CellType.BUILDING);
                        } else {
                            this.setCell(dx, dz, MageIslandPlan.CellType.ROAD_RING);
                        }
                    } else {
                        this.setCell(dx, dz, MageIslandPlan.CellType.ROAD_MAIN);
                    }
                }
            }
        }

        this.smoothRadialAvenue(MageIslandPlan.Facing.EAST);
        this.smoothRadialAvenue(MageIslandPlan.Facing.WEST);
        this.smoothRadialAvenue(MageIslandPlan.Facing.SOUTH);
        this.smoothRadialAvenue(MageIslandPlan.Facing.NORTH);
        int[] archRadii = new int[]{16, Math.round(this.baseRadius * 0.48F), Math.round(this.baseRadius * 0.76F)};

        for (int ar : archRadii) {
            if (ar < this.baseRadius - 7) {
                this.arches.add(new MageIslandPlan.ArchSpec(0, -ar, false, this.surfaceYAt(0, -ar)));
                this.arches.add(new MageIslandPlan.ArchSpec(0, ar, false, this.surfaceYAt(0, ar)));
                this.arches.add(new MageIslandPlan.ArchSpec(-ar, 0, true, this.surfaceYAt(-ar, 0)));
                this.arches.add(new MageIslandPlan.ArchSpec(ar, 0, true, this.surfaceYAt(ar, 0)));
            }
        }

        int[] stallRadii = new int[]{19, 27, 37, 47};

        for (int sr : stallRadii) {
            if (sr < this.baseRadius - 8) {
                if (rng.nextBoolean()) {
                    this.stalls.add(new MageIslandPlan.StallSpec(2, -sr, MageIslandPlan.Facing.WEST, this.surfaceYAt(2, -sr), rng.nextInt(3)));
                }

                if (rng.nextBoolean()) {
                    this.stalls.add(new MageIslandPlan.StallSpec(-2, sr, MageIslandPlan.Facing.EAST, this.surfaceYAt(-2, sr), rng.nextInt(3)));
                }

                if (rng.nextBoolean()) {
                    this.stalls.add(new MageIslandPlan.StallSpec(sr, 2, MageIslandPlan.Facing.NORTH, this.surfaceYAt(sr, 2), rng.nextInt(3)));
                }

                if (rng.nextBoolean()) {
                    this.stalls.add(new MageIslandPlan.StallSpec(-sr, -2, MageIslandPlan.Facing.SOUTH, this.surfaceYAt(-sr, -2), rng.nextInt(3)));
                }
            }
        }
    }

    private void smoothRadialAvenue(MageIslandPlan.Facing dir) {
        boolean hasHarbor = this.harborSides.contains(dir);
        int harborDist = -1;
        if (hasHarbor) {
            for (int dist = 12; dist <= this.baseRadius + 2; dist++) {
                if (this.cellAt(dir.dx * dist, dir.dz * dist) == MageIslandPlan.CellType.HARBOR) {
                    harborDist = dist;
                    break;
                }
            }
        }

        int prevY = this.summitY;

        for (int dist = 12; dist <= this.baseRadius + 2; dist++) {
            int cx = dir.dx * dist;
            int cz = dir.dz * dist;
            MageIslandPlan.CellType centerType = this.cellAt(cx, cz);
            if (centerType == MageIslandPlan.CellType.OCEAN || centerType == MageIslandPlan.CellType.SEAWALL) {
                break;
            }

            int rawY = this.surfaceYAt(cx, cz);
            int smoothY = Math.min(prevY, Math.max(prevY - 1, rawY));
            if (hasHarbor && harborDist > 0) {
                if (centerType != MageIslandPlan.CellType.HARBOR && dist < harborDist) {
                    int stepsToHarbor = harborDist - dist;
                    int maxRampY = this.seaLevel + 1 + stepsToHarbor;
                    smoothY = Math.min(smoothY, maxRampY);
                    smoothY = Math.max(this.seaLevel + 1, Math.min(prevY, smoothY));
                } else {
                    smoothY = this.seaLevel + 1;
                }
            }

            prevY = smoothY;

            for (int w = -2; w <= 2; w++) {
                int rx = cx + (dir.dz != 0 ? w : 0);
                int rz = cz + (dir.dx != 0 ? w : 0);
                MageIslandPlan.CellType ct = this.cellAt(rx, rz);
                if (ct == MageIslandPlan.CellType.ROAD_MAIN || ct == MageIslandPlan.CellType.HARBOR) {
                    this.setSurfaceY(rx, rz, smoothY);
                }
            }
        }
    }

    private void packBuildings(Random rng) {
        boolean[][] occupied = new boolean[this.gridSize][this.gridSize];

        for (int ix = 0; ix < this.gridSize; ix++) {
            for (int iz = 0; iz < this.gridSize; iz++) {
                occupied[ix][iz] = this.cells[ix][iz] != MageIslandPlan.CellType.BUILDING;
            }
        }

        int shopTarget = 2 + (rng.nextInt(3) == 0 ? 1 : 0);
        int shopSpan = 14;
        int ring1 = Math.round(this.baseRadius * 0.28F);
        int ring2 = Math.round(this.baseRadius * 0.61F);
        int band1 = ring1 + 2;
        int band2 = ring2 + 2;
        int[][] shopCandidates = new int[][]{
            {3, band1},
            {-3 - shopSpan, band1},
            {3, -band1 - shopSpan},
            {-3 - shopSpan, -band1 - shopSpan},
            {band1, 3},
            {band1, -3 - shopSpan},
            {-band1 - shopSpan, 3},
            {-band1 - shopSpan, -3 - shopSpan},
            {3, band2},
            {-3 - shopSpan, band2},
            {3, -band2 - shopSpan},
            {-3 - shopSpan, -band2 - shopSpan},
            {band2, 3},
            {band2, -3 - shopSpan},
            {-band2 - shopSpan, 3},
            {-band2 - shopSpan, -3 - shopSpan}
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
            if (this.canReserveRect(occupied, x0, z0, x1, z1)) {
                this.markOccupied(occupied, x0, z0, x1, z1, MageIslandPlan.CellType.SHOP);
                MageIslandPlan.Facing doorFacing = this.pickRoadFacing(x0, z0, x1, z1);
                int doorY = this.computeDoorBaseY(x0, z0, x1, z1, doorFacing);
                this.plots
                    .add(new MageIslandPlan.BuildingPlot(x0, z0, x1, z1, doorY, 3, doorFacing, MageIslandPlan.PlotKind.STARRY_SHOP, shopsPlaced % 2 == 0, 0));
                shopsPlaced++;
            }
        }

        int rareSpan = 10;
        int[][] rareCandidates = new int[][]{
            {3, band1},
            {-3 - rareSpan, band1},
            {3, -band1 - rareSpan},
            {-3 - rareSpan, -band1 - rareSpan},
            {band1, 3},
            {band1, -3 - rareSpan},
            {-band1 - rareSpan, 3},
            {-band1 - rareSpan, -3 - rareSpan},
            {3, band2},
            {-3 - rareSpan, band2},
            {3, -band2 - rareSpan},
            {-3 - rareSpan, -band2 - rareSpan},
            {band2, 3},
            {band2, -3 - rareSpan},
            {-band2 - rareSpan, 3},
            {-band2 - rareSpan, -3 - rareSpan}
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
            if (this.canReserveRect(occupied, x0, z0, x1, z1)) {
                this.markOccupied(occupied, x0, z0, x1, z1, MageIslandPlan.CellType.SHOP);
                MageIslandPlan.Facing doorFacing = this.pickRoadFacing(x0, z0, x1, z1);
                int doorY = this.computeDoorBaseY(x0, z0, x1, z1, doorFacing);
                if (wantInfirmary) {
                    this.plots
                        .add(
                            new MageIslandPlan.BuildingPlot(
                                x0, z0, x1, z1, doorY, 2, doorFacing, MageIslandPlan.PlotKind.HERBALIST_INFIRMARY, rng.nextBoolean(), 0
                            )
                        );
                    wantInfirmary = false;
                } else {
                    this.plots.add(new MageIslandPlan.BuildingPlot(x0, z0, x1, z1, doorY, 4, doorFacing, MageIslandPlan.PlotKind.TOME_TOWER, true, 0));
                    wantTomeTower = false;
                }
            }
        }

        for (int dz = -this.baseRadius; dz <= this.baseRadius; dz++) {
            for (int dx = -this.baseRadius; dx <= this.baseRadius; dx++) {
                if (this.inBounds(dx, dz) && !occupied[dx + this.gridHalf][dz + this.gridHalf]) {
                    int targetW = 6 + rng.nextInt(4);
                    int targetD = 6 + rng.nextInt(4);
                    int maxX = dx;

                    while (maxX - dx + 1 < targetW && this.canReserveRect(occupied, dx, dz, maxX + 1, dz)) {
                        maxX++;
                    }

                    int maxZ = dz;

                    while (maxZ - dz + 1 < targetD && this.canReserveRect(occupied, dx, dz, maxX, maxZ + 1)) {
                        maxZ++;
                    }

                    if (maxX - dx + 1 >= 3 && maxZ - dz + 1 >= 3) {
                        this.markOccupied(occupied, dx, dz, maxX, maxZ, MageIslandPlan.CellType.BUILDING);
                        MageIslandPlan.Facing doorFacing = this.pickRoadFacing(dx, dz, maxX, maxZ);
                        int baseY = this.computeDoorBaseY(dx, dz, maxX, maxZ, doorFacing);
                        int floors = maxX - dx + 1 >= 6 && maxZ - dz + 1 >= 6 && rng.nextInt(3) != 0 ? 3 : 2;
                        boolean ridgeX = maxX - dx >= maxZ - dz;
                        this.plots
                            .add(
                                new MageIslandPlan.BuildingPlot(
                                    dx, dz, maxX, maxZ, baseY, floors, doorFacing, MageIslandPlan.PlotKind.HOUSE, ridgeX, rng.nextInt(3)
                                )
                            );
                    } else {
                        occupied[dx + this.gridHalf][dz + this.gridHalf] = true;
                        this.setCell(dx, dz, MageIslandPlan.CellType.ROAD_RING);
                    }
                }
            }
        }
    }

    private boolean canReserveRect(boolean[][] occupied, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!this.inBounds(x, z)) {
                    return false;
                }

                if (occupied[x + this.gridHalf][z + this.gridHalf]) {
                    return false;
                }
            }
        }

        return true;
    }

    private void markOccupied(boolean[][] occupied, int x0, int z0, int x1, int z1, MageIslandPlan.CellType type) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                occupied[x + this.gridHalf][z + this.gridHalf] = true;
                this.setCell(x, z, type);
            }
        }
    }

    private MageIslandPlan.Facing pickRoadFacing(int x0, int z0, int x1, int z1) {
        int midX = (x0 + x1) / 2;
        int midZ = (z0 + z1) / 2;
        int[] scores = new int[4];
        MageIslandPlan.Facing[] facings = MageIslandPlan.Facing.values();

        for (int i = 0; i < facings.length; i++) {
            MageIslandPlan.Facing f = facings[i];
            int score = 0;

            for (int step = 1; step <= 4; step++) {
                int tx = f == MageIslandPlan.Facing.WEST ? x0 - step : (f == MageIslandPlan.Facing.EAST ? x1 + step : midX);
                int tz = f == MageIslandPlan.Facing.NORTH ? z0 - step : (f == MageIslandPlan.Facing.SOUTH ? z1 + step : midZ);
                MageIslandPlan.CellType ct = this.cellAt(tx, tz);
                if (ct == MageIslandPlan.CellType.ROAD_MAIN || ct == MageIslandPlan.CellType.PLAZA) {
                    score += 20 - step * 3;
                } else if (ct == MageIslandPlan.CellType.ROAD_RING) {
                    score += 12 - step * 2;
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
                ? (midX > 0 ? MageIslandPlan.Facing.WEST : MageIslandPlan.Facing.EAST)
                : (midZ > 0 ? MageIslandPlan.Facing.NORTH : MageIslandPlan.Facing.SOUTH);
        } else {
            return facings[bestIdx];
        }
    }

    private int computeDoorBaseY(int x0, int z0, int x1, int z1, MageIslandPlan.Facing doorFacing) {
        int midX = (x0 + x1) / 2;
        int midZ = (z0 + z1) / 2;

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
        MageIslandPlan.CellType outside = this.cellAt(outsideX, outsideZ);
        return outside != MageIslandPlan.CellType.ROAD_MAIN && outside != MageIslandPlan.CellType.ROAD_RING && outside != MageIslandPlan.CellType.PLAZA
            ? this.surfaceYAt(midX, midZ)
            : this.surfaceYAt(outsideX, outsideZ);
    }

    private void computeCrustBottom() {
        for (int ix = 0; ix < this.gridSize; ix++) {
            System.arraycopy(this.surfaceY[ix], 0, this.crustBottomY[ix], 0, this.gridSize);
        }

        for (MageIslandPlan.BuildingPlot plot : this.plots) {
            int bottom = plot.kind() == MageIslandPlan.PlotKind.STARRY_SHOP ? plot.baseY() - 7 : plot.baseY();

            for (int x = plot.minX(); x <= plot.maxX(); x++) {
                for (int z = plot.minZ(); z <= plot.maxZ(); z++) {
                    if (this.inBounds(x, z)) {
                        this.crustBottomY[x + this.gridHalf][z + this.gridHalf] = bottom;
                    }
                }
            }
        }
    }

    public record ArchSpec(int dx, int dz, boolean alongX, int baseY) {
    }

    public record BuildingPlot(
        int minX,
        int minZ,
        int maxX,
        int maxZ,
        int baseY,
        int floors,
        MageIslandPlan.Facing doorFacing,
        MageIslandPlan.PlotKind kind,
        boolean roofRidgeX,
        int wallVariant
    ) {
        public int width() {
            return this.maxX - this.minX + 1;
        }

        public int depth() {
            return this.maxZ - this.minZ + 1;
        }

        public int roofBaseY() {
            int floorHeight = this.kind == MageIslandPlan.PlotKind.HOUSE ? 4 : 5;
            return this.baseY + this.floors * floorHeight;
        }
    }

    public enum CellType {
        OCEAN,
        SEAWALL,
        HARBOR,
        TOWER,
        PLAZA,
        ROAD_MAIN,
        ROAD_RING,
        BUILDING,
        SHOP;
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

    public record PierSpec(MageIslandPlan.Facing direction, int startDist, int length, int deckY) {
    }

    public enum PlotKind {
        HOUSE,
        STARRY_SHOP,
        HERBALIST_INFIRMARY,
        TOME_TOWER;
    }

    public record StallSpec(int dx, int dz, MageIslandPlan.Facing facing, int baseY, int colorVariant) {
    }
}
