package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.entity.ApothecaryVialRackBlockEntity;
import com.witchatelier.mc.block.entity.EvaporationFlaskBlockEntity;
import com.witchatelier.mc.block.entity.InkwellBlockEntity;
import com.witchatelier.mc.block.entity.SpellDetectorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, WitchAtelierMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EvaporationFlaskBlockEntity>> EVAPORATION_FLASK =
            BLOCK_ENTITIES.register(
                    "evaporation_flask",
                    () -> new BlockEntityType<>(EvaporationFlaskBlockEntity::new, ModBlocks.EVAPORATION_FLASK.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InkwellBlockEntity>> INKWELL =
            BLOCK_ENTITIES.register(
                    "inkwell",
                    () -> new BlockEntityType<>(InkwellBlockEntity::new, ModBlocks.INKWELL.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SpellDetectorBlockEntity>> SPELL_DETECTOR =
            BLOCK_ENTITIES.register(
                    "spell_detector",
                    () -> new BlockEntityType<>(SpellDetectorBlockEntity::new, ModBlocks.SPELL_DETECTOR.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ApothecaryVialRackBlockEntity>> APOTHECARY_VIAL_RACK =
            BLOCK_ENTITIES.register(
                    "apothecary_vial_rack",
                    () -> new BlockEntityType<>(ApothecaryVialRackBlockEntity::new, ModBlocks.APOTHECARY_VIAL_RACK.get())
            );

    private ModBlockEntities() {
    }
}
