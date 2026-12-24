package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.world.structure.ForestAtelierPiece;
import com.witchatelier.mc.world.structure.ForestAtelierStructure;
import com.witchatelier.mc.world.structure.MageIslandPiece;
import com.witchatelier.mc.world.structure.MageIslandStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, WitchAtelierMod.MOD_ID);

    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, WitchAtelierMod.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<MageIslandStructure>> MAGE_ISLAND =
            STRUCTURE_TYPES.register("mage_island", () -> () -> MageIslandStructure.CODEC);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> MAGE_ISLAND_PIECE =
            STRUCTURE_PIECES.register(
                    "mage_island_piece",
                    () -> (StructurePieceType.ContextlessType) MageIslandPiece::new
            );

    public static final DeferredHolder<StructureType<?>, StructureType<ForestAtelierStructure>> FOREST_ATELIER =
            STRUCTURE_TYPES.register("forest_atelier", () -> () -> ForestAtelierStructure.CODEC);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> FOREST_ATELIER_PIECE =
            STRUCTURE_PIECES.register(
                    "forest_atelier_piece",
                    () -> (StructurePieceType.ContextlessType) ForestAtelierPiece::new
            );

    private ModStructures() {
    }
}
