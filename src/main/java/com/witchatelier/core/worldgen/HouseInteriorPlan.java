package com.witchatelier.core.worldgen;

import com.witchatelier.core.worldgen.MageIslandPlan.BuildingPlot;
import com.witchatelier.core.worldgen.MageIslandPlan.Facing;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Furnishes one hillside house of the mage island: a way up, a trade on the ground floor, rooms above.
 * <p>
 * Everything is derived from the plot and the island seed, so that a house cut by chunk borders comes out the same from
 * every chunk. No piece of furniture is ever kept if it would cut the floor in two, or lock a door, a stair or a chest.
 * Coordinates are relative to the plot corner (0 is the wall) and to the ground floor level.
 */
public final class HouseInteriorPlan {
    /** Height of a storey, floor included. */
    public static final int STOREY = 4;

    public enum Part {
        STAIRS, LADDER, OPENING, CHIMNEY, CHIMNEY_TOP, HEARTH_FIRE, HEARTH_BRICK, FENCE,
        LANTERN, RUG, TABLE, CHAIR, CANDLE, POT_PLANT, HANGING_ROOTS,
        BARREL, SHELF, CHEST, BED_HEAD, BED_FOOT, COUNTER, DESK, INKWELL, LECTERN,
        CRAFTING, FURNACE, SMOKER, CAULDRON, COMPOSTER, LOOM, WOOL, STONECUTTER, DECORATED_POT, CLAY,
        CARTOGRAPHY, GRINDSTONE, FLETCHING, KELP, HAY, PLANTER, PLANT, BREWING, FLASK_FIRE, FLASK, CAKE
    }

    public enum Theme {
        COMMON_ROOM, BAKER, CALLIGRAPHER, HERBALIST, WEAVER, POTTER, SCHOLAR, FISHER, STORAGE, BEDROOM
    }

    /** {@code facing} is the side the block looks at (for stairs and beds, the way they climb or point to). */
    public record Placement(int x, int y, int z, Part part, Facing facing, int variant) {
    }

    private interface Builder {
        void put(int x, int z, int index, Facing facing);
    }

    private static final class Room {
        final int floorY;
        final boolean[][] blocked;
        final boolean[][] reserved;
        final boolean[][] noLantern;
        final boolean[][] bareFloor;

        Room(int floorY, int width, int depth) {
            this.floorY = floorY;
            this.blocked = new boolean[width + 2][depth + 2];
            this.reserved = new boolean[width + 2][depth + 2];
            this.noLantern = new boolean[width + 2][depth + 2];
            this.bareFloor = new boolean[width + 2][depth + 2];
        }
    }

    private final int width;
    private final int depth;
    private final int storeys;
    private final Random rng;
    private final int color;
    private final int ridgeHeight;
    private final Room[] rooms;
    private final List<Theme> themes = new ArrayList<>();
    private final List<Placement> placements = new ArrayList<>();
    private boolean hasChest;

    private HouseInteriorPlan(BuildingPlot plot, List<BuildingPlot> annexes, long islandSeed, int seaLevel) {
        this.width = plot.width() - 2;
        this.depth = plot.depth() - 2;
        this.storeys = plot.floors();
        this.rng = new Random(islandSeed * 31L + plot.minX() * 341873128712L + plot.minZ() * 132897987541L);
        this.color = this.rng.nextInt(8);
        this.ridgeHeight = Math.min(6, (Math.min(plot.width(), plot.depth()) + 1) / 2);
        this.rooms = new Room[this.storeys];
        for (int i = 0; i < this.storeys; i++) {
            this.rooms[i] = new Room(i * STOREY, this.width, this.depth);
        }

        // The front door and the openings to the annexes stay clear
        boolean[][] entrances = this.rooms[0].reserved;
        int[] door = doorCell(plot);
        entrances[door[0]][door[1]] = true;
        boolean[][] openWalls = new boolean[this.width + 2][this.depth + 2];
        openWalls[plot.doorX() - plot.minX()][plot.doorZ() - plot.minZ()] = true;
        for (BuildingPlot annex : annexes) {
            int x = annex.doorX() + annex.doorFacing().dx - plot.minX();
            int z = annex.doorZ() + annex.doorFacing().dz - plot.minZ();
            openWalls[x][z] = true;
            entrances[x + annex.doorFacing().dx][z + annex.doorFacing().dz] = true;
        }
        if (!addStairs(entrances)) {
            addLadder(entrances, openWalls);
        }

        for (int i = 0; i < this.storeys; i++) {
            Theme theme = pickTheme(i, plot.baseY() - seaLevel);
            this.themes.add(theme);
            furnish(this.rooms[i], theme, i);
        }
    }

    /** @param annexes the houses entered through this one, see {@link MageIslandPlan#annexesOf} */
    public static HouseInteriorPlan generate(BuildingPlot plot, List<BuildingPlot> annexes, long islandSeed, int seaLevel) {
        return new HouseInteriorPlan(plot, annexes, islandSeed, seaLevel);
    }

    public List<Placement> placements() {
        return this.placements;
    }

    public List<Theme> themes() {
        return this.themes;
    }

    /** The floor cell right behind the front door, always left free: {x, z} from the plot's corner. */
    public static int[] doorCell(BuildingPlot plot) {
        return new int[]{
                plot.doorX() - plot.doorFacing().dx - plot.minX(),
                plot.doorZ() - plot.doorFacing().dz - plot.minZ()
        };
    }

    // ------------------------------------------------------------------ way up

    private boolean addStairs(boolean[][] entrances) {
        int[] best = null;
        Facing bestDir = null;
        double bestScore = -1.0;
        for (Facing dir : Facing.values()) {
            int run = dir.dx != 0 ? this.width : this.depth;
            int across = dir.dx != 0 ? this.depth : this.width;
            if (run < 5 || across < 3) {
                continue;
            }
            for (int side : new int[]{1, across}) {
                for (int offset = 0; offset <= run - 5; offset++) {
                    int along = (dir.dx + dir.dz > 0) ? 1 + offset : run - offset;
                    int x = dir.dx != 0 ? along : side;
                    int z = dir.dx != 0 ? side : along;
                    double score = this.rng.nextDouble() + (offset == run - 5 || offset == 0 ? 0.5 : 0.0);
                    if (score > bestScore && stairsFit(x, z, dir, entrances)) {
                        best = new int[]{x, z};
                        bestDir = dir;
                        bestScore = score;
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }

        markStairs(best[0], best[1], bestDir);
        for (int storey = 0; storey < this.storeys - 1; storey++) {
            int y = storey * STOREY;
            for (int step = 0; step < STOREY; step++) {
                int x = best[0] + bestDir.dx * (step + 1);
                int z = best[1] + bestDir.dz * (step + 1);
                if (step < STOREY - 1) {
                    add(x, y + STOREY, z, Part.OPENING, bestDir, 0);
                }
                if (storey == 0) {
                    // Cupboards under the first flight
                    for (int below = 1; below <= step && step < STOREY - 1; below++) {
                        add(x, below, z, Part.BARREL, sideTowardsRoom(x, z, bestDir), 0);
                    }
                }
            }
        }
        for (int storey = 0; storey < this.storeys - 1; storey++) {
            for (int step = 0; step < STOREY; step++) {
                add(best[0] + bestDir.dx * (step + 1), storey * STOREY + step + 1, best[1] + bestDir.dz * (step + 1),
                        Part.STAIRS, bestDir, 0);
            }
        }

        // Banister around the last stairwell, wherever it leaves enough room to walk
        Room top = this.rooms[this.storeys - 1];
        if (Math.min(this.width, this.depth) >= 5) {
            Facing side = sideTowardsRoom(best[0], best[1], bestDir);
            tryBlock(top, best[0], best[1], Part.FENCE);
            for (int step = 1; step <= 2; step++) {
                tryBlock(top, best[0] + bestDir.dx * step + side.dx, best[1] + bestDir.dz * step + side.dz, Part.FENCE);
            }
        }
        return true;
    }

    private Facing sideTowardsRoom(int x, int z, Facing dir) {
        if (dir.dx != 0) {
            return z == 1 ? Facing.SOUTH : Facing.NORTH;
        }
        return x == 1 ? Facing.EAST : Facing.WEST;
    }

    private boolean stairsFit(int x, int z, Facing dir, boolean[][] entrances) {
        for (int step = 1; step <= STOREY; step++) {
            if (entrances[x + dir.dx * step][z + dir.dz * step]) {
                return false;
            }
        }
        Room probe = new Room(0, this.width, this.depth);
        for (int step = 1; step < STOREY; step++) {
            probe.blocked[x + dir.dx * step][z + dir.dz * step] = true;
        }
        return isConnected(probe);
    }

    private void markStairs(int x, int z, Facing dir) {
        for (int storey = 0; storey < this.storeys; storey++) {
            Room room = this.rooms[storey];
            for (int step = 1; step <= STOREY; step++) {
                int sx = x + dir.dx * step;
                int sz = z + dir.dz * step;
                room.noLantern[sx][sz] = true;
                room.bareFloor[sx][sz] = true;
                if (step < STOREY) {
                    room.blocked[sx][sz] = true;
                } else if (storey > 0) {
                    room.reserved[sx][sz] = true;
                }
            }
            if (storey < this.storeys - 1) {
                room.reserved[x][z] = true;
            }
        }
    }

    private void addLadder(boolean[][] entrances, boolean[][] openWalls) {
        int[] best = null;
        Facing bestFacing = null;
        double bestScore = -1.0;
        for (Facing facing : Facing.values()) {
            for (int along = 1; along <= wallLength(facing); along++) {
                int[] cell = wallCell(facing, along);
                int fx = cell[0] + facing.dx;
                int fz = cell[1] + facing.dz;
                boolean cramped = !inside(fx, fz);
                if (entrances[cell[0]][cell[1]]) {
                    continue;
                }
                Room probe = new Room(0, this.width, this.depth);
                probe.blocked[cell[0]][cell[1]] = true;
                if (!isConnected(probe)) {
                    continue;
                }
                double score = this.rng.nextDouble()
                        + (isWindow(facing, along) ? 0.0 : 2.0) + (cramped ? 0.0 : 4.0)
                        + (along == 1 || along == wallLength(facing) ? 1.0 : 0.0);
                if (score > bestScore) {
                    best = cell;
                    bestFacing = facing;
                    bestScore = score;
                }
            }
        }
        if (best == null) {
            // Cramped house: a ladder is thin enough to walk past, as long as it does not hang across an opening
            search:
            for (int pass = 0; pass < 2; pass++) {
                for (Facing facing : Facing.values()) {
                    for (int along = 1; along <= wallLength(facing); along++) {
                        int[] cell = wallCell(facing, along);
                        if (pass == 0 ? !entrances[cell[0]][cell[1]] : !openWalls[cell[0] - facing.dx][cell[1] - facing.dz]) {
                            best = cell;
                            bestFacing = facing;
                            break search;
                        }
                    }
                }
            }
        }
        if (best == null) {
            return;
        }
        for (int y = 1; y <= (this.storeys - 1) * STOREY + 1; y++) {
            add(best[0], y, best[1], Part.LADDER, bestFacing, 0);
        }
        for (Room room : this.rooms) {
            room.blocked[best[0]][best[1]] = true;
            room.noLantern[best[0]][best[1]] = true;
            for (Facing f : Facing.values()) {
                int fx = best[0] + f.dx;
                int fz = best[1] + f.dz;
                if (inside(fx, fz) && (f == bestFacing || !inside(best[0] + bestFacing.dx, best[1] + bestFacing.dz))) {
                    room.reserved[fx][fz] = true;
                }
            }
        }
    }

    // ------------------------------------------------------------------ rooms

    private Theme pickTheme(int storey, int heightAboveSea) {
        if (Math.min(this.width, this.depth) < 2 || this.width * this.depth < 6) {
            return storey == this.storeys - 1 && this.width * this.depth >= 3 ? Theme.BEDROOM : Theme.STORAGE;
        }
        if (storey == this.storeys - 1) {
            return Theme.BEDROOM;
        }
        if (storey > 0) {
            // A trade keeps its living quarters upstairs
            return this.themes.get(0) != Theme.COMMON_ROOM
                    ? Theme.COMMON_ROOM
                    : (this.rng.nextBoolean() ? Theme.SCHOLAR : Theme.WEAVER);
        }
        if (heightAboveSea <= 8 && this.rng.nextInt(3) != 0) {
            return Theme.FISHER;
        }
        return switch (this.rng.nextInt(9)) {
            case 0, 1, 2 -> Theme.COMMON_ROOM;
            case 3 -> Theme.BAKER;
            case 4 -> Theme.CALLIGRAPHER;
            case 5 -> Theme.HERBALIST;
            case 6 -> Theme.WEAVER;
            case 7 -> Theme.POTTER;
            default -> Theme.SCHOLAR;
        };
    }

    private void furnish(Room room, Theme theme, int storey) {
        switch (theme) {
            case COMMON_ROOM -> {
                addHearth(room, storey);
                addTable(room, 3, true);
                addRow(room, true, Part.CRAFTING, Part.BARREL, Part.CAULDRON);
                addShelves(room, 1);
                addPlant(room);
                addStack(room, Part.BARREL, 1);
            }
            case BAKER -> {
                addHearth(room, storey);
                addRow(room, true, Part.SMOKER, Part.COUNTER, Part.BARREL);
                addStack(room, Part.HAY, 2);
                addTable(room, 2, true);
                addRow(room, false, Part.COUNTER, Part.COUNTER);
                addStack(room, Part.BARREL, 2);
            }
            case CALLIGRAPHER -> {
                addDesk(room, true);
                addShelves(room, 2);
                addRow(room, true, Part.LECTERN);
                addDesk(room, true);
                addStack(room, Part.BARREL, 1);
                addShelves(room, 1);
                addPlant(room);
            }
            case HERBALIST -> {
                addRow(room, true, Part.FLASK_FIRE);
                addPlant(room);
                addPlant(room);
                addRow(room, true, Part.BREWING, Part.COUNTER);
                addShelves(room, 1);
                addPlant(room);
                addRow(room, false, Part.COMPOSTER, Part.CAULDRON);
                hangHerbs(room);
            }
            case WEAVER -> {
                addRow(room, true, Part.LOOM);
                addStack(room, Part.WOOL, 2);
                addTable(room, 2, false);
                addRow(room, true, Part.LOOM, Part.COUNTER);
                addStack(room, Part.WOOL, 1);
                addStack(room, Part.BARREL, 2);
                addPlant(room);
            }
            case POTTER -> {
                addHearth(room, storey);
                addRow(room, true, Part.STONECUTTER, Part.COUNTER);
                addStack(room, Part.CLAY, 2);
                addRow(room, false, Part.DECORATED_POT, Part.DECORATED_POT);
                addRow(room, true, Part.FURNACE);
                addTable(room, 1, false);
                addRow(room, false, Part.CAULDRON, Part.DECORATED_POT);
            }
            case SCHOLAR -> {
                addShelves(room, 3);
                addRow(room, true, Part.CARTOGRAPHY);
                addShelves(room, 2);
                addDesk(room, false);
                addTable(room, 1, true);
                addRow(room, true, Part.LECTERN);
                addPlant(room);
            }
            case FISHER -> {
                addStack(room, Part.BARREL, 2);
                addStack(room, Part.KELP, 2);
                addRow(room, true, Part.FLETCHING, Part.COUNTER);
                addRow(room, true, Part.SMOKER);
                addTable(room, 2, true);
                addRow(room, false, Part.CAULDRON);
                addStack(room, Part.BARREL, 1);
            }
            case STORAGE -> {
                addStack(room, Part.BARREL, 2);
                addShelves(room, 1);
                addStack(room, Part.HAY, 1);
            }
            case BEDROOM -> {
                addBed(room);
                if (this.width * this.depth >= 25 && this.rng.nextInt(3) != 0) {
                    addBed(room);
                }
                if (this.rng.nextInt(4) == 0) {
                    this.hasChest = addRow(room, true, Part.CHEST);
                }
                addShelves(room, 1);
                addDesk(room, false);
                addStack(room, Part.BARREL, 2);
                addPlant(room);
            }
        }
        addLantern(room);
        if (theme != Theme.FISHER && theme != Theme.STORAGE && theme != Theme.POTTER) {
            addRug(room);
        }
    }

    public boolean hasChest() {
        return this.hasChest;
    }

    /** Brick hearth whose flue goes up through the rooms above and out of the roof. */
    private void addHearth(Room room, int storey) {
        for (int len = Math.min(this.width, this.depth) >= 4 ? 3 : 1; len >= 1; len -= 2) {
            int mid = len / 2;
            boolean big = len == 3;
            boolean done = wall(room, len, false, 1, (cx, cz) -> flueFits(cx, cz, storey), (x, z, i, f) -> {
                boolean center = i == mid;
                // The chimney breast walls up the windows it hides
                if (isWindow(f, f.dx != 0 ? z : x)) {
                    add(x - f.dx, room.floorY + 2, z - f.dz, Part.CHIMNEY, f, 0);
                    add(x - f.dx, room.floorY + 3, z - f.dz, Part.CHIMNEY, f, 0);
                }
                add(x, room.floorY + 1, z, center ? (big ? Part.HEARTH_FIRE : Part.FURNACE) : Part.HEARTH_BRICK, f, 0);
                if (!center || !big) {
                    add(x, room.floorY + 2, z, Part.HEARTH_BRICK, f, 0);
                }
                add(x, room.floorY + 3, z, Part.HEARTH_BRICK, f, 0);
                room.noLantern[x][z] = true;
                if (center) {
                    addFlue(x, z, storey);
                }
            });
            if (done) {
                return;
            }
        }
    }

    private boolean flueFits(int x, int z, int storey) {
        for (int above = storey + 1; above < this.storeys; above++) {
            Room room = this.rooms[above];
            if (room.blocked[x][z] || room.reserved[x][z]) {
                return false;
            }
            room.blocked[x][z] = true;
            boolean open = isConnected(room);
            room.blocked[x][z] = false;
            if (!open) {
                return false;
            }
        }
        return true;
    }

    private void addFlue(int x, int z, int storey) {
        Facing inward = x == 1 ? Facing.EAST : x == this.width ? Facing.WEST : z == 1 ? Facing.SOUTH : Facing.NORTH;
        int top = this.storeys * STOREY + this.ridgeHeight + 1;
        for (int y = (storey + 1) * STOREY; y <= top; y++) {
            add(x, y, z, Part.CHIMNEY, Facing.NORTH, 0);
        }
        add(x, top + 1, z, Part.CHIMNEY_TOP, Facing.NORTH, 0);
        for (int above = storey + 1; above < this.storeys; above++) {
            this.rooms[above].blocked[x][z] = true;
            this.rooms[above].noLantern[x][z] = true;
            if (isWindow(inward, inward.dx != 0 ? z : x)) {
                add(x - inward.dx, above * STOREY + 2, z - inward.dz, Part.CHIMNEY, inward, 0);
                add(x - inward.dx, above * STOREY + 3, z - inward.dz, Part.CHIMNEY, inward, 0);
            }
        }
    }

    /** A line of low furniture against a wall, shortened until it fits. */
    private boolean addRow(Room room, boolean needsAccess, Part... parts) {
        for (int len = parts.length; len >= 1; len--) {
            if (wall(room, len, false, needsAccess ? 2 : 0, null, (x, z, i, f) -> {
                Part part = parts[i];
                int y = room.floorY + 1;
                add(x, y, z, part, f, this.rng.nextInt(16));
                switch (part) {
                    case COUNTER, BARREL -> {
                        switch (this.rng.nextInt(4)) {
                            case 0 -> add(x, y + 1, z, Part.CANDLE, f, this.color);
                            case 1 -> add(x, y + 1, z, Part.POT_PLANT, f, this.rng.nextInt(16));
                            case 2 -> {
                                if (part == Part.COUNTER) {
                                    add(x, y + 1, z, Part.CAKE, f, 0);
                                }
                            }
                            default -> {
                            }
                        }
                    }
                    case FLASK_FIRE -> add(x, y + 1, z, Part.FLASK, f, this.rng.nextInt(16));
                    default -> {
                    }
                }
            })) {
                return true;
            }
        }
        return false;
    }

    private void addShelves(Room room, int maxLength) {
        for (int len = maxLength; len >= 1; len--) {
            if (wall(room, len, true, 2, null, (x, z, i, f) -> {
                add(x, room.floorY + 1, z, Part.SHELF, f, this.rng.nextInt());
                add(x, room.floorY + 2, z, Part.SHELF, f, this.rng.nextInt());
            })) {
                return;
            }
        }
    }

    private void addStack(Room room, Part part, int maxLength) {
        for (int len = maxLength; len >= 1; len--) {
            if (wall(room, len, true, 0, null, (x, z, i, f) -> {
                add(x, room.floorY + 1, z, part, f, this.color + i);
                if (this.rng.nextInt(3) != 0) {
                    add(x, room.floorY + 2, z, part, f, this.color + i + 1);
                }
            })) {
                return;
            }
        }
    }

    private void addPlant(Room room) {
        wall(room, 1, false, 0, null, (x, z, i, f) -> {
            add(x, room.floorY + 1, z, Part.PLANTER, f, 0);
            add(x, room.floorY + 2, z, Part.PLANT, f, this.rng.nextInt(64));
        });
    }

    private void addDesk(Room room, boolean inkwell) {
        for (int len = 2; len >= 1; len--) {
            int[] seat = new int[2];
            Facing[] seatFacing = new Facing[1];
            if (wall(room, len, false, 2, null, (x, z, i, f) -> {
                add(x, room.floorY + 1, z, Part.DESK, f, 0);
                if (i == 0) {
                    add(x, room.floorY + 2, z, inkwell ? Part.INKWELL : Part.CANDLE, f, this.color);
                    seat[0] = x + f.dx;
                    seat[1] = z + f.dz;
                    seatFacing[0] = f;
                } else if (this.rng.nextBoolean()) {
                    add(x, room.floorY + 2, z, Part.POT_PLANT, f, this.rng.nextInt(16));
                }
            })) {
                tryChair(room, seat[0], seat[1], seatFacing[0]);
                return;
            }
        }
    }

    private void addBed(Room room) {
        // Lying along a wall; the pillow goes to either end
        boolean flip = this.rng.nextBoolean();
        int variant = this.rng.nextInt(8);
        wall(room, 2, false, 1, null, (x, z, i, f) -> {
            boolean alongX = f.dz != 0;
            Facing toHead = alongX ? (flip ? Facing.WEST : Facing.EAST) : (flip ? Facing.NORTH : Facing.SOUTH);
            boolean head = (i == 1) != flip;
            add(x, room.floorY + 1, z, head ? Part.BED_HEAD : Part.BED_FOOT, toHead, variant);
        });
    }

    private void addTable(Room room, int seats, boolean dressed) {
        if (Math.min(this.width, this.depth) < 4) {
            return;
        }
        int bestX = 0;
        int bestZ = 0;
        double bestScore = Double.MAX_VALUE;
        for (int x = 2; x < this.width; x++) {
            for (int z = 2; z < this.depth; z++) {
                double score = Math.hypot(x - (this.width + 1) / 2.0, z - (this.depth + 1) / 2.0) + this.rng.nextDouble() * 0.4;
                if (score < bestScore && canBlock(room, x, z)) {
                    bestScore = score;
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        if (bestX == 0) {
            return;
        }
        tryBlock(room, bestX, bestZ, Part.TABLE);
        if (dressed) {
            add(bestX, room.floorY + 2, bestZ, this.rng.nextInt(3) == 0 ? Part.POT_PLANT : Part.CANDLE, Facing.NORTH, this.color);
        }
        int first = this.rng.nextInt(4);
        for (int i = 0; i < 4 && seats > 0; i++) {
            // Opposite sides first
            Facing f = Facing.values()[(first + new int[]{0, 1, 2, 3}[i]) % 4];
            if (tryChair(room, bestX + f.dx, bestZ + f.dz, f)) {
                seats--;
            }
        }
    }

    /** A chair whose back is on the {@code away} side. */
    private boolean tryChair(Room room, int x, int z, Facing away) {
        if (!inside(x, z) || !canBlock(room, x, z) || hasNoWayAround(room, x, z)) {
            return false;
        }
        room.blocked[x][z] = true;
        add(x, room.floorY + 1, z, Part.CHAIR, away, 0);
        return true;
    }

    /** Keeps at least one free neighbour that is not a mere dead end beside the chair. */
    private boolean hasNoWayAround(Room room, int x, int z) {
        int free = 0;
        for (Facing f : Facing.values()) {
            if (inside(x + f.dx, z + f.dz) && !room.blocked[x + f.dx][z + f.dz]) {
                free++;
            }
        }
        return free == 0;
    }

    private void hangHerbs(Room room) {
        for (int i = 0; i < 6; i++) {
            int x = 1 + this.rng.nextInt(this.width);
            int z = 1 + this.rng.nextInt(this.depth);
            // Only over furniture, never at eye level in the way
            if (room.blocked[x][z] && !room.noLantern[x][z]) {
                add(x, room.floorY + 3, z, Part.HANGING_ROOTS, Facing.NORTH, 0);
                room.noLantern[x][z] = true;
            }
        }
    }

    private void addLantern(Room room) {
        int bestX = 0;
        int bestZ = 0;
        double best = Double.MAX_VALUE;
        for (int x = 1; x <= this.width; x++) {
            for (int z = 1; z <= this.depth; z++) {
                double score = Math.hypot(x - (this.width + 1) / 2.0, z - (this.depth + 1) / 2.0);
                if (!room.noLantern[x][z] && score < best) {
                    best = score;
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        if (bestX > 0) {
            add(bestX, room.floorY + 3, bestZ, Part.LANTERN, Facing.NORTH, 0);
        }
    }

    private void addRug(Room room) {
        if (Math.min(this.width, this.depth) < 3) {
            return;
        }
        for (int x = 2; x < this.width; x++) {
            for (int z = 2; z < this.depth; z++) {
                if (!room.blocked[x][z] && !room.bareFloor[x][z]) {
                    boolean rim = x == 2 || z == 2 || x == this.width - 1 || z == this.depth - 1;
                    add(x, room.floorY + 1, z, Part.RUG, Facing.NORTH, rim ? this.color : this.color + 1);
                }
            }
        }
    }

    // ------------------------------------------------------------------ placing

    private interface CellTest {
        boolean test(int x, int z);
    }

    /**
     * Finds the best free stretch of wall.
     *
     * @param access 0 if the furniture can be walled in, 1 if one of its blocks must stay reachable, 2 if all of them must
     */
    private boolean wall(Room room, int len, boolean tall, int access, CellTest centerTest, Builder builder) {
        Facing bestFacing = null;
        int bestStart = 0;
        double bestScore = -1.0;
        for (Facing facing : Facing.values()) {
            int length = wallLength(facing);
            for (int start = 1; start + len - 1 <= length; start++) {
                double score = this.rng.nextDouble() * 1.5;
                int[] before = wallCell(facing, start - 1);
                int[] after = wallCell(facing, start + len);
                score += !inside(before[0], before[1]) || room.blocked[before[0]][before[1]] ? 1.0 : 0.0;
                score += !inside(after[0], after[1]) || room.blocked[after[0]][after[1]] ? 1.0 : 0.0;
                if (score > bestScore && fits(room, facing, start, len, tall, access, centerTest)) {
                    bestFacing = facing;
                    bestStart = start;
                    bestScore = score;
                }
            }
        }
        if (bestFacing == null) {
            return false;
        }
        for (int i = 0; i < len; i++) {
            int[] cell = wallCell(bestFacing, bestStart + i);
            room.blocked[cell[0]][cell[1]] = true;
        }
        boolean opened = false;
        for (int i = 0; i < len; i++) {
            int[] cell = wallCell(bestFacing, bestStart + i);
            int fx = cell[0] + bestFacing.dx;
            int fz = cell[1] + bestFacing.dz;
            if (access == 2 || (access == 1 && !opened && inside(fx, fz) && !room.blocked[fx][fz])) {
                room.reserved[fx][fz] = true;
                opened = true;
            }
        }
        for (int i = 0; i < len; i++) {
            int[] cell = wallCell(bestFacing, bestStart + i);
            builder.put(cell[0], cell[1], i, bestFacing);
        }
        return true;
    }

    private boolean fits(Room room, Facing facing, int start, int len, boolean tall, int access, CellTest centerTest) {
        int reachable = 0;
        for (int i = 0; i < len; i++) {
            int[] cell = wallCell(facing, start + i);
            if (room.blocked[cell[0]][cell[1]] || room.reserved[cell[0]][cell[1]] || (tall && isWindow(facing, start + i))) {
                return false;
            }
            int fx = cell[0] + facing.dx;
            int fz = cell[1] + facing.dz;
            if (inside(fx, fz) && !room.blocked[fx][fz]) {
                reachable++;
            }
        }
        if ((access == 1 && reachable == 0) || (access == 2 && reachable < len)) {
            return false;
        }
        int[] center = wallCell(facing, start + len / 2);
        if (centerTest != null && !centerTest.test(center[0], center[1])) {
            return false;
        }
        for (int i = 0; i < len; i++) {
            int[] cell = wallCell(facing, start + i);
            room.blocked[cell[0]][cell[1]] = true;
        }
        boolean ok = isConnected(room) && isAiry(room);
        for (int i = 0; i < len; i++) {
            int[] cell = wallCell(facing, start + i);
            room.blocked[cell[0]][cell[1]] = false;
        }
        return ok;
    }

    private boolean tryBlock(Room room, int x, int z, Part part) {
        if (!inside(x, z) || !canBlock(room, x, z)) {
            return false;
        }
        room.blocked[x][z] = true;
        add(x, room.floorY + 1, z, part, Facing.NORTH, 0);
        return true;
    }

    private boolean canBlock(Room room, int x, int z) {
        if (room.blocked[x][z] || room.reserved[x][z]) {
            return false;
        }
        room.blocked[x][z] = true;
        boolean ok = isConnected(room) && isAiry(room);
        room.blocked[x][z] = false;
        return ok;
    }

    /** At least 40 % of the floor stays free. */
    private boolean isAiry(Room room) {
        int free = 0;
        for (int x = 1; x <= this.width; x++) {
            for (int z = 1; z <= this.depth; z++) {
                free += room.blocked[x][z] ? 0 : 1;
            }
        }
        return free * 5 >= this.width * this.depth * 2;
    }

    private boolean isConnected(Room room) {
        int free = 0;
        int[] queue = new int[this.width * this.depth];
        boolean[][] seen = new boolean[this.width + 2][this.depth + 2];
        int tail = 0;
        for (int x = 1; x <= this.width; x++) {
            for (int z = 1; z <= this.depth; z++) {
                if (!room.blocked[x][z]) {
                    free++;
                    if (tail == 0) {
                        queue[tail++] = x * 64 + z;
                        seen[x][z] = true;
                    }
                }
            }
        }
        for (int head = 0; head < tail; head++) {
            for (Facing f : Facing.values()) {
                int x = queue[head] / 64 + f.dx;
                int z = queue[head] % 64 + f.dz;
                if (inside(x, z) && !room.blocked[x][z] && !seen[x][z]) {
                    seen[x][z] = true;
                    queue[tail++] = x * 64 + z;
                }
            }
        }
        return free > 0 && tail == free;
    }

    private boolean inside(int x, int z) {
        return x >= 1 && x <= this.width && z >= 1 && z <= this.depth;
    }

    private int wallLength(Facing inward) {
        return inward.dx != 0 ? this.depth : this.width;
    }

    /** Cell number {@code along} (from 1) of the row standing against the wall that looks towards {@code inward}. */
    private int[] wallCell(Facing inward, int along) {
        return switch (inward) {
            case SOUTH -> new int[]{along, 1};
            case NORTH -> new int[]{along, this.depth};
            case EAST -> new int[]{1, along};
            case WEST -> new int[]{this.width, along};
        };
    }

    /** Same rule as the walls of the house: a window every other block, away from the corners. */
    private boolean isWindow(Facing inward, int along) {
        int last = wallLength(inward) + 1;
        return along > 1 && along < last - 1 && along % 2 == 0;
    }

    private void add(int x, int y, int z, Part part, Facing facing, int variant) {
        this.placements.add(new Placement(x, y, z, part, facing, variant));
    }
}
