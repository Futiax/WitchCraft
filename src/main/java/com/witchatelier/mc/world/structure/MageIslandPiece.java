package com.witchatelier.mc.world.structure;

import com.witchatelier.core.worldgen.HouseInteriorPlan;
import com.witchatelier.core.worldgen.HouseInteriorPlan.Part;
import com.witchatelier.core.worldgen.HouseInteriorPlan.Placement;
import com.witchatelier.core.worldgen.MageIslandPlan;
import com.witchatelier.core.worldgen.MageIslandPlan.ArchSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.BuildingPlot;
import com.witchatelier.core.worldgen.MageIslandPlan.CellType;
import com.witchatelier.core.worldgen.MageIslandPlan.Facing;
import com.witchatelier.core.worldgen.MageIslandPlan.PierSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.PlotKind;
import com.witchatelier.core.worldgen.MageIslandPlan.StallSpec;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.block.SilverwoodBranchBlock;
import com.witchatelier.mc.item.SymbolTomeItem;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModEntities;
import com.witchatelier.mc.registry.ModStructures;
import com.witchatelier.mc.registry.ModVillagers;
import com.witchatelier.mc.world.entity.AtelierMage;
import com.witchatelier.mc.world.entity.IslandResidents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class MageIslandPiece extends StructurePiece {
    private static final ResourceKey<LootTable> SHOP_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/mage_shop")
    );
    private static final ResourceKey<LootTable> SHOP_RARE_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/mage_shop_rare")
    );
    private static final ResourceKey<LootTable> SHOP_BASEMENT_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/mage_shop_basement")
    );
    private static final ResourceKey<LootTable> INFIRMARY_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/kalhn_infirmary")
    );
    private static final ResourceKey<LootTable> HOUSE_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/mage_house")
    );
    private static final ResourceKey<LootTable> TOME_TOWER_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chests/tome_tower")
    );

    private static final int TOWER_STOREY = 8;
    private static final double TOWER_TAPER = 1.45;
    /** One turn of the tower's spiral staircase, half a block per step. */
    private static final int[][] TOWER_STEPS = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    /** Chance for each bookshelf of the rare buildings to hide a symbol tome (the tower has about 140, the infirmary about 15). */
    private static final float TOWER_TOME_CHANCE = 0.02F;
    private static final float INFIRMARY_TOME_CHANCE = 0.08F;

    private static final ThreadLocal<List<BlockPos>> CONNECTABLES = ThreadLocal.withInitial(ArrayList::new);

    private final int centerX;
    private final int centerZ;
    private final int seaLevel;
    private final long islandSeed;
    private transient MageIslandPlan plan;

    public MageIslandPiece(int centerX, int centerZ, int seaLevel, long islandSeed, MageIslandPlan plan) {
        super(
                ModStructures.MAGE_ISLAND_PIECE.get(),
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
        super(ModStructures.MAGE_ISLAND_PIECE.get(), tag);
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

    /**
     * Monster-repelling ward radius centered on the central tower: 5x the island's base radius (~300-355 blocks).
     */
    public int wardRadius() {
        return getPlan().baseRadius() * MageIslandWardData.RADIUS_FACTOR;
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
        MageIslandPlan p = getPlan();

        // Register the central tower's 5x monster-repelling ward in world SavedData
        MageIslandWardData.get(level.getLevel()).registerWard(this.centerX, this.centerZ, p.baseRadius() * MageIslandWardData.RADIUS_FACTOR);

        List<BlockPos> connectables = CONNECTABLES.get();
        connectables.clear();
        try {
            // Phase 1: Fill the solid rocky island foundation & coastal seawalls under the city crust
            buildIslandGroundAndRoads(level, chunkBox, p);

            // Phase 2: Build the Great White Central Spire Tower
            buildCentralTower(level, chunkBox, p);
            furnishCentralTower(level, chunkBox, p, random);

            // Phase 3: Build packed hillside houses, Starry Shops, and rare special city buildings
            for (BuildingPlot plot : p.plots()) {
                if (!plotIntersectsChunk(plot, chunkBox)) {
                    continue;
                }
                switch (plot.kind()) {
                    case STARRY_SHOP -> buildStarryShop(level, chunkBox, plot, random);
                    case HERBALIST_INFIRMARY -> buildKalhnInfirmary(level, chunkBox, plot, random);
                    case TOME_TOWER -> buildTomeTower(level, chunkBox, plot, random);
                    case HOUSE -> buildHillsideHouse(level, chunkBox, plot, random);
                }
            }

            // Phase 4: Build stone street arches, market stalls & wooden harbor piers
            for (ArchSpec arch : p.arches()) {
                buildStreetArch(level, chunkBox, arch);
            }
            for (StallSpec stall : p.stalls()) {
                buildMarketStall(level, chunkBox, stall);
            }
            for (PierSpec pier : p.piers()) {
                buildWoodenPier(level, chunkBox, pier, random);
            }

            // Phase 5: Force shape updates on all placed fences, walls, iron bars & gates (including chunk borders)
            StructureConnectionHelper.connectAll(level, connectables, random);
        } finally {
            connectables.clear();
        }
    }

    private boolean plotIntersectsChunk(BuildingPlot plot, BoundingBox chunkBox) {
        int wx0 = this.centerX + plot.minX() - 2;
        int wz0 = this.centerZ + plot.minZ() - 2;
        int wx1 = this.centerX + plot.maxX() + 2;
        int wz1 = this.centerZ + plot.maxZ() + 2;
        return wx1 >= chunkBox.minX() && wx0 <= chunkBox.maxX()
                && wz1 >= chunkBox.minZ() && wz0 <= chunkBox.maxZ();
    }

    private void buildIslandGroundAndRoads(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan p) {
        int minWx = Math.max(chunkBox.minX(), this.centerX - p.gridHalf());
        int maxWx = Math.min(chunkBox.maxX(), this.centerX + p.gridHalf());
        int minWz = Math.max(chunkBox.minZ(), this.centerZ - p.gridHalf());
        int maxWz = Math.min(chunkBox.maxZ(), this.centerZ + p.gridHalf());

        int vanillaTransitionY = this.seaLevel - 3;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int wx = minWx; wx <= maxWx; wx++) {
            int dx = wx - this.centerX;
            for (int wz = minWz; wz <= maxWz; wz++) {
                int dz = wz - this.centerZ;
                CellType cell = p.cellAt(dx, dz);
                int h = hash(dx, dz);

                int vanillaFloorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, wx, wz) - 1;
                vanillaFloorY = Math.max(level.getMinY() + 1, Math.min(vanillaTransitionY, vanillaFloorY));

                // Smooth organic underwater island skirt blending into vanilla seabed starting 3 blocks underwater
                if (cell == CellType.OCEAN) {
                    double slope = p.underwaterSlopeFactor(dx, dz);
                    if (slope <= 0.01) {
                        continue;
                    }
                    int slopeTopY = vanillaFloorY + (int) Math.round((vanillaTransitionY - vanillaFloorY) * slope);
                    if (slopeTopY <= vanillaFloorY) {
                        continue;
                    }
                    for (int y = slopeTopY; y > vanillaFloorY; y--) {
                        cursor.set(wx, y, wz);
                        if (!isReplaceableWaterOrPlant(level.getBlockState(cursor))) {
                            break;
                        }
                        int depthFromTop = slopeTopY - y;
                        setIfInside(level, chunkBox, cursor, pickVanillaUnderwaterBlock(wx, y, wz, depthFromTop, h));
                    }
                    continue;
                }

                int crustY = p.crustBottomYAt(dx, dz);
                int surfaceY = p.surfaceYAt(dx, dz);

                // Clear air above roads, plazas, and harbors so nothing blocks the stepped streets
                if (cell == CellType.ROAD_MAIN || cell == CellType.ROAD_RING || cell == CellType.PLAZA || cell == CellType.HARBOR) {
                    for (int y = surfaceY + 1; y <= surfaceY + 14; y++) {
                        setIfInside(level, chunkBox, cursor.set(wx, y, wz), Blocks.AIR.defaultBlockState());
                    }
                }

                // Above (seaLevel - 3): city rock crust & coastal seawall; below (seaLevel - 3): vanilla natural terrain down to vanilla floor
                int fillTop = (cell == CellType.SEAWALL) ? surfaceY + 2 : Math.max(crustY, surfaceY) - 1;
                for (int y = fillTop; y > vanillaFloorY; y--) {
                    cursor.set(wx, y, wz);
                    if (y <= vanillaTransitionY && !isReplaceableWaterOrPlant(level.getBlockState(cursor))) {
                        break;
                    }
                    BlockState soil;
                    if (y <= vanillaTransitionY) {
                        // Resume vanilla-like natural island geology 3 blocks underwater
                        int depthBelowTransition = vanillaTransitionY - y;
                        soil = pickVanillaUnderwaterBlock(wx, y, wz, (cell == CellType.SEAWALL) ? depthBelowTransition : depthBelowTransition + 3, h);
                    } else if (cell == CellType.SEAWALL) {
                        soil = pickSeawallBlock(dx, y, dz, surfaceY, h);
                    } else if (y > fillTop - 3) {
                        soil = (h % 3 == 0) ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    } else {
                        soil = (h % 5 == 0) ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    }
                    setIfInside(level, chunkBox, cursor, soil);
                }

                // Top paving / coastal parapet / stepped stairs
                if (cell == CellType.SEAWALL) {
                    if (((dx + dz) & 1) == 0) {
                        setIfInside(level, chunkBox, cursor.set(wx, surfaceY + 3, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState());
                    }
                } else if (cell == CellType.HARBOR) {
                    BlockState dock = ((dx + dz) & 1) == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState();
                    setIfInside(level, chunkBox, cursor.set(wx, surfaceY, wz), dock);
                    Direction uphill = findUphillDirection(p, dx, dz, surfaceY);
                    if (uphill != null) {
                        BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, uphill)
                                .setValue(StairBlock.HALF, Half.BOTTOM);
                        setIfInside(level, chunkBox, cursor.set(wx, surfaceY + 1, wz), stair);
                    }
                } else if (cell == CellType.PLAZA) {
                    BlockState tile = ((dx + dz) & 1) == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                    if (Math.hypot(dx, dz) > 10.5) {
                        tile = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    }
                    setIfInside(level, chunkBox, cursor.set(wx, surfaceY, wz), tile);
                } else if (cell == CellType.ROAD_MAIN) {
                    placeSteppedRoadBlock(level, chunkBox, p, wx, wz, dx, dz, surfaceY, true, h);
                } else if (cell == CellType.ROAD_RING) {
                    placeSteppedRoadBlock(level, chunkBox, p, wx, wz, dx, dz, surfaceY, false, h);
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
        // Smooth organic patch selector for natural vanilla seabed feel (sand/gravel/clay/dirt/stone)
        double patch = Math.sin(wx * 0.09) * Math.cos(wz * 0.09) + 0.5 * Math.sin((wx + wz) * 0.05);
        if (depthFromTop == 0) {
            if (y >= this.seaLevel - 7) {
                return patch > -0.25 ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            }
            if (patch > 0.65) {
                return Blocks.CLAY.defaultBlockState();
            }
            if (patch > 0.05) {
                return Blocks.SAND.defaultBlockState();
            }
            return (patch > -0.55) ? Blocks.GRAVEL.defaultBlockState() : Blocks.DIRT.defaultBlockState();
        }
        if (depthFromTop <= 2) {
            if (patch > 0.15) {
                return (y >= this.seaLevel - 8) ? Blocks.SANDSTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            }
            return (h % 3 == 0) ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
        }
        // Deep natural vanilla rock strata
        int strata = hash(wx >> 2, (y >> 2) * 31 + (wz >> 2)) & 15;
        return switch (strata) {
            case 0 -> Blocks.ANDESITE.defaultBlockState();
            case 1 -> Blocks.DIORITE.defaultBlockState();
            case 2 -> Blocks.GRANITE.defaultBlockState();
            case 3 -> Blocks.GRAVEL.defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    private BlockState pickSeawallBlock(int dx, int y, int dz, int surfaceY, int h) {
        if (y <= this.seaLevel + 1) {
            return (h % 3 == 0) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
        }
        if (y == surfaceY + 2) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        }
        return switch ((h + y) & 3) {
            case 0 -> Blocks.CALCITE.defaultBlockState();
            case 1 -> Blocks.DIORITE.defaultBlockState();
            case 2 -> Blocks.POLISHED_CALCITE.defaultBlockState();
            default -> Blocks.STONE_BRICKS.defaultBlockState();
        };
    }

    private void placeSteppedRoadBlock(
            WorldGenLevel level,
            BoundingBox chunkBox,
            MageIslandPlan p,
            int wx,
            int wz,
            int dx,
            int dz,
            int surfaceY,
            boolean mainAvenue,
            int h
    ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(wx, surfaceY, wz);
        boolean isGutter = mainAvenue && (Math.abs(dx) == 2 || Math.abs(dz) == 2);

        // Base road block (light stone cobble center + darker gutter curb like Reference Image 3)
        BlockState paving;
        if (isGutter) {
            paving = (h % 3 == 0) ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        } else if (mainAvenue) {
            paving = switch (h & 3) {
                case 0 -> Blocks.STONE_BRICKS.defaultBlockState();
                case 1 -> Blocks.COBBLESTONE.defaultBlockState();
                case 2 -> Blocks.POLISHED_ANDESITE.defaultBlockState();
                default -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            };
        } else {
            paving = (h % 2 == 0) ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
        }
        setIfInside(level, chunkBox, pos, paving);

        // Place uphill stairs automatically wherever an adjacent road cell steps up by 1!
        Direction uphill = findUphillDirection(p, dx, dz, surfaceY);
        if (uphill != null && !isGutter) {
            BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, uphill)
                    .setValue(StairBlock.HALF, Half.BOTTOM);
            setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz), stair);
        }
    }

    private Direction findUphillDirection(MageIslandPlan p, int dx, int dz, int y) {
        if (isRoadLike(p.cellAt(dx, dz - 1)) && p.surfaceYAt(dx, dz - 1) == y + 1) {
            return Direction.NORTH;
        }
        if (isRoadLike(p.cellAt(dx, dz + 1)) && p.surfaceYAt(dx, dz + 1) == y + 1) {
            return Direction.SOUTH;
        }
        if (isRoadLike(p.cellAt(dx - 1, dz)) && p.surfaceYAt(dx - 1, dz) == y + 1) {
            return Direction.WEST;
        }
        if (isRoadLike(p.cellAt(dx + 1, dz)) && p.surfaceYAt(dx + 1, dz) == y + 1) {
            return Direction.EAST;
        }
        return null;
    }

    private static boolean isRoadLike(CellType c) {
        return c == CellType.ROAD_MAIN || c == CellType.ROAD_RING || c == CellType.PLAZA || c == CellType.HARBOR;
    }

    /**
     * Iconic tall white tapering tower at the island's summit with spiral exterior bands & conical roof (Image 1 & 2).
     */
    private void buildCentralTower(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan p) {
        int baseY = p.summitY();
        int height = p.towerHeight();
        int rMax = p.towerRadius() + 1;
        if (this.centerX + rMax < chunkBox.minX() || this.centerX - rMax > chunkBox.maxX()
                || this.centerZ + rMax < chunkBox.minZ() || this.centerZ - rMax > chunkBox.maxZ()) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= height + 10; dy++) {
            int y = baseY + dy;
            double radius;
            boolean isRoof = dy > height;
            if (!isRoof) {
                double frac = dy / (double) height;
                radius = p.towerRadius() - frac * TOWER_TAPER; // Subtle taper toward top like Image 1
            } else {
                double roofFrac = (dy - height) / 10.0;
                radius = Math.max(0.4, (p.towerRadius() - 1.1) * (1.0 - roofFrac));
            }

            int bound = (int) Math.ceil(radius) + 1;
            for (int dx = -bound; dx <= bound; dx++) {
                int wx = this.centerX + dx;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX()) {
                    continue;
                }
                for (int dz = -bound; dz <= bound; dz++) {
                    int wz = this.centerZ + dz;
                    if (wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                        continue;
                    }
                    double r = Math.hypot(dx, dz);
                    if (r > radius + 0.35) {
                        continue;
                    }

                    pos.set(wx, y, wz);
                    if (isRoof) {
                        if (dy == height + 10 && dx == 0 && dz == 0) {
                            setIfInside(level, chunkBox, pos, Blocks.LANTERN.defaultBlockState());
                        } else if (r >= radius - 1.1 || dy == height + 9) {
                            setIfInside(level, chunkBox, pos, (dy % 2 == 0)
                                    ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                                    : Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                        continue;
                    }

                    if (dy == 0) {
                        setIfInside(level, chunkBox, pos, Blocks.SMOOTH_STONE.defaultBlockState());
                        continue;
                    }

                    boolean isShell = r >= radius - 1.25;
                    if (!isShell) {
                        // Interior floor landings every 8 blocks
                        if (dy % TOWER_STOREY == 0 && r > 1.5) {
                            setIfInside(level, chunkBox, pos, ModBlocks.SILVERWOOD_PLANKS.get().defaultBlockState());
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                        continue;
                    }

                    // Entrance archway on south side (dz > 0, |dx| <= 1, dy 1..4)
                    if (dz > 0 && Math.abs(dx) <= 1 && dy >= 1 && dy <= 4) {
                        setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        continue;
                    }

                    // One tall window per storey on each side
                    if ((dx == 0 || dz == 0) && dy < height - 2 && dy % TOWER_STOREY >= 3 && dy % TOWER_STOREY <= 5
                            && !(dy < TOWER_STOREY && dz > 0)) {
                        setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
                        continue;
                    }

                    // Diagonal spiral window / relief band wrapping up the white tower (Image 1!)
                    double angle = Math.atan2(dz, dx);
                    double spiralPhase = ((angle / (Math.PI * 2.0)) * 12.0 + dy * 0.55) % 6.0;
                    if (spiralPhase < 0) {
                        spiralPhase += 6.0;
                    }
                    if (dy >= 4 && dy <= height - 3 && spiralPhase < 0.7 && (dy % 2 == 0)) {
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

    /**
     * Spiral staircase around a silverwood trunk, and one room per landing: entrance hall, library, calligraphy room,
     * alchemy room, keeper's quarters and, under the spire, the observatory.
     */
    private void furnishCentralTower(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan p, RandomSource random) {
        int reach = p.towerRadius() + 1;
        if (this.centerX + reach < chunkBox.minX() || this.centerX - reach > chunkBox.maxX()
                || this.centerZ + reach < chunkBox.minZ() || this.centerZ - reach > chunkBox.maxZ()) {
            return;
        }
        int baseY = p.summitY();
        int height = p.towerHeight();
        int landings = (height - 1) / TOWER_STOREY;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        BlockState trunk = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState();
        for (int dy = 1; dy < height; dy++) {
            setIfInside(level, chunkBox, pos.set(this.centerX, baseY + dy, this.centerZ), trunk);
        }
        setIfInside(level, chunkBox, pos.set(this.centerX, baseY + height, this.centerZ), Blocks.LANTERN.defaultBlockState());
        for (int step = 0; step < landings * TOWER_STOREY * 2; step++) {
            int[] cell = TOWER_STEPS[step % TOWER_STEPS.length];
            setIfInside(level, chunkBox, pos.set(this.centerX + cell[0], baseY + 1 + step / 2, this.centerZ + cell[1]),
                    Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, (step & 1) == 0 ? SlabType.BOTTOM : SlabType.TOP));
        }

        for (int room = 0; room <= landings; room++) {
            int floor = room * TOWER_STOREY;
            // Measured three blocks up, where the tapering wall is already closer
            double inner = p.towerRadius() - (floor + 3) / (double) height * TOWER_TAPER - 1.25;
            List<int[]> rim = new ArrayList<>();
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r >= inner) {
                        continue;
                    }
                    if (Math.hypot(Math.abs(dx) + 1, dz) >= inner || Math.hypot(dx, Math.abs(dz) + 1) >= inner) {
                        rim.add(new int[]{dx, dz});
                    } else if (r > 1.5 && r < 3.3 && room != 3) {
                        setIfInside(level, chunkBox, pos.set(this.centerX + dx, baseY + floor + 1, this.centerZ + dz),
                                (r < 2.5 ? Blocks.CARPET.lightBlue() : Blocks.CARPET.blue()).defaultBlockState());
                    }
                }
            }
            rim.sort(Comparator.comparingDouble(cell -> Math.atan2(cell[1], cell[0])));

            for (int i = 0; i < rim.size(); i++) {
                int dx = rim.get(i)[0];
                int dz = rim.get(i)[1];
                boolean besideWindow = dx == 0 || dz == 0;
                if (room == 0 && dz > 0 && Math.abs(dx) <= 2) {
                    continue; // entrance
                }
                Direction inward = Math.abs(dx) >= Math.abs(dz)
                        ? (dx > 0 ? Direction.WEST : Direction.EAST)
                        : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
                Part[] stack = towerFurniture(room, i, besideWindow);
                for (int up = 0; up < stack.length; up++) {
                    placeFurniture(level, chunkBox, pos.set(this.centerX + dx, baseY + floor + 1 + up, this.centerZ + dz),
                            stack[up], stack[up] == Part.CHAIR ? inward.getOpposite() : inward, hash(i + up * 31, room),
                            room == landings ? TOME_TOWER_LOOT : HOUSE_LOOT, random);
                }
            }

            if (room == 4) {
                int bedX = (int) Math.ceil(inner) - 1;
                placeBed(level, chunkBox, this.centerX - bedX, baseY + floor + 1, this.centerZ, Direction.WEST, Blocks.BED.blue());
                placeBed(level, chunkBox, this.centerX + bedX, baseY + floor + 1, this.centerZ, Direction.EAST, Blocks.BED.lightBlue());
            }
            if (room < landings) {
                for (int corner = 0; corner < 4; corner++) {
                    setIfInside(level, chunkBox, pos.set(this.centerX + ((corner & 1) == 0 ? 2 : -2), baseY + floor + TOWER_STOREY - 1,
                            this.centerZ + ((corner & 2) == 0 ? 2 : -2)), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
            }
        }
    }

    /** What stands at place {@code i} along the round wall of a tower room, from the floor up. */
    private static Part[] towerFurniture(int room, int i, boolean besideWindow) {
        return switch (room) {
            case 0 -> switch (i % 6) {
                case 0 -> new Part[]{Part.PLANTER, Part.PLANT};
                case 2, 3 -> new Part[]{Part.CHAIR};
                case 5 -> new Part[]{Part.DECORATED_POT};
                default -> new Part[0];
            };
            case 1 -> besideWindow
                    ? new Part[]{Part.LECTERN}
                    : new Part[]{Part.SHELF, Part.SHELF, Part.SHELF};
            case 2 -> switch (i % 6) {
                case 0 -> new Part[]{Part.DESK, Part.INKWELL};
                case 1, 4 -> new Part[]{Part.DESK, Part.CANDLE};
                case 2 -> new Part[]{Part.SHELF, Part.SHELF};
                case 3 -> new Part[]{Part.LECTERN};
                default -> new Part[]{Part.DESK, Part.POT_PLANT};
            };
            case 3 -> switch (i % 7) {
                case 0 -> new Part[]{Part.FLASK_FIRE, Part.FLASK};
                case 1 -> new Part[]{Part.BARREL, Part.CANDLE};
                case 2 -> new Part[]{Part.CAULDRON};
                case 3 -> new Part[]{Part.PLANTER, Part.PLANT};
                case 4 -> new Part[]{Part.COUNTER, Part.BREWING};
                case 5 -> new Part[]{Part.SHELF, Part.SHELF};
                default -> new Part[]{Part.PLANTER, Part.PLANT};
            };
            case 4 -> besideWindow ? new Part[0] : switch (i % 6) {
                case 0 -> i == 6 ? new Part[]{Part.CHEST} : new Part[]{Part.DESK, Part.CANDLE};
                case 1 -> new Part[]{Part.BARREL, Part.BARREL};
                case 2 -> new Part[]{Part.PLANTER, Part.PLANT};
                case 3 -> new Part[]{Part.CRAFTING};
                case 4 -> new Part[]{Part.SHELF, Part.SHELF};
                default -> new Part[]{Part.CHAIR};
            };
            default -> i == 0 ? new Part[]{Part.CHEST} : switch (i % 5) {
                case 0 -> new Part[]{Part.LECTERN};
                case 1 -> new Part[]{Part.CARTOGRAPHY, Part.CANDLE};
                case 2 -> new Part[]{Part.SHELF, Part.SHELF};
                case 3 -> new Part[]{Part.PLANTER, Part.PLANT};
                default -> new Part[]{Part.DESK, Part.INKWELL};
            };
        };
    }

    /**
     * Packed Mediterranean hillside dwelling (matching Reference Images 1-3), furnished by {@link HouseInteriorPlan}.
     */
    private void buildHillsideHouse(WorldGenLevel level, BoundingBox chunkBox, BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int baseY = plot.baseY();
        int wallTopY = plot.roofBaseY();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // 1. Foundation down into hillside so downhill side never floats
        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;
                for (int y = baseY - 1; y >= baseY - 6; y--) {
                    pos.set(wx, y, wz);
                    if (y < baseY - 1 && !level.getBlockState(pos).isAir() && !level.getBlockState(pos).is(Blocks.WATER)) {
                        break;
                    }
                    setIfInside(level, chunkBox, pos, border
                            ? (((wx + y + wz) & 3) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState())
                            : Blocks.COBBLESTONE.defaultBlockState());
                }
                // Ground floor planks
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), border
                        ? Blocks.STONE_BRICKS.defaultBlockState()
                        : Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }

        // 2. Storey floors + Mediterranean white plaster walls + recessed dark windows
        List<BuildingPlot> annexes = getPlan().annexesOf(plot);

        for (int y = baseY + 1; y <= wallTopY; y++) {
            int localY = y - baseY;
            boolean floorBeam = (localY % 4 == 0);
            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = (wx == x0 || wx == x1);
                    boolean onZ = (wz == z0 || wz == z1);
                    pos.set(wx, y, wz);

                    if (!onX && !onZ) {
                        setIfInside(level, chunkBox, pos, floorBeam
                                ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                                : Blocks.AIR.defaultBlockState());
                        continue;
                    }

                    // Front door facing street
                    boolean atDoor = wx == this.centerX + plot.doorX() && wz == this.centerZ + plot.doorZ();
                    if (localY <= 3 && ((atDoor && plot.annex()) || opensToAnnex(annexes, wx, wz))) {
                        // Merged houses: a timbered opening runs through both walls
                        setIfInside(level, chunkBox, pos, localY == 3
                                ? Blocks.DARK_OAK_PLANKS.defaultBlockState()
                                : Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    if (atDoor && (localY == 1 || localY == 2)) {
                        Direction facing = toDirection(plot.doorFacing()).getOpposite();
                        BlockState door = Blocks.DARK_OAK_DOOR.defaultBlockState()
                                .setValue(DoorBlock.FACING, facing)
                                .setValue(DoorBlock.HALF, localY == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
                        setIfInside(level, chunkBox, pos, door);
                        continue;
                    }

                    if (onX && onZ) {
                        // Stone quoin corners
                        setIfInside(level, chunkBox, pos, (localY <= 3 && ((y + wx) & 1) == 0)
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState());
                    } else if (floorBeam && y == wallTopY) {
                        setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    } else if ((localY % 4 == 2 || localY % 4 == 3) && localY >= 2 && isWindowSlot(wx, wz, x0, z0, x1, z1)) {
                        setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.gray().defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, localY <= 2));
                    }
                }
            }
        }

        // 3. Dark Slate Gable Roof (interlocking orientations like Reference Image 1)
        buildGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), false);
        if (Math.min(plot.width(), plot.depth()) >= 6) {
            // Keeps the closed loft from breeding monsters over the bedrooms
            setIfInside(level, chunkBox, pos.set(this.centerX + plot.midX(), wallTopY + 1, this.centerZ + plot.midZ()), Blocks.LANTERN.defaultBlockState());
        }

        // 4. Way up, furniture & chimney
        for (Placement placement : HouseInteriorPlan.generate(plot, annexes, this.islandSeed, this.seaLevel).placements()) {
            placeFurniture(level, chunkBox, pos.set(x0 + placement.x(), baseY + placement.y(), z0 + placement.z()),
                    placement.part(), toDirection(placement.facing()), placement.variant(), HOUSE_LOOT, random);
        }

        // 5. The mage who lives here, just inside the door. Annexes belong to the mage of the house they open into
        if (plot.annex()) {
            return;
        }
        int[] doorCell = HouseInteriorPlan.doorCell(plot);
        BlockPos home = new BlockPos(x0 + doorCell[0], baseY + 1, z0 + doorCell[1]);
        if (isInside(chunkBox, home)) {
            AtelierMage mage = ModEntities.MAGE.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (mage != null) {
                List<BoundingBox> rooms = new ArrayList<>();
                for (BuildingPlot part : getPlan().household(plot)) {
                    rooms.add(new BoundingBox(
                            this.centerX + part.minX(), part.baseY(), this.centerZ + part.minZ(),
                            this.centerX + part.maxX(), part.roofBaseY() + 1, this.centerZ + part.maxZ()));
                }
                mage.settle(rooms, home);
                mage.snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, toDirection(plot.doorFacing()).toYRot(), 0.0F);
                level.addFreshEntityWithPassengers(mage);
            }
        }
    }

    private boolean opensToAnnex(List<BuildingPlot> annexes, int wx, int wz) {
        for (BuildingPlot annex : annexes) {
            if (wx == this.centerX + annex.doorX() + annex.doorFacing().dx && wz == this.centerZ + annex.doorZ() + annex.doorFacing().dz) {
                return true;
            }
        }
        return false;
    }

    private void placeFurniture(
            WorldGenLevel level,
            BoundingBox chunkBox,
            BlockPos pos,
            Part part,
            Direction facing,
            int variant,
            ResourceKey<LootTable> loot,
            RandomSource random
    ) {
        switch (part) {
            case SHELF -> placeBookShelf(level, chunkBox, pos, stockedShelf(facing, variant), 0.0F, random);
            case CHEST -> placeLootChest(level, chunkBox, pos.getX(), pos.getY(), pos.getZ(), facing, loot, random);
            default -> setIfInside(level, chunkBox, pos, InteriorBlocks.of(part, facing, variant));
        }
    }

    /**
     * Grand 15x15 3-Story Starry Silverwood Mage Shop + Underground Storage Vault (Sous-sol):
     * - Floor 1 (Grand Hall, 5 blocks tall): Stone-tiled hall, central circular mossy Silverwood hearth,
     *   two towering rear mullioned windows flanking a tall dark-wood ink-jar apothecary cabinet,
     *   wrap-around wooden drawer counters, slanted pigeonhole ink racks, rare plant displays, Atelier Merchant.
     * - Basement Storage & Archive Vault (Sous-sol, baseY-6..baseY-1): Sealed emerald-teal plastered room
     *   with stone brick archway, overflowing bookshelves & step ladder, pale carved apothecary drawers,
     *   colorful pigment/ink jars, hanging aqua glass bowl terrarium, and 2 basement archive chests!
     * - Floor 2 & 3 (5 blocks each): Soaring open atrium around the massive gnarled Silverwood tree & spiral
     *   staircase, evaporation alchemy workshop, master's calligraphy study, and huge sunlit glass roof skylights.
     */
    private void buildStarryShop(WorldGenLevel level, BoundingBox chunkBox, BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int baseY = plot.baseY();
        int floorH = 5;
        int wallTopY = baseY + floorH * 3; // 3 grand 5-block-tall floors (y+1..5, y+6..10, y+11..15)
        int basementFloorY = baseY - 6;    // Sous-sol interior: baseY-5 .. baseY-1 (5 blocks tall!)
        int cx = this.centerX + plot.midX();
        int cz = this.centerZ + plot.midZ();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // =========================================================================
        // 1. SEALED BASEMENT STORAGE VAULT (Sous-sol, Reference Image 4) + GROUND FLOOR
        // =========================================================================
        BlockState tealPlaster = Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
        BlockState emeraldAccent = Blocks.DARK_PRISMARINE.defaultBlockState();
        BlockState warpedTrim = Blocks.WARPED_PLANKS.defaultBlockState();

        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = (wx == x0 || wx == x1 || wz == z0 || wz == z1);
                boolean innerWall = !border && (wx == x0 + 1 || wx == x1 - 1 || wz == z0 + 1 || wz == z1 - 1);

                // Solid rock sub-foundation underneath the basement so it never floats on slopes
                for (int y = basementFloorY - 1; y >= basementFloorY - 5; y--) {
                    pos.set(wx, y, wz);
                    if (y < basementFloorY - 1 && !level.getBlockState(pos).isAir() && !level.getBlockState(pos).is(Blocks.WATER)) {
                        break;
                    }
                    setIfInside(level, chunkBox, pos, border
                            ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                            : Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                }

                // Basement floor (warm dark oak & polished deepslate checkerboard)
                BlockState bFloor = border
                        ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                        : (((wx + wz) & 1) == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, basementFloorY, wz), bFloor);

                // Basement shell (y = basementFloorY + 1 .. baseY - 1): waterproof outer deepslate + teal inner plaster walls!
                for (int y = basementFloorY + 1; y <= baseY - 1; y++) {
                    pos.set(wx, y, wz);
                    if (border) {
                        setIfInside(level, chunkBox, pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                    } else if (innerWall && (wx == x0 + 1 || wx == x1 - 1 || wz == z0 + 1 || wz == z1 - 1)) {
                        // Subtle dark-teal/emerald plaster wall finish on the basement perimeter (only outermost interior face?
                        // Wait: keep the full 13x13 interior open and paint the border's inner blocks directly!)
                        setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                    }
                }
                // Paint the visible inner faces of the basement perimeter in dark emerald-teal plaster (Image 4!)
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
                            wallMat = (((wx + wz + y) % 5) == 0) ? emeraldAccent : tealPlaster;
                        }
                        setIfInside(level, chunkBox, pos.set(wx, y, wz), wallMat);
                    }
                }

                // Ground Floor (baseY): Stone-tiled grand hall + circular stepped mossy Silverwood hearth (Image 2!)
                double distCenter = Math.hypot(wx - cx, wz - cz);
                BlockState floorBlock;
                if (border) {
                    floorBlock = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                } else if (distCenter <= 3.1) {
                    floorBlock = Blocks.MOSS_BLOCK.defaultBlockState();
                } else if (distCenter <= 4.0) {
                    floorBlock = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                } else {
                    floorBlock = ((wx + wz) & 1) == 0
                            ? Blocks.STONE_BRICKS.defaultBlockState()
                            : Blocks.POLISHED_ANDESITE.defaultBlockState();
                }
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), floorBlock);
            }
        }

        // =========================================================================
        // 2. THREE GRAND 5-BLOCK-TALL STORIES + OPEN 7x7 ATRIUM BALCONIES
        // =========================================================================
        for (int y = baseY + 1; y <= wallTopY; y++) {
            int ly = y - baseY;
            boolean isBalconyFloor = (ly == floorH || ly == floorH * 2);
            int floorLocalY = ((ly - 1) % floorH) + 1; // 1..5 inside each story

            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = (wx == x0 || wx == x1);
                    boolean onZ = (wz == z0 || wz == z1);
                    pos.set(wx, y, wz);

                    if (!onX && !onZ) {
                        boolean inAtrium = Math.abs(wx - cx) <= 3 && Math.abs(wz - cz) <= 3;
                        if (isBalconyFloor && !inAtrium) {
                            BlockState deck = ((wx + wz) & 1) == 0
                                    ? ModBlocks.SILVERWOOD_PLANKS.get().defaultBlockState()
                                    : Blocks.DARK_OAK_PLANKS.defaultBlockState();
                            setIfInside(level, chunkBox, pos, deck);
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                        continue;
                    }

                    // Double entrance doorway facing the street (2 blocks wide, opposite outer hinges!)
                    if (isShopDoubleDoor(wx, wz, x0, z0, x1, z1, cx, cz, plot.doorFacing()) && ly >= 1 && ly <= 3) {
                        if (ly <= 2) {
                            Direction facing = toDirection(plot.doorFacing()).getOpposite();
                            DoorHingeSide hinge = computeDoubleDoorHinge(wx, wz, cx, cz, plot.doorFacing());
                            setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_DOOR.defaultBlockState()
                                    .setValue(DoorBlock.FACING, facing)
                                    .setValue(DoorBlock.HINGE, hinge)
                                    .setValue(DoorBlock.HALF, ly == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
                        }
                        continue;
                    }

                    if (onX && onZ) {
                        setIfInside(level, chunkBox, pos, ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState());
                    } else if (ly == floorH || ly == floorH * 2 || ly == wallTopY) {
                        setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    } else if (floorLocalY >= 2 && floorLocalY <= 4 && isShopTallWindow(wx, wz, x0, z0, x1, z1, cx, cz)) {
                        // Tall sunlit mullioned windows (3 blocks tall, full stained glass blocks — Image 2!)
                        setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, ly <= 2));
                    }
                }
            }
        }

        // Balcony wooden railings around the 7x7 atrium on Floors 2 & 3
        for (int balconyY : new int[]{baseY + floorH + 1, baseY + floorH * 2 + 1}) {
            for (int d = -4; d <= 4; d++) {
                setIfInside(level, chunkBox, pos.set(cx + d, balconyY, cz - 4), Blocks.DARK_OAK_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + d, balconyY, cz + 4), Blocks.DARK_OAK_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 4, balconyY, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + 4, balconyY, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
            }
        }

        // =========================================================================
        // 3. TALL GABLE ROOF WITH MASSIVE SLANTED GLASS SKYLIGHTS
        // =========================================================================
        buildGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), true);

        // =========================================================================
        // 4. MASSIVE GNARLED CENTRAL SILVERWOOD TREE (Floor 1 -> Skylight Canopy)
        // Use SILVERWOOD_WOOD (all-bark) so roots, trunk bends & limbs never expose cut end-grain!
        // =========================================================================
        BlockState logY = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState logX = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState logZ = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState leaves = ModBlocks.SILVERWOOD_LEAVES.get().defaultBlockState();

        // Sprawling roots across the circular moss hearth
        for (int rdx = -3; rdx <= 3; rdx++) {
            for (int rdz = -3; rdz <= 3; rdz++) {
                int distSq = rdx * rdx + rdz * rdz;
                if (distSq <= 2) {
                    setIfInside(level, chunkBox, pos.set(cx + rdx, baseY + 1, cz + rdz), logY);
                    if (distSq <= 1) {
                        setIfInside(level, chunkBox, pos.set(cx + rdx, baseY + 2, cz + rdz), logY);
                    }
                } else if (distSq <= 5 && ((rdx + rdz) & 1) == 0) {
                    setIfInside(level, chunkBox, pos.set(cx + rdx, baseY + 1, cz + rdz),
                            Math.abs(rdx) >= Math.abs(rdz) ? logX : logZ);
                }
            }
        }
        // Massive twisting gnarled Silverwood trunk (y+2 .. y+16)
        for (int dy = 2; dy <= 16; dy++) {
            int twistX = (dy >= 5 && dy <= 11) ? 1 : (dy >= 12 ? -1 : 0);
            int twistZ = (dy >= 7 && dy <= 13) ? -1 : (dy >= 14 ? 1 : 0);
            setIfInside(level, chunkBox, pos.set(cx, baseY + dy, cz), logY);
            setIfInside(level, chunkBox, pos.set(cx + twistX, baseY + dy, cz), logY);
            setIfInside(level, chunkBox, pos.set(cx, baseY + dy, cz + twistZ), logY);
        }
        // Sweeping Silverwood canopy limbs & luminous foliage under the glass skylights
        int[][] limbs = {
                {-1, 13, 0, 1}, {-2, 14, 0, 1}, {-3, 15, 0, 1}, {-4, 15, 0, 1},
                {1, 13, 0, 1}, {2, 14, 0, 1}, {3, 15, 0, 1}, {4, 15, 0, 1},
                {0, 13, -1, 0}, {0, 14, -2, 0}, {0, 15, -3, 0}, {0, 15, -4, 0},
                {0, 13, 1, 0}, {0, 14, 2, 0}, {0, 15, 3, 0}, {0, 15, 4, 0}
        };
        for (int[] limb : limbs) {
            setIfInside(level, chunkBox, pos.set(cx + limb[0], baseY + limb[1], cz + limb[2]), limb[3] == 1 ? logX : logZ);
        }
        for (int dy = 14; dy <= 18; dy++) {
            int rad = (dy <= 16) ? 5 : 4;
            for (int ldx = -rad; ldx <= rad; ldx++) {
                for (int ldz = -rad; ldz <= rad; ldz++) {
                    int wx = cx + ldx;
                    int wz = cz + ldz;
                    if (wx <= x0 || wx >= x1 || wz <= z0 || wz >= z1) {
                        continue;
                    }
                    if (Math.abs(ldx) + Math.abs(ldz) <= rad + 2) {
                        pos.set(wx, baseY + dy, wz);
                        if (isInside(chunkBox, pos) && level.getBlockState(pos).isAir()) {
                            setIfInside(level, chunkBox, pos, leaves);
                        }
                    }
                }
            }
        }
        // Harvestable Silverwood branches hanging overhead in the luminous canopy!
        setIfInside(level, chunkBox, pos.set(cx - 3, baseY + 13, cz - 1), ModBlocks.SILVERWOOD_BRANCH_MATURE.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));
        setIfInside(level, chunkBox, pos.set(cx + 3, baseY + 13, cz + 1), ModBlocks.SILVERWOOD_BRANCH_MATURE.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));
        setIfInside(level, chunkBox, pos.set(cx - 2, baseY + 13, cz + 2), ModBlocks.SILVERWOOD_BRANCH_YOUNG.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));
        setIfInside(level, chunkBox, pos.set(cx + 2, baseY + 13, cz - 2), ModBlocks.SILVERWOOD_BRANCH_YOUNG.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));

        // =========================================================================
        // 5. WIDE SPIRAL STAIRCASE WRAPPING AROUND THE TRUNK (Floor 1 -> 2 -> 3)
        // =========================================================================
        // First flight along the west side of the atrium, second one along the south side; each ends level with a balcony
        for (int step = 0; step < floorH; step++) {
            placeOpenStair(level, chunkBox, cx - 3, baseY + 1 + step, cz - 2 + step, Direction.SOUTH);
            placeOpenStair(level, chunkBox, cx - 2 + step, baseY + floorH + 1 + step, cz + 3, Direction.EAST);
        }
        for (int[] landing : new int[][]{{cx - 3, baseY + floorH}, {cx + 3, baseY + floorH * 2}}) {
            setIfInside(level, chunkBox, pos.set(landing[0], landing[1], cz + 3),
                    Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            setIfInside(level, chunkBox, pos.set(landing[0], landing[1] + 1, cz + 3), Blocks.AIR.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(landing[0], landing[1] + 2, cz + 3), Blocks.AIR.defaultBlockState());
        }
        // Openings in the balcony railings where the flights land
        setIfInside(level, chunkBox, pos.set(cx - 4, baseY + floorH + 1, cz + 2), Blocks.AIR.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx - 3, baseY + floorH + 1, cz + 4), Blocks.AIR.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx + 2, baseY + floorH * 2 + 1, cz + 4), Blocks.AIR.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx + 3, baseY + floorH * 2 + 1, cz + 4), Blocks.AIR.defaultBlockState());

        // =========================================================================
        // 6. FLOOR 1 GRAND HALL FURNISHING (Images 2 & 3: Apothecary Cabinet, U-Counters, Ink Racks!)
        // =========================================================================
        BlockState darkSlabTop = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState darkBarrel = Blocks.BARREL.defaultBlockState();

        // Place the towering apothecary cabinet on the wall opposite an East/West door so it NEVER blocks the entrance!
        boolean eastDoor = (plot.doorFacing() == Facing.EAST);
        int cabWallX = eastDoor ? (x0 + 1) : (x1 - 1);
        int counterX = eastDoor ? (x0 + 2) : (x1 - 2);
        int merchantX = eastDoor ? (x0 + 3) : (x1 - 3);
        Direction cabFacing = eastDoor ? Direction.EAST : Direction.WEST;

        // Towering central apothecary ink-jar cabinet flanked by tall sunlit windows (oriented inward!)
        for (int wz = cz - 2; wz <= cz + 2; wz++) {
            setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 1, wz), darkBarrel);
            placeBookShelf(level, chunkBox, pos.set(cabWallX, baseY + 2, wz), stockedShelf(cabFacing, hash(cabWallX, wz + 2)), 0.0F, random);
            setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 3, wz), Blocks.BOOKSHELF.defaultBlockState());
            placeBookShelf(level, chunkBox, pos.set(cabWallX, baseY + 4, wz), stockedShelf(cabFacing, hash(cabWallX, wz + 4)), 0.0F, random);
        }
        // Long wooden drawer counter in front of the apothecary cabinet
        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            setIfInside(level, chunkBox, pos.set(counterX, baseY + 1, wz), (wz % 2 == 0) ? darkBarrel : darkSlabTop);
        }
        // Top the main apothecary counter with Inkwells, Evaporation Flasks & colorful ink-bottle candles!
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz - 3), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz - 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 3));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz + 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz + 3), ModBlocks.EVAPORATION_FLASK.get().defaultBlockState().setValue(EvaporationFlaskBlock.STAGE, 6));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz - 4), candleCluster(Blocks.DYED_CANDLE.lightBlue(), 3));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz), candleCluster(Blocks.DYED_CANDLE.purple(), 4));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz + 4), candleCluster(Blocks.DYED_CANDLE.yellow(), 3));
        placeLootChest(level, chunkBox, cabWallX, baseY + 1, cz, cabFacing, SHOP_LOOT, random);
        // Nothing solid right above, or the lid could not open
        setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 2, cz), InteriorBlocks.of(Part.POT_PLANT, cabFacing, cz));

        // North & South wing slanted ink-display pigeonhole racks (facing inward: SOUTH on North wall, NORTH on South wall!)
        for (int wx = x0 + 3; wx <= x1 - 3; wx++) {
            if (Math.abs(wx - cx) <= 1) {
                continue; // keep doorway clear if North/South entrance!
            }
            // North counter (z0 + 1) -> faces SOUTH into the hall
            setIfInside(level, chunkBox, pos.set(wx, baseY + 1, z0 + 1), darkBarrel);
            placeBookShelf(level, chunkBox, pos.set(wx, baseY + 2, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, z0 + 1)), 0.0F, random);
            // South counter (z1 - 1) -> faces NORTH into the hall
            setIfInside(level, chunkBox, pos.set(wx, baseY + 1, z1 - 1), darkBarrel);
            placeBookShelf(level, chunkBox, pos.set(wx, baseY + 2, z1 - 1), stockedShelf(Direction.NORTH, hash(wx, z1 - 1)), 0.0F, random);
        }
        // Decorative glass ink jars, mortar/pots, & rare botanical specimens along North/South counters
        setIfInside(level, chunkBox, pos.set(x0 + 4, baseY + 3, z0 + 1), candleCluster(Blocks.DYED_CANDLE.cyan(), 4));
        setIfInside(level, chunkBox, pos.set(x1 - 4, baseY + 3, z0 + 1), candleCluster(Blocks.DYED_CANDLE.red(), 3));
        setIfInside(level, chunkBox, pos.set(x0 + 4, baseY + 3, z1 - 1), Blocks.DECORATED_POT.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 4, baseY + 3, z1 - 1), candleCluster(Blocks.DYED_CANDLE.lime(), 4));

        // Mossy rare-plant showcase planters flanking the hall corners
        placePlanterBox(level, chunkBox, eastDoor ? (x1 - 2) : (x0 + 2), baseY + 1, z1 - 2, ModBlocks.AZUREMOON_FLOWER.get().defaultBlockState());
        placePlanterBox(level, chunkBox, merchantX, baseY + 1, z0 + 2, ModBlocks.TRANQUILEAF.get().defaultBlockState());
        placePlanterBox(level, chunkBox, merchantX, baseY + 1, z1 - 2, ModBlocks.SLEEPING_WILLOW.get().defaultBlockState());

        // Hanging warm iron lanterns across the high 5-block hall ceiling
        for (int[] lp : new int[][]{{x0 + 3, z0 + 3}, {x1 - 3, z0 + 3}, {x0 + 3, z1 - 3}, {x1 - 3, z1 - 3}}) {
            setIfInside(level, chunkBox, pos.set(lp[0], baseY + 4, lp[1]), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        // Spawn Atelier Merchant Villager cleanly in the open sunlit hall near the main counter
        BlockPos villagerPos = new BlockPos(merchantX, baseY + 1, cz);
        if (isInside(chunkBox, villagerPos)) {
            setIfInside(level, chunkBox, villagerPos, Blocks.AIR.defaultBlockState());
            setIfInside(level, chunkBox, villagerPos.above(), Blocks.AIR.defaultBlockState());
            addStaff(level, chunkBox, villagerPos, ModVillagers.ATELIER_MERCHANT.unwrapKey().orElseThrow(), null);
        }

        // =========================================================================
        // 7. STAIRCASE DOWN INTO THE BASEMENT STORAGE VAULT (Opposite the Apothecary Counter)
        // =========================================================================
        int stairX = eastDoor ? (x1 - 2) : (x0 + 2);
        int railX = eastDoor ? (x1 - 3) : (x0 + 3);
        for (int step = 0; step < 6; step++) {
            int wz = z0 + 2 + step;
            int stepY = baseY - step;
            // Carve open stairwell shaft from Floor 1 down into the Basement
            for (int clearY = stepY + 1; clearY <= baseY + 3; clearY++) {
                setIfInside(level, chunkBox, pos.set(stairX, clearY, wz), Blocks.AIR.defaultBlockState());
            }
            BlockState stepStair = Blocks.DARK_OAK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.NORTH)
                    .setValue(StairBlock.HALF, Half.BOTTOM);
            setIfInside(level, chunkBox, pos.set(stairX, stepY, wz), stepStair);
        }
        // The last two steps run under the hall: closing the floor there keeps the west entrance clear of the shaft
        setIfInside(level, chunkBox, pos.set(stairX, baseY, z0 + 6), Blocks.STONE_BRICKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(stairX, baseY, z0 + 7), Blocks.POLISHED_ANDESITE.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(stairX, baseY + 1, z0 + 6), Blocks.DARK_OAK_FENCE.defaultBlockState());
        // Railing beside the basement opening on Floor 1
        for (int wz = z0 + 2; wz <= z0 + 6; wz++) {
            setIfInside(level, chunkBox, pos.set(railX, baseY + 1, wz), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }

        // =========================================================================
        // 8. BASEMENT ARCHIVE & STORAGE VAULT FURNISHING (Reference Image 4!)
        // =========================================================================
        // Stone brick archway dividing the staircase landing (x = x0 + 4) from the main teal vault!
        for (int wz = z0 + 1; wz <= z1 - 1; wz++) {
            for (int y = basementFloorY + 1; y <= baseY - 1; y++) {
                int relY = y - basementFloorY;
                boolean inArchOpening = (wz >= cz - 1 && wz <= cz + 1 && relY <= 3)
                        || (wz == cz && relY == 4);
                boolean inStairClear = (wz >= z0 + 6 && wz <= z0 + 9 && relY <= 3);
                if (inArchOpening || inStairClear) {
                    setIfInside(level, chunkBox, pos.set(x0 + 4, y, wz), Blocks.AIR.defaultBlockState());
                } else if (Math.abs(wz - cz) == 2 || relY == 4) {
                    setIfInside(level, chunkBox, pos.set(x0 + 4, y, wz), Blocks.STONE_BRICKS.defaultBlockState());
                } else {
                    setIfInside(level, chunkBox, pos.set(x0 + 4, y, wz), tealPlaster);
                }
            }
        }

        // Right Wall of Basement (z1 - 1): Towering floor-to-ceiling overflowing Bookshelves (facing NORTH inward!) + wooden step-ladder!
        for (int wx = x0 + 5; wx <= x1 - 2; wx++) {
            for (int y = basementFloorY + 1; y <= baseY - 2; y++) {
                if ((wx + y) % 3 == 0) {
                    placeBookShelf(level, chunkBox, pos.set(wx, y, z1 - 1), stockedShelf(Direction.NORTH, hash(wx, y)), 0.0F, random);
                } else {
                    setIfInside(level, chunkBox, pos.set(wx, y, z1 - 1), Blocks.BOOKSHELF.defaultBlockState());
                }
            }
        }
        // Wooden step-ladder leaning against the tall bookshelves (Image 4!)
        for (int y = basementFloorY + 1; y <= baseY - 2; y++) {
            setIfInside(level, chunkBox, pos.set(cx + 2, y, z1 - 2),
                    Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }

        // Left Wall of Basement (z0 + 1): Carved Pale Sandstone Apothecary Drawer Chest + Pastel Ink/Powder Jar Counter!
        for (int wx = x0 + 5; wx <= x0 + 7; wx++) {
            for (int y = basementFloorY + 1; y <= basementFloorY + 2; y++) {
                setIfInside(level, chunkBox, pos.set(wx, y, z0 + 1), Blocks.CHISELED_SANDSTONE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, y, z0 + 2), Blocks.BIRCH_TRAPDOOR.defaultBlockState()
                        .setValue(TrapDoorBlock.FACING, Direction.SOUTH)
                        .setValue(TrapDoorBlock.OPEN, true));
            }
            // Mossy planter top on the pale apothecary cabinet so rare plants stay rooted cleanly!
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 3, z0 + 1), Blocks.MOSS_BLOCK.defaultBlockState());
        }
        setIfInside(level, chunkBox, pos.set(x0 + 5, basementFloorY + 4, z0 + 1), ModBlocks.MILLFLOWER.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 6, basementFloorY + 4, z0 + 1), ModBlocks.AZUREMOON_FLOWER.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 7, basementFloorY + 4, z0 + 1), ModBlocks.DIADEM_HERB.get().defaultBlockState());

        // Long wooden storage counter packed with vibrant pastel pigment & ink jars (pink, lavender, blue, green!)
        Block[] pastelJars = {
                Blocks.DYED_CANDLE.pink(),
                Blocks.DYED_CANDLE.purple(),
                Blocks.DYED_CANDLE.lightBlue(),
                Blocks.DYED_CANDLE.lime(),
                Blocks.DYED_CANDLE.yellow(),
                Blocks.DYED_CANDLE.magenta()
        };
        for (int wx = x0 + 8; wx <= x1 - 2; wx++) {
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 1, z0 + 1), darkBarrel);
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 2, z0 + 1),
                    candleCluster(pastelJars[(wx - x0) % pastelJars.length], 4));
            placeBookShelf(level, chunkBox, pos.set(wx, basementFloorY + 3, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, z0 + 3)), 0.0F, random);
        }

        // Far East Wall of Basement (x1 - 1): Storage racks (facing WEST inward!) + 2 Basement Archive Chests + Inkwells!
        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            setIfInside(level, chunkBox, pos.set(x1 - 1, basementFloorY + 1, wz), darkBarrel);
            placeBookShelf(level, chunkBox, pos.set(x1 - 1, basementFloorY + 2, wz), stockedShelf(Direction.WEST, hash(x1 - 1, wz)), 0.0F, random);
            setIfInside(level, chunkBox, pos.set(x1 - 1, basementFloorY + 3, wz), Blocks.BOOKSHELF.defaultBlockState());
        }
        placeLootChest(level, chunkBox, x1 - 2, basementFloorY + 1, cz - 2, Direction.WEST, SHOP_BASEMENT_LOOT, random);
        placeLootChest(level, chunkBox, x1 - 2, basementFloorY + 1, cz + 2, Direction.WEST, SHOP_BASEMENT_LOOT, random);
        int archiveDeskZ = eastDoor ? cz + 4 : cz; // the stairs come down there when the entrance faces east
        setIfInside(level, chunkBox, pos.set(x1 - 2, basementFloorY + 1, archiveDeskZ), darkSlabTop);
        setIfInside(level, chunkBox, pos.set(x1 - 2, basementFloorY + 2, archiveDeskZ),
                ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));

        // Center of Basement Ceiling: Hanging Aqua Glass Bowl Terrarium on Iron Chains (Iconic Image 4 detail!)
        int bowlX = cx + 2;
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 1, cz), Blocks.IRON_CHAIN.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz), Blocks.SEA_LANTERN.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX - 1, baseY - 2, cz), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX + 1, baseY - 2, cz), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz - 1), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz + 1), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 3, cz), darkSlabTop);
        // Warm corner lighting in the basement so mobs never spawn
        setIfInside(level, chunkBox, pos.set(x0 + 2, baseY - 1, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(x1 - 3, baseY - 1, z0 + 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(x1 - 3, baseY - 1, z1 - 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // =========================================================================
        // 9. FLOOR 2 FURNISHING (Alchemy, Evaporation Flasks & Rare Botanical Herbarium)
        // =========================================================================
        int f2Y = baseY + floorH + 1;
        setIfInside(level, chunkBox, pos.set(x0 + 2, f2Y, z0 + 1), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        setIfInside(level, chunkBox, pos.set(x0 + 2, f2Y + 1, z0 + 1), ModBlocks.EVAPORATION_FLASK.get().defaultBlockState()
                .setValue(EvaporationFlaskBlock.BOILING, true)
                .setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true)
                .setValue(EvaporationFlaskBlock.STAGE, 3));
        setIfInside(level, chunkBox, pos.set(cx, f2Y, z0 + 1), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        setIfInside(level, chunkBox, pos.set(cx, f2Y + 1, z0 + 1), ModBlocks.EVAPORATION_FLASK.get().defaultBlockState()
                .setValue(EvaporationFlaskBlock.BOILING, true)
                .setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true)
                .setValue(EvaporationFlaskBlock.STAGE, 6));
        setIfInside(level, chunkBox, pos.set(x1 - 2, f2Y, z0 + 1), Blocks.WATER_CAULDRON.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz - 2), Blocks.BREWING_STAND.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz), Blocks.CRAFTING_TABLE.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz + 2), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        placeLootChest(level, chunkBox, x1 - 1, f2Y, cz + 4, Direction.WEST, SHOP_LOOT, random);

        // Rare botanical herbarium planters on Floor 2
        placePlanterBox(level, chunkBox, x0 + 1, f2Y, cz - 2, ModBlocks.BLAZE_BEAN.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x0 + 1, f2Y, cz + 2, ModBlocks.SEABRIAR.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x0 + 3, f2Y, z1 - 1, ModBlocks.WILLOWGRAPE.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x1 - 3, f2Y, z1 - 1, ModBlocks.HONEYTREE_BULB.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 2, f2Y + 3, z0 + 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(x1 - 2, f2Y + 3, z1 - 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // =========================================================================
        // 10. FLOOR 3 FURNISHING (Master's Calligraphy Study, Skylight Canopy & Rare Chest)
        // =========================================================================
        int f3Y = baseY + floorH * 2 + 1;
        for (int wz = cz - 3; wz <= cz + 3; wz++) {
            if (wz != cz) {
                setIfInside(level, chunkBox, pos.set(x1 - 1, f3Y, wz), Blocks.BOOKSHELF.defaultBlockState());
                placeBookShelf(level, chunkBox, pos.set(x1 - 1, f3Y + 1, wz), stockedShelf(Direction.WEST, hash(x1 - 1, wz + 11)), 0.0F, random);
            }
        }
        setIfInside(level, chunkBox, pos.set(x1 - 2, f3Y, cz), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST));
        setIfInside(level, chunkBox, pos.set(x1 - 2, f3Y, cz - 2), darkSlabTop);
        setIfInside(level, chunkBox, pos.set(x1 - 2, f3Y + 1, cz - 2), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        placeLootChest(level, chunkBox, x1 - 1, f3Y, cz, Direction.WEST, SHOP_RARE_LOOT, random);
        placePlanterBox(level, chunkBox, x0 + 1, f3Y, cz, ModBlocks.DIADEM_HERB.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x0 + 2, f3Y, z0 + 1, ModBlocks.MOUNTAIN_APPLE.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x1 - 2, f3Y, z1 - 1, ModBlocks.HORNCAPS.get().defaultBlockState());

        // Pigment store along the south wall of Floor 2, supplies between the two alembics
        for (int wx = x0 + 5; wx <= x1 - 5; wx++) {
            setIfInside(level, chunkBox, pos.set(wx, f2Y, z1 - 1), darkBarrel);
            setIfInside(level, chunkBox, pos.set(wx, f2Y + 1, z1 - 1), candleCluster(pastelJars[(wx - x0) % pastelJars.length], 1 + (wx & 3)));
        }
        for (int wx : new int[]{x0 + 4, x0 + 5, x1 - 5, x1 - 4}) {
            placeBookShelf(level, chunkBox, pos.set(wx, f2Y, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, f2Y)), 0.0F, random);
            setIfInside(level, chunkBox, pos.set(wx, f2Y + 1, z0 + 1), Blocks.DECORATED_POT.defaultBlockState());
        }

        // Master's quarters on Floor 3: bed & wardrobe to the west, a wall of books and a drafting table to the north
        placeBed(level, chunkBox, x0 + 1, f3Y, z1 - 2, Direction.SOUTH, Blocks.BED.purple());
        setIfInside(level, chunkBox, pos.set(x0 + 1, f3Y, z1 - 4), darkBarrel);
        setIfInside(level, chunkBox, pos.set(x0 + 1, f3Y + 1, z1 - 4), Blocks.LANTERN.defaultBlockState());
        for (int wx = x0 + 4; wx <= x1 - 4; wx++) {
            if (Math.abs(wx - cx) <= 1) {
                continue;
            }
            placeBookShelf(level, chunkBox, pos.set(wx, f3Y, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, f3Y)), 0.0F, random);
            placeBookShelf(level, chunkBox, pos.set(wx, f3Y + 1, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, f3Y + 1)), 0.0F, random);
        }
        setIfInside(level, chunkBox, pos.set(cx, f3Y, z0 + 1), Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f3Y + 1, z0 + 1), Blocks.LANTERN.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx + 1, f3Y, z0 + 1), darkSlabTop);
        setIfInside(level, chunkBox, pos.set(cx + 1, f3Y + 1, z0 + 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 3));
        for (int wx = x0 + 5; wx <= x1 - 5; wx++) {
            setIfInside(level, chunkBox, pos.set(wx, f3Y, z1 - 1), darkBarrel);
        }
        setIfInside(level, chunkBox, pos.set(cx, f3Y + 1, z1 - 1), Blocks.LANTERN.defaultBlockState());
    }

    /** One step of a staircase with nothing under it, and the headroom above. */
    private static void placeOpenStair(WorldGenLevel level, BoundingBox chunkBox, int wx, int wy, int wz, Direction climbing) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(wx, wy, wz);
        setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, climbing));
        for (int up = 1; up <= 3; up++) {
            setIfInside(level, chunkBox, pos.set(wx, wy + up, wz), Blocks.AIR.defaultBlockState());
        }
    }

    private void placePlanterBox(WorldGenLevel level, BoundingBox chunkBox, int wx, int wy, int wz, BlockState plantState) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(wx, wy, wz);
        setIfInside(level, chunkBox, pos, Blocks.MOSS_BLOCK.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(wx, wy + 1, wz), plantState);
    }

    private static BlockState candleCluster(Block candleBlock, int count) {
        return candleBlock.defaultBlockState()
                .setValue(CandleBlock.CANDLES, Math.max(1, Math.min(4, count)))
                .setValue(CandleBlock.LIT, false);
    }

    private static BlockState stockedShelf(Direction facingInward, int seed) {
        BlockState state = Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                .setValue(ChiseledBookShelfBlock.FACING, facingInward);
        for (int i = 0; i < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); i++) {
            boolean filled = ((seed >>> i) & 1) == 0 || i == 0 || i == 3;
            state = state.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(i), filled);
        }
        return state;
    }

    /** Places a stocked shelf whose visible books can really be taken, one of them being a symbol tome on rare occasions. */
    static void placeBookShelf(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState shelf, float tomeChance, RandomSource random) {
        if (!box.isInside(pos)) {
            return;
        }
        setIfInside(level, box, pos, shelf);
        if (!(level.getBlockEntity(pos) instanceof ChiseledBookShelfBlockEntity entity)) {
            return;
        }
        List<Integer> filled = new ArrayList<>();
        for (int slot = 0; slot < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); slot++) {
            if (shelf.getValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot))) {
                // Straight into the list: setItem() needs a live level, which does not exist during generation
                entity.getItems().set(slot, new ItemStack(Items.BOOK));
                filled.add(slot);
            }
        }
        if (!filled.isEmpty() && random.nextFloat() < tomeChance) {
            entity.getItems().set(filled.get(random.nextInt(filled.size())), SymbolTomeItem.random(random));
        }
    }

    private static DoorHingeSide computeDoubleDoorHinge(int wx, int wz, int cx, int cz, Facing outwardFacing) {
        // Facing of the door block is outwardFacing.getOpposite() (looking inward from outside):
        // Place hinges on the OUTER jambs so both doors swing open away from the center!
        return switch (outwardFacing) {
            case SOUTH -> (wx == cx) ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT;
            case NORTH -> (wx == cx) ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
            case WEST -> (wz == cz) ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT;
            case EAST -> (wz == cz) ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
        };
    }

    private static boolean isShopDoubleDoor(int wx, int wz, int x0, int z0, int x1, int z1, int cx, int cz, Facing facing) {
        return switch (facing) {
            case WEST -> wx == x0 && (wz == cz || wz == cz + 1);
            case EAST -> wx == x1 && (wz == cz || wz == cz + 1);
            case NORTH -> wz == z0 && (wx == cx || wx == cx + 1);
            case SOUTH -> wz == z1 && (wx == cx || wx == cx + 1);
        };
    }

    private static boolean isShopTallWindow(int wx, int wz, int x0, int z0, int x1, int z1, int cx, int cz) {
        if (wx == x0 || wx == x1) {
            // Two large 3-wide mullioned windows flanking the central 5-wide apothecary wall (Image 2!)
            return (wz >= z0 + 2 && wz <= z0 + 4) || (wz >= z1 - 4 && wz <= z1 - 2);
        }
        return (wx >= x0 + 2 && wx <= x0 + 4) || (wx >= x1 - 4 && wx <= x1 - 2);
    }

    private void buildGableRoof(
            WorldGenLevel level,
            BoundingBox chunkBox,
            int x0,
            int z0,
            int x1,
            int z1,
            int startY,
            boolean ridgeAlongX,
            boolean withSkylights
    ) {
        int span = ridgeAlongX ? (z1 - z0 + 1) : (x1 - x0 + 1);
        int maxLayers = Math.min(withSkylights ? 8 : 6, (span + 1) / 2);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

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
                    if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                        continue;
                    }
                    pos.set(wx, y, wz);
                    boolean onSlope = (a == minA || a == maxA);
                    boolean onGableEnd = (b == minB || b == maxB);

                    if (onSlope) {
                        // Skylights in the middle slopes of the Starry Shop roof (Reference Image 5!)
                        boolean isSkylight = withSkylights && !onGableEnd && layer >= 1 && layer <= maxLayers - 2
                                && b >= minB + 2 && b <= maxB - 2;
                        if (isSkylight) {
                            setIfInside(level, chunkBox, pos, ((b + layer) & 1) == 0
                                    ? Blocks.STAINED_GLASS.lightBlue().defaultBlockState()
                                    : Blocks.GLASS.defaultBlockState());
                        } else if (minA == maxA) {
                            setIfInside(level, chunkBox, pos, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                        } else {
                            Direction stairFace = ridgeAlongX
                                    ? (a == minA ? Direction.SOUTH : Direction.NORTH)
                                    : (a == minA ? Direction.EAST : Direction.WEST);
                            setIfInside(level, chunkBox, pos, Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                                    .setValue(StairBlock.FACING, stairFace)
                                    .setValue(StairBlock.HALF, Half.BOTTOM));
                        }
                    } else if (onGableEnd) {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, false));
                    }
                }
            }
        }
    }

    /**
     * Rare City Variant #1: Kalhn Herbalist Infirmary (11x11, 2 tall stories, oxidized copper medical roof).
     * Ground floor: herbalist apothecary, brewing stand, cauldron, indoor Witch Hat Atelier medicinal planters,
     * stocked shelves, inkwell, and infirmary supply chest.
     * Upper floor: cozy patient recovery ward with beds, connected spruce fence privacy screens & calming herbs.
     */
    private void buildKalhnInfirmary(WorldGenLevel level, BoundingBox chunkBox, BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int cx = this.centerX + plot.midX();
        int cz = this.centerZ + plot.midZ();
        int baseY = plot.baseY();
        int floorH = 5;
        int f2Y = baseY + floorH;
        int wallTopY = plot.roofBaseY();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState copperStairs = Blocks.CUT_COPPER_STAIRS.waxed().oxidized().defaultBlockState();
        BlockState copperSlab = Blocks.CUT_COPPER_SLAB.waxed().oxidized().defaultBlockState();
        BlockState sprucePlank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState limeGlass = Blocks.STAINED_GLASS.lime().defaultBlockState();
        BlockState greenGlass = Blocks.STAINED_GLASS.green().defaultBlockState();

        // 1. Foundation & ground floor
        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;
                for (int y = baseY - 1; y >= baseY - 7; y--) {
                    setIfInside(level, chunkBox, pos.set(wx, y, wz), border
                            ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                            : Blocks.COBBLESTONE.defaultBlockState());
                }
                BlockState floor = border
                        ? Blocks.STONE_BRICKS.defaultBlockState()
                        : (((wx + wz) & 1) == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.CALCITE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), floor);
            }
        }

        // 2. Two 5-block-tall walls + upper floor slab
        for (int y = baseY + 1; y <= wallTopY; y++) {
            int ly = y - baseY;
            int localY = ((ly - 1) % floorH) + 1;
            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = wx == x0 || wx == x1;
                    boolean onZ = wz == z0 || wz == z1;
                    pos.set(wx, y, wz);

                    if (!onX && !onZ) {
                        if (y == f2Y) {
                            // Leave stair opening in the SE interior corner
                            boolean stairHole = wx >= x1 - 2 && wx <= x1 - 1 && wz >= z1 - 4 && wz <= z1 - 1;
                            setIfInside(level, chunkBox, pos, stairHole ? Blocks.AIR.defaultBlockState() : sprucePlank);
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                        continue;
                    }

                    if (isShopDoubleDoor(wx, wz, x0, z0, x1, z1, cx, cz, plot.doorFacing()) && ly >= 1 && ly <= 3) {
                        if (ly <= 2) {
                            Direction facing = toDirection(plot.doorFacing()).getOpposite();
                            DoorHingeSide hinge = computeDoubleDoorHinge(wx, wz, cx, cz, plot.doorFacing());
                            setIfInside(level, chunkBox, pos, Blocks.SPRUCE_DOOR.defaultBlockState()
                                    .setValue(DoorBlock.FACING, facing)
                                    .setValue(DoorBlock.HINGE, hinge)
                                    .setValue(DoorBlock.HALF, ly == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
                        } else {
                            setIfInside(level, chunkBox, pos, limeGlass);
                        }
                        continue;
                    }

                    if (onX && onZ) {
                        setIfInside(level, chunkBox, pos, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                    } else if (y == f2Y || y == wallTopY) {
                        setIfInside(level, chunkBox, pos, Blocks.CUT_COPPER.waxed().weathered().defaultBlockState());
                    } else if (localY >= 2 && localY <= 3 && isWindowSlot(wx, wz, x0, z0, x1, z1)) {
                        setIfInside(level, chunkBox, pos, ((wx + wz) & 1) == 0 ? limeGlass : greenGlass);
                    } else {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, ly <= 2));
                    }
                }
            }
        }

        // 3. Pitched oxidized-copper medical roof (distinctive sage-teal silhouette in Kalhn)
        buildCustomGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), copperStairs, copperSlab);

        // 4. Ground Floor Interior: Apothecary Counter, Canon Medicinal Planters & Stocked Shelves
        int f1Y = baseY + 1;
        boolean westDoor = plot.doorFacing() == Facing.WEST;
        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            if (westDoor && wz >= cz - 1 && wz <= cz + 2) {
                continue; // never in front of the entrance
            }
            placeBookShelf(level, chunkBox, pos.set(x0 + 1, f1Y, wz), stockedShelf(Direction.EAST, wz), INFIRMARY_TOME_CHANCE, random);
            placeBookShelf(level, chunkBox, pos.set(x0 + 1, f1Y + 1, wz), stockedShelf(Direction.EAST, wz + 11), INFIRMARY_TOME_CHANCE, random);
        }
        // Central apothecary brewing table
        setIfInside(level, chunkBox, pos.set(cx, f1Y, cz - 1), Blocks.SPRUCE_PLANKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y + 1, cz - 1), Blocks.BREWING_STAND.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y, cz), Blocks.WATER_CAULDRON.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y, cz + 1), Blocks.SPRUCE_PLANKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f1Y + 1, cz + 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        // Indoor herbalist planter boxes with rare canon Witch Hat Atelier plants
        placePlanterBox(level, chunkBox, x0 + 2, f1Y, z0 + 1, ModBlocks.DIADEM_HERB.get().defaultBlockState());
        placePlanterBox(level, chunkBox, cx - 1, f1Y, z0 + 1, ModBlocks.TRANQUILEAF.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x1 - 2, f1Y, z0 + 1, ModBlocks.SLEEPING_WILLOW.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x0 + 2, f1Y, z1 - 1, ModBlocks.AZUREMOON_FLOWER.get().defaultBlockState());
        placePlanterBox(level, chunkBox, cx - 1, f1Y, z1 - 1, ModBlocks.GUARD_BRIAR.get().defaultBlockState());
        placeLootChest(level, chunkBox, westDoor ? x0 + 1 : x0 + 2, f1Y, westDoor ? cz + 2 : cz, Direction.EAST, INFIRMARY_LOOT, random);
        // Herbs drying over the preparation table
        for (int[] herb : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}, {0, -2}, {0, 2}}) {
            setIfInside(level, chunkBox, pos.set(cx + herb[0], f2Y - 1, cz + herb[1]), Blocks.HANGING_ROOTS.defaultBlockState());
        }
        setIfInside(level, chunkBox, pos.set(cx, f2Y - 1, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // Wooden staircase along east interior wall up to Patient Ward
        for (int step = 0; step < floorH; step++) {
            int sy = f1Y + step;
            int sz = z1 - 1 - step;
            if (sz >= z0 + 2) {
                setIfInside(level, chunkBox, pos.set(x1 - 1, sy, sz), Blocks.SPRUCE_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.NORTH)
                        .setValue(StairBlock.HALF, Half.BOTTOM));
                if (step > 0 && step < floorH - 1) {
                    setIfInside(level, chunkBox, pos.set(x1 - 2, sy, sz), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            }
        }

        // 5. Upper Floor Interior: Cozy Patient Recovery Ward (3 beds + connected fence dividers + calming herbs)
        int wardY = f2Y + 1;
        placeBed(level, chunkBox, x0 + 2, wardY, z0 + 2, Direction.WEST, Blocks.BED.white());
        placeBed(level, chunkBox, x0 + 2, wardY, cz, Direction.WEST, Blocks.BED.lime());
        placeBed(level, chunkBox, x0 + 2, wardY, z1 - 2, Direction.WEST, Blocks.BED.white());
        // Connected spruce fence privacy partitions between patient beds
        for (int dx = 1; dx <= 3; dx++) {
            setIfInside(level, chunkBox, pos.set(x0 + dx, wardY, z0 + 3), Blocks.SPRUCE_FENCE.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(x0 + dx, wardY, z1 - 3), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        // A lamp and a drawer at each bedside, a rug down the aisle, and the healer's desk
        for (int bedZ : new int[]{z0 + 2, cz, z1 - 2}) {
            setIfInside(level, chunkBox, pos.set(x0 + 1, wardY, bedZ), Blocks.BARREL.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(x0 + 1, wardY + 1, bedZ), candleCluster(Blocks.DYED_CANDLE.white(), 2).setValue(CandleBlock.LIT, true));
        }
        for (int wz = z0 + 2; wz <= z1 - 3; wz++) {
            setIfInside(level, chunkBox, pos.set(cx, wardY, wz), Blocks.CARPET.lime().defaultBlockState());
            setIfInside(level, chunkBox, pos.set(cx + 1, wardY, wz), Blocks.CARPET.white().defaultBlockState());
        }
        setIfInside(level, chunkBox, pos.set(cx, wardY, z1 - 1), Blocks.SPRUCE_PLANKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, wardY + 1, z1 - 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 2));
        setIfInside(level, chunkBox, pos.set(cx, wardY, z1 - 2), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        placeBookShelf(level, chunkBox, pos.set(cx + 1, wardY, z1 - 1), stockedShelf(Direction.NORTH, z1), INFIRMARY_TOME_CHANCE, random);
        // Railing around stairwell on upper floor
        for (int wz = z1 - 4; wz <= z1 - 1; wz++) {
            setIfInside(level, chunkBox, pos.set(x1 - 3, wardY, wz), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        placePlanterBox(level, chunkBox, x1 - 1, wardY, z0 + 1, ModBlocks.MILLFLOWER.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x1 - 1, wardY, z0 + 3, ModBlocks.TRANQUILEAF.get().defaultBlockState());
        placeLootChest(level, chunkBox, cx + 1, wardY, z0 + 1, Direction.SOUTH, INFIRMARY_LOOT, random);
        for (int wx = x0 + 1; wx < x1; wx++) {
            setIfInside(level, chunkBox, pos.set(wx, wallTopY, cz), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        setIfInside(level, chunkBox, pos.set(cx, wallTopY - 1, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // 6. Nurses: one at the preparation table, one with the patients
        Component nurse = Component.translatable("entity.witch_atelier.nurse");
        addStaff(level, chunkBox, new BlockPos(cx + 1, f1Y, cz), VillagerProfession.CLERIC, nurse);
        addStaff(level, chunkBox, new BlockPos(cx, wardY, cz), VillagerProfession.CLERIC, nurse);
    }

    /** The only villagers of the island who are not mages, see {@link IslandResidents}. */
    private static void addStaff(WorldGenLevel level, BoundingBox chunkBox, BlockPos pos, ResourceKey<VillagerProfession> profession, @Nullable Component name) {
        if (!isInside(chunkBox, pos)) {
            return;
        }
        Villager villager = EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (villager != null) {
            // Slightly up: there may be a carpet
            villager.snapTo(pos.getX() + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5, 0.0F, 0.0F);
            IslandResidents.employ(villager, level.getLevel(), profession);
            villager.setCustomName(name);
            level.addFreshEntityWithPassengers(villager);
        }
    }

    /**
     * Rare City Variant #2: Tower of Tomes (11x11, 4 tall scholarly gallery stories + indigo/slate spire).
     * Vertical library walls of inward-facing stocked chiseled bookshelves, spiral silverwood stairs,
     * reading lecterns, inkwells, enchanting seal-study sanctuary at the summit, and rare tome chests.
     */
    private void buildTomeTower(WorldGenLevel level, BoundingBox chunkBox, BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int cx = this.centerX + plot.midX();
        int cz = this.centerZ + plot.midZ();
        int baseY = plot.baseY();
        int floorH = 5;
        int wallTopY = plot.roofBaseY();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState purpleGlass = Blocks.STAINED_GLASS.purple().defaultBlockState();
        BlockState blueGlass = Blocks.STAINED_GLASS.blue().defaultBlockState();
        BlockState silverPlanks = ModBlocks.SILVERWOOD_PLANKS.get().defaultBlockState();
        BlockState darkPlanks = Blocks.DARK_OAK_PLANKS.defaultBlockState();

        // 1. Deep stone foundation & inlaid library ground floor
        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = wx == x0 || wx == x1 || wz == z0 || wz == z1;
                for (int y = baseY - 1; y >= baseY - 7; y--) {
                    setIfInside(level, chunkBox, pos.set(wx, y, wz), border
                            ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState());
                }
                BlockState floor = border
                        ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                        : (((wx + wz) & 1) == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), floor);
            }
        }

        // 2. Four 5-block-tall scholarly tower stories with cathedral stained glass & open central lightwell
        for (int y = baseY + 1; y <= wallTopY; y++) {
            int ly = y - baseY;
            boolean isGalleryFloor = (ly % floorH == 0) && y < wallTopY;
            int localY = ((ly - 1) % floorH) + 1;
            int storyIdx = (ly - 1) / floorH; // 0..3

            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = wx == x0 || wx == x1;
                    boolean onZ = wz == z0 || wz == z1;
                    pos.set(wx, y, wz);

                    if (!onX && !onZ) {
                        if (isGalleryFloor) {
                            boolean inLightwell = Math.abs(wx - cx) <= 1 && Math.abs(wz - cz) <= 1 && y < baseY + floorH * 3;
                            boolean stairWell = (wx == x1 - 1 && wz >= z0 + 4 && wz <= z1 - 2 && (storyIdx % 2 == 0))
                                    || (wx == x0 + 1 && wz >= z0 + 2 && wz <= z1 - 4 && (storyIdx % 2 == 1));
                            if (inLightwell || stairWell) {
                                setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                            } else {
                                setIfInside(level, chunkBox, pos, ((wx + wz) & 1) == 0 ? silverPlanks : darkPlanks);
                            }
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                        continue;
                    }

                    if (isShopDoubleDoor(wx, wz, x0, z0, x1, z1, cx, cz, plot.doorFacing()) && ly >= 1 && ly <= 3) {
                        if (ly <= 2) {
                            Direction facing = toDirection(plot.doorFacing()).getOpposite();
                            DoorHingeSide hinge = computeDoubleDoorHinge(wx, wz, cx, cz, plot.doorFacing());
                            setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_DOOR.defaultBlockState()
                                    .setValue(DoorBlock.FACING, facing)
                                    .setValue(DoorBlock.HINGE, hinge)
                                    .setValue(DoorBlock.HALF, ly == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
                        } else {
                            setIfInside(level, chunkBox, pos, purpleGlass);
                        }
                        continue;
                    }

                    if (onX && onZ) {
                        setIfInside(level, chunkBox, pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                    } else if (ly % floorH == 0) {
                        setIfInside(level, chunkBox, pos, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                    } else if (localY >= 2 && localY <= 4 && (wx == cx || wz == cz)) {
                        // Tall narrow cathedral stained-glass lancet windows
                        setIfInside(level, chunkBox, pos, (localY == 3) ? purpleGlass : blueGlass);
                    } else {
                        setIfInside(level, chunkBox, pos, ((wx + wz + y) % 4 == 0)
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : pickWhitePlaster(wx, y, wz, ly <= 2));
                    }
                }
            }
        }

        // 3. Steep pyramidal deepslate & amethyst scholarly spire roof
        int halfW = (x1 - x0) / 2;
        for (int step = 0; step <= halfW + 2; step++) {
            int y = wallTopY + 1 + step;
            int minX = x0 + Math.min(step, halfW);
            int maxX = x1 - Math.min(step, halfW);
            int minZ = z0 + Math.min(step, halfW);
            int maxZ = z1 - Math.min(step, halfW);
            if (step > halfW) {
                // Tall finial spire tip
                setIfInside(level, chunkBox, pos.set(cx, y, cz), step == halfW + 2
                        ? Blocks.LANTERN.defaultBlockState()
                        : Blocks.AMETHYST_BLOCK.defaultBlockState());
                continue;
            }
            for (int wx = Math.max(minX, chunkBox.minX()); wx <= Math.min(maxX, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(minZ, chunkBox.minZ()); wz <= Math.min(maxZ, chunkBox.maxZ()); wz++) {
                    boolean edge = wx == minX || wx == maxX || wz == minZ || wz == maxZ;
                    if (!edge && step < halfW) {
                        continue;
                    }
                    BlockState roofMat;
                    if (step == halfW) {
                        roofMat = Blocks.DEEPSLATE_TILES.defaultBlockState();
                    } else if ((wx == minX || wx == maxX) && (wz == minZ || wz == maxZ)) {
                        roofMat = Blocks.AMETHYST_BLOCK.defaultBlockState();
                    } else {
                        roofMat = ((step & 1) == 0)
                                ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                                : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                    }
                    setIfInside(level, chunkBox, pos.set(wx, y, wz), roofMat);
                }
            }
        }

        // 4. Populate all 4 gallery stories with inward-facing bookshelves, connected railings, stairs, lecterns & loot
        for (int story = 0; story < 4; story++) {
            int fy = baseY + story * floorH + 1;
            // Inward-facing stocked chiseled bookshelves along North & South interior walls (avoiding doorways/windows)
            for (int wx = x0 + 2; wx <= x1 - 2; wx++) {
                if (wx == cx) {
                    continue;
                }
                for (int dy = 0; dy <= 2; dy++) {
                    if (!(story == 0 && plot.doorFacing() == Facing.NORTH && Math.abs(wx - cx) <= 1)) {
                        placeBookShelf(level, chunkBox, pos.set(wx, fy + dy, z0 + 1), stockedShelf(Direction.SOUTH, wx + dy * 7 + story * 19), TOWER_TOME_CHANCE, random);
                    }
                    if (!(story == 0 && plot.doorFacing() == Facing.SOUTH && Math.abs(wx - cx) <= 1)) {
                        placeBookShelf(level, chunkBox, pos.set(wx, fy + dy, z1 - 1), stockedShelf(Direction.NORTH, wx + dy * 11 + story * 23), TOWER_TOME_CHANCE, random);
                    }
                }
            }

            // Lightwell fence railing on Floors 2 & 3 (auto-connected!)
            if (story == 1 || story == 2) {
                for (int d = -2; d <= 2; d++) {
                    setIfInside(level, chunkBox, pos.set(cx + d, fy, cz - 2), Blocks.DARK_OAK_FENCE.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(cx + d, fy, cz + 2), Blocks.DARK_OAK_FENCE.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(cx + 2, fy, cz + d), Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            }

            // Alternating side staircases up to the next gallery
            if (story < 3) {
                boolean eastSide = (story % 2 == 0);
                int sx = eastSide ? x1 - 1 : x0 + 1;
                for (int step = 0; step < floorH; step++) {
                    int sz = eastSide ? (z1 - 2 - step) : (z0 + 2 + step);
                    Direction stairDir = eastSide ? Direction.NORTH : Direction.SOUTH;
                    setIfInside(level, chunkBox, pos.set(sx, fy + step, sz), Blocks.DARK_OAK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, stairDir)
                            .setValue(StairBlock.HALF, Half.BOTTOM));
                }
            }

            // Reading rug on the two floors without a lightwell
            if (story == 0 || story == 3) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                        setIfInside(level, chunkBox, pos.set(cx + dx, fy, cz + dz),
                                (rim ? Blocks.CARPET.purple() : Blocks.CARPET.blue()).defaultBlockState());
                    }
                }
                // Reading corner against the west wall, the only one without a staircase here
                if (story == 3 || plot.doorFacing() != Facing.WEST) {
                    for (int dz : new int[]{-2, 2}) {
                        setIfInside(level, chunkBox, pos.set(x0 + 1, fy, cz + dz), Blocks.DARK_OAK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, Direction.WEST));
                        setIfInside(level, chunkBox, pos.set(x0 + 1, fy, cz + dz / 2), darkPlanks);
                        setIfInside(level, chunkBox, pos.set(x0 + 1, fy + 1, cz + dz / 2),
                                candleCluster(Blocks.DYED_CANDLE.purple(), 3).setValue(CandleBlock.LIT, true));
                    }
                }
            }

            // Floor-specific study furnishings
            if (story == 0) {
                setIfInside(level, chunkBox, pos.set(cx, fy, cz), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, toDirection(plot.doorFacing())));
                setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 2, fy + 1, cz), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
                placeLootChest(level, chunkBox, cx + 2, fy, cz, Direction.WEST, TOME_TOWER_LOOT, random);
            } else if (story == 1 || story == 2) {
                setIfInside(level, chunkBox, pos.set(cx, fy, z0 + 1), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH));
                setIfInside(level, chunkBox, pos.set(cx, fy, z1 - 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 3));
            } else {
                // Top Sanctuary (Floor 4): Enchanting seal-study pedestal + amethyst corners + twin rare chests
                setIfInside(level, chunkBox, pos.set(cx, fy, cz), Blocks.ENCHANTING_TABLE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz - 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + 2, fy, cz - 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 2, fy, cz + 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx + 2, fy, cz + 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(cx - 2, fy + 1, cz - 2), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
                setIfInside(level, chunkBox, pos.set(cx + 2, fy + 1, cz + 2), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
                placeLootChest(level, chunkBox, x0 + 2, fy, cz, Direction.EAST, TOME_TOWER_LOOT, random);
                placeLootChest(level, chunkBox, x1 - 2, fy, cz, Direction.WEST, TOME_TOWER_LOOT, random);
            }
            for (int corner : new int[]{-1, 1}) {
                if (story < 3) {
                    setIfInside(level, chunkBox, pos.set(cx + corner * 3, fy + floorH - 2, cz - corner * 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                } else {
                    // No ceiling under the spire: the lamps stand on the two bare amethyst blocks
                    setIfInside(level, chunkBox, pos.set(cx + corner * 2, fy + 1, cz - corner * 2), Blocks.LANTERN.defaultBlockState());
                }
            }
        }
        // Chandelier falling through the lightwell, from under the top floor down to the entrance hall
        for (int y = baseY + 6; y < baseY + floorH * 3; y++) {
            setIfInside(level, chunkBox, pos.set(cx, y, cz), Blocks.IRON_CHAIN.defaultBlockState());
        }
        setIfInside(level, chunkBox, pos.set(cx, baseY + 5, cz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void buildCustomGableRoof(
            WorldGenLevel level,
            BoundingBox chunkBox,
            int x0,
            int z0,
            int x1,
            int z1,
            int startY,
            boolean ridgeAlongX,
            BlockState roofStairs,
            BlockState ridgeSlab
    ) {
        int span = ridgeAlongX ? (z1 - z0 + 1) : (x1 - x0 + 1);
        int maxStep = (span + 1) / 2;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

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
                boolean onGableEnd = (b == minB || b == maxB);
                for (int a = minA; a <= maxA; a++) {
                    int wx = ridgeAlongX ? b : a;
                    int wz = ridgeAlongX ? a : b;
                    if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                        continue;
                    }
                    pos.set(wx, y, wz);
                    if (a == minA || a == maxA) {
                        if (minA == maxA) {
                            setIfInside(level, chunkBox, pos, ridgeSlab);
                        } else {
                            Direction stairFace = ridgeAlongX
                                    ? (a == minA ? Direction.SOUTH : Direction.NORTH)
                                    : (a == minA ? Direction.EAST : Direction.WEST);
                            setIfInside(level, chunkBox, pos, roofStairs
                                    .setValue(StairBlock.FACING, stairFace)
                                    .setValue(StairBlock.HALF, Half.BOTTOM));
                        }
                    } else if (onGableEnd) {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, false));
                    }
                }
            }
        }
    }

    private static void placeBed(
            WorldGenLevel level,
            BoundingBox chunkBox,
            int headX,
            int y,
            int headZ,
            Direction facing,
            Block bedBlock
    ) {
        BlockPos headPos = new BlockPos(headX, y, headZ);
        BlockPos footPos = headPos.relative(facing.getOpposite());
        setIfInside(level, chunkBox, headPos, bedBlock.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.HEAD));
        setIfInside(level, chunkBox, footPos, bedBlock.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.FOOT));
    }

    /**
     * Tiled stone archway spanning a stepped avenue (Reference Image 2!).
     */
    private void buildStreetArch(WorldGenLevel level, BoundingBox chunkBox, ArchSpec arch) {
        int cx = this.centerX + arch.dx();
        int cz = this.centerZ + arch.dz();
        int baseY = arch.baseY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int span = -3; span <= 3; span++) {
            int wx = arch.alongX() ? cx : cx + span;
            int wz = arch.alongX() ? cz + span : cz;
            if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                continue;
            }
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
            // Tiled slate arch cap + hanging lantern
            // Both ends run into the house walls, where a slab would leave a gap
            setIfInside(level, chunkBox, pos.set(wx, baseY + 6, wz), (abs == 3 ? Blocks.DEEPSLATE_TILES : Blocks.DEEPSLATE_TILE_SLAB).defaultBlockState());
            if (span == 0) {
                setIfInside(level, chunkBox, pos.set(wx, baseY + 4, wz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
    }

    /**
     * Market stall beside an avenue (Reference Image 3!): a three-block counter under a striped awning on two posts.
     * It follows the steps of the avenue and leaves the front doors behind it clear.
     */
    private void buildMarketStall(WorldGenLevel level, BoundingBox chunkBox, StallSpec stall) {
        Block awning = switch (stall.colorVariant()) {
            case 0 -> Blocks.WOOL.brown();
            case 1 -> Blocks.WOOL.yellow();
            default -> Blocks.WOOL.orange();
        };
        Facing front = stall.facing();
        boolean alongX = front.dz != 0;
        int roofY = stall.baseY() + 4;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = -1; i <= 1; i++) {
            int dx = stall.dx() + (alongX ? i : 0);
            int dz = stall.dz() + (alongX ? 0 : i);
            int wx = this.centerX + dx;
            int wz = this.centerZ + dz;
            int groundY = getPlan().surfaceYAt(dx, dz);
            if (Math.abs(groundY - stall.baseY()) > 1 || isFrontStep(dx, dz)) {
                continue;
            }

            BlockState cloth = (i == 0 ? Blocks.WOOL.white() : awning).defaultBlockState();
            setIfInside(level, chunkBox, pos.set(wx, roofY, wz), cloth);
            setIfInside(level, chunkBox, pos.set(wx + front.dx, roofY, wz + front.dz), cloth);
            if (i != 0) {
                for (int y = groundY + 1; y < roofY; y++) {
                    setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
                continue;
            }
            setIfInside(level, chunkBox, pos.set(wx, groundY + 1, wz), InteriorBlocks.of(Part.BARREL, toDirection(front), 0));
            BlockState wares = switch (stall.colorVariant()) {
                case 0 -> Blocks.DECORATED_POT.defaultBlockState();
                case 1 -> Blocks.MELON.defaultBlockState();
                default -> InteriorBlocks.of(Part.POT_PLANT, Direction.NORTH, stall.dx() + stall.dz());
            };
            setIfInside(level, chunkBox, pos.set(wx, groundY + 2, wz), wares);
            setIfInside(level, chunkBox, pos.set(wx, roofY - 1, wz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    /** Whether someone leaving a building steps onto this cell. */
    private boolean isFrontStep(int dx, int dz) {
        for (BuildingPlot plot : getPlan().plots()) {
            Facing door = plot.doorFacing();
            int x = dx - door.dx;
            int z = dz - door.dz;
            if (x < plot.minX() || x > plot.maxX() || z < plot.minZ() || z > plot.maxZ()) {
                continue;
            }
            if (plot.annex()) {
                return false;
            }
            int offset = door.dx != 0 ? z - plot.doorZ() : x - plot.doorX();
            // Shops have double doors
            return offset == 0 || (offset == 1 && plot.kind() != PlotKind.HOUSE);
        }
        return false;
    }

    /**
     * Wooden harbor pier extending from a coastal avenue gate out into the ocean,
     * with log pilings driven to the seabed, boat finger-docks, lanterns, barrels, and a harbor gate arch.
     */
    private void buildWoodenPier(WorldGenLevel level, BoundingBox chunkBox, PierSpec pier, RandomSource random) {
        Facing dir = pier.direction();
        int perpX = -dir.dz;
        int perpZ = dir.dx;
        int deckY = pier.deckY();
        int startDist = pier.startDist();
        int endDist = startDist + pier.length();

        // Fast bounding-box reject against current chunk
        int minWx = Math.min(this.centerX + dir.dx * (startDist - 3), this.centerX + dir.dx * (endDist + 1)) - 6;
        int maxWx = Math.max(this.centerX + dir.dx * (startDist - 3), this.centerX + dir.dx * (endDist + 1)) + 6;
        int minWz = Math.min(this.centerZ + dir.dz * (startDist - 3), this.centerZ + dir.dz * (endDist + 1)) - 6;
        int maxWz = Math.max(this.centerZ + dir.dz * (startDist - 3), this.centerZ + dir.dz * (endDist + 1)) + 6;
        if (maxWx < chunkBox.minX() || minWx > chunkBox.maxX() || maxWz < chunkBox.minZ() || minWz > chunkBox.maxZ()) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState darkLog = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState sprucePlank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState darkPlank = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState spruceSlabTop = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState darkFence = Blocks.DARK_OAK_FENCE.defaultBlockState();

        // 1. Main wooden jetty + wide quay landing + T-head dock at the tip (starts at startDist so HARBOR stairs stay intact!)
        int midPierDist = startDist + pier.length() / 2;
        for (int dist = startDist; dist <= endDist; dist++) {
            boolean isQuay = dist <= startDist + 1;
            boolean isTHead = dist >= endDist - 2;
            boolean isMidDock = Math.abs(dist - midPierDist) <= 1;
            int halfW = isTHead ? 5 : (isQuay ? 3 : (isMidDock ? 4 : 2));

            for (int side = -halfW; side <= halfW; side++) {
                int wx = this.centerX + dir.dx * dist + perpX * side;
                int wz = this.centerZ + dir.dz * dist + perpZ * side;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                    continue;
                }

                // Clear headroom above the wooden pier
                for (int y = deckY + 1; y <= deckY + 6; y++) {
                    setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.AIR.defaultBlockState());
                }

                boolean isEdge = (Math.abs(side) == halfW) || (dist == endDist);
                boolean isPiling = (Math.abs(side) == halfW && ((dist - startDist) % 4 == 0 || dist == endDist))
                        || (isTHead && dist == endDist && Math.abs(side) == 2);

                if (isPiling) {
                    // Drive dark oak piling down into the ocean floor + mooring post above deck
                    setIfInside(level, chunkBox, pos.set(wx, deckY, wz), darkLog);
                    setIfInside(level, chunkBox, pos.set(wx, deckY + 1, wz), darkLog);
                    boolean hasLantern = (dist == endDist && Math.abs(side) == halfW)
                            || (dist == startDist + 4 && Math.abs(side) == halfW)
                            || (isMidDock && dist == midPierDist && Math.abs(side) == halfW);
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
                } else if (isEdge && !isQuay && !isMidDock && !isTHead) {
                    setIfInside(level, chunkBox, pos.set(wx, deckY, wz), darkPlank);
                } else {
                    BlockState deck = ((dist + side) & 1) == 0 ? sprucePlank : spruceSlabTop;
                    setIfInside(level, chunkBox, pos.set(wx, deckY, wz), isQuay ? darkPlank : deck);
                }
            }
        }

        // 2. Harbor entrance archway + quay cargo (barrels + loot chest)
        for (int side = -3; side <= 3; side++) {
            int wx = this.centerX + dir.dx * startDist + perpX * side;
            int wz = this.centerZ + dir.dz * startDist + perpZ * side;
            if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                continue;
            }
            int abs = Math.abs(side);
            if (abs == 3) {
                for (int dy = 1; dy <= 4; dy++) {
                    setIfInside(level, chunkBox, pos.set(wx, deckY + dy, wz), darkLog);
                }
            } else if (abs == 2) {
                setIfInside(level, chunkBox, pos.set(wx, deckY + 4, wz), Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
            setIfInside(level, chunkBox, pos.set(wx, deckY + 5, wz), darkPlank);
            if (side == 0) {
                setIfInside(level, chunkBox, pos.set(wx, deckY + 4, wz), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }

        // Quay cargo barrels & harbor supply chest
        int barrelX = this.centerX + dir.dx * (startDist + 1) + perpX * 2;
        int barrelZ = this.centerZ + dir.dz * (startDist + 1) + perpZ * 2;
        setIfInside(level, chunkBox, pos.set(barrelX, deckY + 1, barrelZ), Blocks.BARREL.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(barrelX, deckY + 2, barrelZ), Blocks.BARREL.defaultBlockState());

        int chestX = this.centerX + dir.dx * (startDist + 1) - perpX * 2;
        int chestZ = this.centerZ + dir.dz * (startDist + 1) - perpZ * 2;
        placeLootChest(level, chunkBox, chestX, deckY + 1, chestZ, toDirection(dir), SHOP_LOOT, random);
    }

    private void placeLootChest(
            WorldGenLevel level,
            BoundingBox chunkBox,
            int wx,
            int wy,
            int wz,
            Direction facing,
            ResourceKey<LootTable> lootTable,
            RandomSource random
    ) {
        BlockPos pos = new BlockPos(wx, wy, wz);
        if (!isInside(chunkBox, pos)) {
            return;
        }
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, lootTable);
    }

    private static boolean isWindowSlot(int wx, int wz, int x0, int z0, int x1, int z1) {
        if (wx == x0 || wx == x1) {
            return wz > z0 + 1 && wz < z1 - 1 && ((wz - z0) % 2 == 0);
        }
        return wx > x0 + 1 && wx < x1 - 1 && ((wx - x0) % 2 == 0);
    }

    private static Direction toDirection(Facing facing) {
        return switch (facing) {
            case NORTH -> Direction.NORTH;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
            case EAST -> Direction.EAST;
        };
    }

    private static BlockState pickWhitePlaster(int x, int y, int z, boolean nearGround) {
        int h = hash(x * 3 + y, z * 5 - y);
        if (nearGround && (h % 4 == 0)) {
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
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 0x7FFFFFFF;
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
