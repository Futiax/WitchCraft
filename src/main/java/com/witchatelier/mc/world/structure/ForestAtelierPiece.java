package com.witchatelier.mc.world.structure;

import com.witchatelier.mc.block.SilverwoodBranchBlock;
import com.witchatelier.core.worldgen.HouseInteriorPlan.Part;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.InkwellBlock;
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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;

/**
 * Secluded Forest Witch Atelier (19x19 footprint):
 * - Stone-and-Silverwood two-story cottage with steep dark-slate roof & stone chimney
 * - Opposite-hinged double doors, full stained-glass windows, inward stocked chiseled bookshelves
 * - Stone fireplace hearth with lit campfire + Evaporation Flask (extended campfire legs)
 * - Inkwell desk, brewing stand, lectern, upstairs apprentice loft with twin cyan beds
 * - Fenced front garden with a Silverwood tree (with branches!) and rare canon herbs
 */
public final class ForestAtelierPiece extends StructurePiece {
    private static final ResourceKey<LootTable> ATELIER_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/forest_atelier")
    );

    private static final int HALF = 9;

    private final int centerX;
    private final int baseY;
    private final int centerZ;
    private final long atelierSeed;

    public ForestAtelierPiece(int centerX, int baseY, int centerZ, long atelierSeed) {
        super(
                ModStructures.FOREST_ATELIER_PIECE.get(),
                0,
                new BoundingBox(
                        centerX - HALF,
                        baseY - 8,
                        centerZ - HALF,
                        centerX + HALF,
                        baseY + 20,
                        centerZ + HALF
                )
        );
        this.centerX = centerX;
        this.baseY = baseY;
        this.centerZ = centerZ;
        this.atelierSeed = atelierSeed;
    }

    public ForestAtelierPiece(CompoundTag tag) {
        super(ModStructures.FOREST_ATELIER_PIECE.get(), tag);
        this.centerX = tag.getIntOr("center_x", 0);
        this.baseY = tag.getIntOr("base_y", 64);
        this.centerZ = tag.getIntOr("center_z", 0);
        this.atelierSeed = tag.getLongOr("atelier_seed", 0L);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("center_x", this.centerX);
        tag.putInt("base_y", this.baseY);
        tag.putInt("center_z", this.centerZ);
        tag.putLong("atelier_seed", this.atelierSeed);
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
        List<BlockPos> connectables = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        int x0 = this.centerX - 6;
        int x1 = this.centerX + 6;
        int z0 = this.centerZ - 6;
        int z1 = this.centerZ + 3; // 13x10 cottage footprint
        int f1Y = this.baseY + 1;
        int f2Y = this.baseY + 6;
        int wallTopY = this.baseY + 10;

        BlockState silverWoodY = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState silverPlanks = ModBlocks.SILVERWOOD_PLANKS.get().defaultBlockState();
        BlockState sprucePlanks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState darkFence = Blocks.DARK_OAK_FENCE.defaultBlockState();
        BlockState warmGlass = Blocks.STAINED_GLASS.lightBlue().defaultBlockState();

        // 1. Level terrace & clear trees/brush across the 19x19 clearing
        for (int dx = -HALF; dx <= HALF; dx++) {
            int wx = this.centerX + dx;
            if (wx < chunkBox.minX() || wx > chunkBox.maxX()) {
                continue;
            }
            for (int dz = -HALF; dz <= HALF; dz++) {
                int wz = this.centerZ + dz;
                if (wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                    continue;
                }
                boolean insideCottage = wx >= x0 && wx <= x1 && wz >= z0 && wz <= z1;
                // Fill foundation under terrace so hillsides never leave floating corners
                for (int y = this.baseY - 1; y >= this.baseY - 7; y--) {
                    pos.set(wx, y, wz);
                    BlockState existing = level.getBlockState(pos);
                    if (!existing.isAir() && !existing.is(Blocks.WATER) && y < this.baseY - 2 && !insideCottage) {
                        break;
                    }
                    BlockState soil = insideCottage
                            ? Blocks.COBBLESTONE.defaultBlockState()
                            : (y == this.baseY - 1 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState());
                    put(level, chunkBox, pos, soil, connectables);
                }

                // Clear headroom above the terrace
                for (int y = this.baseY + 1; y <= this.baseY + 18; y++) {
                    put(level, chunkBox, pos.set(wx, y, wz), Blocks.AIR.defaultBlockState(), connectables);
                }

                // Ground surface: cottage stone/wood floor vs grassy garden & cobblestone path
                if (insideCottage) {
                    boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;
                    BlockState floor = border
                            ? Blocks.STONE_BRICKS.defaultBlockState()
                            : (((wx + wz) & 1) == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    put(level, chunkBox, pos.set(wx, this.baseY, wz), floor, connectables);
                } else {
                    boolean onPath = Math.abs(dx) <= 1 && dz >= 4;
                    BlockState yard = onPath
                            ? (((dx + dz) & 1) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState())
                            : (((dx * 7 + dz * 13) & 3) == 0 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
                    put(level, chunkBox, pos.set(wx, this.baseY, wz), yard, connectables);
                }
            }
        }

        // 2. Two-story Stone & Silverwood Cottage Walls + Apprentice Loft Floor
        for (int y = f1Y; y <= wallTopY; y++) {
            int ly = y - this.baseY;
            int localY = ((ly - 1) % 5) + 1;
            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = wx == x0 || wx == x1;
                    boolean onZ = wz == z0 || wz == z1;
                    pos.set(wx, y, wz);

                    if (!onX && !onZ) {
                        if (y == f2Y) {
                            boolean stairGap = wx == x1 - 1 && wz >= z0 + 2 && wz <= z0 + 5;
                            put(level, chunkBox, pos, stairGap ? Blocks.AIR.defaultBlockState() : silverPlanks, connectables);
                        }
                        continue;
                    }

                    // Double south-facing entrance doors with opposite outer hinges (dx = 0 & 1 at z1)
                    if (wz == z1 && (wx == this.centerX || wx == this.centerX + 1) && ly >= 1 && ly <= 3) {
                        if (ly <= 2) {
                            DoorHingeSide hinge = (wx == this.centerX) ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT;
                            put(level, chunkBox, pos, Blocks.SPRUCE_DOOR.defaultBlockState()
                                    .setValue(DoorBlock.FACING, Direction.NORTH)
                                    .setValue(DoorBlock.HINGE, hinge)
                                    .setValue(DoorBlock.HALF, ly == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), connectables);
                        } else {
                            put(level, chunkBox, pos, warmGlass, connectables);
                        }
                        continue;
                    }

                    if (onX && onZ) {
                        put(level, chunkBox, pos, silverWoodY, connectables);
                    } else if (y == f2Y || y == wallTopY) {
                        put(level, chunkBox, pos, sprucePlanks, connectables);
                    } else if (localY >= 2 && localY <= 3 && isWindow(wx, wz, x0, z0, x1, z1)) {
                        put(level, chunkBox, pos, warmGlass, connectables);
                    } else if (ly <= 2) {
                        put(level, chunkBox, pos, ((wx + wz) % 3 == 0)
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState(), connectables);
                    } else {
                        put(level, chunkBox, pos, ((wx + wz + y) % 3 == 0)
                                ? Blocks.DIORITE.defaultBlockState()
                                : Blocks.CALCITE.defaultBlockState(), connectables);
                    }
                }
            }
        }

        // 3. Steep Dark-Slate Gable Roof (ridge along X) + Stone Chimney on North Wall
        int spanZ = z1 - z0 + 1; // 10
        int maxStep = (spanZ + 1) / 2;
        for (int step = 0; step < maxStep; step++) {
            int y = wallTopY + 1 + step;
            int minZ = z0 + step;
            int maxZ = z1 - step;
            for (int wx = Math.max(x0 - 1, chunkBox.minX()); wx <= Math.min(x1 + 1, chunkBox.maxX()); wx++) {
                boolean onGable = wx == x0 || wx == x1;
                boolean overhang = wx < x0 || wx > x1;
                for (int wz = minZ; wz <= maxZ; wz++) {
                    if (wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                        continue;
                    }
                    pos.set(wx, y, wz);
                    if (wz == minZ || wz == maxZ) {
                        Direction stairFace = (wz == minZ) ? Direction.SOUTH : Direction.NORTH;
                        put(level, chunkBox, pos, Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, stairFace)
                                .setValue(StairBlock.HALF, Half.BOTTOM), connectables);
                    } else if (onGable && !overhang) {
                        put(level, chunkBox, pos, Blocks.CALCITE.defaultBlockState(), connectables);
                    }
                }
            }
        }
        // Stone chimney rising through the roof above the fireplace hearth (centerX - 3, z0)
        int chimX = this.centerX - 3;
        for (int y = f1Y; y <= wallTopY + maxStep + 2; y++) {
            put(level, chunkBox, pos.set(chimX, y, z0), Blocks.COBBLESTONE.defaultBlockState(), connectables);
            if (y == wallTopY + maxStep + 2) {
                put(level, chunkBox, pos.set(chimX, y + 1, z0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), connectables);
            }
        }

        // 4. Ground Floor Atelier Interior: Campfire + Evaporation Flask, Inkwell Desk, Shelves & Loot
        // Stone hearth with lit campfire + Evaporation Flask with extended iron campfire tripod legs!
        put(level, chunkBox, pos.set(chimX, f1Y, z0 + 1), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), connectables);
        put(level, chunkBox, pos.set(chimX, f1Y + 1, z0 + 1), ModBlocks.EVAPORATION_FLASK.get().defaultBlockState()
                .setValue(EvaporationFlaskBlock.STAGE, 3)
                .setValue(EvaporationFlaskBlock.BOILING, true)
                .setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true), connectables);
        put(level, chunkBox, pos.set(chimX - 1, f1Y, z0 + 1), Blocks.STONE_BRICKS.defaultBlockState(), connectables);
        put(level, chunkBox, pos.set(chimX + 1, f1Y, z0 + 1), Blocks.WATER_CAULDRON.defaultBlockState(), connectables);

        // Long witch workbench along west wall with Inkwell, Brewing Stand & Crafting Table
        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            put(level, chunkBox, pos.set(x0 + 1, f1Y, wz), sprucePlanks, connectables);
        }
        put(level, chunkBox, pos.set(x0 + 1, f1Y + 1, z0 + 2), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4), connectables);
        put(level, chunkBox, pos.set(x0 + 1, f1Y + 1, z0 + 4), Blocks.BREWING_STAND.defaultBlockState(), connectables);
        put(level, chunkBox, pos.set(x0 + 1, f1Y, z1 - 2), Blocks.CRAFTING_TABLE.defaultBlockState(), connectables);

        // Inward-facing stocked chiseled bookshelves along north interior wall
        for (int wx = this.centerX; wx <= x1 - 3; wx++) {
            MageIslandPiece.placeBookShelf(level, chunkBox, pos.set(wx, f1Y, z0 + 1), stockedShelf(Direction.SOUTH, wx), 0.0F, random);
            MageIslandPiece.placeBookShelf(level, chunkBox, pos.set(wx, f1Y + 1, z0 + 1), stockedShelf(Direction.SOUTH, wx + 13), 0.0F, random);
        }
        // Central study lectern & Atelier supply chest
        put(level, chunkBox, pos.set(this.centerX, f1Y, this.centerZ - 1), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH), connectables);
        placeLootChest(level, chunkBox, x0 + 2, f1Y, z1 - 1, Direction.NORTH, random);
        put(level, chunkBox, pos.set(this.centerX, f2Y - 1, this.centerZ - 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), connectables);

        // Wooden stairs along east wall up to Apprentice Loft
        for (int step = 0; step < 6; step++) { // the last one is level with the loft
            int sy = f1Y + step;
            int sz = z0 + 6 - step;
            put(level, chunkBox, pos.set(x1 - 1, sy, sz), Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.NORTH)
                    .setValue(StairBlock.HALF, Half.BOTTOM), connectables);
        }

        // Rug by the lectern, herbs drying along the beam, and a table for the master and the apprentices
        for (int dx = -2; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                put(level, chunkBox, pos.set(this.centerX + dx, f1Y, this.centerZ + dz), Blocks.CARPET.cyan().defaultBlockState(), connectables);
            }
        }
        for (int dx : new int[]{-4, -2, 2}) {
            put(level, chunkBox, pos.set(this.centerX + dx, f2Y - 1, this.centerZ - 2), Blocks.HANGING_ROOTS.defaultBlockState(), connectables);
        }
        put(level, chunkBox, pos.set(x1 - 2, f1Y, this.centerZ + 1), InteriorBlocks.of(Part.TABLE, Direction.NORTH, 0), connectables);
        put(level, chunkBox, pos.set(x1 - 2, f1Y + 1, this.centerZ + 1), InteriorBlocks.of(Part.CANDLE, Direction.NORTH, 1), connectables);
        put(level, chunkBox, pos.set(x1 - 3, f1Y, this.centerZ + 1), InteriorBlocks.of(Part.CHAIR, Direction.WEST, 0), connectables);
        put(level, chunkBox, pos.set(x1 - 2, f1Y, this.centerZ + 2), InteriorBlocks.of(Part.CHAIR, Direction.SOUTH, 0), connectables);

        // 5. Upper Floor Apprentice Loft: Twin Cyan Beds, Study Desk, Railing & Second Chest
        int loftY = f2Y + 1;
        placeBed(level, chunkBox, x0 + 2, loftY, z0 + 2, Direction.WEST, Blocks.BED.cyan(), connectables);
        placeBed(level, chunkBox, x0 + 2, loftY, z1 - 2, Direction.WEST, Blocks.BED.lightBlue(), connectables);
        // Connected fence railing around stairwell
        for (int wz = z0 + 2; wz <= z0 + 6; wz++) {
            put(level, chunkBox, pos.set(x1 - 2, loftY, wz), darkFence, connectables);
        }
        put(level, chunkBox, pos.set(x1 - 1, loftY, z0 + 6), darkFence, connectables);
        // Apprentice calligraphy desk
        put(level, chunkBox, pos.set(this.centerX, loftY, z0 + 1), sprucePlanks, connectables);
        put(level, chunkBox, pos.set(this.centerX, loftY + 1, z0 + 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 3), connectables);
        MageIslandPiece.placeBookShelf(level, chunkBox, pos.set(this.centerX + 1, loftY, z0 + 1), stockedShelf(Direction.SOUTH, 77), 0.0F, random);
        placeLootChest(level, chunkBox, this.centerX, loftY, z1 - 1, Direction.NORTH, random);
        for (int wx = x0 + 1; wx < x1; wx++) {
            put(level, chunkBox, pos.set(wx, wallTopY, this.centerZ - 1), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), connectables);
        }
        put(level, chunkBox, pos.set(this.centerX, wallTopY - 1, this.centerZ - 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), connectables);

        // 6. Enclosed Front Silverwood Garden (dz = 4..9) with Connected Fences, Silverwood Tree & Canon Herbs
        int gMinX = this.centerX - 7;
        int gMaxX = this.centerX + 7;
        int gMaxZ = this.centerZ + 8;
        for (int wx = gMinX; wx <= gMaxX; wx++) {
            if (Math.abs(wx - this.centerX) > 1) {
                put(level, chunkBox, pos.set(wx, f1Y, gMaxZ), darkFence, connectables);
            }
        }
        for (int wz = z1; wz <= gMaxZ; wz++) {
            put(level, chunkBox, pos.set(gMinX, f1Y, wz), darkFence, connectables);
            put(level, chunkBox, pos.set(gMaxX, f1Y, wz), darkFence, connectables);
        }
        // Floatglow Lamp gateposts & Glowstone Path stepping stones at garden entry
        put(level, chunkBox, pos.set(this.centerX - 2, f1Y + 1, gMaxZ), ModBlocks.FLOATGLOW_LAMP.get().defaultBlockState(), connectables);
        put(level, chunkBox, pos.set(this.centerX + 2, f1Y + 1, gMaxZ), ModBlocks.FLOATGLOW_LAMP.get().defaultBlockState(), connectables);
        for (int wz = z1 + 1; wz <= gMaxZ; wz++) {
            put(level, chunkBox, pos.set(this.centerX, this.baseY, wz), ModBlocks.GLOWSTONE_PATH.get().defaultBlockState(), connectables);
        }

        // Handcrafted Silverwood Tree in West Garden (with real Silverwood Logs + Branches!)
        int tx = this.centerX - 4;
        int tz = this.centerZ + 6;
        for (int dy = 0; dy <= 4; dy++) {
            put(level, chunkBox, pos.set(tx, f1Y + dy, tz), ModBlocks.SILVERWOOD_LOG.get().defaultBlockState(), connectables);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 3; dy <= 5; dy++) {
                    int dist = Math.abs(dx) + Math.abs(dz);
                    if (dy == 5 && dist > 1) {
                        continue;
                    }
                    if (dist <= 3 && !(dx == 0 && dz == 0 && dy <= 4)) {
                        put(level, chunkBox, pos.set(tx + dx, f1Y + dy, tz + dz), ModBlocks.SILVERWOOD_LEAVES.get().defaultBlockState(), connectables);
                    }
                }
            }
        }
        put(level, chunkBox, pos.set(tx + 1, f1Y + 2, tz), ModBlocks.SILVERWOOD_BRANCH_MATURE.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.EAST), connectables);
        put(level, chunkBox, pos.set(tx, f1Y + 2, tz + 1), ModBlocks.SILVERWOOD_BRANCH_YOUNG.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.SOUTH), connectables);

        // Rare Botanical Herb Bed in East Garden
        put(level, chunkBox, pos.set(this.centerX + 3, f1Y, this.centerZ + 5), ModBlocks.AZUREMOON_FLOWER.get().defaultBlockState(), connectables);
        put(level, chunkBox, pos.set(this.centerX + 5, f1Y, this.centerZ + 5), ModBlocks.DIADEM_HERB.get().defaultBlockState(), connectables);
        put(level, chunkBox, pos.set(this.centerX + 4, f1Y, this.centerZ + 6), ModBlocks.TRANQUILEAF.get().defaultBlockState(), connectables);
        put(level, chunkBox, pos.set(this.centerX + 3, f1Y, this.centerZ + 7), ModBlocks.SLEEPING_WILLOW.get().defaultBlockState(), connectables);
        put(level, chunkBox, pos.set(this.centerX + 5, f1Y, this.centerZ + 7), ModBlocks.SILVERWOOD_SAPLING.get().defaultBlockState(), connectables);

        // Force all garden & stairwell fences to connect cleanly!
        StructureConnectionHelper.connectAll(level, connectables, random);
    }

    private void placeLootChest(WorldGenLevel level, BoundingBox chunkBox, int wx, int wy, int wz, Direction facing, RandomSource random) {
        BlockPos pos = new BlockPos(wx, wy, wz);
        if (!chunkBox.isInside(pos)) {
            return;
        }
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, ATELIER_LOOT);
    }

    private static void placeBed(
            WorldGenLevel level,
            BoundingBox chunkBox,
            int headX,
            int y,
            int headZ,
            Direction facing,
            Block bedBlock,
            List<BlockPos> connectables
    ) {
        BlockPos headPos = new BlockPos(headX, y, headZ);
        BlockPos footPos = headPos.relative(facing.getOpposite());
        put(level, chunkBox, headPos, bedBlock.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.HEAD), connectables);
        put(level, chunkBox, footPos, bedBlock.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.FOOT), connectables);
    }

    private static BlockState stockedShelf(Direction facingInward, int seed) {
        BlockState state = Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                .setValue(ChiseledBookShelfBlock.FACING, facingInward);
        int h = Math.abs(seed * 374761393 + 668265263);
        for (int slot = 0; slot < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); slot++) {
            boolean occupied = ((h >> slot) & 1) == 1 || (slot % 2 == 0);
            state = state.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot), occupied);
        }
        return state;
    }

    private static boolean isWindow(int wx, int wz, int x0, int z0, int x1, int z1) {
        if (wx == x0 || wx == x1) {
            return wz >= z0 + 2 && wz <= z1 - 2 && ((wz - z0) % 2 == 0);
        }
        return wx >= x0 + 2 && wx <= x1 - 2 && ((wx - x0) % 3 == 2);
    }

    private static void put(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state, List<BlockPos> connectables) {
        if (box.isInside(pos)) {
            level.setBlock(pos, state, 2);
            if (StructureConnectionHelper.needsConnectionUpdate(state)) {
                connectables.add(pos.immutable());
            }
        }
    }
}
