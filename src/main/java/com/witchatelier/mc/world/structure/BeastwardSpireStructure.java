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
 * Canon Beastward Spire: small brick chimney tower placed along roads and wilds,
 * housing a sheltered ward tablet behind a side hatch to keep monsters away.
 */
public final class BeastwardSpireStructure extends Structure {
    public static final MapCodec<BeastwardSpireStructure> CODEC = simpleCodec(BeastwardSpireStructure::new);

    public BeastwardSpireStructure(StructureSettings settings) {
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
        long spireSeed = context.seed() ^ (chunkKey * 0x6C62272E07BB0142L);
        BlockPos origin = new BlockPos(centerX, groundY, centerZ);
        return Optional.of(new GenerationStub(origin, builder ->
                builder.addPiece(new BeastwardSpirePiece(centerX, groundY, centerZ, spireSeed))
        ));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.BEASTWARD_SPIRE.get();
    }
}
