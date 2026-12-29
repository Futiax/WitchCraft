package com.witchatelier.mc.world.structure;

import com.mojang.serialization.MapCodec;
import com.witchatelier.core.worldgen.MageIslandPlan;
import com.witchatelier.mc.AtelierConfig;
import com.witchatelier.mc.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public final class MageIslandStructure extends Structure {
    public static final MapCodec<MageIslandStructure> CODEC = simpleCodec(MageIslandStructure::new);

    public MageIslandStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int centerX = chunkPos.getMiddleBlockX();
        int centerZ = chunkPos.getMiddleBlockZ();
        int seaLevel = context.chunkGenerator().getSeaLevel();
        long chunkKey = (((long) chunkPos.x()) << 32) ^ (chunkPos.z() & 0xFFFFFFFFL);
        long islandSeed = context.seed() ^ (chunkKey * 0x9E3779B97F4A7C15L);

        BlockPos origin = new BlockPos(centerX, seaLevel, centerZ);
        boolean enlarged = AtelierConfig.isEnlargedIsland();
        return Optional.of(new GenerationStub(origin, builder -> {
            MageIslandPlan plan = MageIslandPlan.generate(islandSeed, seaLevel, enlarged);
            builder.addPiece(new MageIslandPiece(centerX, centerZ, seaLevel, islandSeed, enlarged, plan));
        }));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MAGE_ISLAND.get();
    }
}
