package com.witchatelier.mc.world.structure;

import com.witchatelier.core.worldgen.HouseInteriorPlan.Part;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Turns the abstract furniture of the interior plans into blocks. Shelves and chests, which hold items, are left to the piece. */
final class InteriorBlocks {
    private InteriorBlocks() {
    }

    static BlockState of(Part part, Direction facing, int variant) {
        BlockState state = switch (part) {
            case OPENING -> Blocks.AIR.defaultBlockState();
            case STAIRS, CHAIR -> Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
            case LADDER -> Blocks.LADDER.defaultBlockState();
            case CHIMNEY -> ((variant & 1) == 0 ? Blocks.STONE_BRICKS : Blocks.CALCITE).defaultBlockState();
            case HEARTH_BRICK -> Blocks.BRICKS.defaultBlockState();
            case CHIMNEY_TOP, HEARTH_FIRE, FLASK_FIRE -> Blocks.CAMPFIRE.defaultBlockState();
            case FENCE -> Blocks.SPRUCE_FENCE.defaultBlockState();
            case LANTERN -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            case RUG -> rug(variant).defaultBlockState();
            case TABLE -> Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            case CANDLE -> candle(variant).defaultBlockState()
                    .setValue(CandleBlock.CANDLES, 1 + Math.floorMod(variant, 3))
                    .setValue(CandleBlock.LIT, true);
            case POT_PLANT -> potted(variant).defaultBlockState();
            case HANGING_ROOTS -> Blocks.HANGING_ROOTS.defaultBlockState();
            case BARREL -> Blocks.BARREL.defaultBlockState();
            case SHELF -> Blocks.BOOKSHELF.defaultBlockState();
            case CHEST -> Blocks.CHEST.defaultBlockState();
            case BED_HEAD -> bed(variant).defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD);
            case BED_FOOT -> bed(variant).defaultBlockState().setValue(BedBlock.PART, BedPart.FOOT);
            case COUNTER -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case DESK -> ModBlocks.SILVERWOOD_PLANKS.get().defaultBlockState();
            case INKWELL -> ModBlocks.INKWELL.get().defaultBlockState().setValue(InkwellBlock.LEVEL, 3);
            case LECTERN -> Blocks.LECTERN.defaultBlockState();
            case CRAFTING -> Blocks.CRAFTING_TABLE.defaultBlockState();
            case FURNACE -> Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
            case SMOKER -> Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.LIT, true);
            case CAULDRON -> Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
            case COMPOSTER -> Blocks.COMPOSTER.defaultBlockState();
            case LOOM -> Blocks.LOOM.defaultBlockState();
            case WOOL -> wool(variant).defaultBlockState();
            case STONECUTTER -> Blocks.STONECUTTER.defaultBlockState();
            case DECORATED_POT -> Blocks.DECORATED_POT.defaultBlockState();
            case CLAY -> ((variant & 1) == 0 ? Blocks.CLAY : Blocks.TERRACOTTA).defaultBlockState();
            case CARTOGRAPHY -> Blocks.CARTOGRAPHY_TABLE.defaultBlockState();
            case GRINDSTONE -> Blocks.GRINDSTONE.defaultBlockState();
            case FLETCHING -> Blocks.FLETCHING_TABLE.defaultBlockState();
            case KELP -> Blocks.DRIED_KELP_BLOCK.defaultBlockState();
            case HAY -> Blocks.HAY_BLOCK.defaultBlockState();
            case PLANTER -> Blocks.MOSS_BLOCK.defaultBlockState();
            case PLANT -> plant(variant);
            case BREWING -> Blocks.BREWING_STAND.defaultBlockState();
            case FLASK -> ModBlocks.EVAPORATION_FLASK.get().defaultBlockState()
                    .setValue(EvaporationFlaskBlock.BOILING, true)
                    .setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true)
                    .setValue(EvaporationFlaskBlock.STAGE, 1 + Math.floorMod(variant, 6));
            case CAKE -> Blocks.CAKE.defaultBlockState();
        };
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        if (part == Part.BARREL) {
            return state.setValue(BlockStateProperties.FACING, facing);
        }
        return state;
    }

    static BlockState plant(int variant) {
        return (switch (Math.floorMod(variant, 9)) {
            case 0 -> ModBlocks.AZUREMOON_FLOWER.get();
            case 1 -> ModBlocks.TRANQUILEAF.get();
            case 2 -> ModBlocks.DIADEM_HERB.get();
            case 3 -> ModBlocks.MILLFLOWER.get();
            case 4 -> ModBlocks.HORNCAPS.get();
            case 5 -> ModBlocks.WILLOWGRAPE.get();
            case 6 -> ModBlocks.CLIMBING_DEWBERRY.get();
            case 7 -> ModBlocks.SEABRIAR.get();
            default -> ModBlocks.CARAPACE_YAM.get();
        }).defaultBlockState();
    }

    private static Block potted(int variant) {
        return switch (Math.floorMod(variant, 6)) {
            case 0 -> Blocks.POTTED_FERN;
            case 1 -> Blocks.POTTED_ALLIUM;
            case 2 -> Blocks.POTTED_CORNFLOWER;
            case 3 -> Blocks.POTTED_DANDELION;
            case 4 -> Blocks.POTTED_POPPY;
            default -> Blocks.POTTED_AZALEA;
        };
    }

    private static Block candle(int variant) {
        return switch (Math.floorMod(variant, 4)) {
            case 0 -> Blocks.CANDLE;
            case 1 -> Blocks.DYED_CANDLE.white();
            case 2 -> Blocks.DYED_CANDLE.yellow();
            default -> Blocks.DYED_CANDLE.lightBlue();
        };
    }

    private static Block bed(int variant) {
        return switch (Math.floorMod(variant, 6)) {
            case 0 -> Blocks.BED.white();
            case 1 -> Blocks.BED.cyan();
            case 2 -> Blocks.BED.brown();
            case 3 -> Blocks.BED.green();
            case 4 -> Blocks.BED.blue();
            default -> Blocks.BED.red();
        };
    }

    private static Block rug(int variant) {
        return switch (Math.floorMod(variant, 9)) {
            case 0 -> Blocks.CARPET.brown();
            case 1 -> Blocks.CARPET.orange();
            case 2 -> Blocks.CARPET.green();
            case 3 -> Blocks.CARPET.lime();
            case 4 -> Blocks.CARPET.blue();
            case 5 -> Blocks.CARPET.lightBlue();
            case 6 -> Blocks.CARPET.red();
            case 7 -> Blocks.CARPET.white();
            default -> Blocks.CARPET.cyan();
        };
    }

    private static Block wool(int variant) {
        return switch (Math.floorMod(variant, 6)) {
            case 0 -> Blocks.WOOL.white();
            case 1 -> Blocks.WOOL.lightBlue();
            case 2 -> Blocks.WOOL.red();
            case 3 -> Blocks.WOOL.brown();
            case 4 -> Blocks.WOOL.yellow();
            default -> Blocks.WOOL.cyan();
        };
    }
}
