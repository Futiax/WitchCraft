package com.witchatelier.mc.world.structure;

import com.mojang.serialization.MapCodec;
import com.witchatelier.core.worldgen.ZozahPeninsula;
import com.witchatelier.mc.registry.ModStructures;
import com.witchatelier.mc.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Canon Dadah Range: a highland basin lake crowned by floating vegetated earthen spheres
 * rising up toward the clouds, with rare {@code diadem_herb} growing on the highest peak.
 * <p>
 * In a {@code witch_atelier:witch_hat} (Zozah Peninsula) world, spawns strictly <b>once</b>
 * in the northern Dadah Mountains. In normal Overworld worlds, spawns very rarely in mountains.
 */
public final class DadahRangeStructure extends Structure {
    public static final MapCodec<DadahRangeStructure> CODEC = simpleCodec(DadahRangeStructure::new);

    public DadahRangeStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int cellX = Math.floorDiv(chunkPos.x(), ZozahPeninsula.DADAH_GRID_SPACING);
        int cellZ = Math.floorDiv(chunkPos.z(), ZozahPeninsula.DADAH_GRID_SPACING);

        if (ModWorldgen.isZozahWorld(context.chunkGenerator())) {
            // Strictly ONE unique Dadah Range in the northern mountains of the Zozah Peninsula!
            if (cellX != ZozahPeninsula.DADAH_CELL_X || cellZ != ZozahPeninsula.DADAH_CELL_Z) {
                return Optional.empty();
            }
        } else {
            // In non-Zozah worlds, keep it an ultra-rare landmark (~1 per several thousand blocks)
            long hash = (cellX * 73856093L) ^ (cellZ * 19349663L) ^ context.seed();
            if (Math.floorMod(hash, 112) != 0) {
                return Optional.empty();
            }
        }

        int centerX = chunkPos.getMiddleBlockX();
        int centerZ = chunkPos.getMiddleBlockZ();
        int groundY = context.chunkGenerator().getFirstOccupiedHeight(
                centerX,
                centerZ,
                Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(),
                context.randomState()
        );
        int seaLevel = context.chunkGenerator().getSeaLevel();
        if (!ModWorldgen.isZozahWorld(context.chunkGenerator())) {
            if (groundY < seaLevel + 18) {
                return Optional.empty();
            }
        } else if (groundY < seaLevel + 2) {
            groundY = Math.max(groundY, seaLevel + 6);
        }
        // Keep the floating Crown Sphere comfortably below world build limit (Y=319)
        int lakeY = Math.min(groundY, 175);
        long chunkKey = (((long) chunkPos.x()) << 32) ^ (chunkPos.z() & 0xFFFFFFFFL);
        long dadahSeed = context.seed() ^ (chunkKey * 0x9E3779B97F4A7C15L);

        BlockPos origin = new BlockPos(centerX, lakeY, centerZ);
        return Optional.of(new GenerationStub(origin, builder ->
                builder.addPiece(new DadahRangePiece(centerX, lakeY, centerZ, dadahSeed))
        ));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.DADAH_RANGE.get();
    }
}
