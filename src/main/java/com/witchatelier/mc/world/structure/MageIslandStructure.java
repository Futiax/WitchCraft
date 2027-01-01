package com.witchatelier.mc.world.structure;

import com.mojang.serialization.MapCodec;
import com.witchatelier.core.worldgen.MageIslandPlan;
import com.witchatelier.core.worldgen.ZozahPeninsula;
import com.witchatelier.mc.AtelierConfig;
import com.witchatelier.mc.registry.ModStructures;
import com.witchatelier.mc.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public final class MageIslandStructure extends Structure {
    public static final MapCodec<MageIslandStructure> CODEC = simpleCodec(MageIslandStructure::new);
    /** Macro grid of 12×12 fine cells (12 × 8 = 96 chunks) preserving vanilla Overworld rarity. */
    private static final int OVERWORLD_MACRO_CELLS = 12;
    /** Pick sub-cell in [0..5]×[0..5] (= 0..47 chunks) to preserve 48-chunk separation in Overworld. */
    private static final int OVERWORLD_MACRO_RANGE = 6;

    public MageIslandStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int cellX = Math.floorDiv(chunkPos.x(), ZozahPeninsula.KALHN_GRID_SPACING);
        int cellZ = Math.floorDiv(chunkPos.z(), ZozahPeninsula.KALHN_GRID_SPACING);

        if (ModWorldgen.isZozahWorld(context.chunkGenerator())) {
            // Strictly ONE unique Kalhn island city in the Kalhn estuary lagoon of a Witch Hat world!
            if (cellX != ZozahPeninsula.KALHN_CELL_X || cellZ != ZozahPeninsula.KALHN_CELL_Z) {
                return Optional.empty();
            }
        } else {
            // Preserve the exact Overworld rarity & separation (96-chunk spacing, 48-chunk separation)
            int macroX = Math.floorDiv(cellX, OVERWORLD_MACRO_CELLS);
            int macroZ = Math.floorDiv(cellZ, OVERWORLD_MACRO_CELLS);
            long hash = mix64(macroX * 341873128712L + macroZ * 132897987541L + context.seed() + 74918235L);
            int targetLocalX = Math.floorMod(hash, OVERWORLD_MACRO_RANGE);
            int targetLocalZ = Math.floorMod(hash >>> 16, OVERWORLD_MACRO_RANGE);
            int localX = Math.floorMod(cellX, OVERWORLD_MACRO_CELLS);
            int localZ = Math.floorMod(cellZ, OVERWORLD_MACRO_CELLS);
            if (localX != targetLocalX || localZ != targetLocalZ) {
                return Optional.empty();
            }
        }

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

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MAGE_ISLAND.get();
    }
}
