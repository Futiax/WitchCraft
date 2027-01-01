package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.ApothecaryVialRackBlock;
import com.witchatelier.mc.block.AtelierLatticeGlassBlock;
import com.witchatelier.mc.block.AtelierPendantLampBlock;
import com.witchatelier.mc.block.AtelierPlantBlock;
import com.witchatelier.mc.block.BeastwardTabletBlock;
import com.witchatelier.mc.block.CloudBlock;
import com.witchatelier.mc.block.DriedHerbBundleBlock;
import com.witchatelier.mc.block.DustCloudBlock;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.FloatglowLampBlock;
import com.witchatelier.mc.block.GlowstonePathBlock;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.block.MarketSpiceCrateBlock;
import com.witchatelier.mc.block.PenDisplayRackBlock;
import com.witchatelier.mc.block.SilverwoodBranchMatureBlock;
import com.witchatelier.mc.block.SilverwoodBranchYoungBlock;
import com.witchatelier.mc.block.SilverwoodLeavesBlock;
import com.witchatelier.mc.block.SilverwoodLogBlock;
import com.witchatelier.mc.block.SilverwoodSaplingBlock;
import com.witchatelier.mc.block.SilverwoodSpiralStairBlock;
import com.witchatelier.mc.block.SpellDetectorBlock;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(WitchAtelierMod.MOD_ID);

    public static final DeferredBlock<SilverwoodLogBlock> SILVERWOOD_LOG = BLOCKS.registerBlock(
            "silverwood_log",
            SilverwoodLogBlock::new,
            props -> props
                    .randomTicks()
                    .mapColor(MapColor.QUARTZ)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F)
                    .sound(BlockSoundSets.WOOD)
                    .ignitedByLava()
    );

    public static final DeferredBlock<RotatedPillarBlock> SILVERWOOD_WOOD = BLOCKS.registerBlock(
            "silverwood_wood",
            RotatedPillarBlock::new,
            props -> props
                    .mapColor(MapColor.QUARTZ)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F)
                    .sound(BlockSoundSets.WOOD)
                    .ignitedByLava()
    );

    public static final DeferredBlock<Block> SILVERWOOD_PLANKS = BLOCKS.registerSimpleBlock(
            "silverwood_planks",
            props -> props
                    .mapColor(MapColor.QUARTZ)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F)
                    .sound(BlockSoundSets.WOOD)
                    .ignitedByLava()
    );

    public static final DeferredBlock<SilverwoodLeavesBlock> SILVERWOOD_LEAVES = BLOCKS.registerBlock(
            "silverwood_leaves",
            SilverwoodLeavesBlock::new,
            props -> props
                    .mapColor(MapColor.SNOW)
                    .strength(0.2F)
                    .randomTicks()
                    .sound(BlockSoundSets.GRASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, entityType) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos, aabb) -> false)
                    .ignitedByLava()
                    .pushReaction(PushReaction.POPPED)
    );

    public static final DeferredBlock<SilverwoodSaplingBlock> SILVERWOOD_SAPLING = BLOCKS.registerBlock(
            "silverwood_sapling",
            SilverwoodSaplingBlock::new,
            props -> props
                    .mapColor(MapColor.SNOW)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .sound(BlockSoundSets.GRASS)
                    .pushReaction(PushReaction.POPPED)
    );

    public static final DeferredBlock<SilverwoodBranchYoungBlock> SILVERWOOD_BRANCH_YOUNG = BLOCKS.registerBlock(
            "silverwood_branch_young",
            SilverwoodBranchYoungBlock::new,
            props -> props
                    .mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .strength(0.2F)
                    .sound(BlockSoundSets.GRASS)
                    .noOcclusion()
                    .pushReaction(PushReaction.POPPED)
    );

    public static final DeferredBlock<SilverwoodBranchMatureBlock> SILVERWOOD_BRANCH_MATURE = BLOCKS.registerBlock(
            "silverwood_branch_mature",
            SilverwoodBranchMatureBlock::new,
            props -> props
                    .mapColor(MapColor.QUARTZ)
                    .noCollision()
                    .strength(0.3F)
                    .sound(BlockSoundSets.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.POPPED)
    );

    public static final DeferredBlock<EvaporationFlaskBlock> EVAPORATION_FLASK = BLOCKS.registerBlock(
            "evaporation_flask",
            EvaporationFlaskBlock::new,
            props -> props
                    .mapColor(MapColor.NONE)
                    .strength(0.5F)
                    .sound(BlockSoundSets.GLASS)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(EvaporationFlaskBlock.BOILING) ? 4 : 0)
    );

    public static final DeferredBlock<InkwellBlock> INKWELL = BLOCKS.registerBlock(
            "inkwell",
            InkwellBlock::new,
            props -> props
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(0.6F)
                    .sound(BlockSoundSets.GLASS)
                    .noOcclusion()
    );

    // Carn & Starry Silverwood Shop Architectural & Apothecary Blocks
    public static final DeferredBlock<ApothecaryVialRackBlock> APOTHECARY_VIAL_RACK = BLOCKS.registerBlock(
            "apothecary_vial_rack",
            ApothecaryVialRackBlock::new,
            props -> props
                    .mapColor(MapColor.COLOR_BROWN)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(1.8F, 2.5F)
                    .sound(BlockSoundSets.WOOD)
                    .noOcclusion()
                    .ignitedByLava()
    );

    public static final DeferredBlock<AtelierLatticeGlassBlock> ATELIER_LATTICE_GLASS = BLOCKS.registerBlock(
            "atelier_lattice_glass",
            AtelierLatticeGlassBlock::new,
            props -> props
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .instrument(NoteBlockInstrument.HAT)
                    .strength(0.4F)
                    .sound(BlockSoundSets.GLASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, entityType) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos, aabb) -> false)
    );

    public static final DeferredBlock<PenDisplayRackBlock> PEN_DISPLAY_RACK = BLOCKS.registerBlock(
            "pen_display_rack",
            PenDisplayRackBlock::new,
            props -> props
                    .mapColor(MapColor.COLOR_BROWN)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(1.0F)
                    .sound(BlockSoundSets.WOOD)
                    .noOcclusion()
                    .ignitedByLava()
    );

    public static final DeferredBlock<AtelierPendantLampBlock> ATELIER_PENDANT_LAMP = BLOCKS.registerBlock(
            "atelier_pendant_lamp",
            AtelierPendantLampBlock::new,
            props -> props
                    .mapColor(MapColor.METAL)
                    .strength(1.2F)
                    .sound(BlockSoundSets.LANTERN)
                    .noOcclusion()
                    .lightLevel(state -> 15)
    );

    public static final DeferredBlock<GlowstonePathBlock> GLOWSTONE_PATH = BLOCKS.registerBlock(
            "glowstone_path",
            GlowstonePathBlock::new,
            props -> props
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(1.5F, 6.0F)
                    .sound(BlockSoundSets.STONE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(GlowstonePathBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<FloatglowLampBlock> FLOATGLOW_LAMP = BLOCKS.registerBlock(
            "floatglow_lamp",
            FloatglowLampBlock::new,
            props -> props
                    .mapColor(MapColor.METAL)
                    .strength(1.0F)
                    .sound(BlockSoundSets.LANTERN)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(FloatglowLampBlock.LIT) ? 15 : 0)
    );

    public static final DeferredBlock<BeastwardTabletBlock> BEASTWARD_TABLET = BLOCKS.registerBlock(
            "beastward_tablet",
            BeastwardTabletBlock::new,
            props -> props
                    .mapColor(MapColor.TERRACOTTA_BROWN)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(2.0F, 6.0F)
                    .sound(BlockSoundSets.STONE)
                    .lightLevel(state -> state.getValue(BeastwardTabletBlock.ACTIVE) ? 7 : 0)
    );

    public static final DeferredBlock<MarketSpiceCrateBlock> MARKET_SPICE_CRATE = BLOCKS.registerBlock(
            "market_spice_crate",
            MarketSpiceCrateBlock::new,
            props -> props
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(1.5F, 2.0F)
                    .sound(BlockSoundSets.WOOD)
                    .noOcclusion()
                    .ignitedByLava()
    );

    public static final DeferredBlock<DriedHerbBundleBlock> DRIED_HERB_BUNDLE = BLOCKS.registerBlock(
            "dried_herb_bundle",
            DriedHerbBundleBlock::new,
            props -> props
                    .mapColor(MapColor.PLANT)
                    .noCollision()
                    .instabreak()
                    .sound(BlockSoundSets.GRASS)
                    .noOcclusion()
                    .pushReaction(PushReaction.POPPED)
    );

    public static final DeferredBlock<SilverwoodSpiralStairBlock> SILVERWOOD_SPIRAL_STAIR = BLOCKS.registerBlock(
            "silverwood_spiral_stair",
            SilverwoodSpiralStairBlock::new,
            props -> props
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F)
                    .sound(BlockSoundSets.WOOD)
                    .noOcclusion()
                    .ignitedByLava()
    );

    /** Same, out of the ground: see {@link DustCloudBlock}. */
    public static final DeferredBlock<DustCloudBlock> DUST_CLOUD = BLOCKS.registerBlock(
            "dust_cloud",
            DustCloudBlock::new,
            props -> props
                    .mapColor(MapColor.SAND)
                    .strength(0.2F)
                    .sound(BlockSoundSets.SAND)
                    .noOcclusion()
                    .fallDistanceReduction(1.0F)
                    .isValidSpawn((state, level, pos, entityType) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
    );

    /** Only spells make it, for as long as they last. */
    public static final DeferredBlock<CloudBlock> CLOUD = BLOCKS.registerBlock(
            "cloud",
            CloudBlock::new,
            props -> props
                    .mapColor(MapColor.SNOW)
                    .strength(0.2F)
                    .sound(BlockSoundSets.WOOL)
                    .noOcclusion()
                    .bounceRestitution(0.8F)
                    .fallDistanceReduction(1.0F)
                    .isValidSpawn((state, level, pos, entityType) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos, aabb) -> false)
                    .pushReaction(PushReaction.POPPED)
    );

    /** Tells which spells reach a place. Only a tool: it cannot be crafted. */
    public static final DeferredBlock<SpellDetectorBlock> SPELL_DETECTOR = BLOCKS.registerBlock(
            "spell_detector",
            SpellDetectorBlock::new,
            props -> props
                    .mapColor(MapColor.STONE)
                    .strength(0.5F)
                    .sound(BlockSoundSets.GLASS)
                    .noOcclusion()
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos, aabb) -> false)
                    .lightLevel(state -> state.getValue(SpellDetectorBlock.POWERED) ? 7 : 0)
    );

    // Canon Witch Hat Atelier Plants (Category:Plants — very rare in the wild, also traded by Atelier Merchants)
    public static final DeferredBlock<AtelierPlantBlock> AZUREMOON_FLOWER = registerPlant(
            "azuremoon_flower", MobEffects.NIGHT_VISION, 8.0F, false, 6);
    public static final DeferredBlock<AtelierPlantBlock> DIADEM_HERB = registerPlant(
            "diadem_herb", MobEffects.LUCK, 10.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> GUARD_BRIAR = registerPlant(
            "guard_briar", MobEffects.RESISTANCE, 6.0F, true, 0);
    public static final DeferredBlock<AtelierPlantBlock> MILLFLOWER = registerPlant(
            "millflower", MobEffects.INVISIBILITY, 6.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> SEABRIAR = registerPlant(
            "seabriar", MobEffects.WATER_BREATHING, 8.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> SLEEPING_WILLOW = registerPlant(
            "sleeping_willow", MobEffects.SLOW_FALLING, 8.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> THORNBARK = registerPlant(
            "thornbark", MobEffects.STRENGTH, 6.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> TRANQUILEAF = registerPlant(
            "tranquileaf", MobEffects.REGENERATION, 8.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> HORNCAPS = registerPlant(
            "horncaps", MobEffects.SATURATION, 4.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> BLAZE_BEAN = registerPlant(
            "blaze_bean", MobEffects.FIRE_RESISTANCE, 8.0F, false, 5);
    public static final DeferredBlock<AtelierPlantBlock> CARAPACE_YAM = registerPlant(
            "carapace_yam", MobEffects.ABSORPTION, 6.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> CLIMBING_DEWBERRY = registerPlant(
            "climbing_dewberry", MobEffects.SPEED, 6.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> WILLOWGRAPE = registerPlant(
            "willowgrape", MobEffects.JUMP_BOOST, 6.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> MOUNTAIN_APPLE = registerPlant(
            "mountain_apple", MobEffects.REGENERATION, 5.0F, false, 0);
    public static final DeferredBlock<AtelierPlantBlock> HONEYTREE_BULB = registerPlant(
            "honeytree_bulb", MobEffects.SATURATION, 6.0F, false, 0);

    private static DeferredBlock<AtelierPlantBlock> registerPlant(
            String name,
            Holder<MobEffect> stewEffect,
            float durationSeconds,
            boolean thorny,
            int lightLevel
    ) {
        return BLOCKS.registerBlock(
                name,
                props -> new AtelierPlantBlock(stewEffect, durationSeconds, thorny, props),
                props -> {
                    BlockBehaviour.Properties p = props
                            .mapColor(MapColor.PLANT)
                            .noCollision()
                            .instabreak()
                            .sound(BlockSoundSets.GRASS)
                            .offsetType(BlockBehaviour.OffsetType.XZ)
                            .pushReaction(PushReaction.POPPED);
                    return lightLevel > 0 ? p.lightLevel(state -> lightLevel) : p;
                }
        );
    }

    private ModBlocks() {
    }
}
