package com.witchatelier.mc.world.structure;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Dadah Range: a scenic mountain lake beneath 8 floating vegetated earthen spheres
 * climbing in a dramatic spiral up to the clouds. The highest Crown Sphere hosts rare
 * {@link ModBlocks#DIADEM_HERB}, weathered stone trial pillars, and a trial loot chest.
 */
public final class DadahRangePiece extends StructurePiece {
    private static final ResourceKey<LootTable> DADAH_CROWN_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/dadah_crown")
    );

    private static final int HALF_XZ = 60;
    private static final int LAKE_RADIUS = 36;

    private record Sphere(int cx, int cy, int cz, int radius, boolean waterfall, boolean crown, boolean silverwood) {
    }

    private final int centerX;
    private final int lakeY;
    private final int centerZ;
    private final long dadahSeed;

    public DadahRangePiece(int centerX, int lakeY, int centerZ, long dadahSeed) {
        super(
                ModStructures.DADAH_RANGE_PIECE.get(),
                0,
                new BoundingBox(
                        centerX - HALF_XZ,
                        lakeY - 18,
                        centerZ - HALF_XZ,
                        centerX + HALF_XZ,
                        lakeY + 115,
                        centerZ + HALF_XZ
                )
        );
        this.centerX = centerX;
        this.lakeY = lakeY;
        this.centerZ = centerZ;
        this.dadahSeed = dadahSeed;
    }

    public DadahRangePiece(CompoundTag tag) {
        super(ModStructures.DADAH_RANGE_PIECE.get(), tag);
        this.centerX = tag.getIntOr("center_x", 0);
        this.lakeY = tag.getIntOr("lake_y", 80);
        this.centerZ = tag.getIntOr("center_z", 0);
        this.dadahSeed = tag.getLongOr("dadah_seed", 0L);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("center_x", this.centerX);
        tag.putInt("lake_y", this.lakeY);
        tag.putInt("center_z", this.centerZ);
        tag.putLong("dadah_seed", this.dadahSeed);
    }

    private List<Sphere> buildPlan() {
        Random rng = new Random(this.dadahSeed ^ 0x5A17DADA1234L);
        double baseAngle = rng.nextDouble() * Math.PI * 2.0;

        // 7 ascending orbiting spheres + 1 majestic Crown Sphere at the peak
        int[] heights = {2, 16, 28, 40, 52, 62, 70};
        int[] radii = {9, 8, 10, 9, 11, 8, 9};
        double[] orbits = {15.0, 27.0, 32.0, 28.0, 34.0, 24.0, 20.0};

        List<Sphere> spheres = new ArrayList<>();
        for (int i = 0; i < heights.length; i++) {
            double angle = baseAngle + i * 0.96 + (rng.nextDouble() - 0.5) * 0.22;
            double dist = orbits[i] + (rng.nextDouble() - 0.5) * 4.0;
            int sx = this.centerX + (int) Math.round(Math.cos(angle) * dist);
            int sz = this.centerZ + (int) Math.round(Math.sin(angle) * dist);
            int sy = this.lakeY + heights[i] + rng.nextInt(3) - 1;
            boolean waterfall = (i == 2 || i == 4);
            boolean silverwood = (i == 4 || i == 6);
            spheres.add(new Sphere(sx, sy, sz, radii[i], waterfall, false, silverwood));
        }

        // The Crown Sphere: huge vegetated orb soaring near the clouds above the lake center
        int crownX = this.centerX + rng.nextInt(7) - 3;
        int crownZ = this.centerZ + rng.nextInt(7) - 3;
        int crownY = this.lakeY + 84;
        spheres.add(new Sphere(crownX, crownY, crownZ, 14, true, true, true));
        return spheres;
    }

    @Override
    public void postProcess(
            WorldGenLevel level,
            StructureManager structureManager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox chunkBox,
            ChunkPos chunkPos,
            BlockPos pivot
    ) {
        carveLakeBasin(level, chunkBox, random);
        buildLandingPier(level, chunkBox);

        List<Sphere> spheres = buildPlan();
        for (Sphere sphere : spheres) {
            buildFloatingSphere(level, chunkBox, sphere, random);
        }
    }

    private void carveLakeBasin(WorldGenLevel level, BoundingBox chunkBox, RandomSource random) {
        int minX = Math.max(chunkBox.minX(), this.centerX - LAKE_RADIUS - 4);
        int maxX = Math.min(chunkBox.maxX(), this.centerX + LAKE_RADIUS + 4);
        int minZ = Math.max(chunkBox.minZ(), this.centerZ - LAKE_RADIUS - 4);
        int maxZ = Math.min(chunkBox.maxZ(), this.centerZ + LAKE_RADIUS + 4);
        if (minX > maxX || minZ > maxZ) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double dx = x - this.centerX;
                double dz = z - this.centerZ;
                double angle = Math.atan2(dz, dx);
                double shoreNoise = Math.sin(angle * 3.0 + this.dadahSeed) * 2.8 + Math.cos(angle * 5.0 - this.dadahSeed) * 1.6;
                double dist = Math.hypot(dx, dz) + shoreNoise;
                if (dist > LAKE_RADIUS + 3.0) {
                    continue;
                }

                if (dist <= LAKE_RADIUS) {
                    double frac = 1.0 - (dist / LAKE_RADIUS);
                    int depth = Math.max(2, (int) Math.round(frac * 9.0 + 1.5));
                    int floorY = this.lakeY - depth;

                    // Clear air above the basin so mountain walls don't bury the lake
                    for (int y = this.lakeY + 1; y <= this.lakeY + 14; y++) {
                        pos.set(x, y, z);
                        if (!level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                    // Fill clear basin water
                    for (int y = floorY + 1; y <= this.lakeY; y++) {
                        pos.set(x, y, z);
                        level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                    }
                    // Lakebed stone / gravel / clay
                    pos.set(x, floorY, z);
                    BlockState bed = random.nextInt(3) == 0
                            ? Blocks.GRAVEL.defaultBlockState()
                            : (random.nextInt(4) == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState());
                    level.setBlock(pos, bed, 2);
                    pos.set(x, floorY - 1, z);
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
                } else {
                    // Gently terraced rocky-mossy shoreline
                    pos.set(x, this.lakeY, z);
                    if (level.getBlockState(pos).isAir() || level.getBlockState(pos).is(Blocks.WATER)) {
                        level.setBlock(pos, random.nextBoolean() ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private void buildLandingPier(WorldGenLevel level, BoundingBox chunkBox) {
        int pierX = this.centerX;
        int startZ = this.centerZ + LAKE_RADIUS - 2;
        for (int z = startZ; z <= startZ + 5; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                place(level, chunkBox, pierX + dx, this.lakeY + 1, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                if ((z == startZ || z == startZ + 5) && Math.abs(dx) == 1) {
                    for (int y = this.lakeY - 3; y <= this.lakeY; y++) {
                        place(level, chunkBox, pierX + dx, y, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                    }
                }
            }
        }
        place(level, chunkBox, pierX - 1, this.lakeY + 2, startZ, Blocks.SPRUCE_FENCE.defaultBlockState());
        place(level, chunkBox, pierX - 1, this.lakeY + 3, startZ, ModBlocks.FLOATGLOW_LAMP.get().defaultBlockState());
    }

    private void buildFloatingSphere(WorldGenLevel level, BoundingBox chunkBox, Sphere s, RandomSource random) {
        int r = s.radius();
        int pad = r + 3;
        int minX = Math.max(chunkBox.minX(), s.cx() - pad);
        int maxX = Math.min(chunkBox.maxX(), s.cx() + pad);
        int minZ = Math.max(chunkBox.minZ(), s.cz() - pad);
        int maxZ = Math.min(chunkBox.maxZ(), s.cz() + pad);
        if (minX > maxX || minZ > maxZ) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int topY = Integer.MIN_VALUE;
                int bottomY = Integer.MAX_VALUE;

                for (int y = s.cy() - pad; y <= s.cy() + pad; y++) {
                    double dx = x - s.cx();
                    double dy = y - s.cy();
                    double dz = z - s.cz();
                    // Slightly flatter top cap for nicer footing & flora while keeping a clear orb silhouette
                    double yScale = dy > 0 ? 1.12 : 0.96;
                    double rough = Math.sin(x * 0.42 + y * 0.31) * 0.45 + Math.cos(z * 0.39 - y * 0.27) * 0.45;
                    double d = Math.sqrt(dx * dx + (dy * yScale) * (dy * yScale) + dz * dz) + rough;
                    if (d <= r) {
                        if (y > topY) topY = y;
                        if (y < bottomY) bottomY = y;
                    }
                }

                if (topY == Integer.MIN_VALUE) {
                    continue;
                }

                for (int y = bottomY; y <= topY; y++) {
                    pos.set(x, y, z);
                    BlockState block;
                    if (y == topY && topY >= this.lakeY) {
                        block = (s.crown() && random.nextInt(7) == 0)
                                ? Blocks.MOSS_BLOCK.defaultBlockState()
                                : Blocks.GRASS_BLOCK.defaultBlockState();
                    } else if (y >= topY - 2 && topY >= this.lakeY) {
                        block = Blocks.DIRT.defaultBlockState();
                    } else if (y <= bottomY + 1) {
                        block = random.nextInt(3) == 0
                                ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                                : (random.nextInt(4) == 0 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState());
                    } else {
                        block = random.nextInt(6) == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    }
                    level.setBlock(pos, block, 2);
                }

                // Hanging roots underneath floating orbs
                if (bottomY > this.lakeY + 3 && random.nextInt(5) == 0) {
                    place(level, chunkBox, x, bottomY - 1, z, Blocks.HANGING_ROOTS.defaultBlockState());
                }

                // Surface flora
                if (topY >= this.lakeY + 1) {
                    decorateSurface(level, chunkBox, s, x, topY + 1, z, random);
                }
            }
        }

        // Waterfall cascading off the rim of selected spheres down into the lake
        if (s.waterfall()) {
            int wx = s.cx() + (s.crown() ? r - 2 : r - 1);
            int wz = s.cz();
            int topRim = s.cy() + (int) Math.round(r * 0.35);
            place(level, chunkBox, wx - 1, topRim, wz, Blocks.WATER.defaultBlockState());
            for (int y = this.lakeY + 1; y <= topRim; y++) {
                place(level, chunkBox, wx, y, wz, Blocks.WATER.defaultBlockState());
            }
        }

        // Trees on mid/upper spheres
        if (!s.crown() && s.cy() > this.lakeY + 6) {
            int treeTop = surfaceTopY(s, s.cx(), s.cz());
            if (treeTop > this.lakeY + 2) {
                placeMiniTree(level, chunkBox, s.cx(), treeTop + 1, s.cz(), s.silverwood(), random);
            }
        }

        // Crown Sphere sanctuary: ancient stone ring, Diadem Herb patch, Glowstone Path & Trial Chest
        if (s.crown()) {
            buildCrownSanctuary(level, chunkBox, s, random);
        }
    }

    private void decorateSurface(WorldGenLevel level, BoundingBox chunkBox, Sphere s, int x, int y, int z, RandomSource random) {
        int distSq = (x - s.cx()) * (x - s.cx()) + (z - s.cz()) * (z - s.cz());
        if (s.crown() && distSq <= 25) {
            return; // Keep central sanctuary clear for Diadem Herb & shrine
        }
        int roll = random.nextInt(26);
        BlockState plant = null;
        if (roll < 6) {
            plant = Blocks.SHORT_GRASS.defaultBlockState();
        } else if (roll == 6) {
            plant = Blocks.CORNFLOWER.defaultBlockState();
        } else if (roll == 7) {
            plant = Blocks.ALLIUM.defaultBlockState();
        } else if (roll == 8) {
            plant = Blocks.OXEYE_DAISY.defaultBlockState();
        } else if (roll == 9 && s.cy() >= this.lakeY + 45) {
            plant = ModBlocks.AZUREMOON_FLOWER.get().defaultBlockState();
        } else if (roll == 10) {
            plant = ModBlocks.MOUNTAIN_APPLE.get().defaultBlockState();
        }
        if (plant != null) {
            place(level, chunkBox, x, y, z, plant);
        }
    }

    private void buildCrownSanctuary(WorldGenLevel level, BoundingBox chunkBox, Sphere s, RandomSource random) {
        int sy = surfaceTopY(s, s.cx(), s.cz());

        // Flattened mossy stone-and-grass summit dais
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 4.4) continue;
                int wx = s.cx() + dx;
                int wz = s.cz() + dz;
                BlockState floor;
                if (d <= 1.8) {
                    floor = Blocks.MOSS_BLOCK.defaultBlockState();
                } else if (Math.abs(d - 3.0) < 0.55) {
                    floor = (dx == 0 || dz == 0)
                            ? ModBlocks.GLOWSTONE_PATH.get().defaultBlockState()
                            : Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                } else {
                    floor = Blocks.GRASS_BLOCK.defaultBlockState();
                }
                place(level, chunkBox, wx, sy, wz, floor);
                for (int clear = 1; clear <= 5; clear++) {
                    place(level, chunkBox, wx, sy + clear, wz, Blocks.AIR.defaultBlockState());
                }
            }
        }

        // Canon Diadem Herb growing at the very crown of the Dadah Range!
        int[][] herbOffsets = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}};
        for (int[] off : herbOffsets) {
            place(level, chunkBox, s.cx() + off[0], sy + 1, s.cz() + off[1], ModBlocks.DIADEM_HERB.get().defaultBlockState());
        }

        // Four weathered ancient stone pillars flanking the summit ring
        int[][] pillars = {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}};
        for (int i = 0; i < pillars.length; i++) {
            int px = s.cx() + pillars[i][0];
            int pz = s.cz() + pillars[i][1];
            int h = 2 + (i % 2);
            for (int dy = 1; dy <= h; dy++) {
                place(level, chunkBox, px, sy + dy, pz,
                        dy == 1 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
            if (i % 2 == 0) {
                place(level, chunkBox, px, sy + h + 1, pz, ModBlocks.FLOATGLOW_LAMP.get().defaultBlockState());
            }
        }

        // Silverwood sentinel tree on the outer rim of the Crown Sphere
        int treeX = s.cx() - 6;
        int treeZ = s.cz() - 4;
        int treeY = surfaceTopY(s, treeX, treeZ);
        placeMiniTree(level, chunkBox, treeX, treeY + 1, treeZ, true, random);

        // Weathered apprentice trial chest tucked by the north stone pillar
        BlockPos chestPos = new BlockPos(s.cx(), sy + 1, s.cz() - 4);
        if (chunkBox.isInside(chestPos)) {
            level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), 2);
            RandomizableContainer.setBlockEntityLootTable(level, random, chestPos, DADAH_CROWN_LOOT);
        }
    }

    private void placeMiniTree(WorldGenLevel level, BoundingBox chunkBox, int tx, int baseY, int tz, boolean silverwood, RandomSource random) {
        BlockState log = silverwood ? ModBlocks.SILVERWOOD_LOG.get().defaultBlockState() : Blocks.OAK_LOG.defaultBlockState();
        BlockState leaves = silverwood ? ModBlocks.SILVERWOOD_LEAVES.get().defaultBlockState() : Blocks.OAK_LEAVES.defaultBlockState();
        int height = 4 + random.nextInt(2);
        for (int dy = 0; dy < height; dy++) {
            place(level, chunkBox, tx, baseY + dy, tz, log);
        }
        for (int dy = height - 2; dy <= height + 1; dy++) {
            int rad = dy == height + 1 ? 1 : 2;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.abs(dx) == rad && Math.abs(dz) == rad && (dy == height + 1 || random.nextBoolean())) {
                        continue;
                    }
                    if (dx == 0 && dz == 0 && dy < height) continue;
                    place(level, chunkBox, tx + dx, baseY + dy, tz + dz, leaves);
                }
            }
        }
    }

    private static int surfaceTopY(Sphere s, int x, int z) {
        double dx = x - s.cx();
        double dz = z - s.cz();
        double rem = s.radius() * s.radius() - dx * dx - dz * dz;
        if (rem <= 0) return s.cy();
        return s.cy() + (int) Math.floor(Math.sqrt(rem) / 1.12);
    }

    private static void place(WorldGenLevel level, BoundingBox chunkBox, int x, int y, int z, BlockState state) {
        BlockPos pos = new BlockPos(x, y, z);
        if (chunkBox.isInside(pos)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }
}
