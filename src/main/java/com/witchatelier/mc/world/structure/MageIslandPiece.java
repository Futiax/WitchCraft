package com.witchatelier.mc.world.structure;

import com.witchatelier.core.worldgen.MageIslandPlan;
import com.witchatelier.mc.block.AtelierPlantBlock;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.block.SilverwoodBranchMatureBlock;
import com.witchatelier.mc.block.SilverwoodBranchYoungBlock;
import com.witchatelier.mc.block.SilverwoodLeavesBlock;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModStructures;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

public final class MageIslandPiece extends StructurePiece {
    private static final ResourceKey<LootTable> SHOP_LOOT = ResourceKey.create(
        Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("witch_atelier", "chests/mage_shop")
    );
    private static final ResourceKey<LootTable> SHOP_RARE_LOOT = ResourceKey.create(
        Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("witch_atelier", "chests/mage_shop_rare")
    );
    private static final ResourceKey<LootTable> SHOP_BASEMENT_LOOT = ResourceKey.create(
        Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("witch_atelier", "chests/mage_shop_basement")
    );
    private static final ResourceKey<LootTable> INFIRMARY_LOOT = ResourceKey.create(
        Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("witch_atelier", "chests/kalhn_infirmary")
    );
    private static final ResourceKey<LootTable> TOME_TOWER_LOOT = ResourceKey.create(
        Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("witch_atelier", "chests/tome_tower")
    );
    private static final ThreadLocal<List<BlockPos>> CONNECTABLES = ThreadLocal.withInitial(ArrayList::new);
    private final int centerX;
    private final int centerZ;
    private final int seaLevel;
    private final long islandSeed;
    private transient MageIslandPlan plan;

    public MageIslandPiece(int centerX, int centerZ, int seaLevel, long islandSeed, MageIslandPlan plan) {
        super(
            (StructurePieceType)ModStructures.MAGE_ISLAND_PIECE.get(),
            0,
            new BoundingBox(
                centerX - plan.gridHalf(),
                seaLevel - 48,
                centerZ - plan.gridHalf(),
                centerX + plan.gridHalf(),
                plan.summitY() + plan.towerHeight() + 20,
                centerZ + plan.gridHalf()
            )
        );
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.seaLevel = seaLevel;
        this.islandSeed = islandSeed;
        this.plan = plan;
    }

    public MageIslandPiece(CompoundTag tag) {
        super((StructurePieceType)ModStructures.MAGE_ISLAND_PIECE.get(), tag);
        this.centerX = tag.getIntOr("center_x", 0);
        this.centerZ = tag.getIntOr("center_z", 0);
        this.seaLevel = tag.getIntOr("sea_level", 63);
        this.islandSeed = tag.getLongOr("island_seed", 0L);
        this.plan = MageIslandPlan.generate(this.islandSeed, this.seaLevel);
    }

    private MageIslandPlan getPlan() {
        if (this.plan == null) {
            this.plan = MageIslandPlan.generate(this.islandSeed, this.seaLevel);
        }

        return this.plan;
    }

    public int centerX() {
        return this.centerX;
    }

    public int centerZ() {
        return this.centerZ;
    }

    public int wardRadius() {
        return this.getPlan().baseRadius() * 5;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("center_x", this.centerX);
        tag.putInt("center_z", this.centerZ);
        tag.putInt("sea_level", this.seaLevel);
        tag.putLong("island_seed", this.islandSeed);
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
        MageIslandPlan p = this.getPlan();
        MageIslandWardData.get(level.getLevel()).registerWard(this.centerX, this.centerZ, p.baseRadius() * 5);
        List<BlockPos> connectables = CONNECTABLES.get();
        connectables.clear();

        try {
            this.buildIslandGroundAndRoads(level, chunkBox, p);
            this.buildCentralTower(level, chunkBox, p);

            for (MageIslandPlan.BuildingPlot plot : p.plots()) {
                if (this.plotIntersectsChunk(plot, chunkBox)) {
                    switch (plot.kind()) {
                        case STARRY_SHOP:
                            this.buildStarryShop(level, chunkBox, plot, random);
                            break;
                        case HERBALIST_INFIRMARY:
                            this.buildKalhnInfirmary(level, chunkBox, plot, random);
                            break;
                        case TOME_TOWER:
                            this.buildTomeTower(level, chunkBox, plot, random);
                            break;
                        case HOUSE:
                            this.buildEmptyHillsideHouse(level, chunkBox, plot);
                    }
                }
            }

            for (MageIslandPlan.ArchSpec arch : p.arches()) {
                this.buildStreetArch(level, chunkBox, arch);
            }

            for (MageIslandPlan.StallSpec stall : p.stalls()) {
                this.buildMarketStall(level, chunkBox, stall);
            }

            for (MageIslandPlan.PierSpec pier : p.piers()) {
                this.buildWoodenPier(level, chunkBox, pier, random);
            }

            StructureConnectionHelper.connectAll(level, connectables, random);
        } finally {
            connectables.clear();
        }
    }

    private boolean plotIntersectsChunk(MageIslandPlan.BuildingPlot plot, BoundingBox chunkBox) {
        int wx0 = this.centerX + plot.minX() - 2;
        int wz0 = this.centerZ + plot.minZ() - 2;
        int wx1 = this.centerX + plot.maxX() + 2;
        int wz1 = this.centerZ + plot.maxZ() + 2;
        return wx1 >= chunkBox.minX() && wx0 <= chunkBox.maxX() && wz1 >= chunkBox.minZ() && wz0 <= chunkBox.maxZ();
    }

    private void buildIslandGroundAndRoads(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan p) {
        int minWx = Math.max(chunkBox.minX(), this.centerX - p.gridHalf());
        int maxWx = Math.min(chunkBox.maxX(), this.centerX + p.gridHalf());
        int minWz = Math.max(chunkBox.minZ(), this.centerZ - p.gridHalf());
        int maxWz = Math.min(chunkBox.maxZ(), this.centerZ + p.gridHalf());
        int vanillaTransitionY = this.seaLevel - 3;
        MutableBlockPos cursor = new MutableBlockPos();

        for (int wx = minWx; wx <= maxWx; wx++) {
            int dx = wx - this.centerX;

            for (int wz = minWz; wz <= maxWz; wz++) {
                int dz = wz - this.centerZ;
                MageIslandPlan.CellType cell = p.cellAt(dx, dz);
                int h = hash(dx, dz);
                int vanillaFloorY = level.getHeight(Types.OCEAN_FLOOR_WG, wx, wz) - 1;
                vanillaFloorY = Math.max(level.getMinY() + 1, Math.min(vanillaTransitionY, vanillaFloorY));
                if (cell == MageIslandPlan.CellType.OCEAN) {
                    double slope = p.underwaterSlopeFactor(dx, dz);
                    if (!(slope <= 0.01)) {
                        int slopeTopY = vanillaFloorY + (int)Math.round((vanillaTransitionY - vanillaFloorY) * slope);
                        if (slopeTopY > vanillaFloorY) {
                            for (int y = slopeTopY; y > vanillaFloorY; y--) {
                                cursor.set(wx, y, wz);
                                if (!isReplaceableWaterOrPlant(level.getBlockState(cursor))) {
                                    break;
                                }

                                int depthFromTop = slopeTopY - y;
                                setIfInside(level, chunkBox, cursor, this.pickVanillaUnderwaterBlock(wx, y, wz, depthFromTop, h));
                            }
                        }
                    }
                } else {
                    int crustY = p.crustBottomYAt(dx, dz);
                    int surfaceY = p.surfaceYAt(dx, dz);
                    if (cell == MageIslandPlan.CellType.ROAD_MAIN
                        || cell == MageIslandPlan.CellType.ROAD_RING
                        || cell == MageIslandPlan.CellType.PLAZA
                        || cell == MageIslandPlan.CellType.HARBOR) {
                        for (int y = surfaceY + 1; y <= surfaceY + 14; y++) {
                            setIfInside(level, chunkBox, cursor.set(wx, y, wz), Blocks.AIR.defaultBlockState());
                        }
                    }

                    int fillTop = cell == MageIslandPlan.CellType.SEAWALL ? surfaceY + 2 : Math.max(crustY, surfaceY) - 1;

                    for (int y = fillTop; y > vanillaFloorY; y--) {
                        cursor.set(wx, y, wz);
                        if (y <= vanillaTransitionY && !isReplaceableWaterOrPlant(level.getBlockState(cursor))) {
                            break;
                        }

                        BlockState soil;
                        if (y <= vanillaTransitionY) {
                            int depthBelowTransition = vanillaTransitionY - y;
                            soil = this.pickVanillaUnderwaterBlock(
                                wx, y, wz, cell == MageIslandPlan.CellType.SEAWALL ? depthBelowTransition : depthBelowTransition + 3, h
                            );
                        } else if (cell == MageIslandPlan.CellType.SEAWALL) {
                            soil = this.pickSeawallBlock(dx, y, dz, surfaceY, h);
                        } else if (y > fillTop - 3) {
                            soil = h % 3 == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                        } else {
                            soil = h % 5 == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                        }

                        setIfInside(level, chunkBox, cursor, soil);
                    }

                    if (cell == MageIslandPlan.CellType.SEAWALL) {
                        if ((dx + dz & 1) == 0) {
                            setIfInside(level, chunkBox, cursor.set(wx, surfaceY + 3, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState());
                        }
                    } else if (cell == MageIslandPlan.CellType.HARBOR) {
                        BlockState dock = (dx + dz & 1) == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState();
                        setIfInside(level, chunkBox, cursor.set(wx, surfaceY, wz), dock);
                        Direction uphill = this.findUphillDirection(p, dx, dz, surfaceY);
                        if (uphill != null) {
                            BlockState stair = Blocks.STONE_BRICK_STAIRS
                                .defaultBlockState()
                                .setValue(StairBlock.FACING, uphill)
                                .setValue(StairBlock.HALF, Half.BOTTOM);
                            setIfInside(level, chunkBox, cursor.set(wx, surfaceY + 1, wz), stair);
                        }
                    } else if (cell == MageIslandPlan.CellType.PLAZA) {
                        BlockState tile = (dx + dz & 1) == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                        if (Math.hypot(dx, dz) > 10.5) {
                            tile = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                        }

                        setIfInside(level, chunkBox, cursor.set(wx, surfaceY, wz), tile);
                    } else if (cell == MageIslandPlan.CellType.ROAD_MAIN) {
                        this.placeSteppedRoadBlock(level, chunkBox, p, wx, wz, dx, dz, surfaceY, true, h);
                    } else if (cell == MageIslandPlan.CellType.ROAD_RING) {
                        this.placeSteppedRoadBlock(level, chunkBox, p, wx, wz, dx, dz, surfaceY, false, h);
                    }
                }
            }
        }
    }

    private static boolean isReplaceableWaterOrPlant(BlockState state) {
        return state.isAir()
            || state.is(Blocks.WATER)
            || state.is(Blocks.KELP)
            || state.is(Blocks.KELP_PLANT)
            || state.is(Blocks.SEAGRASS)
            || state.is(Blocks.TALL_SEAGRASS);
    }

    private BlockState pickVanillaUnderwaterBlock(int wx, int y, int wz, int depthFromTop, int h) {
        double patch = Math.sin(wx * 0.09) * Math.cos(wz * 0.09) + 0.5 * Math.sin((wx + wz) * 0.05);
        if (depthFromTop == 0) {
            if (y >= this.seaLevel - 7) {
                return patch > -0.25 ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            } else if (patch > 0.65) {
                return Blocks.CLAY.defaultBlockState();
            } else if (patch > 0.05) {
                return Blocks.SAND.defaultBlockState();
            } else {
                return patch > -0.55 ? Blocks.GRAVEL.defaultBlockState() : Blocks.DIRT.defaultBlockState();
            }
        } else if (depthFromTop <= 2) {
            if (patch > 0.15) {
                return y >= this.seaLevel - 8 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            } else {
                return h % 3 == 0 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
            }
        } else {
            int strata = hash(wx >> 2, (y >> 2) * 31 + (wz >> 2)) & 15;

            return switch (strata) {
                case 0 -> Blocks.ANDESITE.defaultBlockState();
                case 1 -> Blocks.DIORITE.defaultBlockState();
                case 2 -> Blocks.GRANITE.defaultBlockState();
                case 3 -> Blocks.GRAVEL.defaultBlockState();
                default -> Blocks.STONE.defaultBlockState();
            };
        }
    }

    private BlockState pickSeawallBlock(int dx, int y, int dz, int surfaceY, int h) {
        if (y <= this.seaLevel + 1) {
            return h % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
        }

        if (y == surfaceY + 2) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        }

        return switch (h + y & 3) {
            case 0 -> Blocks.CALCITE.defaultBlockState();
            case 1 -> Blocks.DIORITE.defaultBlockState();
            case 2 -> Blocks.POLISHED_CALCITE.defaultBlockState();
            default -> Blocks.STONE_BRICKS.defaultBlockState();
        };
    }

    private void placeSteppedRoadBlock(
        WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan p, int wx, int wz, int dx, int dz, int surfaceY, boolean mainAvenue, int h
    ) {
        MutableBlockPos pos = new MutableBlockPos(wx, surfaceY, wz);
        boolean isGutter = mainAvenue && (Math.abs(dx) == 2 || Math.abs(dz) == 2);
        BlockState paving;
        if (isGutter) {
            paving = h % 3 == 0 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        } else if (mainAvenue) {
            paving = switch (h & 3) {
                case 0 -> Blocks.STONE_BRICKS.defaultBlockState();
                case 1 -> Blocks.COBBLESTONE.defaultBlockState();
                case 2 -> Blocks.POLISHED_ANDESITE.defaultBlockState();
                default -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            };
        } else {
            paving = h % 2 == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
        }

        setIfInside(level, chunkBox, pos, paving);
        Direction uphill = this.findUphillDirection(p, dx, dz, surfaceY);
        if (uphill != null && !isGutter) {
            BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, uphill).setValue(StairBlock.HALF, Half.BOTTOM);
            setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz), stair);
        }
    }

    private Direction findUphillDirection(MageIslandPlan p, int dx, int dz, int y) {
        if (isRoadLike(p.cellAt(dx, dz - 1)) && p.surfaceYAt(dx, dz - 1) == y + 1) {
            return Direction.NORTH;
        } else if (isRoadLike(p.cellAt(dx, dz + 1)) && p.surfaceYAt(dx, dz + 1) == y + 1) {
            return Direction.SOUTH;
        } else if (isRoadLike(p.cellAt(dx - 1, dz)) && p.surfaceYAt(dx - 1, dz) == y + 1) {
            return Direction.WEST;
        } else {
            return isRoadLike(p.cellAt(dx + 1, dz)) && p.surfaceYAt(dx + 1, dz) == y + 1 ? Direction.EAST : null;
        }
    }

    private static boolean isRoadLike(MageIslandPlan.CellType c) {
        return c == MageIslandPlan.CellType.ROAD_MAIN
            || c == MageIslandPlan.CellType.ROAD_RING
            || c == MageIslandPlan.CellType.PLAZA
            || c == MageIslandPlan.CellType.HARBOR;
    }

    private void buildCentralTower(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan p) {
        int baseY = p.summitY();
        int height = p.towerHeight();
        int rMax = p.towerRadius() + 1;
        if (this.centerX + rMax >= chunkBox.minX()
            && this.centerX - rMax <= chunkBox.maxX()
            && this.centerZ + rMax >= chunkBox.minZ()
            && this.centerZ - rMax <= chunkBox.maxZ()) {
            MutableBlockPos pos = new MutableBlockPos();

            for (int dy = 0; dy <= height + 10; dy++) {
                int y = baseY + dy;
                boolean isRoof = dy > height;
                double radius;
                if (!isRoof) {
                    double frac = (double)dy / height;
                    radius = p.towerRadius() - frac * 1.45;
                } else {
                    double roofFrac = (dy - height) / 10.0;
                    radius = Math.max(0.4, (p.towerRadius() - 1.1) * (1.0 - roofFrac));
                }

                int bound = (int)Math.ceil(radius) + 1;

                for (int dx = -bound; dx <= bound; dx++) {
                    int wx = this.centerX + dx;
                    if (wx >= chunkBox.minX() && wx <= chunkBox.maxX()) {
                        for (int dz = -bound; dz <= bound; dz++) {
                            int wz = this.centerZ + dz;
                            if (wz >= chunkBox.minZ() && wz <= chunkBox.maxZ()) {
                                double r = Math.hypot(dx, dz);
                                if (!(r > radius + 0.35)) {
                                    pos.set(wx, y, wz);
                                    if (isRoof) {
                                        if (dy == height + 10 && dx == 0 && dz == 0) {
                                            setIfInside(level, chunkBox, pos, Blocks.LANTERN.defaultBlockState());
                                        } else if (!(r >= radius - 1.1) && dy != height + 9) {
                                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                                        } else {
                                            setIfInside(
                                                level,
                                                chunkBox,
                                                pos,
                                                dy % 2 == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                                            );
                                        }
                                    } else if (dy == 0) {
                                        setIfInside(level, chunkBox, pos, Blocks.SMOOTH_STONE.defaultBlockState());
                                    } else {
                                        boolean isShell = r >= radius - 1.25;
                                        if (!isShell) {
                                            if (dy % 8 == 0 && r > 1.5) {
                                                setIfInside(level, chunkBox, pos, ((Block)ModBlocks.SILVERWOOD_PLANKS.get()).defaultBlockState());
                                            } else {
                                                setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                                            }
                                        } else if (dz > 0 && Math.abs(dx) <= 1 && dy >= 1 && dy <= 4) {
                                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                                        } else {
                                            double angle = Math.atan2(dz, dx);
                                            double spiralPhase = (angle / (Math.PI * 2) * 12.0 + dy * 0.55) % 6.0;
                                            if (spiralPhase < 0.0) {
                                                spiralPhase += 6.0;
                                            }

                                            if (dy >= 4 && dy <= height - 3 && spiralPhase < 0.7 && dy % 2 == 0) {
                                                setIfInside(level, chunkBox, pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                                            } else if (dy == height) {
                                                setIfInside(level, chunkBox, pos, Blocks.STONE_BRICKS.defaultBlockState());
                                            } else {
                                                setIfInside(level, chunkBox, pos, pickWhitePlaster(dx, y, dz, dy < 4));
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void buildEmptyHillsideHouse(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan.BuildingPlot plot) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int baseY = plot.baseY();
        int wallTopY = plot.roofBaseY();
        MutableBlockPos pos = new MutableBlockPos();

        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;

                for (int y = baseY - 1; y >= baseY - 6; y--) {
                    pos.set(wx, y, wz);
                    if (y < baseY - 1 && !level.getBlockState(pos).isAir() && !level.getBlockState(pos).is(Blocks.WATER)) {
                        break;
                    }

                    setIfInside(
                        level,
                        chunkBox,
                        pos,
                        border
                            ? ((wx + y + wz & 3) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState())
                            : Blocks.COBBLESTONE.defaultBlockState()
                    );
                }

                setIfInside(
                    level, chunkBox, pos.set(wx, baseY, wz), border ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState()
                );
            }
        }

        int midX = (x0 + x1) / 2;
        int midZ = (z0 + z1) / 2;

        for (int y = baseY + 1; y <= wallTopY; y++) {
            int localY = y - baseY;
            boolean floorBeam = localY % 4 == 0;

            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = wx == x0 || wx == x1;
                    boolean onZ = wz == z0 || wz == z1;
                    pos.set(wx, y, wz);
                    if (!onX && !onZ) {
                        setIfInside(level, chunkBox, pos, y == wallTopY ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    } else if (!isDoorPos(wx, wz, x0, z0, x1, z1, midX, midZ, plot.doorFacing()) || localY != 1 && localY != 2) {
                        if (onX && onZ) {
                            setIfInside(
                                level,
                                chunkBox,
                                pos,
                                localY <= 3 && (y + wx & 1) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState()
                            );
                        } else if (floorBeam && y == wallTopY) {
                            setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                        } else if ((localY % 4 == 2 || localY % 4 == 3) && localY >= 2 && isWindowSlot(wx, wz, x0, z0, x1, z1)) {
                            setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.gray().defaultBlockState());
                        } else {
                            setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, localY <= 2));
                        }
                    } else {
                        Direction facing = toDirection(plot.doorFacing()).getOpposite();
                        BlockState door = Blocks.DARK_OAK_DOOR
                            .defaultBlockState()
                            .setValue(DoorBlock.FACING, facing)
                            .setValue(DoorBlock.HALF, localY == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
                        setIfInside(level, chunkBox, pos, door);
                    }
                }
            }
        }

        this.buildGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), false);
    }

    private void buildStarryShop(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan.BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int baseY = plot.baseY();
        int floorH = 5;
        int wallTopY = baseY + floorH * 3;
        int basementFloorY = baseY - 6;
        int cx = (x0 + x1) / 2;
        int cz = (z0 + z1) / 2;
        MutableBlockPos pos = new MutableBlockPos();
        BlockState tealPlaster = Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
        BlockState emeraldAccent = Blocks.DARK_PRISMARINE.defaultBlockState();
        BlockState warpedTrim = Blocks.WARPED_PLANKS.defaultBlockState();

        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;
                boolean innerWall = !border && (wx == x0 + 1 || wx == x1 - 1 || wz == z0 + 1 || wz == z1 - 1);

                for (int y = basementFloorY - 1; y >= basementFloorY - 5; y--) {
                    pos.set(wx, y, wz);
                    if (y < basementFloorY - 1 && !level.getBlockState(pos).isAir() && !level.getBlockState(pos).is(Blocks.WATER)) {
                        break;
                    }

                    setIfInside(level, chunkBox, pos, border ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                }

                BlockState bFloor = border
                    ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                    : ((wx + wz & 1) == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, basementFloorY, wz), bFloor);

                for (int y = basementFloorY + 1; y <= baseY - 1; y++) {
                    pos.set(wx, y, wz);
                    if (border) {
                        setIfInside(level, chunkBox, pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                    } else if (!innerWall || wx != x0 + 1 && wx != x1 - 1 && wz != z0 + 1 && wz != z1 - 1) {
                        setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                    }
                }

                if (border) {
                    boolean corner = (wx == x0 || wx == x1) && (wz == z0 || wz == z1);

                    for (int y = basementFloorY + 1; y <= baseY - 1; y++) {
                        BlockState wallMat;
                        if (corner) {
                            wallMat = Blocks.STONE_BRICKS.defaultBlockState();
                        } else if (y == basementFloorY + 1) {
                            wallMat = emeraldAccent;
                        } else if (y == baseY - 1) {
                            wallMat = warpedTrim;
                        } else {
                            wallMat = (wx + wz + y) % 5 == 0 ? emeraldAccent : tealPlaster;
                        }

                        setIfInside(level, chunkBox, pos.set(wx, y, wz), wallMat);
                    }
                }

                double distCenter = Math.hypot(wx - cx, wz - cz);
                BlockState floorBlock;
                if (border) {
                    floorBlock = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                } else if (distCenter <= 3.1) {
                    floorBlock = Blocks.MOSS_BLOCK.defaultBlockState();
                } else if (distCenter <= 4.0) {
                    floorBlock = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                } else {
                    floorBlock = (wx + wz & 1) == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState();
                }

                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), floorBlock);
            }
        }

        for (int y = baseY + 1; y <= wallTopY; y++) {
            int ly = y - baseY;
            boolean isBalconyFloor = ly == floorH || ly == floorH * 2;
            int floorLocalY = (ly - 1) % floorH + 1;

            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = wx == x0 || wx == x1;
                    boolean onZ = wz == z0 || wz == z1;
                    pos.set(wx, y, wz);
                    if (!onX && !onZ) {
                        boolean inAtrium = Math.abs(wx - cx) <= 3 && Math.abs(wz - cz) <= 3;
                        if (isBalconyFloor && !inAtrium) {
                            BlockState deck = (wx + wz & 1) == 0
                                ? ((Block)ModBlocks.SILVERWOOD_PLANKS.get()).defaultBlockState()
                                : Blocks.DARK_OAK_PLANKS.defaultBlockState();
                            setIfInside(level, chunkBox, pos, deck);
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                    } else if (isShopDoubleDoor(wx, wz, x0, z0, x1, z1, cx, cz, plot.doorFacing()) && ly >= 1 && ly <= 3) {
                        if (ly <= 2) {
                            Direction facing = toDirection(plot.doorFacing()).getOpposite();
                            DoorHingeSide hinge = computeDoubleDoorHinge(wx, wz, cx, cz, plot.doorFacing());
                            setIfInside(
                                level,
                                chunkBox,
                                pos,
                                Blocks.DARK_OAK_DOOR
                                    .defaultBlockState()
                                    .setValue(DoorBlock.FACING, facing)
                                    .setValue(DoorBlock.HINGE, hinge)
                                    .setValue(DoorBlock.HALF, ly == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
                            );
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
                        }
                    } else if (onX && onZ) {
                        setIfInside(level, chunkBox, pos, ((RotatedPillarBlock)ModBlocks.SILVERWOOD_WOOD.get()).defaultBlockState());
                    } else if (ly == floorH || ly == floorH * 2 || ly == wallTopY) {
                        setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    } else if (floorLocalY >= 2 && floorLocalY <= 4 && isShopTallWindow(wx, wz, x0, z0, x1, z1, cx, cz)) {
                        setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, ly <= 2));
                    }
                }
            }
        }

        for (int balconyY : new int[]{baseY + floorH + 1, baseY + floorH * 2 + 1}) {
            for (int d = -4; d <= 4; d++) {
                setIfInside(level, chunkBox, pos.set(cx + d, balconyY, cz - 4), Blocks.DARK_OAK_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + d, balconyY, cz + 4), Blocks.DARK_OAK_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 4, balconyY, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + 4, balconyY, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
            }
        }

        this.buildGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), true);
        BlockState logY = ((RotatedPillarBlock)ModBlocks.SILVERWOOD_WOOD.get()).defaultBlockState().setValue(RotatedPillarBlock.AXIS, Axis.Y);
        BlockState logX = ((RotatedPillarBlock)ModBlocks.SILVERWOOD_WOOD.get()).defaultBlockState().setValue(RotatedPillarBlock.AXIS, Axis.X);
        BlockState logZ = ((RotatedPillarBlock)ModBlocks.SILVERWOOD_WOOD.get()).defaultBlockState().setValue(RotatedPillarBlock.AXIS, Axis.Z);
        BlockState leaves = ((SilverwoodLeavesBlock)ModBlocks.SILVERWOOD_LEAVES.get()).defaultBlockState();

        for (int rdx = -3; rdx <= 3; rdx++) {
            for (int rdz = -3; rdz <= 3; rdz++) {
                int distSq = rdx * rdx + rdz * rdz;
                if (distSq <= 2) {
                    setIfInside(level, chunkBox, pos.set(cx + rdx, baseY + 1, cz + rdz), logY);
                    if (distSq <= 1) {
                        setIfInside(level, chunkBox, pos.set(cx + rdx, baseY + 2, cz + rdz), logY);
                    }
                } else if (distSq <= 5 && (rdx + rdz & 1) == 0) {
                    setIfInside(level, chunkBox, pos.set(cx + rdx, baseY + 1, cz + rdz), Math.abs(rdx) >= Math.abs(rdz) ? logX : logZ);
                }
            }
        }

        for (int dy = 2; dy <= 16; dy++) {
            int twistX = dy >= 5 && dy <= 11 ? 1 : (dy >= 12 ? -1 : 0);
            int twistZ = dy >= 7 && dy <= 13 ? -1 : (dy >= 14 ? 1 : 0);
            setIfInside(level, chunkBox, pos.set(cx, baseY + dy, cz), logY);
            setIfInside(level, chunkBox, pos.set(cx + twistX, baseY + dy, cz), logY);
            setIfInside(level, chunkBox, pos.set(cx, baseY + dy, cz + twistZ), logY);
        }

        int[][] limbs = new int[][]{
            {-1, 13, 0, 1},
            {-2, 14, 0, 1},
            {-3, 15, 0, 1},
            {-4, 15, 0, 1},
            {1, 13, 0, 1},
            {2, 14, 0, 1},
            {3, 15, 0, 1},
            {4, 15, 0, 1},
            {0, 13, -1, 0},
            {0, 14, -2, 0},
            {0, 15, -3, 0},
            {0, 15, -4, 0},
            {0, 13, 1, 0},
            {0, 14, 2, 0},
            {0, 15, 3, 0},
            {0, 15, 4, 0}
        };

        for (int[] limb : limbs) {
            setIfInside(level, chunkBox, pos.set(cx + limb[0], baseY + limb[1], cz + limb[2]), limb[3] == 1 ? logX : logZ);
        }

        for (int dy = 14; dy <= 18; dy++) {
            int rad = dy <= 16 ? 5 : 4;

            for (int ldx = -rad; ldx <= rad; ldx++) {
                for (int ldz = -rad; ldz <= rad; ldz++) {
                    int wx = cx + ldx;
                    int wz = cz + ldz;
                    if (wx > x0 && wx < x1 && wz > z0 && wz < z1 && Math.abs(ldx) + Math.abs(ldz) <= rad + 2) {
                        pos.set(wx, baseY + dy, wz);
                        if (isInside(chunkBox, pos) && level.getBlockState(pos).isAir()) {
                            setIfInside(level, chunkBox, pos, leaves);
                        }
                    }
                }
            }
        }

        setIfInside(
            level, chunkBox, pos.set(cx - 3, baseY + 13, cz - 1), ((SilverwoodBranchMatureBlock)ModBlocks.SILVERWOOD_BRANCH_MATURE.get()).defaultBlockState()
        );
        setIfInside(
            level, chunkBox, pos.set(cx + 3, baseY + 13, cz + 1), ((SilverwoodBranchMatureBlock)ModBlocks.SILVERWOOD_BRANCH_MATURE.get()).defaultBlockState()
        );
        setIfInside(
            level, chunkBox, pos.set(cx - 2, baseY + 13, cz + 2), ((SilverwoodBranchYoungBlock)ModBlocks.SILVERWOOD_BRANCH_YOUNG.get()).defaultBlockState()
        );
        setIfInside(
            level, chunkBox, pos.set(cx + 2, baseY + 13, cz - 2), ((SilverwoodBranchYoungBlock)ModBlocks.SILVERWOOD_BRANCH_YOUNG.get()).defaultBlockState()
        );
        int[][] spiralRing = new int[][]{
            {-3, -2},
            {-3, -1},
            {-3, 0},
            {-3, 1},
            {-3, 2},
            {-3, 3},
            {-2, 3},
            {-1, 3},
            {0, 3},
            {1, 3},
            {2, 3},
            {3, 3},
            {3, 2},
            {3, 1},
            {3, 0},
            {3, -1},
            {3, -2},
            {3, -3}
        };

        for (int step = 0; step < 10; step++) {
            int[] offset = spiralRing[step % spiralRing.length];
            int sx = cx + offset[0];
            int sy = baseY + 1 + step;
            int sz = cz + offset[1];
            setIfInside(level, chunkBox, pos.set(sx, sy, sz), Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            setIfInside(level, chunkBox, pos.set(sx, sy + 1, sz), Blocks.AIR.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(sx, sy + 2, sz), Blocks.AIR.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(sx, sy + 3, sz), Blocks.AIR.defaultBlockState());
        }

        setIfInside(level, chunkBox, pos.set(cx - 2, baseY + floorH + 1, cz + 4), Blocks.AIR.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx - 1, baseY + floorH + 1, cz + 4), Blocks.AIR.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx + 3, baseY + floorH * 2 + 1, cz + 4), Blocks.AIR.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx + 2, baseY + floorH * 2 + 1, cz + 4), Blocks.AIR.defaultBlockState());
        BlockState darkSlabTop = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState darkBarrel = Blocks.BARREL.defaultBlockState();
        boolean eastDoor = plot.doorFacing() == MageIslandPlan.Facing.EAST;
        int cabWallX = eastDoor ? x0 + 1 : x1 - 1;
        int counterX = eastDoor ? x0 + 2 : x1 - 2;
        int merchantX = eastDoor ? x0 + 3 : x1 - 3;
        Direction cabFacing = eastDoor ? Direction.EAST : Direction.WEST;

        for (int wz = cz - 2; wz <= cz + 2; wz++) {
            setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 1, wz), darkBarrel);
            setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 2, wz), stockedShelf(cabFacing, hash(cabWallX, wz + 2)));
            setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 3, wz), Blocks.BOOKSHELF.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 4, wz), stockedShelf(cabFacing, hash(cabWallX, wz + 4)));
        }

        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            setIfInside(level, chunkBox, pos.set(counterX, baseY + 1, wz), wz % 2 == 0 ? darkBarrel : darkSlabTop);
        }

        setIfInside(
            level, chunkBox, pos.set(counterX, baseY + 2, cz - 3), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4)
        );
        setIfInside(
            level, chunkBox, pos.set(counterX, baseY + 2, cz - 1), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 3)
        );
        setIfInside(
            level, chunkBox, pos.set(counterX, baseY + 2, cz + 1), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4)
        );
        setIfInside(
            level,
            chunkBox,
            pos.set(counterX, baseY + 2, cz + 3),
            ((EvaporationFlaskBlock)ModBlocks.EVAPORATION_FLASK.get()).defaultBlockState().setValue(EvaporationFlaskBlock.STAGE, 6)
        );
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz - 4), candleCluster(Blocks.DYED_CANDLE.lightBlue(), 3));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz), candleCluster(Blocks.DYED_CANDLE.purple(), 4));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz + 4), candleCluster(Blocks.DYED_CANDLE.yellow(), 3));
        this.placeLootChest(level, chunkBox, cabWallX, baseY + 1, cz, cabFacing, SHOP_LOOT, random);

        for (int wx = x0 + 3; wx <= x1 - 3; wx++) {
            if (Math.abs(wx - cx) > 1) {
                setIfInside(level, chunkBox, pos.set(wx, baseY + 1, z0 + 1), darkBarrel);
                setIfInside(level, chunkBox, pos.set(wx, baseY + 2, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, z0 + 1)));
                setIfInside(level, chunkBox, pos.set(wx, baseY + 1, z1 - 1), darkBarrel);
                setIfInside(level, chunkBox, pos.set(wx, baseY + 2, z1 - 1), stockedShelf(Direction.NORTH, hash(wx, z1 - 1)));
            }
        }

        setIfInside(level, chunkBox, pos.set(x0 + 4, baseY + 3, z0 + 1), candleCluster(Blocks.DYED_CANDLE.cyan(), 4));
        setIfInside(level, chunkBox, pos.set(x1 - 4, baseY + 3, z0 + 1), candleCluster(Blocks.DYED_CANDLE.red(), 3));
        setIfInside(level, chunkBox, pos.set(x0 + 4, baseY + 3, z1 - 1), Blocks.DECORATED_POT.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 4, baseY + 3, z1 - 1), candleCluster(Blocks.DYED_CANDLE.lime(), 4));
        this.placePlanterBox(
            level, chunkBox, eastDoor ? x1 - 2 : x0 + 2, baseY + 1, z1 - 2, ((AtelierPlantBlock)ModBlocks.AZUREMOON_FLOWER.get()).defaultBlockState()
        );
        this.placePlanterBox(level, chunkBox, merchantX, baseY + 1, z0 + 2, ((AtelierPlantBlock)ModBlocks.TRANQUILEAF.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, merchantX, baseY + 1, z1 - 2, ((AtelierPlantBlock)ModBlocks.SLEEPING_WILLOW.get()).defaultBlockState());

        for (int[] lp : new int[][]{{x0 + 3, z0 + 3}, {x1 - 3, z0 + 3}, {x0 + 3, z1 - 3}, {x1 - 3, z1 - 3}}) {
            setIfInside(level, chunkBox, pos.set(lp[0], baseY + 4, lp[1]), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        BlockPos villagerPos = new BlockPos(merchantX, baseY + 1, cz);
        if (isInside(chunkBox, villagerPos)) {
            setIfInside(level, chunkBox, villagerPos, Blocks.AIR.defaultBlockState());
            setIfInside(level, chunkBox, villagerPos.above(), Blocks.AIR.defaultBlockState());
            Villager villager = EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (villager != null) {
                villager.setPersistenceRequired();
                villager.snapTo(villagerPos.getX() + 0.5, villagerPos.getY(), villagerPos.getZ() + 0.5, 0.0F, 0.0F);
                level.addFreshEntityWithPassengers(villager);
            }
        }

        int stairX = eastDoor ? x1 - 2 : x0 + 2;
        int railX = eastDoor ? x1 - 3 : x0 + 3;

        for (int step = 0; step < 6; step++) {
            int wz = z0 + 2 + step;
            int stepY = baseY - step;

            for (int clearY = stepY + 1; clearY <= baseY + 3; clearY++) {
                setIfInside(level, chunkBox, pos.set(stairX, clearY, wz), Blocks.AIR.defaultBlockState());
            }

            BlockState stepStair = Blocks.DARK_OAK_STAIRS
                .defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH)
                .setValue(StairBlock.HALF, Half.BOTTOM);
            setIfInside(level, chunkBox, pos.set(stairX, stepY, wz), stepStair);
        }

        for (int wz = z0 + 2; wz <= z0 + 6; wz++) {
            setIfInside(level, chunkBox, pos.set(railX, baseY + 1, wz), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }

        for (int wz = z0 + 1; wz <= z1 - 1; wz++) {
            for (int y = basementFloorY + 1; y <= baseY - 1; y++) {
                int relY = y - basementFloorY;
                boolean inArchOpening = wz >= cz - 1 && wz <= cz + 1 && relY <= 3 || wz == cz && relY == 4;
                boolean inStairClear = wz >= z0 + 6 && wz <= z0 + 9 && relY <= 3;
                if (!inArchOpening && !inStairClear) {
                    if (Math.abs(wz - cz) != 2 && relY != 4) {
                        setIfInside(level, chunkBox, pos.set(x0 + 4, y, wz), tealPlaster);
                    } else {
                        setIfInside(level, chunkBox, pos.set(x0 + 4, y, wz), Blocks.STONE_BRICKS.defaultBlockState());
                    }
                } else {
                    setIfInside(level, chunkBox, pos.set(x0 + 4, y, wz), Blocks.AIR.defaultBlockState());
                }
            }
        }

        for (int wx = x0 + 5; wx <= x1 - 2; wx++) {
            for (int y = basementFloorY + 1; y <= baseY - 2; y++) {
                BlockState shelf = (wx + y) % 3 == 0 ? stockedShelf(Direction.NORTH, hash(wx, y)) : Blocks.BOOKSHELF.defaultBlockState();
                setIfInside(level, chunkBox, pos.set(wx, y, z1 - 1), shelf);
            }
        }

        for (int y = basementFloorY + 1; y <= baseY - 2; y++) {
            setIfInside(level, chunkBox, pos.set(cx + 2, y, z1 - 2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }

        for (int wx = x0 + 5; wx <= x0 + 7; wx++) {
            for (int y = basementFloorY + 1; y <= basementFloorY + 2; y++) {
                setIfInside(level, chunkBox, pos.set(wx, y, z0 + 1), Blocks.CHISELED_SANDSTONE.defaultBlockState());
                setIfInside(
                    level,
                    chunkBox,
                    pos.set(wx, y, z0 + 2),
                    Blocks.BIRCH_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.OPEN, true)
                );
            }

            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 3, z0 + 1), Blocks.MOSS_BLOCK.defaultBlockState());
        }

        setIfInside(level, chunkBox, pos.set(x0 + 5, basementFloorY + 4, z0 + 1), ((AtelierPlantBlock)ModBlocks.MILLFLOWER.get()).defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 6, basementFloorY + 4, z0 + 1), ((AtelierPlantBlock)ModBlocks.AZUREMOON_FLOWER.get()).defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 7, basementFloorY + 4, z0 + 1), ((AtelierPlantBlock)ModBlocks.DIADEM_HERB.get()).defaultBlockState());
        Block[] pastelJars = new Block[]{
            Blocks.DYED_CANDLE.pink(),
            Blocks.DYED_CANDLE.purple(),
            Blocks.DYED_CANDLE.lightBlue(),
            Blocks.DYED_CANDLE.lime(),
            Blocks.DYED_CANDLE.yellow(),
            Blocks.DYED_CANDLE.magenta()
        };

        for (int wx = x0 + 8; wx <= x1 - 2; wx++) {
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 1, z0 + 1), darkBarrel);
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 2, z0 + 1), candleCluster(pastelJars[(wx - x0) % pastelJars.length], 4));
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 3, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, z0 + 3)));
        }

        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            setIfInside(level, chunkBox, pos.set(x1 - 1, basementFloorY + 1, wz), darkBarrel);
            setIfInside(level, chunkBox, pos.set(x1 - 1, basementFloorY + 2, wz), stockedShelf(Direction.WEST, hash(x1 - 1, wz)));
            setIfInside(level, chunkBox, pos.set(x1 - 1, basementFloorY + 3, wz), Blocks.BOOKSHELF.defaultBlockState());
        }

        this.placeLootChest(level, chunkBox, x1 - 2, basementFloorY + 1, cz - 2, Direction.WEST, SHOP_BASEMENT_LOOT, random);
        this.placeLootChest(level, chunkBox, x1 - 2, basementFloorY + 1, cz + 2, Direction.WEST, SHOP_BASEMENT_LOOT, random);
        setIfInside(level, chunkBox, pos.set(x1 - 2, basementFloorY + 1, cz), darkSlabTop);
        setIfInside(
            level,
            chunkBox,
            pos.set(x1 - 2, basementFloorY + 2, cz),
            ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4)
        );
        int bowlX = cx + 2;
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 1, cz), Blocks.IRON_CHAIN.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz), Blocks.SEA_LANTERN.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX - 1, baseY - 2, cz), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX + 1, baseY - 2, cz), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz - 1), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz + 1), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 3, cz), darkSlabTop);
        setIfInside(level, chunkBox, pos.set(x0 + 2, baseY - 1, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(x1 - 3, baseY - 1, z0 + 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(x1 - 3, baseY - 1, z1 - 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        int f2Y = baseY + floorH + 1;
        setIfInside(level, chunkBox, pos.set(x0 + 2, f2Y, z0 + 1), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        setIfInside(
            level,
            chunkBox,
            pos.set(x0 + 2, f2Y + 1, z0 + 1),
            ((EvaporationFlaskBlock)ModBlocks.EVAPORATION_FLASK.get())
                .defaultBlockState()
                .setValue(EvaporationFlaskBlock.BOILING, true)
                .setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true)
                .setValue(EvaporationFlaskBlock.STAGE, 3)
        );
        setIfInside(level, chunkBox, pos.set(cx, f2Y, z0 + 1), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        setIfInside(
            level,
            chunkBox,
            pos.set(cx, f2Y + 1, z0 + 1),
            ((EvaporationFlaskBlock)ModBlocks.EVAPORATION_FLASK.get())
                .defaultBlockState()
                .setValue(EvaporationFlaskBlock.BOILING, true)
                .setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true)
                .setValue(EvaporationFlaskBlock.STAGE, 6)
        );
        setIfInside(level, chunkBox, pos.set(x1 - 2, f2Y, z0 + 1), Blocks.WATER_CAULDRON.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz - 2), Blocks.BREWING_STAND.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz), Blocks.CRAFTING_TABLE.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz + 2), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        this.placeLootChest(level, chunkBox, x1 - 1, f2Y, cz + 4, Direction.WEST, SHOP_LOOT, random);
        this.placePlanterBox(level, chunkBox, x0 + 1, f2Y, cz - 2, ((AtelierPlantBlock)ModBlocks.BLAZE_BEAN.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x0 + 1, f2Y, cz + 2, ((AtelierPlantBlock)ModBlocks.SEABRIAR.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x0 + 3, f2Y, z1 - 1, ((AtelierPlantBlock)ModBlocks.WILLOWGRAPE.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x1 - 3, f2Y, z1 - 1, ((AtelierPlantBlock)ModBlocks.HONEYTREE_BULB.get()).defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 2, f2Y + 3, z0 + 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(x1 - 2, f2Y + 3, z1 - 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        int f3Y = baseY + floorH * 2 + 1;

        for (int wz = cz - 3; wz <= cz + 3; wz++) {
            if (wz != cz) {
                setIfInside(level, chunkBox, pos.set(x1 - 1, f3Y, wz), Blocks.BOOKSHELF.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(x1 - 1, f3Y + 1, wz), stockedShelf(Direction.WEST, hash(x1 - 1, wz + 11)));
            }
        }

        setIfInside(level, chunkBox, pos.set(x1 - 2, f3Y, cz), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST));
        setIfInside(level, chunkBox, pos.set(x1 - 2, f3Y, cz - 2), darkSlabTop);
        setIfInside(
            level, chunkBox, pos.set(x1 - 2, f3Y + 1, cz - 2), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4)
        );
        this.placeLootChest(level, chunkBox, x1 - 1, f3Y, cz, Direction.WEST, SHOP_RARE_LOOT, random);
        this.placePlanterBox(level, chunkBox, x0 + 1, f3Y, cz, ((AtelierPlantBlock)ModBlocks.DIADEM_HERB.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x0 + 2, f3Y, z0 + 1, ((AtelierPlantBlock)ModBlocks.MOUNTAIN_APPLE.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x1 - 2, f3Y, z1 - 1, ((AtelierPlantBlock)ModBlocks.HORNCAPS.get()).defaultBlockState());
    }

    private void placePlanterBox(WorldGenLevel level, BoundingBox chunkBox, int wx, int wy, int wz, BlockState plantState) {
        MutableBlockPos pos = new MutableBlockPos(wx, wy, wz);
        setIfInside(level, chunkBox, pos, Blocks.MOSS_BLOCK.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(wx, wy + 1, wz), plantState);
    }

    private static BlockState candleCluster(Block candleBlock, int count) {
        return candleBlock.defaultBlockState().setValue(CandleBlock.CANDLES, Math.max(1, Math.min(4, count))).setValue(CandleBlock.LIT, false);
    }

    private static BlockState stockedShelf(Direction facingInward, int seed) {
        BlockState state = Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(ChiseledBookShelfBlock.FACING, facingInward);

        for (int i = 0; i < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); i++) {
            boolean filled = (seed >>> i & 1) == 0 || i == 0 || i == 3;
            state = state.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(i), filled);
        }

        return state;
    }

    private static DoorHingeSide computeDoubleDoorHinge(int wx, int wz, int cx, int cz, MageIslandPlan.Facing outwardFacing) {
        return switch (outwardFacing) {
            case SOUTH -> wx == cx ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT;
            case NORTH -> wx == cx ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
            case WEST -> wz == cz ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT;
            case EAST -> wz == cz ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
        };
    }

    private static boolean isShopDoubleDoor(int wx, int wz, int x0, int z0, int x1, int z1, int cx, int cz, MageIslandPlan.Facing facing) {
        return switch (facing) {
            case SOUTH -> wz == z1 && (wx == cx || wx == cx + 1);
            case NORTH -> wz == z0 && (wx == cx || wx == cx + 1);
            case WEST -> wx == x0 && (wz == cz || wz == cz + 1);
            case EAST -> wx == x1 && (wz == cz || wz == cz + 1);
        };
    }

    private static boolean isShopTallWindow(int wx, int wz, int x0, int z0, int x1, int z1, int cx, int cz) {
        return wx != x0 && wx != x1
            ? wx >= x0 + 2 && wx <= x0 + 4 || wx >= x1 - 4 && wx <= x1 - 2
            : wz >= z0 + 2 && wz <= z0 + 4 || wz >= z1 - 4 && wz <= z1 - 2;
    }

    private void buildGableRoof(
        WorldGenLevel level, BoundingBox chunkBox, int x0, int z0, int x1, int z1, int startY, boolean ridgeAlongX, boolean withSkylights
    ) {
        int span = ridgeAlongX ? z1 - z0 + 1 : x1 - x0 + 1;
        int maxLayers = Math.min(withSkylights ? 8 : 6, (span + 1) / 2);
        MutableBlockPos pos = new MutableBlockPos();

        for (int layer = 0; layer < maxLayers; layer++) {
            int y = startY + layer;
            int minA = (ridgeAlongX ? z0 : x0) + layer;
            int maxA = (ridgeAlongX ? z1 : x1) - layer;
            if (minA > maxA) {
                break;
            }

            int minB = ridgeAlongX ? x0 : z0;
            int maxB = ridgeAlongX ? x1 : z1;

            for (int b = minB; b <= maxB; b++) {
                for (int a = minA; a <= maxA; a++) {
                    int wx = ridgeAlongX ? b : a;
                    int wz = ridgeAlongX ? a : b;
                    if (wx >= chunkBox.minX() && wx <= chunkBox.maxX() && wz >= chunkBox.minZ() && wz <= chunkBox.maxZ()) {
                        pos.set(wx, y, wz);
                        boolean onSlope = a == minA || a == maxA;
                        boolean onGableEnd = b == minB || b == maxB;
                        if (onSlope) {
                            boolean isSkylight = withSkylights && !onGableEnd && layer >= 1 && layer <= maxLayers - 2 && b >= minB + 2 && b <= maxB - 2;
                            if (isSkylight) {
                                setIfInside(
                                    level,
                                    chunkBox,
                                    pos,
                                    (b + layer & 1) == 0 ? Blocks.STAINED_GLASS.lightBlue().defaultBlockState() : Blocks.GLASS.defaultBlockState()
                                );
                            } else if (minA == maxA) {
                                setIfInside(level, chunkBox, pos, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                            } else {
                                Direction stairFace = ridgeAlongX
                                    ? (a == minA ? Direction.SOUTH : Direction.NORTH)
                                    : (a == minA ? Direction.EAST : Direction.WEST);
                                setIfInside(
                                    level,
                                    chunkBox,
                                    pos,
                                    Blocks.DEEPSLATE_TILE_STAIRS
                                        .defaultBlockState()
                                        .setValue(StairBlock.FACING, stairFace)
                                        .setValue(StairBlock.HALF, Half.BOTTOM)
                                );
                            }
                        } else if (onGableEnd) {
                            setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, false));
                        }
                    }
                }
            }
        }
    }

    private void buildKalhnInfirmary(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan.BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int cx = (x0 + x1) / 2;
        int cz = (z0 + z1) / 2;
        int baseY = plot.baseY();
        int floorH = 5;
        int f2Y = baseY + floorH;
        int wallTopY = plot.roofBaseY();
        MutableBlockPos pos = new MutableBlockPos();
        BlockState copperStairs = Blocks.CUT_COPPER_STAIRS.waxed().oxidized().defaultBlockState();
        BlockState copperSlab = Blocks.CUT_COPPER_SLAB.waxed().oxidized().defaultBlockState();
        BlockState sprucePlank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState limeGlass = Blocks.STAINED_GLASS.lime().defaultBlockState();
        BlockState greenGlass = Blocks.STAINED_GLASS.green().defaultBlockState();

        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;

                for (int y = baseY - 1; y >= baseY - 7; y--) {
                    setIfInside(
                        level, chunkBox, pos.set(wx, y, wz), border ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState()
                    );
                }

                BlockState floor = border
                    ? Blocks.STONE_BRICKS.defaultBlockState()
                    : ((wx + wz & 1) == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.CALCITE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), floor);
            }
        }

        for (int y = baseY + 1; y <= wallTopY; y++) {
            int ly = y - baseY;
            int localY = (ly - 1) % floorH + 1;

            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = wx == x0 || wx == x1;
                    boolean onZ = wz == z0 || wz == z1;
                    pos.set(wx, y, wz);
                    if (!onX && !onZ) {
                        if (y == f2Y) {
                            boolean stairHole = wx >= x1 - 2 && wx <= x1 - 1 && wz >= z1 - 4 && wz <= z1 - 1;
                            setIfInside(level, chunkBox, pos, stairHole ? Blocks.AIR.defaultBlockState() : sprucePlank);
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                    } else if (isShopDoubleDoor(wx, wz, x0, z0, x1, z1, cx, cz, plot.doorFacing()) && ly >= 1 && ly <= 3) {
                        if (ly <= 2) {
                            Direction facing = toDirection(plot.doorFacing()).getOpposite();
                            DoorHingeSide hinge = computeDoubleDoorHinge(wx, wz, cx, cz, plot.doorFacing());
                            setIfInside(
                                level,
                                chunkBox,
                                pos,
                                Blocks.SPRUCE_DOOR
                                    .defaultBlockState()
                                    .setValue(DoorBlock.FACING, facing)
                                    .setValue(DoorBlock.HINGE, hinge)
                                    .setValue(DoorBlock.HALF, ly == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
                            );
                        } else {
                            setIfInside(level, chunkBox, pos, limeGlass);
                        }
                    } else if (onX && onZ) {
                        setIfInside(level, chunkBox, pos, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                    } else if (y == f2Y || y == wallTopY) {
                        setIfInside(level, chunkBox, pos, Blocks.CUT_COPPER.waxed().weathered().defaultBlockState());
                    } else if (localY >= 2 && localY <= 3 && isWindowSlot(wx, wz, x0, z0, x1, z1)) {
                        setIfInside(level, chunkBox, pos, (wx + wz & 1) == 0 ? limeGlass : greenGlass);
                    } else {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, ly <= 2));
                    }
                }
            }
        }

        this.buildCustomGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), copperStairs, copperSlab);
        int f1Y = baseY + 1;

        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            setIfInside(level, chunkBox, pos.set(x0 + 1, f1Y, wz), stockedShelf(Direction.EAST, wz));
            setIfInside(level, chunkBox, pos.set(x0 + 1, f1Y + 1, wz), stockedShelf(Direction.EAST, wz + 11));
        }

        setIfInside(level, chunkBox, pos.set(cx, f1Y, cz - 1), Blocks.SPRUCE_PLANKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y + 1, cz - 1), Blocks.BREWING_STAND.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y, cz), Blocks.WATER_CAULDRON.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y, cz + 1), Blocks.SPRUCE_PLANKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y + 1, cz + 1), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        this.placePlanterBox(level, chunkBox, x0 + 2, f1Y, z0 + 1, ((AtelierPlantBlock)ModBlocks.DIADEM_HERB.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, cx, f1Y, z0 + 1, ((AtelierPlantBlock)ModBlocks.TRANQUILEAF.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x1 - 2, f1Y, z0 + 1, ((AtelierPlantBlock)ModBlocks.SLEEPING_WILLOW.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x0 + 2, f1Y, z1 - 1, ((AtelierPlantBlock)ModBlocks.AZUREMOON_FLOWER.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, cx, f1Y, z1 - 1, ((AtelierPlantBlock)ModBlocks.GUARD_BRIAR.get()).defaultBlockState());
        this.placeLootChest(level, chunkBox, x0 + 2, f1Y, cz, Direction.EAST, INFIRMARY_LOOT, random);
        setIfInside(level, chunkBox, pos.set(cx, f2Y - 1, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        for (int step = 0; step < floorH; step++) {
            int sy = f1Y + step;
            int sz = z1 - 1 - step;
            if (sz >= z0 + 2) {
                setIfInside(
                    level,
                    chunkBox,
                    pos.set(x1 - 1, sy, sz),
                    Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM)
                );
                if (step > 0) {
                    setIfInside(level, chunkBox, pos.set(x1 - 2, sy, sz), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            }
        }

        int wardY = f2Y + 1;
        placeBed(level, chunkBox, x0 + 2, wardY, z0 + 2, Direction.WEST, Blocks.BED.white());
        placeBed(level, chunkBox, x0 + 2, wardY, cz, Direction.WEST, Blocks.BED.lime());
        placeBed(level, chunkBox, x0 + 2, wardY, z1 - 2, Direction.WEST, Blocks.BED.white());

        for (int dx = 1; dx <= 3; dx++) {
            setIfInside(level, chunkBox, pos.set(x0 + dx, wardY, z0 + 3), Blocks.SPRUCE_FENCE.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(x0 + dx, wardY, z1 - 3), Blocks.SPRUCE_FENCE.defaultBlockState());
        }

        for (int wz = z1 - 4; wz <= z1 - 1; wz++) {
            setIfInside(level, chunkBox, pos.set(x1 - 3, wardY, wz), Blocks.SPRUCE_FENCE.defaultBlockState());
        }

        this.placePlanterBox(level, chunkBox, x1 - 1, wardY, z0 + 1, ((AtelierPlantBlock)ModBlocks.MILLFLOWER.get()).defaultBlockState());
        this.placePlanterBox(level, chunkBox, x1 - 1, wardY, z0 + 3, ((AtelierPlantBlock)ModBlocks.TRANQUILEAF.get()).defaultBlockState());
        this.placeLootChest(level, chunkBox, cx + 1, wardY, z0 + 1, Direction.SOUTH, INFIRMARY_LOOT, random);
        setIfInside(level, chunkBox, pos.set(cx, wallTopY - 1, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void buildTomeTower(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan.BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int cx = (x0 + x1) / 2;
        int cz = (z0 + z1) / 2;
        int baseY = plot.baseY();
        int floorH = 5;
        int wallTopY = plot.roofBaseY();
        MutableBlockPos pos = new MutableBlockPos();
        BlockState purpleGlass = Blocks.STAINED_GLASS.purple().defaultBlockState();
        BlockState blueGlass = Blocks.STAINED_GLASS.blue().defaultBlockState();
        BlockState silverPlanks = ((Block)ModBlocks.SILVERWOOD_PLANKS.get()).defaultBlockState();
        BlockState darkPlanks = Blocks.DARK_OAK_PLANKS.defaultBlockState();

        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;

                for (int y = baseY - 1; y >= baseY - 7; y--) {
                    setIfInside(
                        level, chunkBox, pos.set(wx, y, wz), border ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState()
                    );
                }

                BlockState floor = border
                    ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                    : ((wx + wz & 1) == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), floor);
            }
        }

        for (int y = baseY + 1; y <= wallTopY; y++) {
            int ly = y - baseY;
            boolean isGalleryFloor = ly % floorH == 0 && y < wallTopY;
            int localY = (ly - 1) % floorH + 1;
            int storyIdx = (ly - 1) / floorH;

            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = wx == x0 || wx == x1;
                    boolean onZ = wz == z0 || wz == z1;
                    pos.set(wx, y, wz);
                    if (!onX && !onZ) {
                        if (isGalleryFloor) {
                            boolean inLightwell = Math.abs(wx - cx) <= 1 && Math.abs(wz - cz) <= 1 && y < baseY + floorH * 3;
                            boolean stairWell = wx == x1 - 1 && wz >= z0 + 2 && wz <= z1 - 2 && storyIdx % 2 == 0
                                || wx == x0 + 1 && wz >= z0 + 2 && wz <= z1 - 2 && storyIdx % 2 == 1;
                            if (!inLightwell && !stairWell) {
                                setIfInside(level, chunkBox, pos, (wx + wz & 1) == 0 ? silverPlanks : darkPlanks);
                            } else {
                                setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                            }
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                    } else if (isShopDoubleDoor(wx, wz, x0, z0, x1, z1, cx, cz, plot.doorFacing()) && ly >= 1 && ly <= 3) {
                        if (ly <= 2) {
                            Direction facing = toDirection(plot.doorFacing()).getOpposite();
                            DoorHingeSide hinge = computeDoubleDoorHinge(wx, wz, cx, cz, plot.doorFacing());
                            setIfInside(
                                level,
                                chunkBox,
                                pos,
                                Blocks.DARK_OAK_DOOR
                                    .defaultBlockState()
                                    .setValue(DoorBlock.FACING, facing)
                                    .setValue(DoorBlock.HINGE, hinge)
                                    .setValue(DoorBlock.HALF, ly == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
                            );
                        } else {
                            setIfInside(level, chunkBox, pos, purpleGlass);
                        }
                    } else if (onX && onZ) {
                        setIfInside(level, chunkBox, pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                    } else if (ly % floorH == 0) {
                        setIfInside(level, chunkBox, pos, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                    } else if (localY >= 2 && localY <= 4 && (wx == cx || wz == cz)) {
                        setIfInside(level, chunkBox, pos, localY == 3 ? purpleGlass : blueGlass);
                    } else {
                        setIfInside(
                            level, chunkBox, pos, (wx + wz + y) % 4 == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : pickWhitePlaster(wx, y, wz, ly <= 2)
                        );
                    }
                }
            }
        }

        int halfW = (x1 - x0) / 2;

        for (int step = 0; step <= halfW + 2; step++) {
            int y = wallTopY + 1 + step;
            int minX = x0 + Math.min(step, halfW);
            int maxX = x1 - Math.min(step, halfW);
            int minZ = z0 + Math.min(step, halfW);
            int maxZ = z1 - Math.min(step, halfW);
            if (step > halfW) {
                setIfInside(
                    level, chunkBox, pos.set(cx, y, cz), step == halfW + 2 ? Blocks.LANTERN.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState()
                );
            } else {
                for (int wx = Math.max(minX, chunkBox.minX()); wx <= Math.min(maxX, chunkBox.maxX()); wx++) {
                    for (int wz = Math.max(minZ, chunkBox.minZ()); wz <= Math.min(maxZ, chunkBox.maxZ()); wz++) {
                        boolean edge = wx == minX || wx == maxX || wz == minZ || wz == maxZ;
                        if (edge || step >= halfW) {
                            BlockState roofMat;
                            if (step == halfW) {
                                roofMat = Blocks.DEEPSLATE_TILES.defaultBlockState();
                            } else if (wx != minX && wx != maxX || wz != minZ && wz != maxZ) {
                                roofMat = (step & 1) == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                            } else {
                                roofMat = Blocks.AMETHYST_BLOCK.defaultBlockState();
                            }

                            setIfInside(level, chunkBox, pos.set(wx, y, wz), roofMat);
                        }
                    }
                }
            }
        }

        for (int story = 0; story < 4; story++) {
            int fy = baseY + story * floorH + 1;

            for (int wx = x0 + 2; wx <= x1 - 2; wx++) {
                if (wx != cx) {
                    for (int dy = 0; dy <= 2; dy++) {
                        if (story != 0 || plot.doorFacing() != MageIslandPlan.Facing.NORTH || Math.abs(wx - cx) > 1) {
                            setIfInside(level, chunkBox, pos.set(wx, fy + dy, z0 + 1), stockedShelf(Direction.SOUTH, wx + dy * 7 + story * 19));
                        }

                        if (story != 0 || plot.doorFacing() != MageIslandPlan.Facing.SOUTH || Math.abs(wx - cx) > 1) {
                            setIfInside(level, chunkBox, pos.set(wx, fy + dy, z1 - 1), stockedShelf(Direction.NORTH, wx + dy * 11 + story * 23));
                        }
                    }
                }
            }

            if (story == 1 || story == 2) {
                for (int d = -2; d <= 2; d++) {
                    setIfInside(level, chunkBox, pos.set(cx + d, fy, cz - 2), Blocks.DARK_OAK_FENCE.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(cx + d, fy, cz + 2), Blocks.DARK_OAK_FENCE.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(cx + 2, fy, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            }

            if (story < 3) {
                boolean eastSide = story % 2 == 0;
                int sx = eastSide ? x1 - 1 : x0 + 1;

                for (int step = 0; step < floorH; step++) {
                    int sz = eastSide ? z1 - 2 - step : z0 + 2 + step;
                    Direction stairDir = eastSide ? Direction.NORTH : Direction.SOUTH;
                    setIfInside(
                        level,
                        chunkBox,
                        pos.set(sx, fy + step, sz),
                        Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, stairDir).setValue(StairBlock.HALF, Half.BOTTOM)
                    );
                }
            }

            if (story == 0) {
                setIfInside(
                    level, chunkBox, pos.set(cx, fy, cz), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, toDirection(plot.doorFacing()))
                );
                setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                setIfInside(
                    level, chunkBox, pos.set(cx - 2, fy + 1, cz), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4)
                );
                this.placeLootChest(level, chunkBox, cx + 2, fy, cz, Direction.WEST, TOME_TOWER_LOOT, random);
            } else if (story != 1 && story != 2) {
                setIfInside(level, chunkBox, pos.set(cx, fy, cz), Blocks.ENCHANTING_TABLE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz - 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + 2, fy, cz - 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz + 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + 2, fy, cz + 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(
                    level,
                    chunkBox,
                    pos.set(cx - 2, fy + 1, cz - 2),
                    ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4)
                );
                setIfInside(
                    level,
                    chunkBox,
                    pos.set(cx + 2, fy + 1, cz + 2),
                    ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 4)
                );
                this.placeLootChest(level, chunkBox, x0 + 2, fy, cz, Direction.EAST, TOME_TOWER_LOOT, random);
                this.placeLootChest(level, chunkBox, x1 - 2, fy, cz, Direction.WEST, TOME_TOWER_LOOT, random);
            } else {
                setIfInside(level, chunkBox, pos.set(cx, fy, z0 + 2), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH));
                setIfInside(
                    level, chunkBox, pos.set(cx, fy, z1 - 2), ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState().setValue(InkwellBlock.LEVEL, 3)
                );
            }

            setIfInside(level, chunkBox, pos.set(cx, fy + floorH - 2, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    private void buildCustomGableRoof(
        WorldGenLevel level, BoundingBox chunkBox, int x0, int z0, int x1, int z1, int startY, boolean ridgeAlongX, BlockState roofStairs, BlockState ridgeSlab
    ) {
        int span = ridgeAlongX ? z1 - z0 + 1 : x1 - x0 + 1;
        int maxStep = (span + 1) / 2;
        MutableBlockPos pos = new MutableBlockPos();

        for (int step = 0; step < maxStep; step++) {
            int y = startY + step;
            int minA = (ridgeAlongX ? z0 : x0) + step;
            int maxA = (ridgeAlongX ? z1 : x1) - step;
            int minB = ridgeAlongX ? x0 : z0;
            int maxB = ridgeAlongX ? x1 : z1;
            if (minA > maxA) {
                break;
            }

            for (int b = minB; b <= maxB; b++) {
                boolean onGableEnd = b == minB || b == maxB;

                for (int a = minA; a <= maxA; a++) {
                    int wx = ridgeAlongX ? b : a;
                    int wz = ridgeAlongX ? a : b;
                    if (wx >= chunkBox.minX() && wx <= chunkBox.maxX() && wz >= chunkBox.minZ() && wz <= chunkBox.maxZ()) {
                        pos.set(wx, y, wz);
                        if (a != minA && a != maxA) {
                            if (onGableEnd) {
                                setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, false));
                            }
                        } else if (minA == maxA) {
                            setIfInside(level, chunkBox, pos, ridgeSlab);
                        } else {
                            Direction stairFace = ridgeAlongX ? (a == minA ? Direction.SOUTH : Direction.NORTH) : (a == minA ? Direction.EAST : Direction.WEST);
                            setIfInside(level, chunkBox, pos, roofStairs.setValue(StairBlock.FACING, stairFace).setValue(StairBlock.HALF, Half.BOTTOM));
                        }
                    }
                }
            }
        }
    }

    private static void placeBed(WorldGenLevel level, BoundingBox chunkBox, int headX, int y, int headZ, Direction facing, Block bedBlock) {
        BlockPos headPos = new BlockPos(headX, y, headZ);
        BlockPos footPos = headPos.relative(facing.getOpposite());
        setIfInside(level, chunkBox, headPos, bedBlock.defaultBlockState().setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.HEAD));
        setIfInside(level, chunkBox, footPos, bedBlock.defaultBlockState().setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.FOOT));
    }

    private void buildStreetArch(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan.ArchSpec arch) {
        int cx = this.centerX + arch.dx();
        int cz = this.centerZ + arch.dz();
        int baseY = arch.baseY();
        MutableBlockPos pos = new MutableBlockPos();

        for (int span = -3; span <= 3; span++) {
            int wx = arch.alongX() ? cx : cx + span;
            int wz = arch.alongX() ? cz + span : cz;
            if (wx >= chunkBox.minX() && wx <= chunkBox.maxX() && wz >= chunkBox.minZ() && wz <= chunkBox.maxZ()) {
                int abs = Math.abs(span);
                if (abs == 3) {
                    for (int dy = 1; dy <= 5; dy++) {
                        setIfInside(level, chunkBox, pos.set(wx, baseY + dy, wz), Blocks.STONE_BRICKS.defaultBlockState());
                    }
                } else if (abs == 2) {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + 4, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                    setIfInside(level, chunkBox, pos.set(wx, baseY + 5, wz), Blocks.CALCITE.defaultBlockState());
                } else {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + 5, wz), Blocks.CALCITE.defaultBlockState());
                }

                setIfInside(level, chunkBox, pos.set(wx, baseY + 6, wz), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                if (span == 0) {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + 4, wz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
            }
        }
    }

    private void buildMarketStall(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan.StallSpec stall) {
        int wx = this.centerX + stall.dx();
        int wz = this.centerZ + stall.dz();
        int baseY = stall.baseY();

        Block awning = switch (stall.colorVariant()) {
            case 0 -> (Block)Blocks.WOOL.brown();
            case 1 -> (Block)Blocks.DYED_TERRACOTTA.yellow();
            default -> (Block)Blocks.DYED_TERRACOTTA.orange();
        };
        MutableBlockPos pos = new MutableBlockPos();
        setIfInside(level, chunkBox, pos.set(wx, baseY + 1, wz), Blocks.BARREL.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(wx, baseY + 2, wz), Blocks.DARK_OAK_FENCE.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(wx, baseY + 3, wz), awning.defaultBlockState());
    }

    private void buildWoodenPier(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan.PierSpec pier, RandomSource random) {
        MageIslandPlan.Facing dir = pier.direction();
        int perpX = -dir.dz;
        int perpZ = dir.dx;
        int deckY = pier.deckY();
        int startDist = pier.startDist();
        int endDist = startDist + pier.length();
        int minWx = Math.min(this.centerX + dir.dx * (startDist - 3), this.centerX + dir.dx * (endDist + 1)) - 6;
        int maxWx = Math.max(this.centerX + dir.dx * (startDist - 3), this.centerX + dir.dx * (endDist + 1)) + 6;
        int minWz = Math.min(this.centerZ + dir.dz * (startDist - 3), this.centerZ + dir.dz * (endDist + 1)) - 6;
        int maxWz = Math.max(this.centerZ + dir.dz * (startDist - 3), this.centerZ + dir.dz * (endDist + 1)) + 6;
        if (maxWx >= chunkBox.minX() && minWx <= chunkBox.maxX() && maxWz >= chunkBox.minZ() && minWz <= chunkBox.maxZ()) {
            MutableBlockPos pos = new MutableBlockPos();
            BlockState darkLog = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Axis.Y);
            BlockState sprucePlank = Blocks.SPRUCE_PLANKS.defaultBlockState();
            BlockState darkPlank = Blocks.DARK_OAK_PLANKS.defaultBlockState();
            BlockState spruceSlabTop = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            BlockState darkFence = Blocks.DARK_OAK_FENCE.defaultBlockState();
            int midPierDist = startDist + pier.length() / 2;

            for (int dist = startDist; dist <= endDist; dist++) {
                boolean isQuay = dist <= startDist + 1;
                boolean isTHead = dist >= endDist - 2;
                boolean isMidDock = Math.abs(dist - midPierDist) <= 1;
                int halfW = isTHead ? 5 : (isQuay ? 3 : (isMidDock ? 4 : 2));

                for (int side = -halfW; side <= halfW; side++) {
                    int wx = this.centerX + dir.dx * dist + perpX * side;
                    int wz = this.centerZ + dir.dz * dist + perpZ * side;
                    if (wx >= chunkBox.minX() && wx <= chunkBox.maxX() && wz >= chunkBox.minZ() && wz <= chunkBox.maxZ()) {
                        for (int y = deckY + 1; y <= deckY + 6; y++) {
                            setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.AIR.defaultBlockState());
                        }

                        boolean isEdge = Math.abs(side) == halfW || dist == endDist;
                        boolean isPiling = Math.abs(side) == halfW && ((dist - startDist) % 4 == 0 || dist == endDist)
                            || isTHead && dist == endDist && Math.abs(side) == 2;
                        if (!isPiling) {
                            if (isEdge && !isQuay && !isMidDock && !isTHead) {
                                setIfInside(level, chunkBox, pos.set(wx, deckY, wz), darkPlank);
                            } else {
                                BlockState deck = (dist + side & 1) == 0 ? sprucePlank : spruceSlabTop;
                                setIfInside(level, chunkBox, pos.set(wx, deckY, wz), isQuay ? darkPlank : deck);
                            }
                        } else {
                            setIfInside(level, chunkBox, pos.set(wx, deckY, wz), darkLog);
                            setIfInside(level, chunkBox, pos.set(wx, deckY + 1, wz), darkLog);
                            boolean hasLantern = dist == endDist && Math.abs(side) == halfW
                                || dist == startDist + 4 && Math.abs(side) == halfW
                                || isMidDock && dist == midPierDist && Math.abs(side) == halfW;
                            if (hasLantern) {
                                setIfInside(level, chunkBox, pos.set(wx, deckY + 2, wz), darkFence);
                                setIfInside(level, chunkBox, pos.set(wx, deckY + 3, wz), Blocks.LANTERN.defaultBlockState());
                            }

                            int minY = Math.max(level.getMinY() + 1, this.seaLevel - 38);

                            for (int y = deckY - 1; y >= minY; y--) {
                                pos.set(wx, y, wz);
                                if (!isReplaceableWaterOrPlant(level.getBlockState(pos))) {
                                    break;
                                }

                                setIfInside(level, chunkBox, pos, darkLog);
                            }
                        }
                    }
                }
            }

            for (int side = -3; side <= 3; side++) {
                int wx = this.centerX + dir.dx * startDist + perpX * side;
                int wz = this.centerZ + dir.dz * startDist + perpZ * side;
                if (wx >= chunkBox.minX() && wx <= chunkBox.maxX() && wz >= chunkBox.minZ() && wz <= chunkBox.maxZ()) {
                    int abs = Math.abs(side);
                    if (abs == 3) {
                        for (int dy = 1; dy <= 4; dy++) {
                            setIfInside(level, chunkBox, pos.set(wx, deckY + dy, wz), darkLog);
                        }
                    } else if (abs == 2) {
                        setIfInside(
                            level, chunkBox, pos.set(wx, deckY + 4, wz), Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP)
                        );
                    }

                    setIfInside(level, chunkBox, pos.set(wx, deckY + 5, wz), darkPlank);
                    if (side == 0) {
                        setIfInside(level, chunkBox, pos.set(wx, deckY + 4, wz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    }
                }
            }

            int barrelX = this.centerX + dir.dx * (startDist + 1) + perpX * 2;
            int barrelZ = this.centerZ + dir.dz * (startDist + 1) + perpZ * 2;
            setIfInside(level, chunkBox, pos.set(barrelX, deckY + 1, barrelZ), Blocks.BARREL.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(barrelX, deckY + 2, barrelZ), Blocks.BARREL.defaultBlockState());
            int chestX = this.centerX + dir.dx * (startDist + 1) - perpX * 2;
            int chestZ = this.centerZ + dir.dz * (startDist + 1) - perpZ * 2;
            this.placeLootChest(level, chunkBox, chestX, deckY + 1, chestZ, toDirection(dir), SHOP_LOOT, random);
        }
    }

    private void placeLootChest(
        WorldGenLevel level, BoundingBox chunkBox, int wx, int wy, int wz, Direction facing, ResourceKey<LootTable> lootTable, RandomSource random
    ) {
        BlockPos pos = new BlockPos(wx, wy, wz);
        if (isInside(chunkBox, pos)) {
            level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
            RandomizableContainer.setBlockEntityLootTable(level, random, pos, lootTable);
        }
    }

    private static boolean isDoorPos(int wx, int wz, int x0, int z0, int x1, int z1, int midX, int midZ, MageIslandPlan.Facing facing) {
        return switch (facing) {
            case SOUTH -> wz == z1 && wx == midX;
            case NORTH -> wz == z0 && wx == midX;
            case WEST -> wx == x0 && wz == midZ;
            case EAST -> wx == x1 && wz == midZ;
        };
    }

    private static boolean isWindowSlot(int wx, int wz, int x0, int z0, int x1, int z1) {
        return wx != x0 && wx != x1 ? wx > x0 + 1 && wx < x1 - 1 && (wx - x0) % 2 == 0 : wz > z0 + 1 && wz < z1 - 1 && (wz - z0) % 2 == 0;
    }

    private static Direction toDirection(MageIslandPlan.Facing facing) {
        return switch (facing) {
            case SOUTH -> Direction.SOUTH;
            case NORTH -> Direction.NORTH;
            case WEST -> Direction.WEST;
            case EAST -> Direction.EAST;
        };
    }

    private static BlockState pickWhitePlaster(int x, int y, int z, boolean nearGround) {
        int h = hash(x * 3 + y, z * 5 - y);
        if (nearGround && h % 4 == 0) {
            return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }

        return switch (h & 3) {
            case 0, 1 -> Blocks.CALCITE.defaultBlockState();
            case 2 -> Blocks.DIORITE.defaultBlockState();
            default -> Blocks.POLISHED_CALCITE.defaultBlockState();
        };
    }

    private static int hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return (h ^ h >>> 16) & 2147483647;
    }

    private static boolean isInside(BoundingBox box, BlockPos pos) {
        return box.isInside(pos);
    }

    private static void setIfInside(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state) {
        if (box.isInside(pos)) {
            level.setBlock(pos, state, 2);
            if (StructureConnectionHelper.needsConnectionUpdate(state)) {
                CONNECTABLES.get().add(pos.immutable());
            }
        }
    }
}
