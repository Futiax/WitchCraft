package com.witchatelier.mc.world.structure;

import com.witchatelier.mc.AtelierConfig;
import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Runtime soft-compatibility palette for Mage Island (Carn) worldgen.
 * Detects installed building mods (Builder's Delight, Supplementaries, Quark, Chipped, Create, Macaw's,
 * Decorative Blocks, Handcrafted, Another Furniture, Farmer's Delight) and safely resolves matching
 * decorative blocks from the block registry with zero hard dependencies and automatic fallbacks.
 */
public final class ModCompatPalette {
    private static volatile boolean initialized;
    private static final List<Block> PLASTER_LIGHT = new ArrayList<>();
    private static final List<Block> PLASTER_WARM = new ArrayList<>();
    private static final List<Block> ROOF_SLATE_STAIRS = new ArrayList<>();
    private static final List<Block> SHUTTERS = new ArrayList<>();
    private static final List<Block> HANGING_LANTERNS = new ArrayList<>();
    private static final List<Block> STANDING_LANTERNS = new ArrayList<>();
    private static final List<Block> MARKET_CRATES = new ArrayList<>();
    private static final List<Block> FLOWER_PLANTERS = new ArrayList<>();
    private static final List<Block> BENCHES = new ArrayList<>();
    private static final List<Block> APOTHECARY_JARS = new ArrayList<>();
    private static final List<Block> FRAMED_GLASS = new ArrayList<>();

    private ModCompatPalette() {
    }

    /** Re-scans registries on demand (safe to call from worldgen threads). */
    public static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (ModCompatPalette.class) {
            if (initialized) {
                return;
            }
            refreshLocked();
            initialized = true;
        }
    }

    /** Clears cached pools so config reloads take effect immediately. */
    public static synchronized void invalidate() {
        initialized = false;
    }

    private static void refreshLocked() {
        PLASTER_LIGHT.clear();
        PLASTER_WARM.clear();
        ROOF_SLATE_STAIRS.clear();
        SHUTTERS.clear();
        HANGING_LANTERNS.clear();
        STANDING_LANTERNS.clear();
        MARKET_CRATES.clear();
        FLOWER_PLANTERS.clear();
        BENCHES.clear();
        APOTHECARY_JARS.clear();
        FRAMED_GLASS.clear();

        if (!AtelierConfig.isModCompatEnabled()) {
            return;
        }

        Set<String> activeMods = new LinkedHashSet<>();

        // 1. Builder's Delight (buildersdelight)
        if (isActive("buildersdelight", AtelierConfig.COMPAT_BUILDERS_DELIGHT)) {
            activeMods.add("buildersdelight");
            collect(PLASTER_LIGHT, "buildersdelight",
                    "calcite_1", "calcite_2", "calcite_3", "calcite_4",
                    "diorite_1", "diorite_2", "diorite_3", "diorite_4",
                    "quartz_1", "quartz_2");
            collect(PLASTER_WARM, "buildersdelight",
                    "sandstone_1", "sandstone_2", "sandstone_3", "sandstone_4",
                    "limestone_1", "limestone_2", "limestone_3");
            collect(HANGING_LANTERNS, "buildersdelight",
                    "lantern_1", "lantern_2", "lantern_3", "lantern_4", "lantern_5");
            collect(STANDING_LANTERNS, "buildersdelight",
                    "lantern_1", "lantern_2", "lantern_3", "lantern_4");
            collect(FRAMED_GLASS, "buildersdelight",
                    "glass_1", "glass_2", "glass_3", "glass_4", "glass_5", "glass_6");
        }

        // 2. Supplementaries (supplementaries)
        if (isActive("supplementaries", AtelierConfig.COMPAT_SUPPLEMENTARIES)) {
            activeMods.add("supplementaries");
            collect(FLOWER_PLANTERS, "supplementaries", "flower_box");
            collect(APOTHECARY_JARS, "supplementaries", "jar", "urn", "goblet");
            collect(HANGING_LANTERNS, "supplementaries", "copper_lantern", "brass_lantern", "crimson_lantern");
            collect(STANDING_LANTERNS, "supplementaries", "copper_lantern", "brass_lantern", "candle_holder");
            collect(PLASTER_WARM, "supplementaries", "daub", "daub_frame");
        }

        // 3. Quark (quark)
        if (isActive("quark", AtelierConfig.COMPAT_QUARK)) {
            activeMods.add("quark");
            collect(PLASTER_LIGHT, "quark", "limestone", "polished_limestone", "limestone_bricks", "calcite_bricks");
            collect(PLASTER_WARM, "quark", "limestone_bricks", "jasper_bricks", "shale_bricks");
            collect(ROOF_SLATE_STAIRS, "quark", "shale_bricks_stairs", "blue_nether_bricks_stairs", "duskbound_block_stairs");
            collect(HANGING_LANTERNS, "quark", "paper_lantern", "paper_lantern_sakura");
        }

        // 4. Chipped (chipped)
        if (isActive("chipped", AtelierConfig.COMPAT_CHIPPED)) {
            activeMods.add("chipped");
            collect(PLASTER_LIGHT, "chipped",
                    "smooth_calcite", "bricks_calcite", "cobbled_calcite", "inlaid_calcite",
                    "smooth_diorite", "bricks_diorite", "tiled_diorite");
            collect(PLASTER_WARM, "chipped",
                    "smooth_sandstone", "bricks_sandstone", "small_sandstone_bricks", "carved_sandstone");
        }

        // 5. Create & Create Deco (create / createdeco)
        if (isActive("create", AtelierConfig.COMPAT_CREATE)) {
            activeMods.add("create");
            collect(PLASTER_WARM, "create", "cut_limestone", "cut_limestone_bricks", "small_limestone_bricks", "polished_cut_limestone");
            collect(PLASTER_LIGHT, "create", "cut_calcite", "cut_calcite_bricks", "small_calcite_bricks", "cut_diorite_bricks");
            collect(ROOF_SLATE_STAIRS, "create", "cut_deepslate_brick_stairs", "small_deepslate_brick_stairs", "cut_asurine_brick_stairs");
            collect(FRAMED_GLASS, "create", "framed_glass", "tiled_glass", "ornate_iron_window");
        }

        // 6. Macaw's Mods (mcwwindows, mcwlights, mcwroofs)
        if (AtelierConfig.allow(AtelierConfig.COMPAT_MACAWS)) {
            if (isLoaded("mcwwindows")) {
                activeMods.add("mcwwindows");
                collect(SHUTTERS, "mcwwindows",
                        "spruce_shutter", "dark_oak_shutter", "oak_shutter",
                        "spruce_louvered_shutter", "dark_oak_louvered_shutter");
            }
            if (isLoaded("mcwlights")) {
                activeMods.add("mcwlights");
                collect(HANGING_LANTERNS, "mcwlights", "classic_street_lamp", "tavern_lantern", "iron_lantern", "covered_lantern");
                collect(STANDING_LANTERNS, "mcwlights", "tavern_lantern", "classic_street_lamp", "garden_light");
            }
            if (isLoaded("mcwroofs")) {
                activeMods.add("mcwroofs");
                collect(ROOF_SLATE_STAIRS, "mcwroofs", "deepslate_tiles_roof", "deepslate_bricks_roof", "stone_bricks_roof");
            }
        }

        // 7. Decorative Blocks (decorative_blocks)
        if (isActive("decorative_blocks", AtelierConfig.COMPAT_DECORATIVE_BLOCKS)) {
            activeMods.add("decorative_blocks");
            collect(HANGING_LANTERNS, "decorative_blocks", "chandelier", "soul_chandelier");
            collect(STANDING_LANTERNS, "decorative_blocks", "brazier");
        }

        // 8. Handcrafted (handcrafted)
        if (isActive("handcrafted", AtelierConfig.COMPAT_HANDCRAFTED)) {
            activeMods.add("handcrafted");
            collect(BENCHES, "handcrafted", "spruce_bench", "dark_oak_bench", "oak_bench");
            collect(APOTHECARY_JARS, "handcrafted", "terracotta_thin_pot", "terracotta_medium_pot", "blue_glazed_thin_pot");
        }

        // 9. Another Furniture (another_furniture)
        if (isActive("another_furniture", AtelierConfig.COMPAT_ANOTHER_FURNITURE)) {
            activeMods.add("another_furniture");
            collect(SHUTTERS, "another_furniture", "spruce_shutter", "dark_oak_shutter", "oak_shutter");
            collect(FLOWER_PLANTERS, "another_furniture", "spruce_planter_box", "dark_oak_planter_box", "oak_planter_box");
            collect(BENCHES, "another_furniture", "spruce_bench", "dark_oak_bench", "oak_bench");
        }

        // 10. Farmer's Delight (farmersdelight)
        if (isActive("farmersdelight", AtelierConfig.COMPAT_FARMERS_DELIGHT)) {
            activeMods.add("farmersdelight");
            collect(MARKET_CRATES, "farmersdelight",
                    "carrot_crate", "potato_crate", "beetroot_crate", "cabbage_crate",
                    "tomato_crate", "onion_crate", "rice_bag", "basket");
        }

        if (!activeMods.isEmpty()) {
            WitchAtelierMod.LOGGER.info("Mage Island soft-compat active for building mods: {}", activeMods);
        }
    }

    private static boolean isLoaded(String modId) {
        try {
            ModList modList = ModList.get();
            return modList != null && modList.isLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isActive(String modId, net.neoforged.neoforge.common.ModConfigSpec.BooleanValue toggle) {
        return AtelierConfig.allow(toggle) && isLoaded(modId);
    }

    private static void collect(List<Block> target, String namespace, String... paths) {
        for (String path : paths) {
            Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath(namespace, path));
            block.ifPresent(target::add);
        }
    }

    // -------------------------------------------------------------------------
    // Palette accessors used by MageIslandPiece (with guaranteed safe fallback)
    // -------------------------------------------------------------------------

    /** Blends compat limestone/plaster masonry ~35% of the time when building mods are installed. */
    public static BlockState plaster(int hash, int wallVariant, BlockState fallback) {
        ensureInitialized();
        List<Block> pool = (wallVariant == 1 && !PLASTER_WARM.isEmpty()) ? PLASTER_WARM : PLASTER_LIGHT;
        if (pool.isEmpty() || (hash % 3) != 0) {
            return fallback;
        }
        return pool.get(Math.floorMod(hash / 3, pool.size())).defaultBlockState();
    }

    /** Optional compat slate/shingle roof stair preserving facing & half safely. */
    public static BlockState roofStair(int hash, Direction facing, Half half, BlockState fallback) {
        ensureInitialized();
        if (ROOF_SLATE_STAIRS.isEmpty() || (hash % 4) != 0) {
            return fallback;
        }
        Block block = ROOF_SLATE_STAIRS.get(Math.floorMod(hash / 4, ROOF_SLATE_STAIRS.size()));
        BlockState state = block.defaultBlockState();
        if (half == Half.TOP && !state.hasProperty(BlockStateProperties.HALF)) {
            return fallback;
        }
        state = trySet(state, BlockStateProperties.HORIZONTAL_FACING, facing);
        state = trySet(state, BlockStateProperties.HALF, half);
        return state;
    }

    /** Uses real wooden shutters from Supplementaries / Macaw's Windows / Another Furniture when installed. */
    public static BlockState shutter(Direction outDir, int hash, BlockState fallback) {
        ensureInitialized();
        if (SHUTTERS.isEmpty()) {
            return fallback;
        }
        Block block = SHUTTERS.get(Math.floorMod(hash, SHUTTERS.size()));
        BlockState state = block.defaultBlockState();
        state = trySet(state, BlockStateProperties.HORIZONTAL_FACING, outDir);
        state = trySet(state, BlockStateProperties.OPEN, true);
        return state;
    }

    /** Blends compat hanging or standing lanterns into street lamps and interiors. */
    public static BlockState lantern(boolean hanging, int hash, BlockState fallback) {
        ensureInitialized();
        List<Block> pool = hanging ? HANGING_LANTERNS : STANDING_LANTERNS;
        if (pool.isEmpty() || (hash % 3) != 0) {
            return fallback;
        }
        Block block = pool.get(Math.floorMod(hash / 3, pool.size()));
        BlockState state = block.defaultBlockState();
        state = trySet(state, BlockStateProperties.HANGING, hanging);
        return state;
    }

    /** Blends Farmer's Delight crates/baskets alongside our custom Market Spice Crates in Carn's market streets. */
    public static BlockState marketCrate(int hash, Direction facing, BlockState fallback) {
        ensureInitialized();
        if (MARKET_CRATES.isEmpty() || (hash % 2) == 0) {
            return fallback;
        }
        Block block = MARKET_CRATES.get(Math.floorMod(hash / 2, MARKET_CRATES.size()));
        return trySet(block.defaultBlockState(), BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    /** Window sill planter boxes (Supplementaries / Another Furniture) when present. */
    public static BlockState flowerPlanter(Direction outDir, int hash, BlockState fallback) {
        ensureInitialized();
        if (FLOWER_PLANTERS.isEmpty()) {
            return fallback;
        }
        Block block = FLOWER_PLANTERS.get(Math.floorMod(hash, FLOWER_PLANTERS.size()));
        return trySet(block.defaultBlockState(), BlockStateProperties.HORIZONTAL_FACING, outDir);
    }

    /** Wooden benches for sunlit plazas & wide avenues (Handcrafted / Another Furniture). */
    public static BlockState plazaBench(Direction facing, int hash, BlockState fallback) {
        ensureInitialized();
        if (BENCHES.isEmpty()) {
            return fallback;
        }
        Block block = BENCHES.get(Math.floorMod(hash, BENCHES.size()));
        return trySet(block.defaultBlockState(), BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    /** Extra decorative jars / urns for the Starry Silverwood Shop & apothecary shelves. */
    public static BlockState apothecaryJar(int hash, BlockState fallback) {
        ensureInitialized();
        if (APOTHECARY_JARS.isEmpty() || (hash % 2) == 0) {
            return fallback;
        }
        return APOTHECARY_JARS.get(Math.floorMod(hash / 2, APOTHECARY_JARS.size())).defaultBlockState();
    }

    /** Optional framed glass accent for houses when Builder's Delight or Create is installed. */
    public static BlockState framedGlass(int hash, BlockState fallback) {
        ensureInitialized();
        if (FRAMED_GLASS.isEmpty() || (hash % 3) != 0) {
            return fallback;
        }
        return FRAMED_GLASS.get(Math.floorMod(hash / 3, FRAMED_GLASS.size())).defaultBlockState();
    }

    private static <T extends Comparable<T>> BlockState trySet(BlockState state, Property<T> property, T value) {
        return state.hasProperty(property) ? state.setValue(property, value) : state;
    }
}
