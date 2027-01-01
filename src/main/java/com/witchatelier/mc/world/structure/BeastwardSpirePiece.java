package com.witchatelier.mc.world.structure;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.mc.block.BeastwardTabletBlock;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.registry.ModAttachments;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Tapering brick Beastward Spire (~7 blocks tall) with a sheltered side trapdoor hatch
 * opening onto a {@link BeastwardTabletBlock}.
 * <ul>
 *   <li>40% generate intact with a closed ward seal pre-drawn in ink (active 48-block ward).</li>
 *   <li>60% generate weathered with a small gap erased from the bottom of the ring so the player
 *       can repair it with their Magic Pen to awaken the ward.</li>
 * </ul>
 */
public final class BeastwardSpirePiece extends StructurePiece {
    private static final int HALF = 3;

    private final int centerX;
    private final int baseY;
    private final int centerZ;
    private final long spireSeed;
    private final boolean intact;
    private final Direction facing;

    public BeastwardSpirePiece(int centerX, int baseY, int centerZ, long spireSeed) {
        super(
                ModStructures.BEASTWARD_SPIRE_PIECE.get(),
                0,
                new BoundingBox(centerX - HALF, baseY - 6, centerZ - HALF, centerX + HALF, baseY + 12, centerZ + HALF)
        );
        this.centerX = centerX;
        this.baseY = baseY;
        this.centerZ = centerZ;
        this.spireSeed = spireSeed;
        this.intact = Math.floorMod(spireSeed, 10) < 4;
        Direction[] horizontals = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        this.facing = horizontals[(int) Math.floorMod(spireSeed >>> 8, 4)];
    }

    public BeastwardSpirePiece(CompoundTag tag) {
        super(ModStructures.BEASTWARD_SPIRE_PIECE.get(), tag);
        this.centerX = tag.getIntOr("center_x", 0);
        this.baseY = tag.getIntOr("base_y", 64);
        this.centerZ = tag.getIntOr("center_z", 0);
        this.spireSeed = tag.getLongOr("spire_seed", 0L);
        this.intact = tag.getBooleanOr("intact", false);
        Direction parsed = Direction.byName(tag.getStringOr("facing", "north"));
        this.facing = parsed != null && parsed.getAxis().isHorizontal() ? parsed : Direction.NORTH;
    }

    public int centerX() {
        return this.centerX;
    }

    public int centerZ() {
        return this.centerZ;
    }

    public boolean isIntact() {
        return this.intact;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("center_x", this.centerX);
        tag.putInt("base_y", this.baseY);
        tag.putInt("center_z", this.centerZ);
        tag.putLong("spire_seed", this.spireSeed);
        tag.putBoolean("intact", this.intact);
        tag.putString("facing", this.facing.getName());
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
        int y0 = this.baseY;
        if (chunkBox.isInside(this.centerX, this.baseY, this.centerZ)) {
            int surf = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, this.centerX, this.centerZ);
            if (surf > level.getMinY() + 2 && Math.abs(surf - this.baseY) <= 6) {
                y0 = surf;
            }
        }

        // 1. Ground foundation plinth (3x3 down to solid ground)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int wx = this.centerX + dx;
                int wz = this.centerZ + dz;
                for (int dy = -4; dy <= 0; dy++) {
                    BlockPos p = new BlockPos(wx, y0 + dy, wz);
                    if (!chunkBox.isInside(p)) continue;
                    if (dy == 0 || !level.getBlockState(p).isSolidRender()) {
                        level.setBlock(p, pickStone(random, !this.intact), 2);
                    }
                }
            }
        }

        // Clear small headroom in front of the hatch
        for (int dy = 1; dy <= 3; dy++) {
            place(level, chunkBox, this.centerX + this.facing.getStepX() * 2, y0 + dy, this.centerZ + this.facing.getStepZ() * 2, Blocks.AIR.defaultBlockState());
        }

        // 2. Lower body (Y+1): 3x3 brick base with corner stairs facing inward
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                BlockState s = corner ? pickStone(random, !this.intact) : pickBrick(random, !this.intact);
                place(level, chunkBox, this.centerX + dx, y0 + 1, this.centerZ + dz, s);
            }
        }

        // 3. Sheltered seal chamber (Y+2): brick walls around center BeastwardTabletBlock, trapdoor hatch in front
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int wx = this.centerX + dx;
                int wz = this.centerZ + dz;
                if (dx == 0 && dz == 0) {
                    BlockPos tabletPos = new BlockPos(wx, y0 + 2, wz);
                    if (chunkBox.isInside(tabletPos)) {
                        level.setBlock(tabletPos, ModBlocks.BEASTWARD_TABLET.get().defaultBlockState()
                                .setValue(BeastwardTabletBlock.FACING, this.facing)
                                .setValue(BeastwardTabletBlock.ACTIVE, this.intact), 2);
                        preDrawWardSeal(level, tabletPos, this.facing, this.intact);
                    }
                } else if (dx == this.facing.getStepX() && dz == this.facing.getStepZ()) {
                    // Sheltered hatch opening onto the ward tablet
                    BlockState hatch = Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                            .setValue(TrapDoorBlock.FACING, this.facing)
                            .setValue(TrapDoorBlock.OPEN, true)
                            .setValue(TrapDoorBlock.HALF, Half.BOTTOM);
                    place(level, chunkBox, wx, y0 + 2, wz, hatch);
                } else if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                    place(level, chunkBox, wx, y0 + 2, wz, Blocks.BRICK_WALL.defaultBlockState());
                } else {
                    place(level, chunkBox, wx, y0 + 2, wz, pickBrick(random, !this.intact));
                }
            }
        }

        // 4. Tapered mid-chimney (Y+3): brick core with inward-sloping brick stairs on the 4 cardinal sides
        place(level, chunkBox, this.centerX, y0 + 3, this.centerZ, pickBrick(random, !this.intact));
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockState stair = Blocks.BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, dir.getOpposite())
                    .setValue(StairBlock.HALF, Half.BOTTOM);
            place(level, chunkBox, this.centerX + dir.getStepX(), y0 + 3, this.centerZ + dir.getStepZ(), stair);
        }

        // 5. Upper chimney shaft (Y+4..Y+5) & pointed cap (Y+6..Y+7)
        place(level, chunkBox, this.centerX, y0 + 4, this.centerZ, pickBrick(random, !this.intact));
        place(level, chunkBox, this.centerX, y0 + 5, this.centerZ, Blocks.BRICK_WALL.defaultBlockState());
        place(level, chunkBox, this.centerX, y0 + 6, this.centerZ, Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        if (this.intact) {
            // Subtle warm lantern finial on active spires
            place(level, chunkBox, this.centerX, y0 + 6, this.centerZ, ModBlocks.FLOATGLOW_LAMP.get().defaultBlockState());
        } else {
            // Mossy cobble accent & stepping stone near weathered spires
            place(level, chunkBox, this.centerX + this.facing.getStepX() * 2, y0, this.centerZ + this.facing.getStepZ() * 2, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        }

        // Small glowing stepping stone right in front of intact spires
        if (this.intact) {
            place(level, chunkBox, this.centerX + this.facing.getStepX() * 2, y0, this.centerZ + this.facing.getStepZ() * 2, ModBlocks.GLOWSTONE_PATH.get().defaultBlockState());
        }
    }

    private static void preDrawWardSeal(WorldGenLevel level, BlockPos pos, Direction side, boolean intact) {
        ChunkAccess chunk = level.getChunk(pos);
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        InkFaceGrid grid = data.getOrCreateFace(pos, side);

        // Draw a crisp circular ring (radius 12 around center 16,16) + 4-pointed star sigil inside
        double cx = 15.5;
        double cy = 15.5;
        double radius = 12.0;
        for (int a = 0; a < 180; a++) {
            double deg = a * 2.0;
            // Weathered spires have a clear ~55-degree gap at the bottom (62°..118° in v-down image coords)
            if (!intact && deg >= 62.0 && deg <= 118.0) {
                continue;
            }
            double rad = Math.toRadians(deg);
            int u = (int) Math.round(cx + Math.cos(rad) * radius);
            int v = (int) Math.round(cy + Math.sin(rad) * radius);
            stamp(grid, u, v, InkType.SILVERWOOD);
        }

        // Inner ward diamond + cross sigil so closing the ring immediately forms a non-empty seal
        for (int i = -6; i <= 6; i++) {
            grid.setPixel(16 + i, 16, InkType.SILVERWOOD);
            grid.setPixel(16, 16 + i, InkType.SILVERWOOD);
            int d = 6 - Math.abs(i);
            grid.setPixel(16 + i, 16 + d, InkType.SILVERWOOD);
            grid.setPixel(16 + i, 16 - d, InkType.SILVERWOOD);
        }
        chunk.markUnsaved();
    }

    private static void stamp(InkFaceGrid grid, int u, int v, InkType ink) {
        grid.setPixel(u, v, ink);
        grid.setPixel(u + 1, v, ink);
    }

    private static BlockState pickBrick(RandomSource random, boolean weathered) {
        if (weathered && random.nextInt(3) == 0) {
            return random.nextBoolean() ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }
        return random.nextInt(5) == 0 ? Blocks.TERRACOTTA.defaultBlockState() : Blocks.BRICKS.defaultBlockState();
    }

    private static BlockState pickStone(RandomSource random, boolean weathered) {
        if (weathered && random.nextInt(2) == 0) {
            return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        }
        return random.nextBoolean() ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
    }

    private static void place(WorldGenLevel level, BoundingBox chunkBox, int x, int y, int z, BlockState state) {
        BlockPos pos = new BlockPos(x, y, z);
        if (chunkBox.isInside(pos)) {
            level.setBlock(pos, state, 2);
        }
    }
}
