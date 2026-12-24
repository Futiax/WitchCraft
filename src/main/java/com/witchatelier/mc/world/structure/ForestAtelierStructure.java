package com.witchatelier.mc.world.structure;

import com.mojang.serialization.MapCodec;
import com.witchatelier.mc.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Rare secluded witch workshop cottage nestled in temperate forests (inspired by Qifrey's Atelier),
 * complete with a Silverwood garden, campfire evaporation hearth, inkwell workbench, and apprentice loft.
 */
public final class ForestAtelierStructure extends Structure {
    public static final MapCodec<ForestAtelierStructure> CODEC = simpleCodec(ForestAtelierStructure::new);

    public ForestAtelierStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int centerX = chunkPos.getMiddleBlockX();
        int centerZ = chunkPos.getMiddleBlockZ();
        int groundY = context.chunkGenerator().getFirstOccupiedHeight(
                centerX,
                centerZ,
                Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(),
                context.randomState()
        );
        if (groundY <= context.chunkGenerator().getSeaLevel() + 1) {
            return Optional.empty();
        }
        long chunkKey = (((long) chunkPos.x()) << 32) ^ (chunkPos.z() & 0xFFFFFFFFL);
        long atelierSeed = context.seed() ^ (chunkKey * 0x517CC1B727220A95L);

        BlockPos origin = new BlockPos(centerX, groundY, centerZ);
        return Optional.of(new GenerationStub(origin, builder ->
                builder.addPiece(new ForestAtelierPiece(centerX, groundY, centerZ, atelierSeed))
        ));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.FOREST_ATELIER.get();
    }
}
