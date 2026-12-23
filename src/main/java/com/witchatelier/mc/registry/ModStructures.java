package com.witchatelier.mc.registry;

import com.witchatelier.mc.world.structure.MageIslandPiece;
import com.witchatelier.mc.world.structure.MageIslandStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, "witch_atelier");
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, "witch_atelier");
    public static final DeferredHolder<StructureType<?>, StructureType<MageIslandStructure>> MAGE_ISLAND = STRUCTURE_TYPES.register(
        "mage_island", () -> () -> MageIslandStructure.CODEC
    );
    public static final DeferredHolder<StructurePieceType, StructurePieceType> MAGE_ISLAND_PIECE = STRUCTURE_PIECES.register(
        "mage_island_piece", () -> MageIslandPiece::new
    );

    private ModStructures() {
    }
}
