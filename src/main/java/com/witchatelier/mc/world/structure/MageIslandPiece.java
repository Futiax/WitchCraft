package com.witchatelier.mc.world.structure;

import com.witchatelier.core.worldgen.HouseInteriorPlan;
import com.witchatelier.core.worldgen.HouseInteriorPlan.Part;
import com.witchatelier.core.worldgen.HouseInteriorPlan.Placement;
import com.witchatelier.core.worldgen.MageIslandPlan;
import com.witchatelier.core.worldgen.MageIslandPlan.ArchSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.BuildingPlot;
import com.witchatelier.core.worldgen.MageIslandPlan.CellType;
import com.witchatelier.core.worldgen.MageIslandPlan.Facing;
import com.witchatelier.core.worldgen.MageIslandPlan.FountainSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.IsletSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.PierSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.PlazaSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.PlotKind;
import com.witchatelier.core.worldgen.MageIslandPlan.StallSpec;
import com.witchatelier.core.worldgen.MageIslandPlan.TreeSpec;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.ApothecaryVialRackBlock;
import com.witchatelier.mc.block.AtelierPendantLampBlock;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.block.MarketSpiceCrateBlock;
import com.witchatelier.mc.block.PenDisplayRackBlock;
import com.witchatelier.mc.block.SilverwoodBranchBlock;
import com.witchatelier.mc.block.SilverwoodSpiralStairBlock;
import com.witchatelier.mc.block.entity.ApothecaryVialRackBlockEntity;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.item.SymbolTomeItem;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModEntities;
import com.witchatelier.mc.registry.ModItems;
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
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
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
    private final boolean enlarged;
    private transient MageIslandPlan plan;

    public MageIslandPiece(int centerX, int centerZ, int seaLevel, long islandSeed, boolean enlarged, MageIslandPlan plan) {
        super(
                ModStructures.MAGE_ISLAND_PIECE.get(),
                0,
                new BoundingBox(
                        centerX - plan.gridHalf(),
                        seaLevel - 48,
                        centerZ - plan.gridHalf(),
                        centerX + plan.gridHalf(),
                        plan.summitY() + plan.towerHeight() + 26,
                        centerZ + plan.gridHalf()
                )
        );
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.seaLevel = seaLevel;
        this.islandSeed = islandSeed;
        this.enlarged = enlarged;
        this.plan = plan;
    }

    public MageIslandPiece(CompoundTag tag) {
        super(ModStructures.MAGE_ISLAND_PIECE.get(), tag);
        this.centerX = tag.getIntOr("center_x", 0);
        this.centerZ = tag.getIntOr("center_z", 0);
        this.seaLevel = tag.getIntOr("sea_level", 63);
        this.islandSeed = tag.getLongOr("island_seed", 0L);
        this.enlarged = tag.getBooleanOr("enlarged", false);
        this.plan = MageIslandPlan.generate(this.islandSeed, this.seaLevel, this.enlarged);
    }

    private MageIslandPlan getPlan() {
        if (this.plan == null) {
            this.plan = MageIslandPlan.generate(this.islandSeed, this.seaLevel, this.enlarged);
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
     * Monster-repelling ward radius centered on the central tower: 5x the island's base radius.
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
        tag.putBoolean("enlarged", this.enlarged);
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
            // Phase 1: Fill the solid rocky island foundation, coastal seawalls & offshore rocky islets
            buildIslandGroundAndRoads(level, chunkBox, p);
            for (IsletSpec islet : p.islets()) {
                buildOffshoreIslet(level, chunkBox, islet);
            }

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

            // Phase 4: Mid-slope sunlit plazas, deep vaulted arches, wall fountains, canvas stalls, trees & coastal quays
            for (PlazaSpec plaza : p.midPlazas()) {
                buildMidSlopePlaza(level, chunkBox, plaza);
            }
            for (ArchSpec arch : p.arches()) {
                buildStreetArch(level, chunkBox, arch);
            }
            for (FountainSpec fountain : p.fountains()) {
                buildWallFountain(level, chunkBox, fountain);
            }
            for (StallSpec stall : p.stalls()) {
                buildMarketStall(level, chunkBox, stall);
            }
            for (TreeSpec tree : p.trees()) {
                buildBlossomingTree(level, chunkBox, tree);
            }
            for (PierSpec pier : p.piers()) {
                buildCoastalQuay(level, chunkBox, pier, random);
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
                    boolean outerEdge = p.cellAt(dx + 1, dz) == CellType.OCEAN
                            || p.cellAt(dx - 1, dz) == CellType.OCEAN
                            || p.cellAt(dx, dz + 1) == CellType.OCEAN
                            || p.cellAt(dx, dz - 1) == CellType.OCEAN;
                    if (outerEdge) {
                        BlockState cap = ((dx + dz) & 1) == 0
                                ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                : (((h & 7) == 0) ? Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState() : Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
                        setIfInside(level, chunkBox, cursor.set(wx, surfaceY + 3, wz), cap);
                    } else if ((h % 11) == 0) {
                        setIfInside(level, chunkBox, cursor.set(wx, surfaceY + 3, wz), Blocks.MOSS_CARPET.defaultBlockState());
                    }
                } else if (cell == CellType.HARBOR) {
                    BlockState dock = ((dx + dz) & 1) == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                    setIfInside(level, chunkBox, cursor.set(wx, surfaceY, wz), dock);
                    Direction uphill = findUphillDirection(p, dx, dz, surfaceY);
                    if (uphill != null) {
                        BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, uphill)
                                .setValue(StairBlock.HALF, Half.BOTTOM);
                        setIfInside(level, chunkBox, cursor.set(wx, surfaceY + 1, wz), stair);
                    }
                } else if (cell == CellType.PLAZA) {
                    double distCenter = Math.hypot(dx, dz);
                    BlockState tile;
                    if (distCenter <= p.summitRadius() + 0.5 && distCenter > p.summitRadius() - 1.0) {
                        tile = Blocks.POLISHED_ANDESITE.defaultBlockState();
                    } else {
                        tile = switch ((dx + dz) & 3) {
                            case 0 -> Blocks.SMOOTH_STONE.defaultBlockState();
                            case 1 -> Blocks.CALCITE.defaultBlockState();
                            case 2 -> Blocks.POLISHED_ANDESITE.defaultBlockState();
                            default -> Blocks.STONE_BRICKS.defaultBlockState();
                        };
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
            return (h % 2 == 0) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
        }
        if (y == surfaceY + 2) {
            return ((dx + dz) % 5 == 0) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState();
        }
        // Clean horizontal white limestone/calcite masonry courses like Carn's coastal bastions
        if (y == this.seaLevel + 3) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        }
        return switch ((h + y * 3) & 3) {
            case 0 -> Blocks.CALCITE.defaultBlockState();
            case 1 -> Blocks.POLISHED_CALCITE.defaultBlockState();
            case 2 -> Blocks.DIORITE.defaultBlockState();
            default -> ((h & 4) == 0) ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.CALCITE.defaultBlockState();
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
        int aw = p.avenueHalfWidth();
        boolean isGutter = mainAvenue && (Math.abs(dx) == aw || Math.abs(dz) == aw);

        // Luminous warm grey-ivory Carn flagstone paving with stone-brick curb
        BlockState paving;
        if (isGutter) {
            paving = (h % 5 == 0) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                    : ((h & 1) == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
        } else if (mainAvenue) {
            paving = switch (h & 3) {
                case 0 -> Blocks.SMOOTH_STONE.defaultBlockState();
                case 1 -> Blocks.STONE_BRICKS.defaultBlockState();
                case 2 -> Blocks.POLISHED_ANDESITE.defaultBlockState();
                default -> (h % 12 == 3) ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
            };
        } else {
            paving = switch (h & 3) {
                case 0 -> Blocks.STONE_BRICKS.defaultBlockState();
                case 1 -> Blocks.COBBLESTONE.defaultBlockState();
                case 2 -> Blocks.ANDESITE.defaultBlockState();
                default -> (h % 8 == 3) ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState();
            };
        }
        setIfInside(level, chunkBox, pos, paving);

        // Place uphill stairs automatically wherever an adjacent road cell steps up by 1!
        Direction uphill = findUphillDirection(p, dx, dz, surfaceY);
        if (uphill != null && !isGutter) {
            BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, uphill)
                    .setValue(StairBlock.HALF, Half.BOTTOM);
            setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz), stair);
        } else if (isGutter && !isFrontStep(dx, dz) && !isNearStreetFeature(p, dx, dz)) {
            decorateAvenueCurb(level, chunkBox, p, wx, wz, dx, dz, surfaceY, h);
        }
    }

    /**
     * Populates the furnished curb lane of Carn's wide stepped avenues with street lamps, wooden benches,
     * market spice crates, terracotta planters and mossy tufts — keeping the 5-block central staircase clear.
     */
    private void decorateAvenueCurb(
            WorldGenLevel level,
            BoundingBox chunkBox,
            MageIslandPlan p,
            int wx,
            int wz,
            int dx,
            int dz,
            int surfaceY,
            int h
    ) {
        int aw = p.avenueHalfWidth();
        boolean alongNS = Math.abs(dx) == aw && Math.abs(dz) > aw + 2;
        boolean alongEW = Math.abs(dz) == aw && Math.abs(dx) > aw + 2;
        if (!alongNS && !alongEW) {
            return;
        }
        int along = alongNS ? Math.abs(dz) : Math.abs(dx);
        if (along < (int) Math.ceil(p.summitRadius()) + 3 || along > p.baseRadius() - 5) {
            return;
        }
        // Keep ring boulevard intersections completely unobstructed
        Direction inward = alongNS
                ? (dx > 0 ? Direction.WEST : Direction.EAST)
                : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
        int backX = dx - inward.getStepX();
        int backZ = dz - inward.getStepZ();
        CellType behind = p.cellAt(backX, backZ);
        if (behind != CellType.BUILDING && behind != CellType.SHOP) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        if (p.enlarged()) {
            // Rhythmic ornate street lamp posts every 12 blocks (staggered between left & right curbs)
            int phase = ((dx > 0 || dz > 0) ? 0 : 6);
            if ((along + phase) % 12 == 0) {
                setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz), Blocks.STONE_BRICK_WALL.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, surfaceY + 2, wz), Blocks.SPRUCE_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, surfaceY + 3, wz), Blocks.SPRUCE_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, surfaceY + 4, wz), Blocks.SPRUCE_FENCE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx + inward.getStepX(), surfaceY + 4, wz + inward.getStepZ()),
                        Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                setIfInside(level, chunkBox, pos.set(wx + inward.getStepX(), surfaceY + 3, wz + inward.getStepZ()),
                        ModCompatPalette.lantern(true, h, ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState()
                                .setValue(AtelierPendantLampBlock.EXTENDED, true)));
                return;
            }
            // Curbside benches, market spice crates, flowering shrub planters & mossy stone accents
            int slot = (along + phase) % 12;
            if (slot == 4 || slot == 5) {
                if ((h & 3) != 0) {
                    BlockState fallbackBench = Blocks.SPRUCE_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, inward.getOpposite())
                            .setValue(StairBlock.HALF, Half.BOTTOM);
                    setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz),
                            ModCompatPalette.plazaBench(inward, h, fallbackBench));
                }
            } else if (slot == 8) {
                if ((h % 3) == 0) {
                    BlockState crate = ModBlocks.MARKET_SPICE_CRATE.get().defaultBlockState()
                            .setValue(MarketSpiceCrateBlock.FACING, inward)
                            .setValue(MarketSpiceCrateBlock.VARIANT, h % 3);
                    setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz),
                            ModCompatPalette.marketCrate(h, inward, crate));
                } else if ((h % 3) == 1) {
                    setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz),
                            Blocks.MOSS_BLOCK.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(wx, surfaceY + 2, wz),
                            persistentLeaves((h & 1) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
                } else {
                    setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz), Blocks.DECORATED_POT.defaultBlockState());
                }
            } else if ((h % 13) == 0) {
                setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz), Blocks.MOSS_CARPET.defaultBlockState());
            }
        } else if ((h % 17) == 0) {
            setIfInside(level, chunkBox, pos.set(wx, surfaceY + 1, wz), Blocks.MOSS_CARPET.defaultBlockState());
        }
    }

    private static boolean isNearStreetFeature(MageIslandPlan p, int dx, int dz) {
        for (ArchSpec arch : p.arches()) {
            if (Math.abs(dx - arch.dx()) <= 3 && Math.abs(dz - arch.dz()) <= 3) {
                return true;
            }
        }
        for (StallSpec stall : p.stalls()) {
            if (Math.abs(dx - stall.dx()) <= 2 && Math.abs(dz - stall.dz()) <= 2) {
                return true;
            }
        }
        for (FountainSpec fountain : p.fountains()) {
            if (Math.abs(dx - fountain.dx()) <= 2 && Math.abs(dz - fountain.dz()) <= 2) {
                return true;
            }
        }
        return false;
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
     * Iconic soaring ivory-white tapering tower at Carn's summit with sculpted relief spiral bands
     * and a luminous white pillared lantern-dome (matching Carn/v2 00:02-00:03).
     */
    private void buildCentralTower(WorldGenLevel level, BoundingBox chunkBox, MageIslandPlan p) {
        int baseY = p.summitY();
        int height = p.towerHeight();
        int domeHeight = 14;
        int rMax = p.towerRadius() + 2;
        if (this.centerX + rMax < chunkBox.minX() || this.centerX - rMax > chunkBox.maxX()
                || this.centerZ + rMax < chunkBox.minZ() || this.centerZ - rMax > chunkBox.maxZ()) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double topRadius = p.towerRadius() - TOWER_TAPER;

        for (int dy = 0; dy <= height + domeHeight; dy++) {
            int y = baseY + dy;
            boolean isCrown = dy > height;
            double radius;
            if (!isCrown) {
                double frac = dy / (double) height;
                radius = p.towerRadius() - frac * TOWER_TAPER;
                if (dy == height) {
                    radius += 0.55; // Sculpted white cornice ring below the lantern gallery
                }
            } else {
                int cdy = dy - height; // 1..domeHeight
                if (cdy <= 4) {
                    // Open pillared white lantern drum
                    radius = topRadius - 0.5;
                } else if (cdy <= 11) {
                    // Graceful rounded pure-white dome (quarter-ellipse profile)
                    double t = (cdy - 4) / 7.5;
                    radius = Math.max(0.7, (topRadius - 0.35) * Math.sqrt(Math.max(0.0, 1.0 - t * t)));
                } else {
                    // Slender finial tip
                    radius = 0.35;
                }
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
                    if (isCrown) {
                        int cdy = dy - height;
                        if (cdy > 11) {
                            if (dx == 0 && dz == 0) {
                                setIfInside(level, chunkBox, pos, cdy == domeHeight
                                        ? Blocks.LANTERN.defaultBlockState()
                                        : Blocks.END_ROD.defaultBlockState());
                            }
                        } else if (cdy <= 4) {
                            // Open luminous white lantern drum with quartz pillars & glowing inner core
                            boolean isRim = r >= radius - 1.1;
                            if (isRim) {
                                double ang = Math.atan2(dz, dx);
                                boolean isPillar = Math.abs(Math.sin(ang * 4.0)) < 0.28 || cdy == 4;
                                if (isPillar) {
                                    setIfInside(level, chunkBox, pos, cdy == 4
                                            ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                                            : Blocks.QUARTZ_PILLAR.defaultBlockState());
                                } else {
                                    setIfInside(level, chunkBox, pos, ModBlocks.ATELIER_LATTICE_GLASS.get().defaultBlockState());
                                }
                            } else if (dx == 0 && dz == 0 && cdy >= 2 && cdy <= 3) {
                                setIfInside(level, chunkBox, pos, Blocks.SEA_LANTERN.defaultBlockState());
                            } else {
                                setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                            }
                        } else {
                            // Pure ivory-white ribbed dome
                            if (r >= radius - 1.15 || cdy == 11) {
                                BlockState domeMat = (cdy == 11)
                                        ? Blocks.QUARTZ_SLAB.defaultBlockState()
                                        : (((cdy + Math.abs(dx) + Math.abs(dz)) & 1) == 0
                                        ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                                        : Blocks.CALCITE.defaultBlockState());
                                setIfInside(level, chunkBox, pos, domeMat);
                            } else {
                                setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                            }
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

                    // Vaulted entrance archway on south side (dz > 0, |dx| <= 1, dy 1..4)
                    if (dz > 0 && Math.abs(dx) <= 1 && dy >= 1 && dy <= 4) {
                        if (dy == 4 && Math.abs(dx) == 1) {
                            setIfInside(level, chunkBox, pos, Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                                    .setValue(StairBlock.FACING, dx < 0 ? Direction.WEST : Direction.EAST)
                                    .setValue(StairBlock.HALF, Half.TOP));
                        } else {
                            setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                        }
                        continue;
                    }

                    // Tall arched lancet windows on cardinal sides per storey
                    if ((dx == 0 || dz == 0) && dy < height - 2 && dy % TOWER_STOREY >= 3 && dy % TOWER_STOREY <= 5
                            && !(dy < TOWER_STOREY && dz > 0)) {
                        setIfInside(level, chunkBox, pos, ModBlocks.ATELIER_LATTICE_GLASS.get().defaultBlockState());
                        continue;
                    }

                    // Sculpted pale relief spiral ribbon wrapping gracefully up the white shaft
                    double angle = Math.atan2(dz, dx);
                    double spiralPhase = ((angle / (Math.PI * 2.0)) * 6.0 + dy * 0.24) % 6.0;
                    if (spiralPhase < 0) {
                        spiralPhase += 6.0;
                    }
                    if (dy == height) {
                        setIfInside(level, chunkBox, pos, Blocks.SMOOTH_QUARTZ.defaultBlockState());
                    } else if (dy <= 2) {
                        setIfInside(level, chunkBox, pos, ((dx + dz) & 1) == 0
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    } else if (dy >= 4 && dy <= height - 3 && spiralPhase < 0.72) {
                        setIfInside(level, chunkBox, pos, Blocks.SMOOTH_QUARTZ.defaultBlockState());
                    } else if (dy >= 4 && dy <= height - 3 && spiralPhase >= 0.72 && spiralPhase < 1.15 && (dy % 3 == 0)) {
                        setIfInside(level, chunkBox, pos, Blocks.POLISHED_ANDESITE.defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos, pickWhitePlaster(dx, y, dz, false));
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
            if (room == 3) {
                // Alchemy room: place gridded apothecary vial racks & drying herbs
                for (int i = 0; i < rim.size(); i += 4) {
                    int dx = rim.get(i)[0];
                    int dz = rim.get(i)[1];
                    Direction inward = Math.abs(dx) >= Math.abs(dz)
                            ? (dx > 0 ? Direction.WEST : Direction.EAST)
                            : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
                    placeVialRack(level, chunkBox, pos.set(this.centerX + dx, baseY + floor + 2, this.centerZ + dz),
                            inward, 3 + (i & 1), random);
                }
            }
            if (room < landings) {
                for (int corner = 0; corner < 4; corner++) {
                    setIfInside(level, chunkBox, pos.set(this.centerX + ((corner & 1) == 0 ? 2 : -2), baseY + floor + TOWER_STOREY - 1,
                            this.centerZ + ((corner & 2) == 0 ? 2 : -2)),
                            ModCompatPalette.lantern(true, room * 7 + corner, ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState()));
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
     * Packed Mediterranean Carn hillside dwelling (matching Carn/v2 00:16, 00:20, 00:31):
     * weathered limewash & exposed stone courses, stone quoins, open wooden shutters,
     * overhanging mossy slate roofs, occasional square watch-turrets, and climbing ivy.
     */
    private void buildHillsideHouse(WorldGenLevel level, BoundingBox chunkBox, BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int baseY = plot.baseY();
        int wallTopY = plot.roofBaseY();
        int houseHash = hash(plot.minX() * 17 + plot.maxZ(), plot.minZ() * 31 + plot.maxX());
        int roofVariant = houseHash % 3;
        BlockState shutterWood = ((houseHash & 1) == 0 ? Blocks.SPRUCE_TRAPDOOR : Blocks.DARK_OAK_TRAPDOOR).defaultBlockState();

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
                            ? (((wx + y + wz) & 3) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                            : (((wx + wz) % 5 == 0) ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState()))
                            : Blocks.COBBLESTONE.defaultBlockState());
                }
                // Ground floor planks
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), border
                        ? Blocks.STONE_BRICKS.defaultBlockState()
                        : Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }

        // 2. Storey floors + weathered Carn stucco & stone walls + framed windows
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
                        BlockState door = (((houseHash & 2) == 0) ? Blocks.SPRUCE_DOOR : Blocks.DARK_OAK_DOOR).defaultBlockState()
                                .setValue(DoorBlock.FACING, facing)
                                .setValue(DoorBlock.HALF, localY == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
                        setIfInside(level, chunkBox, pos, door);
                        continue;
                    }
                    if (atDoor && localY == 3) {
                        // Stone arch lintel over doorway
                        setIfInside(level, chunkBox, pos, Blocks.STONE_BRICKS.defaultBlockState());
                        continue;
                    }

                    if (onX && onZ) {
                        // Alternating rustic stone quoin corners
                        setIfInside(level, chunkBox, pos, (localY <= 3 && ((y + wx) & 1) == 0)
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : (((y & 1) == 0) ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState()));
                    } else if (y == wallTopY) {
                        // Subtle pale stone cornice under roof eaves instead of harsh dark plank belt
                        setIfInside(level, chunkBox, pos, ((wx + wz) & 1) == 0
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    } else if ((localY % 4 == 2 || localY % 4 == 3) && localY >= 2 && isWindowSlot(wx, wz, x0, z0, x1, z1)) {
                        BlockState fallbackGlass = ((houseHash & 4) == 0)
                                ? Blocks.STAINED_GLASS.gray().defaultBlockState()
                                : Blocks.STAINED_GLASS.lightGray().defaultBlockState();
                        setIfInside(level, chunkBox, pos, ModCompatPalette.framedGlass(houseHash + localY, fallbackGlass));
                    } else {
                        setIfInside(level, chunkBox, pos, pickHouseWall(wx, y, wz, localY, plot.wallVariant()));
                    }
                }
            }
        }

        // 2b. Exterior facade details facing open streets/air: open wooden shutters, sills, doorway lanterns & climbing ivy
        decorateHouseExterior(level, chunkBox, plot, x0, z0, x1, z1, baseY, wallTopY, shutterWood, houseHash);

        // 3. Overhanging mossy slate gable roof (3 muted Carn slate palettes) + occasional watch-turret
        buildGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), false, roofVariant);
        if (plot.floors() >= 3 && plot.width() >= 7 && plot.depth() >= 7 && (houseHash % 5 == 0)) {
            buildHouseWatchTurret(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, roofVariant, houseHash);
        }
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

    /**
     * Adds open wooden window shutters, stone sills, warm doorway lanterns, and ivy strictly onto open-air street faces
     * so adjacent packed buildings are never clipped.
     */
    private void decorateHouseExterior(
            WorldGenLevel level,
            BoundingBox chunkBox,
            BuildingPlot plot,
            int x0,
            int z0,
            int x1,
            int z1,
            int baseY,
            int wallTopY,
            BlockState shutterWood,
            int houseHash
    ) {
        MageIslandPlan p = getPlan();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // Check all 4 exterior wall faces
        for (Facing side : Facing.values()) {
            Direction outDir = toDirection(side);
            boolean alongZ = side.dx != 0;
            int fixed = switch (side) {
                case WEST -> x0;
                case EAST -> x1;
                case NORTH -> z0;
                case SOUTH -> z1;
            };
            int from = (alongZ ? z0 : x0) + 1;
            int to = (alongZ ? z1 : x1) - 1;

            for (int coord = from; coord <= to; coord++) {
                int wx = alongZ ? fixed : coord;
                int wz = alongZ ? coord : fixed;
                int ox = wx + side.dx;
                int oz = wz + side.dz;
                if (ox < chunkBox.minX() || ox > chunkBox.maxX() || oz < chunkBox.minZ() || oz > chunkBox.maxZ()) {
                    continue;
                }
                // Only decorate faces that open onto a street, plaza, seawall, or ocean — never into a neighbor's plot
                CellType outsideCell = p.cellAt(ox - this.centerX, oz - this.centerZ);
                if (outsideCell == CellType.BUILDING || outsideCell == CellType.SHOP || outsideCell == CellType.TOWER) {
                    continue;
                }

                // Warm lantern hanging over the front doorway under a wooden bracket
                if (!plot.annex() && wx == this.centerX + plot.doorX() && wz == this.centerZ + plot.doorZ() && side == plot.doorFacing()) {
                    setIfAir(level, chunkBox, pos.set(ox, baseY + 4, oz),
                            Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                                    .setValue(TrapDoorBlock.FACING, outDir)
                                    .setValue(TrapDoorBlock.HALF, Half.BOTTOM)
                                    .setValue(TrapDoorBlock.OPEN, false));
                    setIfAir(level, chunkBox, pos.set(ox, baseY + 3, oz),
                            ModCompatPalette.lantern(true, houseHash,
                                    Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)));
                    continue;
                }

                for (int y = baseY + 2; y < wallTopY; y++) {
                    int localY = y - baseY;
                    boolean isWinY = (localY % 4 == 2 || localY % 4 == 3);
                    if (isWinY && isWindowSlot(wx, wz, x0, z0, x1, z1)) {
                        // Place open wooden shutters on the solid wall blocks directly flanking the window
                        for (int delta : new int[]{-1, 1}) {
                            int sx = ox + (alongZ ? 0 : delta);
                            int sz = oz + (alongZ ? delta : 0);
                            int wallCoord = coord + delta;
                            if (wallCoord <= from - 1 || wallCoord >= to + 1) {
                                continue;
                            }
                            if (isWindowSlot(alongZ ? fixed : wallCoord, alongZ ? wallCoord : fixed, x0, z0, x1, z1)) {
                                continue;
                            }
                            if (sx == this.centerX + plot.doorX() + side.dx && sz == this.centerZ + plot.doorZ() + side.dz && localY <= 2) {
                                continue;
                            }
                            BlockState fallbackShutter = shutterWood
                                    .setValue(TrapDoorBlock.FACING, outDir)
                                    .setValue(TrapDoorBlock.OPEN, true);
                            setIfAir(level, chunkBox, pos.set(sx, y, sz),
                                    ModCompatPalette.shutter(outDir, houseHash + delta, fallbackShutter));
                        }
                        // Window sill / flower box beneath upper-floor windows
                        if (localY % 4 == 2 && localY >= 6) {
                            BlockState fallbackSill = Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                                    .setValue(TrapDoorBlock.FACING, outDir)
                                    .setValue(TrapDoorBlock.HALF, Half.TOP)
                                    .setValue(TrapDoorBlock.OPEN, false);
                            setIfAir(level, chunkBox, pos.set(ox, y - 1, oz),
                                    ModCompatPalette.flowerPlanter(outDir, houseHash + coord, fallbackSill));
                        }
                    }
                }

                // Climbing ivy draping down select lower stone walls (Carn/v2 00:16, 00:31)
                int vh = hash(wx * 13 + houseHash, wz * 19);
                if ((vh % 9) == 0 && !(wx == this.centerX + plot.doorX() && wz == this.centerZ + plot.doorZ())) {
                    int vineTop = Math.min(wallTopY - 1, baseY + 3 + (vh % 5));
                    BlockState vine = vineClingingTo(outDir.getOpposite());
                    for (int vy = baseY + 1; vy <= vineTop; vy++) {
                        setIfAir(level, chunkBox, pos.set(ox, vy, oz), vine);
                    }
                }
            }
        }
    }

    /**
     * Charming 3x3 pale plastered watch-turret / dovecote peeking above select taller Carn roofs (v2 00:16).
     */
    private void buildHouseWatchTurret(
            WorldGenLevel level,
            BoundingBox chunkBox,
            int x0,
            int z0,
            int x1,
            int z1,
            int roofY,
            int roofVariant,
            int houseHash
    ) {
        int tx0 = ((houseHash & 1) == 0) ? x0 + 1 : x1 - 3;
        int tz0 = ((houseHash & 2) == 0) ? z0 + 1 : z1 - 3;
        int tx1 = tx0 + 2;
        int tz1 = tz0 + 2;
        if (tx1 + 1 < chunkBox.minX() || tx0 - 1 > chunkBox.maxX() || tz1 + 1 < chunkBox.minZ() || tz0 - 1 > chunkBox.maxZ()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int topY = roofY + 5;
        for (int y = roofY; y <= topY; y++) {
            for (int wx = tx0; wx <= tx1; wx++) {
                for (int wz = tz0; wz <= tz1; wz++) {
                    boolean edge = wx == tx0 || wx == tx1 || wz == tz0 || wz == tz1;
                    boolean corner = (wx == tx0 || wx == tx1) && (wz == tz0 || wz == tz1);
                    if (!edge) {
                        setIfInside(level, chunkBox, pos.set(wx, y, wz), y == topY
                                ? Blocks.LANTERN.defaultBlockState()
                                : Blocks.AIR.defaultBlockState());
                    } else if (y == topY - 1 && !corner) {
                        setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.STAINED_GLASS.gray().defaultBlockState());
                    } else if (corner) {
                        setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.STONE_BRICKS.defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos.set(wx, y, wz), pickWhitePlaster(wx, y, wz, false));
                    }
                }
            }
        }
        // Steep little pyramid slate cap
        BlockState capSlab = pickRoofSlab(roofVariant, 0);
        for (int wx = tx0; wx <= tx1; wx++) {
            for (int wz = tz0; wz <= tz1; wz++) {
                if (wx == tx0 + 1 && wz == tz0 + 1) {
                    setIfInside(level, chunkBox, pos.set(wx, topY + 1, wz), Blocks.DEEPSLATE_TILES.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(wx, topY + 2, wz), capSlab);
                } else {
                    Direction face = (wx == tx0) ? Direction.EAST : (wx == tx1 ? Direction.WEST : (wz == tz0 ? Direction.SOUTH : Direction.NORTH));
                    setIfInside(level, chunkBox, pos.set(wx, topY + 1, wz), pickRoofStair(roofVariant, wx + wz, face, Half.BOTTOM));
                }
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
     * Grand 15x15 3-Story Starry Silverwood Shop (faithful to Carn/v1 — Nolnoa's Silverwood Shop) + Underground Vault:
     * - Offset gnarled living Silverwood tree rising from a curved mossy stone hearth through all 3 floors into the skylight.
     * - True tight wooden spiral staircase wrapping directly around the Silverwood trunk with a lantern hanging from a branch.
     * - Floor 1: Spacious sunlit shop hall, moon-carved apothecary bookcase wall, drawer counter with inkwells & flasks,
     *   wall-mounted quill/wand display racks, rare botanical planters, and the Atelier Merchant.
     * - Basement Archive Vault (Sous-sol, baseY-6..baseY-1): Sealed emerald-teal room with stone brick archway,
     *   overflowing bookshelves & step ladder, pale sandstone apothecary drawers, pastel pigment jars, hanging glass terrarium & 2 chests.
     * - Floor 2: Open L-shaped alchemy & herbarium mezzanine overlooking the tree and ground hall.
     * - Floor 3: Wide sunlit mansard craft workshop under the circular-lattice sloped glass skylight, central craftsman's workbench,
     *   potted Silverwood cutting, master's study alcove, and rare loot chest.
     */
    private void buildStarryShop(WorldGenLevel level, BoundingBox chunkBox, BuildingPlot plot, RandomSource random) {
        int x0 = this.centerX + plot.minX();
        int z0 = this.centerZ + plot.minZ();
        int x1 = this.centerX + plot.maxX();
        int z1 = this.centerZ + plot.maxZ();
        int baseY = plot.baseY();
        int floorH = 5;
        int wallTopY = baseY + floorH * 3;
        int basementFloorY = baseY - 6;
        int cx = this.centerX + plot.midX();
        int cz = this.centerZ + plot.midZ();

        // Offset living Silverwood tree cleanly away from the main apothecary counter & basement stairwell (Carn/v1!)
        boolean eastDoor = (plot.doorFacing() == Facing.EAST);
        int tx = eastDoor ? (cx + 1) : (cx - 1);
        int tz = cz + 2;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // =========================================================================
        // 1. SEALED BASEMENT STORAGE VAULT (Sous-sol) + GROUND FLOOR
        // =========================================================================
        BlockState tealPlaster = Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
        BlockState emeraldAccent = Blocks.DARK_PRISMARINE.defaultBlockState();
        BlockState warpedTrim = Blocks.WARPED_PLANKS.defaultBlockState();

        for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
            for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                boolean border = (wx == x0 || wx == x1 || wz == z0 || wz == z1);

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

                // Basement interior & emerald-teal plastered perimeter
                for (int y = basementFloorY + 1; y <= baseY - 1; y++) {
                    pos.set(wx, y, wz);
                    if (border) {
                        boolean corner = (wx == x0 || wx == x1) && (wz == z0 || wz == z1);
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
                        setIfInside(level, chunkBox, pos, wallMat);
                    } else {
                        setIfInside(level, chunkBox, pos, Blocks.AIR.defaultBlockState());
                    }
                }

                // Ground Floor (baseY): Warm stone-tiled hall + offset circular mossy Silverwood hearth
                double distTree = Math.hypot(wx - tx, wz - tz);
                BlockState floorBlock;
                if (border) {
                    floorBlock = Blocks.STONE_BRICKS.defaultBlockState();
                } else if (distTree <= 2.35) {
                    floorBlock = Blocks.MOSS_BLOCK.defaultBlockState();
                } else if (distTree <= 3.15) {
                    floorBlock = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                } else {
                    floorBlock = ((wx + wz) & 1) == 0
                            ? Blocks.SMOOTH_STONE.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState();
                }
                setIfInside(level, chunkBox, pos.set(wx, baseY, wz), floorBlock);
            }
        }

        // =========================================================================
        // 2. THREE GRAND 5-BLOCK-TALL STORIES + SPACIOUS MEZZANINE & MANSARD ATTIC
        // =========================================================================
        for (int y = baseY + 1; y <= wallTopY; y++) {
            int ly = y - baseY;
            boolean isFloor2Deck = (ly == floorH);
            boolean isFloor3Deck = (ly == floorH * 2);
            int floorLocalY = ((ly - 1) % floorH) + 1;

            for (int wx = Math.max(x0, chunkBox.minX()); wx <= Math.min(x1, chunkBox.maxX()); wx++) {
                for (int wz = Math.max(z0, chunkBox.minZ()); wz <= Math.min(z1, chunkBox.maxZ()); wz++) {
                    boolean onX = (wx == x0 || wx == x1);
                    boolean onZ = (wz == z0 || wz == z1);
                    pos.set(wx, y, wz);

                    if (!onX && !onZ) {
                        boolean inTreeWell = Math.abs(wx - tx) <= 2 && Math.abs(wz - tz) <= 2;
                        if ((isFloor2Deck || isFloor3Deck) && !inTreeWell) {
                            BlockState deck = ((wx + wz) & 1) == 0
                                    ? ModBlocks.SILVERWOOD_PLANKS.get().defaultBlockState()
                                    : Blocks.SPRUCE_PLANKS.defaultBlockState();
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
                            setIfInside(level, chunkBox, pos, ModBlocks.ATELIER_LATTICE_GLASS.get().defaultBlockState());
                        }
                        continue;
                    }

                    if (onX && onZ) {
                        setIfInside(level, chunkBox, pos, ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState());
                    } else if (ly == floorH || ly == floorH * 2 || y == wallTopY) {
                        setIfInside(level, chunkBox, pos, (y == wallTopY)
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    } else if (floorLocalY >= 2 && floorLocalY <= 4 && isShopTallWindow(wx, wz, x0, z0, x1, z1, cx, cz)) {
                        setIfInside(level, chunkBox, pos, ModBlocks.ATELIER_LATTICE_GLASS.get().defaultBlockState());
                    } else {
                        setIfInside(level, chunkBox, pos, pickHouseWall(wx, y, wz, ly, 0));
                    }
                }
            }
        }

        // Open wooden shutters flanking the Starry Shop's exterior windows
        for (Facing side : Facing.values()) {
            Direction outDir = toDirection(side);
            boolean alongZ = side.dx != 0;
            int fixed = switch (side) {
                case WEST -> x0;
                case EAST -> x1;
                case NORTH -> z0;
                case SOUTH -> z1;
            };
            int from = (alongZ ? z0 : x0) + 1;
            int to = (alongZ ? z1 : x1) - 1;
            for (int c = from; c <= to; c++) {
                int wx = alongZ ? fixed : c;
                int wz = alongZ ? c : fixed;
                int ox = wx + side.dx;
                int oz = wz + side.dz;
                CellType outCell = getPlan().cellAt(ox - this.centerX, oz - this.centerZ);
                if (outCell == CellType.BUILDING || outCell == CellType.SHOP || outCell == CellType.TOWER) {
                    continue;
                }
                if (isShopTallWindow(wx, wz, x0, z0, x1, z1, cx, cz)) {
                    for (int story = 0; story < 3; story++) {
                        int sy = baseY + story * floorH + 2;
                        for (int dy = 0; dy <= 2; dy++) {
                            if (c == from + 1 || c == to - 1) {
                                int delta = (c == from + 1) ? -1 : 1;
                                BlockState shopShutter = Blocks.DARK_OAK_TRAPDOOR.defaultBlockState()
                                        .setValue(TrapDoorBlock.FACING, outDir)
                                        .setValue(TrapDoorBlock.OPEN, true);
                                setIfAir(level, chunkBox, pos.set(ox + (alongZ ? 0 : delta), sy + dy, oz + (alongZ ? delta : 0)),
                                        ModCompatPalette.shutter(outDir, c + story, shopShutter));
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 3. TALL GABLE ROOF WITH MASSIVE CIRCULAR-LATTICE SLANTED GLASS SKYLIGHTS (Carn/v1 00:35)
        // =========================================================================
        buildGableRoof(level, chunkBox, x0, z0, x1, z1, wallTopY + 1, plot.roofRidgeX(), true, 0);

        // =========================================================================
        // 4. LIVING GNARLED SILVERWOOD TREE AT (tx, tz) RISING INTO THE SKYLIGHT
        // =========================================================================
        BlockState logY = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState logX = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState logZ = ModBlocks.SILVERWOOD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState leaves = ModBlocks.SILVERWOOD_LEAVES.get().defaultBlockState();

        // Sprawling surface roots hugging the curved moss hearth
        for (int rdx = -2; rdx <= 2; rdx++) {
            for (int rdz = -2; rdz <= 2; rdz++) {
                int distSq = rdx * rdx + rdz * rdz;
                if (distSq <= 1) {
                    setIfInside(level, chunkBox, pos.set(tx + rdx, baseY + 1, tz + rdz), logY);
                    if (distSq == 0) {
                        setIfInside(level, chunkBox, pos.set(tx, baseY + 2, tz), logY);
                    }
                } else if (distSq == 4) {
                    setIfInside(level, chunkBox, pos.set(tx + rdx, baseY + 1, tz + rdz),
                            Math.abs(rdx) >= Math.abs(rdz) ? logX : logZ);
                }
            }
        }
        // Sculpted twisting Silverwood trunk rising smoothly through Floors 1, 2 & Mansard Attic (y+2 .. y+16)
        for (int dy = 2; dy <= 16; dy++) {
            int twistX = (dy >= 4 && dy <= 9) ? 1 : (dy >= 12 ? -1 : 0);
            int twistZ = (dy >= 6 && dy <= 11) ? -1 : (dy >= 13 ? 1 : 0);
            setIfInside(level, chunkBox, pos.set(tx, baseY + dy, tz), logY);
            if (dy <= 14) {
                setIfInside(level, chunkBox, pos.set(tx + twistX, baseY + dy, tz), logY);
            }
            if (dy >= 5 && dy <= 13) {
                setIfInside(level, chunkBox, pos.set(tx, baseY + dy, tz + twistZ), logY);
            }
        }
        // Sweeping Silverwood canopy limbs & luminous silver foliage spreading under the mansard skylight
        int[][] limbs = {
                {-1, 14, 0, 1}, {-2, 15, 0, 1}, {-3, 16, 0, 1}, {-4, 16, -1, 1},
                {1, 14, 0, 1}, {2, 15, 0, 1}, {3, 16, 0, 1},
                {0, 14, -1, 0}, {0, 15, -2, 0}, {0, 16, -3, 0}, {-1, 16, -4, 0},
                {0, 14, 1, 0}, {0, 15, 2, 0}, {0, 16, 3, 0}
        };
        for (int[] limb : limbs) {
            int lx = tx + limb[0];
            int lz = tz + limb[2];
            if (lx > x0 && lx < x1 && lz > z0 && lz < z1) {
                setIfInside(level, chunkBox, pos.set(lx, baseY + limb[1], lz), limb[3] == 1 ? logX : logZ);
            }
        }
        for (int dy = 15; dy <= 19; dy++) {
            int rad = (dy <= 17) ? 5 : 4;
            for (int ldx = -rad; ldx <= rad; ldx++) {
                for (int ldz = -rad; ldz <= rad; ldz++) {
                    int wx = tx + ldx;
                    int wz = tz + ldz;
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
        // Harvestable Silverwood branches hanging in the sunlit skylight canopy!
        setIfInside(level, chunkBox, pos.set(tx - 2, baseY + 14, tz - 1), ModBlocks.SILVERWOOD_BRANCH_MATURE.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));
        setIfInside(level, chunkBox, pos.set(tx + 2, baseY + 14, tz - 1), ModBlocks.SILVERWOOD_BRANCH_MATURE.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));
        setIfInside(level, chunkBox, pos.set(tx - 1, baseY + 14, tz - 3), ModBlocks.SILVERWOOD_BRANCH_YOUNG.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));
        setIfInside(level, chunkBox, pos.set(tx + 1, baseY + 14, tz + 2), ModBlocks.SILVERWOOD_BRANCH_YOUNG.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.DOWN));

        // =========================================================================
        // 5. CUSTOM SPIRAL STAIRCASE WRAPPING AROUND THE SILVERWOOD TRUNK (Carn/v1 00:03, 00:16)
        // =========================================================================
        int[][] spiralRing = {
                {-2, -1}, {-2, -2}, {-1, -2}, {0, -2}, {1, -2}, {2, -2}, {2, -1}, {2, 0},
                {2, 1}, {2, 2}, {1, 2}, {0, 2}, {-1, 2}, {-2, 2}, {-2, 1}, {-2, 0}
        };
        Direction[] spiralFacing = {
                Direction.NORTH, Direction.NORTH, Direction.EAST, Direction.EAST,
                Direction.EAST, Direction.EAST, Direction.SOUTH, Direction.SOUTH,
                Direction.SOUTH, Direction.SOUTH, Direction.WEST, Direction.WEST,
                Direction.WEST, Direction.WEST, Direction.NORTH, Direction.NORTH
        };
        // 20 smooth custom spiral steps with outer turned railings climb 10 full blocks cleanly
        // (Floor 1 -> Floor 2 -> Mansard Attic Floor 3)
        for (int step = 0; step < floorH * 4; step++) {
            int ringIdx = step % spiralRing.length;
            int[] cell = spiralRing[ringIdx];
            int sx = tx + cell[0];
            int sy = baseY + 1 + (step / 2);
            int sz = tz + cell[1];
            Half half = (step & 1) == 0 ? Half.BOTTOM : Half.TOP;
            boolean isCorner = (ringIdx == 1 || ringIdx == 5 || ringIdx == 9 || ringIdx == 13);
            boolean isEntryOrLanding = (step == 0 || step == 9 || step == 19);
            BlockState bare = ModBlocks.SILVERWOOD_SPIRAL_STAIR.get().defaultBlockState()
                    .setValue(SilverwoodSpiralStairBlock.FACING, spiralFacing[ringIdx])
                    .setValue(SilverwoodSpiralStairBlock.HALF, half);
            BlockState railed = !isEntryOrLanding ? SilverwoodSpiralStairBlock.climbing(bare, isCorner)
                    // Out to the south from the first landing, to the north from the last one: nobody falls off its east side
                    : step > 0 ? bare.setValue(SilverwoodSpiralStairBlock.RAILINGS.get(Direction.EAST), SilverwoodSpiralStairBlock.Railing.FLAT) : bare;
            setIfInside(level, chunkBox, pos.set(sx, sy, sz), railed);
            // Generous 3-block headroom above every spiral step
            for (int clear = 1; clear <= 3; clear++) {
                if (baseY + 1 + (step / 2) + clear < wallTopY) {
                    setIfInside(level, chunkBox, pos.set(sx, sy + clear, sz), Blocks.AIR.defaultBlockState());
                }
            }
        }
        // Iconic gnarled Silverwood branch reaching above the low foot of the spiral staircase with a pendant lamp (Carn/v1 00:03!)
        // Placed on the west/low side of the ring (step 1 is at baseY+1, giving 3 full blocks of headroom underneath).
        setIfInside(level, chunkBox, pos.set(tx - 1, baseY + 4, tz - 1), logX);
        setIfInside(level, chunkBox, pos.set(tx - 2, baseY + 4, tz - 2), logX);
        setIfAir(level, chunkBox, pos.set(tx - 3, baseY + 4, tz - 2), logX);
        setIfAir(level, chunkBox, pos.set(tx - 3, baseY + 3, tz - 2),
                ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState());
        // Protective dark-oak railings around the compact 5x5 tree stairwell on Floor 2 & Floor 3 (with entry openings!)
        for (int deckIdx = 0; deckIdx < 2; deckIdx++) {
            int railY = baseY + floorH * (deckIdx + 1) + 1;
            int exitStep = (deckIdx == 0) ? 9 : 19;
            int[] exitCell = spiralRing[exitStep % spiralRing.length];
            for (int d = -3; d <= 3; d++) {
                int[][] rimPts = {{tx + d, tz - 3}, {tx + d, tz + 3}, {tx - 3, tz + d}, {tx + 3, tz + d}};
                for (int[] rp : rimPts) {
                    if (rp[0] <= x0 || rp[0] >= x1 || rp[1] <= z0 || rp[1] >= z1) {
                        continue;
                    }
                    // Keep the landing exit wide open (2-block opening beside exitCell)
                    boolean besideRailing = deckIdx == 0 && rp[0] == tx + 3 && rp[1] < tz + 3;
                    if (!besideRailing && Math.abs(rp[0] - (tx + exitCell[0])) <= 1 && Math.abs(rp[1] - (tz + exitCell[1])) <= 1) {
                        continue;
                    }
                    setIfInside(level, chunkBox, pos.set(rp[0], railY, rp[1]), Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            }
        }

        // =========================================================================
        // 6. FLOOR 1 GRAND HALL FURNISHING (Carn/v1 00:10, 00:16, 00:67: Apothecary, Wand Racks & Counter)
        // =========================================================================
        BlockState darkSlabTop = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState darkBarrel = Blocks.BARREL.defaultBlockState();

        int cabWallX = eastDoor ? (x0 + 1) : (x1 - 1);
        int counterX = eastDoor ? (x0 + 2) : (x1 - 2);
        int merchantX = eastDoor ? (x0 + 3) : (x1 - 3);
        Direction cabFacing = eastDoor ? Direction.EAST : Direction.WEST;

        // Towering gridded apothecary vial cabinet & bookcase flanked by tall sunlit windows (Carn/v1 00:16!)
        for (int wz = cz - 2; wz <= cz + 2; wz++) {
            setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 1, wz), darkBarrel);
            if (wz == cz) {
                placeBookShelf(level, chunkBox, pos.set(cabWallX, baseY + 2, wz), stockedShelf(cabFacing, hash(cabWallX, wz + 2)), 0.0F, random);
                setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 3, wz), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                placeVialRack(level, chunkBox, pos.set(cabWallX, baseY + 4, wz), cabFacing, 4, random);
            } else {
                placeVialRack(level, chunkBox, pos.set(cabWallX, baseY + 2, wz), cabFacing, 3 + (wz & 1), random);
                placeVialRack(level, chunkBox, pos.set(cabWallX, baseY + 3, wz), cabFacing, 2 + Math.abs(wz - cz), random);
                placeBookShelf(level, chunkBox, pos.set(cabWallX, baseY + 4, wz), stockedShelf(cabFacing, hash(cabWallX, wz + 4)), 0.0F, random);
            }
        }
        // Long wooden drawer counter in front of the apothecary cabinet
        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            setIfInside(level, chunkBox, pos.set(counterX, baseY + 1, wz), (wz % 2 == 0) ? darkBarrel : darkSlabTop);
        }
        // Top the main counter with Inkwells, Evaporation Flask & colorful ink-bottle / compat apothecary jars
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz - 3), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz - 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 3));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz + 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz + 3), ModBlocks.EVAPORATION_FLASK.get().defaultBlockState().setValue(EvaporationFlaskBlock.STAGE, 6));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz - 4),
                ModCompatPalette.apothecaryJar(cz - 4, candleCluster(Blocks.DYED_CANDLE.lightBlue(), 3)));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz),
                ModCompatPalette.apothecaryJar(cz, candleCluster(Blocks.DYED_CANDLE.purple(), 4)));
        setIfInside(level, chunkBox, pos.set(counterX, baseY + 2, cz + 4),
                ModCompatPalette.apothecaryJar(cz + 4, candleCluster(Blocks.DYED_CANDLE.yellow(), 3)));
        placeLootChest(level, chunkBox, cabWallX, baseY + 1, cz, cabFacing, SHOP_LOOT, random);
        setIfInside(level, chunkBox, pos.set(cabWallX, baseY + 2, cz), InteriorBlocks.of(Part.POT_PLANT, cabFacing, cz));

        // North & South wall-mounted Silverwood pen display racks & gridded vial racks (Carn/v1 00:10, 00:67!)
        int stairX = eastDoor ? (x1 - 2) : (x0 + 2);
        int railX = eastDoor ? (x1 - 3) : (x0 + 3);
        for (int wx = x0 + 3; wx <= x1 - 3; wx++) {
            if (Math.abs(wx - cx) <= 1) {
                continue;
            }
            // Keep the top entrance to the basement stairwell completely clear of barrels/racks
            if (wx != railX && wx != stairX) {
                setIfInside(level, chunkBox, pos.set(wx, baseY + 1, z0 + 1), darkBarrel);
                if ((wx & 1) == 0) {
                    placeVialRack(level, chunkBox, pos.set(wx, baseY + 2, z0 + 1), Direction.SOUTH, 3 + (wx & 1), random);
                } else {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + 2, z0 + 1),
                            ModBlocks.PEN_DISPLAY_RACK.get().defaultBlockState()
                                    .setValue(PenDisplayRackBlock.FACING, Direction.SOUTH));
                }
                setIfInside(level, chunkBox, pos.set(wx, baseY + 3, z0 + 1),
                        ModBlocks.PEN_DISPLAY_RACK.get().defaultBlockState()
                                .setValue(PenDisplayRackBlock.FACING, Direction.SOUTH));
            }
            if (Math.abs(wx - tx) > 2) {
                setIfInside(level, chunkBox, pos.set(wx, baseY + 1, z1 - 1), darkBarrel);
                if ((wx & 1) == 0) {
                    placeVialRack(level, chunkBox, pos.set(wx, baseY + 2, z1 - 1), Direction.NORTH, 4, random);
                } else {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + 2, z1 - 1),
                            ModBlocks.PEN_DISPLAY_RACK.get().defaultBlockState()
                                    .setValue(PenDisplayRackBlock.FACING, Direction.NORTH));
                }
            }
        }
        setIfInside(level, chunkBox, pos.set(x0 + 4, baseY + 4, z0 + 1), ModBlocks.DRIED_HERB_BUNDLE.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 4, baseY + 4, z0 + 1), ModBlocks.DRIED_HERB_BUNDLE.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(merchantX, baseY + 1, cz - 4), Blocks.DECORATED_POT.defaultBlockState());

        // Mossy rare-plant showcase planters
        placePlanterBox(level, chunkBox, merchantX, baseY + 1, z0 + 2, ModBlocks.TRANQUILEAF.get().defaultBlockState());
        placePlanterBox(level, chunkBox, merchantX, baseY + 1, z1 - 2, ModBlocks.SLEEPING_WILLOW.get().defaultBlockState());
        placePlanterBox(level, chunkBox, eastDoor ? (x1 - 2) : (x0 + 2), baseY + 1, z1 - 2, ModBlocks.AZUREMOON_FLOWER.get().defaultBlockState());

        // Warm flared bronze pendant lamps across the high 5-block hall ceiling
        for (int[] lp : new int[][]{{x0 + 3, z0 + 3}, {x1 - 3, z0 + 3}, {x0 + 3, z1 - 3}, {x1 - 3, z1 - 3}}) {
            if (Math.abs(lp[0] - tx) > 2 || Math.abs(lp[1] - tz) > 2) {
                setIfInside(level, chunkBox, pos.set(lp[0], baseY + 4, lp[1]),
                        ModCompatPalette.lantern(true, lp[0] + lp[1], ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState()));
            }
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
        // Mirror ALL basement X coordinates cleanly with eastDoor so the stairs (d=2) ALWAYS
        // descend inside the enclosed stairwell (d=1..3), separated by the arched partition
        // wall (d=4) from the main cellar archive room (d=5..13).
        java.util.function.IntUnaryOperator bx = d -> eastDoor ? (x1 - d) : (x0 + d);
        Direction vaultInward = eastDoor ? Direction.EAST : Direction.WEST;

        // Clear unobstructed ground-floor landing at the top of the stairs (z0 + 1)
        for (int clearY = baseY + 1; clearY <= baseY + 3; clearY++) {
            setIfInside(level, chunkBox, pos.set(stairX, clearY, z0 + 1), Blocks.AIR.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(railX, clearY, z0 + 1), Blocks.AIR.defaultBlockState());
        }
        for (int step = 0; step < 6; step++) {
            int wz = z0 + 2 + step;
            int stepY = baseY - step;
            for (int clearY = stepY + 1; clearY <= baseY + 3; clearY++) {
                setIfInside(level, chunkBox, pos.set(stairX, clearY, wz), Blocks.AIR.defaultBlockState());
            }
            BlockState stepStair = Blocks.DARK_OAK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.NORTH)
                    .setValue(StairBlock.HALF, Half.BOTTOM);
            setIfInside(level, chunkBox, pos.set(stairX, stepY, wz), stepStair);
        }
        setIfInside(level, chunkBox, pos.set(stairX, baseY, z0 + 6), Blocks.STONE_BRICKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(stairX, baseY, z0 + 7), Blocks.POLISHED_ANDESITE.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(stairX, baseY + 1, z0 + 6), Blocks.DARK_OAK_FENCE.defaultBlockState());
        for (int wz = z0 + 2; wz <= z0 + 6; wz++) {
            setIfInside(level, chunkBox, pos.set(railX, baseY + 1, wz), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }

        // =========================================================================
        // 8. BASEMENT ARCHIVE & STORAGE VAULT FURNISHING (Fully mirrored with eastDoor)
        // =========================================================================
        int partitionX = bx.applyAsInt(4);
        for (int wz = z0 + 1; wz <= z1 - 1; wz++) {
            for (int y = basementFloorY + 1; y <= baseY - 1; y++) {
                int relY = y - basementFloorY;
                boolean inArchOpening = (wz >= cz - 1 && wz <= cz + 1 && relY <= 3)
                        || (wz == cz && relY == 4);
                boolean inStairClear = (wz >= z0 + 6 && wz <= z0 + 9 && relY <= 3);
                if (inArchOpening || inStairClear) {
                    setIfInside(level, chunkBox, pos.set(partitionX, y, wz), Blocks.AIR.defaultBlockState());
                } else if (Math.abs(wz - cz) == 2 || relY == 4) {
                    setIfInside(level, chunkBox, pos.set(partitionX, y, wz), Blocks.STONE_BRICKS.defaultBlockState());
                } else {
                    setIfInside(level, chunkBox, pos.set(partitionX, y, wz), tealPlaster);
                }
            }
        }

        // South wall archive bookshelves (d = 5..12) + library ladder (d = 9)
        for (int d = 5; d <= 12; d++) {
            int wx = bx.applyAsInt(d);
            for (int y = basementFloorY + 1; y <= baseY - 2; y++) {
                if ((wx + y) % 3 == 0) {
                    placeBookShelf(level, chunkBox, pos.set(wx, y, z1 - 1), stockedShelf(Direction.NORTH, hash(wx, y)), 0.0F, random);
                } else {
                    setIfInside(level, chunkBox, pos.set(wx, y, z1 - 1), Blocks.BOOKSHELF.defaultBlockState());
                }
            }
        }
        int ladderX = bx.applyAsInt(9);
        for (int y = basementFloorY + 1; y <= baseY - 2; y++) {
            setIfInside(level, chunkBox, pos.set(ladderX, y, z1 - 2),
                    Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }

        // North wall sandstone botanical display alcove (d = 5..7)
        for (int d = 5; d <= 7; d++) {
            int wx = bx.applyAsInt(d);
            for (int y = basementFloorY + 1; y <= basementFloorY + 2; y++) {
                setIfInside(level, chunkBox, pos.set(wx, y, z0 + 1), Blocks.CHISELED_SANDSTONE.defaultBlockState());
                setIfInside(level, chunkBox, pos.set(wx, y, z0 + 2), Blocks.BIRCH_TRAPDOOR.defaultBlockState()
                        .setValue(TrapDoorBlock.FACING, Direction.SOUTH)
                        .setValue(TrapDoorBlock.OPEN, true));
            }
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 3, z0 + 1), Blocks.MOSS_BLOCK.defaultBlockState());
        }
        setIfInside(level, chunkBox, pos.set(bx.applyAsInt(5), basementFloorY + 4, z0 + 1), ModBlocks.MILLFLOWER.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bx.applyAsInt(6), basementFloorY + 4, z0 + 1), ModBlocks.AZUREMOON_FLOWER.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bx.applyAsInt(7), basementFloorY + 4, z0 + 1), ModBlocks.DIADEM_HERB.get().defaultBlockState());

        // North wall apothecary pigment jars & vial racks (d = 8..12)
        Block[] pastelJars = {
                Blocks.DYED_CANDLE.pink(),
                Blocks.DYED_CANDLE.purple(),
                Blocks.DYED_CANDLE.lightBlue(),
                Blocks.DYED_CANDLE.lime(),
                Blocks.DYED_CANDLE.yellow(),
                Blocks.DYED_CANDLE.magenta()
        };
        for (int d = 8; d <= 12; d++) {
            int wx = bx.applyAsInt(d);
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 1, z0 + 1), darkBarrel);
            setIfInside(level, chunkBox, pos.set(wx, basementFloorY + 2, z0 + 1),
                    ModCompatPalette.apothecaryJar(wx, candleCluster(pastelJars[d % pastelJars.length], 4)));
            placeVialRack(level, chunkBox, pos.set(wx, basementFloorY + 3, z0 + 1), Direction.SOUTH, 3 + (d & 1), random);
        }

        // Far vault wall shelves (d = 13) & loot chests + archive desk (d = 12)
        int vaultWallX = bx.applyAsInt(13);
        int vaultChestX = bx.applyAsInt(12);
        for (int wz = z0 + 2; wz <= z1 - 2; wz++) {
            setIfInside(level, chunkBox, pos.set(vaultWallX, basementFloorY + 1, wz), darkBarrel);
            if ((wz & 1) == 0) {
                placeVialRack(level, chunkBox, pos.set(vaultWallX, basementFloorY + 2, wz), vaultInward, 4, random);
            } else {
                placeBookShelf(level, chunkBox, pos.set(vaultWallX, basementFloorY + 2, wz), stockedShelf(vaultInward, hash(vaultWallX, wz)), 0.0F, random);
            }
            setIfInside(level, chunkBox, pos.set(vaultWallX, basementFloorY + 3, wz), Blocks.BOOKSHELF.defaultBlockState());
        }
        placeLootChest(level, chunkBox, vaultChestX, basementFloorY + 1, cz - 2, vaultInward, SHOP_BASEMENT_LOOT, random);
        placeLootChest(level, chunkBox, vaultChestX, basementFloorY + 1, cz + 2, vaultInward, SHOP_BASEMENT_LOOT, random);
        setIfInside(level, chunkBox, pos.set(vaultChestX, basementFloorY + 1, cz), darkSlabTop);
        setIfInside(level, chunkBox, pos.set(vaultChestX, basementFloorY + 2, cz),
                ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));

        // Central glowing terrarium chandelier (d = 9) & warm ceiling lanterns
        int bowlX = bx.applyAsInt(9);
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 1, cz), Blocks.IRON_CHAIN.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz), Blocks.SEA_LANTERN.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX - 1, baseY - 2, cz), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX + 1, baseY - 2, cz), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz - 1), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 2, cz + 1), Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(bowlX, baseY - 3, cz), darkSlabTop);
        setIfInside(level, chunkBox, pos.set(bx.applyAsInt(2), baseY - 1, z1 - 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(bx.applyAsInt(11), baseY - 1, z0 + 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        setIfInside(level, chunkBox, pos.set(bx.applyAsInt(11), baseY - 1, z1 - 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // =========================================================================
        // 9. FLOOR 2 FURNISHING (Open L-Shaped Alchemy Mezzanine & Herbarium)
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
        setIfInside(level, chunkBox, pos.set(x1 - 2, f2Y, z0 + 1), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz - 3), Blocks.BREWING_STAND.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz - 2), Blocks.CRAFTING_TABLE.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 1, f2Y, cz - 1), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        placeLootChest(level, chunkBox, x1 - 1, f2Y, z0 + 2, Direction.WEST, SHOP_LOOT, random);

        for (int wx : new int[]{x0 + 4, x0 + 5, x1 - 5, x1 - 4}) {
            placeVialRack(level, chunkBox, pos.set(wx, f2Y, z0 + 1), Direction.SOUTH, 3 + (wx & 1), random);
            setIfInside(level, chunkBox, pos.set(wx, f2Y + 1, z0 + 1),
                    ModCompatPalette.apothecaryJar(wx, Blocks.DECORATED_POT.defaultBlockState()));
        }
        placePlanterBox(level, chunkBox, x0 + 1, f2Y, cz - 2, ModBlocks.BLAZE_BEAN.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x0 + 1, f2Y, cz + 2, ModBlocks.SEABRIAR.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x0 + 2, f2Y, z1 - 1, ModBlocks.WILLOWGRAPE.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x1 - 2, f2Y, z1 - 1, ModBlocks.HONEYTREE_BULB.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 3, f2Y + 3, z0 + 3), ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 3, f2Y + 3, z0 + 3), ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(cx, f2Y + 3, z0 + 3), ModBlocks.DRIED_HERB_BUNDLE.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x0 + 4, f2Y + 3, z0 + 2), ModBlocks.DRIED_HERB_BUNDLE.get().defaultBlockState());

        // =========================================================================
        // 10. FLOOR 3: WIDE SUNLIT MANSARD CRAFT WORKSHOP UNDER SKYLIGHT (Carn/v1 00:35-00:41!)
        // =========================================================================
        int f3Y = baseY + floorH * 2 + 1;
        // Central sunlit artisan workbench on the wide northern half of the mansard floor (v1 00:35)
        int benchZ = z0 + 4;
        for (int wx = cx - 2; wx <= cx + 2; wx++) {
            setIfInside(level, chunkBox, pos.set(wx, f3Y, benchZ),
                    wx == cx ? Blocks.CRAFTING_TABLE.defaultBlockState()
                            : (wx == cx - 1 ? Blocks.CARTOGRAPHY_TABLE.defaultBlockState() : darkSlabTop));
        }
        setIfInside(level, chunkBox, pos.set(cx - 2, f3Y + 1, benchZ), ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 4));
        setIfInside(level, chunkBox, pos.set(cx + 1, f3Y + 1, benchZ), ModBlocks.EVAPORATION_FLASK.get().defaultBlockState().setValue(EvaporationFlaskBlock.STAGE, 5));
        setIfInside(level, chunkBox, pos.set(cx + 2, f3Y + 1, benchZ), candleCluster(Blocks.DYED_CANDLE.white(), 3).setValue(CandleBlock.LIT, true));
        setIfAir(level, chunkBox, pos.set(cx, f3Y + 4, benchZ), ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState());
        // Iconic potted Silverwood cutting right on the workshop table side (Carn/v1 00:41!)
        placePlanterBox(level, chunkBox, cx - 3, f3Y, benchZ, ModBlocks.SILVERWOOD_SAPLING.get().defaultBlockState());
        // Craftsman's stool facing the workbench
        setIfInside(level, chunkBox, pos.set(cx, f3Y, benchZ - 1),
                Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));

        // North wall of the mansard studio: towering bookcases, vial racks, pen display racks, drafting desk & lectern
        for (int wx = x0 + 3; wx <= x1 - 3; wx++) {
            if (Math.abs(wx - cx) <= 1) {
                continue;
            }
            if ((wx & 1) == 0) {
                placeVialRack(level, chunkBox, pos.set(wx, f3Y, z0 + 1), Direction.SOUTH, 4, random);
                setIfInside(level, chunkBox, pos.set(wx, f3Y + 1, z0 + 1),
                        ModBlocks.PEN_DISPLAY_RACK.get().defaultBlockState()
                                .setValue(PenDisplayRackBlock.FACING, Direction.SOUTH));
            } else {
                placeBookShelf(level, chunkBox, pos.set(wx, f3Y, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, f3Y)), 0.0F, random);
                placeBookShelf(level, chunkBox, pos.set(wx, f3Y + 1, z0 + 1), stockedShelf(Direction.SOUTH, hash(wx, f3Y + 1)), 0.0F, random);
            }
        }
        setIfInside(level, chunkBox, pos.set(cx, f3Y, z0 + 1), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH));
        placeLootChest(level, chunkBox, cx + 1, f3Y, z0 + 1, Direction.SOUTH, SHOP_RARE_LOOT, random);

        // Master's cozy alcove & botanical specimens
        placeBed(level, chunkBox, x0 + 1, f3Y, z0 + 2, Direction.NORTH, Blocks.BED.purple());
        setIfInside(level, chunkBox, pos.set(x0 + 1, f3Y, z0 + 4), darkBarrel);
        setIfInside(level, chunkBox, pos.set(x0 + 1, f3Y + 1, z0 + 4), Blocks.LANTERN.defaultBlockState());
        placePlanterBox(level, chunkBox, x1 - 1, f3Y, z0 + 2, ModBlocks.DIADEM_HERB.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x1 - 1, f3Y, z0 + 4, ModBlocks.MOUNTAIN_APPLE.get().defaultBlockState());
        placePlanterBox(level, chunkBox, x0 + 1, f3Y, z1 - 2, ModBlocks.HORNCAPS.get().defaultBlockState());
        setIfInside(level, chunkBox, pos.set(x1 - 2, f3Y + 1, z0 + 3), Blocks.LANTERN.defaultBlockState());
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

    /** Places a stocked 3x3 apothecary vial rack holding real, takeable ink bottles & empty vials. */
    static void placeVialRack(
            WorldGenLevel level,
            BoundingBox box,
            BlockPos pos,
            Direction facing,
            int fillLevel,
            RandomSource random
    ) {
        if (!box.isInside(pos)) {
            return;
        }
        setIfInside(level, box, pos, ModBlocks.APOTHECARY_VIAL_RACK.get().defaultBlockState()
                .setValue(ApothecaryVialRackBlock.FACING, facing));
        if (!(level.getBlockEntity(pos) instanceof ApothecaryVialRackBlockEntity rack)) {
            return;
        }
        MagicInkItem[] specialtyInks = {
                ModItems.AZUREMOON_INK.get(),
                ModItems.WATERPROOF_INK.get(),
                ModItems.LUMINOUS_INK.get(),
                ModItems.INVISIBLE_INK.get(),
                ModItems.CRIMSON_INK.get(),
                ModItems.VERDANT_INK.get(),
                ModItems.SOMNUS_INK.get(),
                ModItems.GILDED_INK.get(),
                ModItems.AMETHYST_INK.get(),
                ModItems.AMBER_HONEY_INK.get()
        };
        float fillChance = switch (Math.max(0, Math.min(4, fillLevel))) {
            case 0 -> 0.0F;
            case 1 -> 0.25F;
            case 2 -> 0.45F;
            case 3 -> 0.65F;
            default -> 0.80F;
        };
        for (int slot = 0; slot < ApothecaryVialRackBlockEntity.SLOT_COUNT; slot++) {
            if (random.nextFloat() >= fillChance) {
                continue;
            }
            float roll = random.nextFloat();
            ItemStack vial;
            if (roll < 0.30F) {
                vial = new ItemStack(Items.GLASS_BOTTLE);
            } else if (roll < 0.65F) {
                vial = new ItemStack(ModItems.MAGIC_INK.get());
                MagicInkItem.setInk(vial, 250 + random.nextInt(751));
            } else {
                MagicInkItem specialty = specialtyInks[random.nextInt(specialtyInks.length)];
                vial = new ItemStack(specialty);
                MagicInkItem.setInk(vial, 300 + random.nextInt(701));
            }
            // Straight into the list: setItem() needs a live level, which does not exist during generation
            rack.getItems().set(slot, vial);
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
            boolean withSkylights,
            int roofVariant
    ) {
        int span = ridgeAlongX ? (z1 - z0 + 1) : (x1 - x0 + 1);
        int maxLayers = Math.min(withSkylights ? 8 : 6, (span + 1) / 2);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minB = ridgeAlongX ? x0 : z0;
        int maxB = ridgeAlongX ? x1 : z1;
        int midB = (minB + maxB) / 2;

        for (int layer = 0; layer < maxLayers; layer++) {
            int y = startY + layer;
            int minA = (ridgeAlongX ? z0 : x0) + layer;
            int maxA = (ridgeAlongX ? z1 : x1) - layer;
            if (minA > maxA) {
                break;
            }

            // Include a 1-block gable overhang into open air so roofs have crisp Carn silhouettes
            for (int b = minB - 1; b <= maxB + 1; b++) {
                boolean isOverhangEnd = (b < minB || b > maxB);
                for (int a = minA; a <= maxA; a++) {
                    int wx = ridgeAlongX ? b : a;
                    int wz = ridgeAlongX ? a : b;
                    if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                        continue;
                    }
                    pos.set(wx, y, wz);
                    boolean onSlope = (a == minA || a == maxA);
                    boolean onGableEnd = (b == minB || b == maxB);

                    if (isOverhangEnd) {
                        // Only project the sloping eaves over open air/streets — never overwrite neighbor walls!
                        if (onSlope) {
                            int rh = hash(wx * 7 + layer, wz * 11);
                            if (minA == maxA) {
                                setIfAir(level, chunkBox, pos, pickRoofSlab(roofVariant, rh));
                            } else {
                                Direction stairFace = ridgeAlongX
                                        ? (a == minA ? Direction.SOUTH : Direction.NORTH)
                                        : (a == minA ? Direction.EAST : Direction.WEST);
                                setIfAir(level, chunkBox, pos, pickRoofStair(roofVariant, rh, stairFace, Half.BOTTOM));
                            }
                        }
                        continue;
                    }

                    if (onSlope) {
                        int rh = hash(wx * 7 + layer, wz * 11);
                        // Circular-lattice sunlit glass skylight on the Starry Shop's mansard attic roof (Carn/v1 00:35!)
                        boolean isSkylight = withSkylights && !onGableEnd && layer >= 1 && layer <= maxLayers - 2
                                && b >= minB + 2 && b <= maxB - 2;
                        if (isSkylight) {
                            boolean latticeBar = (b == midB) || (layer == 3 && Math.abs(b - midB) <= 2);
                            if (latticeBar && (b == midB && layer == 3)) {
                                setIfInside(level, chunkBox, pos, Blocks.DARK_OAK_SLAB.defaultBlockState());
                            } else {
                                setIfInside(level, chunkBox, pos, ModBlocks.ATELIER_LATTICE_GLASS.get().defaultBlockState());
                            }
                        } else if (minA == maxA) {
                            setIfInside(level, chunkBox, pos, pickRoofSlab(roofVariant, rh));
                            if (!withSkylights && (rh % 5) == 0) {
                                setIfAir(level, chunkBox, pos.set(wx, y + 1, wz), Blocks.MOSS_CARPET.defaultBlockState());
                            }
                        } else {
                            Direction stairFace = ridgeAlongX
                                    ? (a == minA ? Direction.SOUTH : Direction.NORTH)
                                    : (a == minA ? Direction.EAST : Direction.WEST);
                            setIfInside(level, chunkBox, pos, pickRoofStair(roofVariant, rh, stairFace, Half.BOTTOM));
                            // Subtle mossy roof tufts on weathered lower slopes (Carn/v2 00:01, 00:16)
                            if (!withSkylights && layer <= 1 && (rh % 9) == 0) {
                                setIfAir(level, chunkBox, pos.set(wx, y + 1, wz), Blocks.MOSS_CARPET.defaultBlockState());
                            }
                        }
                    } else if (onGableEnd) {
                        // Small attic oculus window near the peak of wider gables
                        if (layer == maxLayers - 2 && maxA - minA >= 2 && a == (minA + maxA) / 2) {
                            setIfInside(level, chunkBox, pos, Blocks.STAINED_GLASS.gray().defaultBlockState());
                        } else {
                            setIfInside(level, chunkBox, pos, pickWhitePlaster(wx, y, wz, false));
                        }
                    }
                }
            }
        }

        // Safe 1-block eave drip edge extending outward along the lowest slope into open street air
        int eaveY = startY;
        int lowA = (ridgeAlongX ? z0 : x0) - 1;
        int highA = (ridgeAlongX ? z1 : x1) + 1;
        for (int b = minB; b <= maxB; b++) {
            for (int side = 0; side < 2; side++) {
                int a = (side == 0) ? lowA : highA;
                int wx = ridgeAlongX ? b : a;
                int wz = ridgeAlongX ? a : b;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                    continue;
                }
                CellType outsideCell = getPlan().cellAt(wx - this.centerX, wz - this.centerZ);
                if (outsideCell == CellType.BUILDING || outsideCell == CellType.SHOP || outsideCell == CellType.TOWER) {
                    continue;
                }
                Direction face = ridgeAlongX
                        ? (side == 0 ? Direction.SOUTH : Direction.NORTH)
                        : (side == 0 ? Direction.EAST : Direction.WEST);
                setIfAir(level, chunkBox, pos.set(wx, eaveY - 1, wz), pickRoofStair(roofVariant, hash(wx, wz), face, Half.TOP));
            }
        }
    }

    private static BlockState pickRoofStair(int roofVariant, int h, Direction facing, Half half) {
        BlockState fallback = (switch (roofVariant) {
            case 0 -> (h % 4 == 0) ? Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState()
                    : Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
            case 1 -> (h % 5 == 0) ? Blocks.MOSSY_STONE_BRICK_STAIRS.defaultBlockState()
                    : ((h & 1) == 0 ? Blocks.TUFF_BRICK_STAIRS.defaultBlockState() : Blocks.POLISHED_TUFF_STAIRS.defaultBlockState());
            default -> (h % 4 == 0) ? Blocks.MOSSY_STONE_BRICK_STAIRS.defaultBlockState()
                    : ((h % 3 == 0) ? Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState() : Blocks.STONE_BRICK_STAIRS.defaultBlockState());
        }).setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
        return ModCompatPalette.roofStair(h, facing, half, fallback);
    }

    private static BlockState pickRoofSlab(int roofVariant, int h) {
        return switch (roofVariant) {
            case 0 -> Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
            case 1 -> (h % 4 == 0) ? Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState() : Blocks.TUFF_BRICK_SLAB.defaultBlockState();
            default -> (h % 3 == 0) ? Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState() : Blocks.STONE_BRICK_SLAB.defaultBlockState();
        };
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
            if ((wz & 1) == 0) {
                placeVialRack(level, chunkBox, pos.set(x0 + 1, f1Y, wz), Direction.EAST, 3 + ((wz / 2) & 1), random);
            } else {
                placeBookShelf(level, chunkBox, pos.set(x0 + 1, f1Y, wz), stockedShelf(Direction.EAST, wz), INFIRMARY_TOME_CHANCE, random);
            }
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
            setIfInside(level, chunkBox, pos.set(cx + herb[0], f2Y - 1, cz + herb[1]), ModBlocks.DRIED_HERB_BUNDLE.get().defaultBlockState());
        }
        setIfInside(level, chunkBox, pos.set(cx, f2Y - 1, cz), ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState());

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
     * Deep 3-block-thick vaulted stone archway spanning a stepped avenue (Carn/v2 00:12, 00:16),
     * scaling automatically to both grand 7-block avenues and classic 5-block avenues,
     * with curved inverted-stair intrados, pitched slate cap, moss accents, pendant lamp & ivy.
     */
    private void buildStreetArch(WorldGenLevel level, BoundingBox chunkBox, ArchSpec arch) {
        int cx = this.centerX + arch.dx();
        int cz = this.centerZ + arch.dz();
        int baseY = arch.baseY();
        int pillarSpan = getPlan().avenueHalfWidth() + 1; // 4 on grand 7-block avenues, 3 on 5-block avenues
        int crownY = (pillarSpan >= 4) ? 6 : 5;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int depth = -1; depth <= 1; depth++) {
            for (int span = -pillarSpan; span <= pillarSpan; span++) {
                int wx = arch.alongX() ? cx + depth : cx + span;
                int wz = arch.alongX() ? cz + span : cz + depth;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                    continue;
                }
                int abs = Math.abs(span);
                int ah = hash(wx * 5 + depth, wz * 7);
                Direction towardPier = arch.alongX()
                        ? (span < 0 ? Direction.NORTH : Direction.SOUTH)
                        : (span < 0 ? Direction.WEST : Direction.EAST);

                if (abs == pillarSpan) {
                    for (int dy = 1; dy <= crownY; dy++) {
                        BlockState pierMat = (dy <= 2 && (ah % 3 == 0))
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : ((dy == crownY) ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                        setIfInside(level, chunkBox, pos.set(wx, baseY + dy, wz), pierMat);
                    }
                } else if (abs == pillarSpan - 1) {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + crownY - 1, wz), Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, towardPier)
                            .setValue(StairBlock.HALF, Half.TOP));
                    setIfInside(level, chunkBox, pos.set(wx, baseY + crownY, wz), pickWhitePlaster(wx, baseY + crownY, wz, false));
                } else if (abs == pillarSpan - 2) {
                    if (depth == 0) {
                        setIfInside(level, chunkBox, pos.set(wx, baseY + crownY, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                    } else {
                        setIfInside(level, chunkBox, pos.set(wx, baseY + crownY, wz), Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, towardPier)
                                .setValue(StairBlock.HALF, Half.TOP));
                    }
                } else {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + crownY, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                }

                // Pitched slate-tile arch roof cap with mossy ridge accents
                int roofY = baseY + crownY + 1;
                if (depth == 0) {
                    setIfInside(level, chunkBox, pos.set(wx, roofY, wz),
                            abs == pillarSpan ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                    if (abs <= pillarSpan - 1 && (ah % 4 == 0)) {
                        setIfAir(level, chunkBox, pos.set(wx, roofY + 1, wz), Blocks.MOSS_CARPET.defaultBlockState());
                    }
                } else {
                    Direction capFace = arch.alongX()
                            ? (depth < 0 ? Direction.EAST : Direction.WEST)
                            : (depth < 0 ? Direction.SOUTH : Direction.NORTH);
                    setIfInside(level, chunkBox, pos.set(wx, roofY, wz), Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, capFace)
                            .setValue(StairBlock.HALF, Half.BOTTOM));
                }

                // Flared bronze pendant lamp hanging in the center of the vault
                if (depth == 0 && span == 0) {
                    setIfInside(level, chunkBox, pos.set(wx, baseY + crownY - 1, wz),
                            ModCompatPalette.lantern(true, ah, ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState()));
                }

                // Trailing ivy tendrils on outer arch faces (Carn/v2 00:12)
                if (depth != 0 && abs == pillarSpan - 1 && (ah % 3 == 0)) {
                    int ox = wx + (arch.alongX() ? depth : 0);
                    int oz = wz + (arch.alongX() ? 0 : depth);
                    Direction clingDir = arch.alongX()
                            ? (depth < 0 ? Direction.EAST : Direction.WEST)
                            : (depth < 0 ? Direction.SOUTH : Direction.NORTH);
                    BlockState vine = vineClingingTo(clingDir);
                    setIfAir(level, chunkBox, pos.set(ox, baseY + crownY, oz), vine);
                    setIfAir(level, chunkBox, pos.set(ox, baseY + crownY - 1, oz), vine);
                }
            }
        }
    }

    /**
     * Sunlit mid-slope flagstone plaza with mossy reflecting basin & stone statue OR compass mosaic & benches (Carn/v2 00:06, 00:16).
     */
    private void buildMidSlopePlaza(WorldGenLevel level, BoundingBox chunkBox, PlazaSpec plaza) {
        int cx = this.centerX + plaza.cx();
        int cz = this.centerZ + plaza.cz();
        int y = plaza.floorY();
        int margin = Math.max(plaza.halfW(), plaza.halfD()) + 2;
        if (cx + margin < chunkBox.minX() || cx - margin > chunkBox.maxX()
                || cz + margin < chunkBox.minZ() || cz - margin > chunkBox.maxZ()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        if (plaza.hasBasin()) {
            // 5x5 mossy stone reflecting basin with central carved stone urn/statue (Carn/v2 00:06!)
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int wx = cx + dx;
                    int wz = cz + dz;
                    boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    if (rim) {
                        BlockState curb = corner
                                ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                                : (((dx + dz) & 1) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                        setIfInside(level, chunkBox, pos.set(wx, y, wz), curb);
                        setIfInside(level, chunkBox, pos.set(wx, y + 1, wz), corner
                                ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                : (((dx + dz) % 3 == 0) ? Blocks.MOSS_CARPET.defaultBlockState() : Blocks.STONE_BRICK_SLAB.defaultBlockState()));
                    } else {
                        setIfInside(level, chunkBox, pos.set(wx, y - 1, wz), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                        setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.WATER.defaultBlockState());
                        setIfInside(level, chunkBox, pos.set(wx, y + 1, wz), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            // Weathered stone statue / fountain pedestal at the center of the basin
            setIfInside(level, chunkBox, pos.set(cx, y, cz), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(cx, y + 1, cz), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(cx, y + 2, cz), Blocks.STONE_BRICK_WALL.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(cx, y + 3, cz), ModBlocks.FLOATGLOW_LAMP.get().defaultBlockState());
        } else {
            // Sunlit limestone mosaic medallion with Glowstone Path accents + corner lamp posts + stone benches (Carn/v2 00:16)
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int dist = Math.abs(dx) + Math.abs(dz);
                    boolean glowCardinal = (Math.abs(dx) == 2 && dz == 0) || (dx == 0 && Math.abs(dz) == 2);
                    BlockState inlay = glowCardinal
                            ? ModBlocks.GLOWSTONE_PATH.get().defaultBlockState()
                            : (dist == 0
                                    ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                                    : (dist <= 2 ? Blocks.CALCITE.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState()));
                    setIfInside(level, chunkBox, pos.set(cx + dx, y, cz + dz), inlay);
                }
            }
            BlockState northBench = ModCompatPalette.plazaBench(Direction.SOUTH, cx,
                    Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            setIfInside(level, chunkBox, pos.set(cx - 1, y + 1, cz - 3), northBench);
            setIfInside(level, chunkBox, pos.set(cx, y + 1, cz - 3), northBench);
            setIfInside(level, chunkBox, pos.set(cx + 1, y + 1, cz - 3), northBench);
            if (plaza.halfW() >= 5) {
                BlockState southBench = ModCompatPalette.plazaBench(Direction.NORTH, cz,
                        Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
                setIfInside(level, chunkBox, pos.set(cx - 1, y + 1, cz + 3), southBench);
                setIfInside(level, chunkBox, pos.set(cx + 1, y + 1, cz + 3), southBench);
                setIfInside(level, chunkBox, pos.set(cx - 3, y + 1, cz),
                        ModBlocks.MARKET_SPICE_CRATE.get().defaultBlockState()
                                .setValue(MarketSpiceCrateBlock.FACING, Direction.EAST)
                                .setValue(MarketSpiceCrateBlock.VARIANT, Math.floorMod(cx + cz, 3)));
            }
        }

        // Warm stone-post lanterns framing opposite corners of the plaza (avoiding the tree corner)
        int[][] corners = {
                {cx - plaza.halfW() + 1, cz - plaza.halfD() + 1},
                {cx + plaza.halfW() - 1, cz + plaza.halfD() - 1}
        };
        for (int[] c : corners) {
            if (Math.abs(c[0] - (this.centerX + plaza.treeDx())) <= 1 && Math.abs(c[1] - (this.centerZ + plaza.treeDz())) <= 1) {
                continue;
            }
            setIfInside(level, chunkBox, pos.set(c[0], y + 1, c[1]), Blocks.STONE_BRICK_WALL.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(c[0], y + 2, c[1]), Blocks.SPRUCE_FENCE.defaultBlockState());
            setIfInside(level, chunkBox, pos.set(c[0], y + 3, c[1]),
                    ModCompatPalette.lantern(false, c[0] + c[1], Blocks.LANTERN.defaultBlockState()));
        }
    }

    /**
     * Carved stone & oxidized-copper wall fountain nestled on a stepped avenue curb (Carn/v1 00:01, v2 00:31).
     */
    private void buildWallFountain(WorldGenLevel level, BoundingBox chunkBox, FountainSpec fountain) {
        int wx = this.centerX + fountain.dx();
        int wz = this.centerZ + fountain.dz();
        int y = fountain.baseY();
        if (wx + 2 < chunkBox.minX() || wx - 2 > chunkBox.maxX() || wz + 2 < chunkBox.minZ() || wz - 2 > chunkBox.maxZ()) {
            return;
        }
        Direction out = toDirection(fountain.facing());
        Direction side = out.getClockWise();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // Carved stone backplate & oxidized copper spout
        setIfInside(level, chunkBox, pos.set(wx, y + 1, wz), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(wx, y + 2, wz), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(wx, y + 3, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState());
        // Water basin right in front of the spout
        setIfInside(level, chunkBox, pos.set(wx + out.getStepX(), y + 1, wz + out.getStepZ()),
                Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        // Oxidized copper spout cap above basin
        setIfInside(level, chunkBox, pos.set(wx + out.getStepX(), y + 2, wz + out.getStepZ()),
                Blocks.CUT_COPPER_SLAB.waxed().oxidized().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        // Lush terrace shrub flanking the fountain (Carn/v2 00:31!)
        setIfAir(level, chunkBox, pos.set(wx + side.getStepX(), y + 1, wz + side.getStepZ()),
                persistentLeaves(Blocks.FLOWERING_AZALEA_LEAVES));
    }

    /**
     * Airy blossoming courtyard tree peeking over stone walls & sunlit plazas (Carn/v2 00:05, 00:12, 00:16).
     * Leaves are placed strictly in AIR so adjacent buildings & roofs remain untouched.
     */
    private void buildBlossomingTree(WorldGenLevel level, BoundingBox chunkBox, TreeSpec tree) {
        int tx = this.centerX + tree.dx();
        int tz = this.centerZ + tree.dz();
        int baseY = tree.baseY();
        if (tx + 4 < chunkBox.minX() || tx - 4 > chunkBox.maxX() || tz + 4 < chunkBox.minZ() || tz - 4 > chunkBox.maxZ()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState primaryLeaf;
        BlockState accentLeaf;
        BlockState bark;
        switch (tree.variant()) {
            case 0 -> {
                // Lilac-pink blossom tree (wisteria/cherry look from Carn/v2 00:05, 00:12)
                primaryLeaf = persistentLeaves(Blocks.CHERRY_LEAVES);
                accentLeaf = persistentLeaves(Blocks.FLOWERING_AZALEA_LEAVES);
                bark = Blocks.CHERRY_LOG.defaultBlockState();
            }
            case 1 -> {
                // Mediterranean flowering azalea & olive canopy
                primaryLeaf = persistentLeaves(Blocks.FLOWERING_AZALEA_LEAVES);
                accentLeaf = persistentLeaves(Blocks.AZALEA_LEAVES);
                bark = Blocks.OAK_LOG.defaultBlockState();
            }
            default -> {
                // Sunlit bright courtyard canopy
                primaryLeaf = persistentLeaves(Blocks.OAK_LEAVES);
                accentLeaf = persistentLeaves(Blocks.BIRCH_LEAVES);
                bark = Blocks.BIRCH_LOG.defaultBlockState();
            }
        }

        // Raised mossy stone planter base
        setIfInside(level, chunkBox, pos.set(tx, baseY, tz), Blocks.MOSS_BLOCK.defaultBlockState());
        for (int dy = 1; dy <= 4; dy++) {
            setIfInside(level, chunkBox, pos.set(tx, baseY + dy, tz), bark);
        }
        // Airy organic crown starting at y+4 so players walk freely underneath
        int crownY = baseY + 4;
        for (int dy = 0; dy <= 3; dy++) {
            int rad = (dy == 1) ? 3 : (dy == 3 ? 1 : 2);
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (dx == 0 && dz == 0 && dy == 0) {
                        continue;
                    }
                    double dist = Math.hypot(dx, dz);
                    if (dist > rad + 0.35) {
                        continue;
                    }
                    int lh = hash((tx + dx) * 11 + dy, (tz + dz) * 13);
                    if (dist > rad - 0.25 && (lh % 3 == 0)) {
                        continue;
                    }
                    setIfAir(level, chunkBox, pos.set(tx + dx, crownY + dy, tz + dz),
                            (lh % 3 == 0) ? accentLeaf : primaryLeaf);
                }
            }
        }
    }

    /**
     * Small verdant rocky satellite islet floating just off the fortified coast (Carn/v2 00:02).
     */
    private void buildOffshoreIslet(WorldGenLevel level, BoundingBox chunkBox, IsletSpec islet) {
        int cx = this.centerX + islet.cx();
        int cz = this.centerZ + islet.cz();
        int rad = islet.radius();
        if (cx + rad + 2 < chunkBox.minX() || cx - rad - 2 > chunkBox.maxX()
                || cz + rad + 2 < chunkBox.minZ() || cz - rad - 2 > chunkBox.maxZ()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = Math.max(level.getMinY() + 1, this.seaLevel - 14);
        for (int dx = -rad - 1; dx <= rad + 1; dx++) {
            for (int dz = -rad - 1; dz <= rad + 1; dz++) {
                int wx = cx + dx;
                int wz = cz + dz;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                    continue;
                }
                double d = Math.hypot(dx, dz);
                if (d > rad + 0.8) {
                    continue;
                }
                double norm = Math.max(0.0, 1.0 - d / (rad + 0.8));
                int topY = this.seaLevel - 1 + (int) Math.round(islet.height() * Math.pow(norm, 0.85));
                int ih = hash(wx * 3, wz * 5);
                for (int y = topY; y >= minY; y--) {
                    pos.set(wx, y, wz);
                    if (y < this.seaLevel - 2 && !isReplaceableWaterOrPlant(level.getBlockState(pos))) {
                        break;
                    }
                    BlockState mat;
                    if (y == topY && y > this.seaLevel) {
                        mat = ((ih & 1) == 0) ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
                    } else if (y >= this.seaLevel - 1) {
                        mat = (ih % 3 == 0) ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    } else {
                        mat = (ih % 4 == 0) ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    }
                    setIfInside(level, chunkBox, pos, mat);
                }
                // Lush green shrubs crowning the islet
                if (topY >= this.seaLevel + 2 && (ih % 2 == 0)) {
                    setIfAir(level, chunkBox, pos.set(wx, topY + 1, wz),
                            persistentLeaves((ih % 4 == 0) ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
                }
            }
        }
    }

    /**
     * Authentic Carn market canopy beside a stepped avenue (Carn/v2 00:18-00:20):
     * muted natural linen/khaki/slate-blue canvas on timber poles, hanging dried herbs,
     * warm lantern, and rich crates of pots, inkwells, pigment jars & fresh wares.
     */
    private void buildMarketStall(WorldGenLevel level, BoundingBox chunkBox, StallSpec stall) {
        Block awning = switch (stall.colorVariant()) {
            case 0 -> Blocks.WOOL.green();      // Olive-moss & cream canvas
            case 1 -> Blocks.WOOL.brown();      // Warm khaki-sand & linen
            default -> Blocks.WOOL.cyan();      // Muted coastal slate-blue & cream
        };
        Block carpetTrim = switch (stall.colorVariant()) {
            case 0 -> Blocks.CARPET.white();
            case 1 -> Blocks.CARPET.brown();
            default -> Blocks.CARPET.lightBlue();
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
            setIfAir(level, chunkBox, pos.set(wx, roofY + 1, wz), carpetTrim.defaultBlockState());

            if (i != 0) {
                for (int y = groundY + 1; y < roofY; y++) {
                    setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
                // Dried herb bundles hanging from the awning poles (Carn/v2 00:18!)
                setIfAir(level, chunkBox, pos.set(wx + front.dx, roofY - 1, wz + front.dz),
                        ModBlocks.DRIED_HERB_BUNDLE.get().defaultBlockState());
                // Side wares: divided wooden spice crates (blended with Farmer's Delight crates if installed)
                if (i == -1) {
                    BlockState crate = ModBlocks.MARKET_SPICE_CRATE.get().defaultBlockState()
                            .setValue(MarketSpiceCrateBlock.FACING, toDirection(front))
                            .setValue(MarketSpiceCrateBlock.VARIANT, stall.colorVariant() % 3);
                    setIfAir(level, chunkBox, pos.set(wx + front.dx, groundY + 1, wz + front.dz),
                            ModCompatPalette.marketCrate(hash(wx, wz), toDirection(front), crate));
                } else if (getPlan().enlarged()) {
                    BlockState crate2 = ModBlocks.MARKET_SPICE_CRATE.get().defaultBlockState()
                            .setValue(MarketSpiceCrateBlock.FACING, toDirection(front))
                            .setValue(MarketSpiceCrateBlock.VARIANT, (stall.colorVariant() + 1) % 3);
                    setIfAir(level, chunkBox, pos.set(wx + front.dx, groundY + 1, wz + front.dz),
                            ModCompatPalette.marketCrate(hash(wx + 7, wz), toDirection(front), crate2));
                }
                continue;
            }

            // Center counter packed with colorful Carn market wares
            BlockState baseCounter = (stall.colorVariant() == 0)
                    ? ModBlocks.MARKET_SPICE_CRATE.get().defaultBlockState()
                            .setValue(MarketSpiceCrateBlock.FACING, toDirection(front))
                            .setValue(MarketSpiceCrateBlock.VARIANT, Math.floorMod(wx + wz, 3))
                    : InteriorBlocks.of(Part.BARREL, toDirection(front), 0);
            setIfInside(level, chunkBox, pos.set(wx, groundY + 1, wz), baseCounter);
            BlockState wares = switch (stall.colorVariant()) {
                case 0 -> ModCompatPalette.apothecaryJar(wx + wz, candleCluster(Blocks.DYED_CANDLE.yellow(), 3));
                case 1 -> ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 3);
                default -> InteriorBlocks.of(Part.POT_PLANT, Direction.NORTH, stall.dx() + stall.dz());
            };
            if (stall.colorVariant() != 0) {
                setIfInside(level, chunkBox, pos.set(wx, groundY + 2, wz), wares);
            }
            setIfInside(level, chunkBox, pos.set(wx, roofY - 1, wz),
                    ModCompatPalette.lantern(true, hash(wx, wz), ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState()));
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
     * Discreet pale-stone and timber coastal quay emerging from a vaulted white seawall water-gate,
     * paired with a small moored wooden sailboat bobbing beside the landing.
     */
    private void buildCoastalQuay(WorldGenLevel level, BoundingBox chunkBox, PierSpec pier, RandomSource random) {
        Facing dir = pier.direction();
        int perpX = -dir.dz;
        int perpZ = dir.dx;
        int deckY = pier.deckY();
        int startDist = pier.startDist();
        int endDist = startDist + pier.length();

        int minWx = Math.min(this.centerX + dir.dx * (startDist - 3), this.centerX + dir.dx * (endDist + 2)) - 9;
        int maxWx = Math.max(this.centerX + dir.dx * (startDist - 3), this.centerX + dir.dx * (endDist + 2)) + 9;
        int minWz = Math.min(this.centerZ + dir.dz * (startDist - 3), this.centerZ + dir.dz * (endDist + 2)) - 9;
        int maxWz = Math.max(this.centerZ + dir.dz * (startDist - 3), this.centerZ + dir.dz * (endDist + 2)) + 9;
        if (maxWx < chunkBox.minX() || minWx > chunkBox.maxX() || maxWz < chunkBox.minZ() || minWz > chunkBox.maxZ()) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState spruceLog = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState sprucePlank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState spruceSlabTop = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);

        // 1. Discreet pale-stone masonry base transitioning cleanly into a low timber landing
        for (int dist = startDist; dist <= endDist; dist++) {
            boolean isStoneQuay = dist <= startDist + 3;
            boolean isTip = dist >= endDist - 1;
            int halfW = isStoneQuay ? 3 : (isTip ? 3 : 2);

            for (int side = -halfW; side <= halfW; side++) {
                int wx = this.centerX + dir.dx * dist + perpX * side;
                int wz = this.centerZ + dir.dz * dist + perpZ * side;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                    continue;
                }

                for (int y = deckY + 1; y <= deckY + 6; y++) {
                    setIfInside(level, chunkBox, pos.set(wx, y, wz), Blocks.AIR.defaultBlockState());
                }

                boolean isEdge = (Math.abs(side) == halfW) || (dist == endDist);
                boolean isPiling = Math.abs(side) == halfW && ((dist - startDist) % 3 == 0 || dist == endDist);

                if (isStoneQuay) {
                    int h = hash(wx, wz);
                    BlockState paving = isEdge
                            ? Blocks.STONE_BRICKS.defaultBlockState()
                            : (((dist + side) & 1) == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    setIfInside(level, chunkBox, pos.set(wx, deckY, wz), paving);
                    int minY = Math.max(level.getMinY() + 1, this.seaLevel - 16);
                    for (int y = deckY - 1; y >= minY; y--) {
                        pos.set(wx, y, wz);
                        if (y < this.seaLevel - 2 && !isReplaceableWaterOrPlant(level.getBlockState(pos))) {
                            break;
                        }
                        BlockState foundation = (y >= this.seaLevel - 1 && (h % 2 == 0))
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState();
                        setIfInside(level, chunkBox, pos, foundation);
                    }
                    if (dist == startDist + 3 && Math.abs(side) == halfW) {
                        setIfInside(level, chunkBox, pos.set(wx, deckY + 1, wz), Blocks.STONE_BRICK_WALL.defaultBlockState());
                        setIfInside(level, chunkBox, pos.set(wx, deckY + 2, wz), Blocks.LANTERN.defaultBlockState());
                    }
                } else if (isPiling) {
                    setIfInside(level, chunkBox, pos.set(wx, deckY, wz), spruceLog);
                    setIfInside(level, chunkBox, pos.set(wx, deckY + 1, wz), Blocks.STONE_BRICK_WALL.defaultBlockState());
                    if (dist == endDist && Math.abs(side) == halfW) {
                        setIfInside(level, chunkBox, pos.set(wx, deckY + 2, wz), Blocks.LANTERN.defaultBlockState());
                    }
                    int minY = Math.max(level.getMinY() + 1, this.seaLevel - 32);
                    for (int y = deckY - 1; y >= minY; y--) {
                        pos.set(wx, y, wz);
                        if (!isReplaceableWaterOrPlant(level.getBlockState(pos))) {
                            break;
                        }
                        setIfInside(level, chunkBox, pos, spruceLog);
                    }
                } else {
                    BlockState deck = isEdge ? Blocks.STONE_BRICKS.defaultBlockState()
                            : (((dist + side) & 1) == 0 ? sprucePlank : spruceSlabTop);
                    setIfInside(level, chunkBox, pos.set(wx, deckY, wz), deck);
                }
            }
        }

        // 2. Vaulted white-stone coastal water-gate arch integrated into the seawall
        int gateHalf = getPlan().avenueHalfWidth() + 1;
        for (int side = -gateHalf; side <= gateHalf; side++) {
            int wx = this.centerX + dir.dx * startDist + perpX * side;
            int wz = this.centerZ + dir.dz * startDist + perpZ * side;
            if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                continue;
            }
            int abs = Math.abs(side);
            if (abs == gateHalf) {
                for (int dy = 1; dy <= 5; dy++) {
                    setIfInside(level, chunkBox, pos.set(wx, deckY + dy, wz),
                            dy <= 2 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                }
            } else if (abs == gateHalf - 1) {
                Direction towardPier = toDirection(dir).getClockWise();
                if (side < 0) {
                    towardPier = towardPier.getOpposite();
                }
                setIfInside(level, chunkBox, pos.set(wx, deckY + 4, wz), Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, towardPier)
                        .setValue(StairBlock.HALF, Half.TOP));
                setIfInside(level, chunkBox, pos.set(wx, deckY + 5, wz), pickWhitePlaster(wx, deckY + 5, wz, false));
            } else {
                setIfInside(level, chunkBox, pos.set(wx, deckY + 5, wz), pickWhitePlaster(wx, deckY + 5, wz, false));
            }
            setIfInside(level, chunkBox, pos.set(wx, deckY + 6, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState());
            if (side == 0) {
                setIfInside(level, chunkBox, pos.set(wx, deckY + 4, wz),
                        ModCompatPalette.lantern(true, startDist, ModBlocks.ATELIER_PENDANT_LAMP.get().defaultBlockState()));
            }
        }

        // Quay cargo barrels, spice crates & harbor supply chest
        int barrelX = this.centerX + dir.dx * (startDist + 2) + perpX * 2;
        int barrelZ = this.centerZ + dir.dz * (startDist + 2) + perpZ * 2;
        setIfInside(level, chunkBox, pos.set(barrelX, deckY + 1, barrelZ), Blocks.BARREL.defaultBlockState());
        setIfInside(level, chunkBox, pos.set(barrelX, deckY + 2, barrelZ), Blocks.DECORATED_POT.defaultBlockState());
        int crateX = this.centerX + dir.dx * (startDist + 3) + perpX * 2;
        int crateZ = this.centerZ + dir.dz * (startDist + 3) + perpZ * 2;
        setIfInside(level, chunkBox, pos.set(crateX, deckY + 1, crateZ),
                ModCompatPalette.marketCrate(startDist, toDirection(dir),
                        ModBlocks.MARKET_SPICE_CRATE.get().defaultBlockState()
                                .setValue(MarketSpiceCrateBlock.FACING, toDirection(dir))
                                .setValue(MarketSpiceCrateBlock.VARIANT, 1)));

        int chestX = this.centerX + dir.dx * (startDist + 2) - perpX * 2;
        int chestZ = this.centerZ + dir.dz * (startDist + 2) - perpZ * 2;
        placeLootChest(level, chunkBox, chestX, deckY + 1, chestZ, toDirection(dir), SHOP_LOOT, random);

        // 3. Charming moored Mediterranean wooden sailboat floating gently beside the quay
        int sideSign = pier.boatOnRight() ? 1 : -1;
        int boatDist = startDist + 6;
        int boatPerp = sideSign * 5;
        buildMooredSailboat(level, chunkBox,
                this.centerX + dir.dx * boatDist + perpX * boatPerp,
                this.centerZ + dir.dz * boatDist + perpZ * boatPerp,
                dir);
    }

    /**
     * Compact wooden skiff / coastal sailboat moored beside a Carn quay (length 7, beam 3, cream sail).
     */
    private void buildMooredSailboat(WorldGenLevel level, BoundingBox chunkBox, int bx, int bz, Facing heading) {
        int waterY = this.seaLevel;
        int fx = heading.dx;
        int fz = heading.dz;
        int rx = -heading.dz;
        int rz = heading.dx;
        Direction bowDir = toDirection(heading);
        Direction sternDir = bowDir.getOpposite();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // Hull (length -3..+3 along heading, beam -1..+1)
        for (int l = -3; l <= 3; l++) {
            int halfBeam = (Math.abs(l) == 3) ? 0 : 1;
            for (int w = -halfBeam; w <= halfBeam; w++) {
                int wx = bx + fx * l + rx * w;
                int wz = bz + fz * l + rz * w;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) {
                    continue;
                }
                // Keel & deck at seaLevel
                setIfInside(level, chunkBox, pos.set(wx, waterY, wz),
                        (Math.abs(l) == 3) ? Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP)
                                : Blocks.SPRUCE_PLANKS.defaultBlockState());
                // Raised gunwales & bow/stern stems at seaLevel + 1
                if (Math.abs(l) == 3) {
                    setIfInside(level, chunkBox, pos.set(wx, waterY + 1, wz), Blocks.DARK_OAK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, l > 0 ? sternDir : bowDir)
                            .setValue(StairBlock.HALF, Half.BOTTOM));
                } else if (Math.abs(w) == 1) {
                    setIfInside(level, chunkBox, pos.set(wx, waterY + 1, wz), Blocks.SPRUCE_SLAB.defaultBlockState());
                } else if (l == -2) {
                    setIfInside(level, chunkBox, pos.set(wx, waterY + 1, wz), Blocks.BARREL.defaultBlockState());
                }
            }
        }
        // Bow lantern
        setIfInside(level, chunkBox, pos.set(bx + fx * 3, waterY + 2, bz + fz * 3), Blocks.LANTERN.defaultBlockState());
        // Mast + billowing cream lateen-style sail
        for (int dy = 1; dy <= 5; dy++) {
            setIfInside(level, chunkBox, pos.set(bx, waterY + dy, bz), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        for (int dy = 2; dy <= 4; dy++) {
            for (int w = -1; w <= 1; w++) {
                if (dy == 4 && Math.abs(w) == 1) {
                    continue;
                }
                int sailForward = (w == 0) ? 1 : 0;
                setIfInside(level, chunkBox, pos.set(bx + fx * sailForward + rx * w, waterY + dy, bz + fz * sailForward + rz * w),
                        (dy == 3 && w == 0) ? Blocks.WOOL.lightBlue().defaultBlockState() : Blocks.WOOL.white().defaultBlockState());
            }
        }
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

    /**
     * Three weathered Mediterranean Carn wall finishes: ivory limewash, warm sunlit cream stucco,
     * and rustic exposed stone-and-plaster with mossy rubble stone plinths (Carn/v2 00:16, 00:20, 00:31).
     */
    private static BlockState pickHouseWall(int x, int y, int z, int localY, int wallVariant) {
        int h = hash(x * 3 + y * 7, z * 5 - y * 11);
        // Rustic stone plinth on lower 2 blocks
        if (localY <= 2) {
            return switch (h % 5) {
                case 0 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                case 1, 2 -> Blocks.STONE_BRICKS.defaultBlockState();
                case 3 -> Blocks.ANDESITE.defaultBlockState();
                default -> Blocks.COBBLESTONE.defaultBlockState();
            };
        }
        // Subtle exposed stone patches piercing aged plaster
        if ((h % 11) == 0) {
            return ((h & 1) == 0) ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
        }
        BlockState fallback = switch (wallVariant % 3) {
            case 0 -> switch (h & 3) {
                case 0, 1 -> Blocks.CALCITE.defaultBlockState();
                case 2 -> Blocks.POLISHED_CALCITE.defaultBlockState();
                default -> Blocks.DIORITE.defaultBlockState();
            };
            case 1 -> switch (h & 3) {
                case 0 -> Blocks.CALCITE.defaultBlockState();
                case 1, 2 -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                default -> Blocks.DIORITE.defaultBlockState();
            };
            default -> switch (h % 5) {
                case 0, 1 -> Blocks.CALCITE.defaultBlockState();
                case 2 -> Blocks.STONE_BRICKS.defaultBlockState();
                case 3 -> Blocks.DIORITE.defaultBlockState();
                default -> Blocks.ANDESITE.defaultBlockState();
            };
        };
        return ModCompatPalette.plaster(h, wallVariant, fallback);
    }

    private static BlockState pickWhitePlaster(int x, int y, int z, boolean nearGround) {
        int h = hash(x * 3 + y, z * 5 - y);
        if (nearGround && (h % 4 == 0)) {
            return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }
        BlockState fallback = switch (h & 3) {
            case 0, 1 -> Blocks.CALCITE.defaultBlockState();
            case 2 -> Blocks.DIORITE.defaultBlockState();
            default -> Blocks.POLISHED_CALCITE.defaultBlockState();
        };
        return ModCompatPalette.plaster(h, 0, fallback);
    }

    private static BlockState persistentLeaves(Block leavesBlock) {
        return leavesBlock.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    private static BlockState vineClingingTo(Direction wallDirection) {
        BlockState state = Blocks.VINE.defaultBlockState();
        return switch (wallDirection) {
            case NORTH -> state.setValue(VineBlock.NORTH, true);
            case SOUTH -> state.setValue(VineBlock.SOUTH, true);
            case WEST -> state.setValue(VineBlock.WEST, true);
            case EAST -> state.setValue(VineBlock.EAST, true);
            default -> state;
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

    private static void setIfAir(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state) {
        if (box.isInside(pos) && level.getBlockState(pos).isAir()) {
            setIfInside(level, box, pos, state);
        }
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
