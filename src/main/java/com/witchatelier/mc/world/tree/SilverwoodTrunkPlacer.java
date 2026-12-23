package com.witchatelier.mc.world.tree;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.mc.registry.ModTreePlacers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

import java.util.List;
import java.util.function.BiConsumer;

public final class SilverwoodTrunkPlacer extends TrunkPlacer {
    public static final MapCodec<SilverwoodTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(
            instance -> trunkPlacerParts(instance).apply(instance, SilverwoodTrunkPlacer::new)
    );

    private static final int[][] TRUNK_OFFSETS = {
            // Roots (y = -1): {x, y, z, axis: 0=X, 1=Y, 2=Z}
            {0, -1, -2, 2}, {1, -1, -1, 2}, {-2, -1, 0, 0}, {3, -1, 0, 0},
            {-1, -1, 1, 2}, {2, -1, 1, 0}, {1, -1, 3, 2},
            // Base (y = 0)
            {0, 0, -1, 1}, {-1, 0, 0, 0}, {0, 0, 0, 1}, {1, 0, 0, 1},
            {2, 0, 0, 0}, {0, 0, 1, 1}, {1, 0, 1, 1}, {1, 0, 2, 2},
            // Lower trunk (y = 1..5)
            {0, 1, 0, 1}, {1, 1, 0, 1}, {0, 1, 1, 1}, {1, 1, 1, 1},
            {0, 2, 0, 1}, {0, 2, 1, 1}, {1, 2, 1, 1},
            {0, 3, 0, 1}, {1, 3, 0, 1}, {0, 3, 1, 1}, {1, 3, 1, 1},
            {0, 4, 0, 1}, {1, 4, 0, 1}, {1, 4, 1, 1},
            {0, 5, 0, 1}, {1, 5, 0, 1}, {0, 5, 1, 1}, {1, 5, 1, 1}, {-1, 5, 2, 2},
            // Upper limbs (y = 6..8)
            {-1, 6, -1, 2}, {2, 6, -1, 2}, {0, 6, 0, 1}, {1, 6, 0, 1},
            {0, 6, 1, 1}, {1, 6, 1, 1}, {-2, 6, 3, 0},
            {-2, 7, -2, 2}, {3, 7, -2, 2}, {1, 7, 0, 1}, {-1, 7, 1, 1},
            {2, 7, 2, 2}, {3, 7, 3, 0},
            {-1, 8, 0, 1}, {1, 8, 1, 1},
    };

    private static final Direction.Axis[] AXES = {Direction.Axis.X, Direction.Axis.Y, Direction.Axis.Z};

    public SilverwoodTrunkPlacer(int baseHeight, int heightRandA, int heightRandB) {
        super(baseHeight, heightRandA, heightRandB);
    }

    @Override
    protected TrunkPlacerType<?> type() {
        return ModTreePlacers.SILVERWOOD_TRUNK_PLACER.get();
    }

    @Override
    public List<FoliagePlacer.FoliageAttachment> placeTrunk(
            WorldGenLevel level,
            BiConsumer<BlockPos, BlockState> blockSetter,
            RandomSource random,
            int freeTreeHeight,
            BlockPos origin,
            TreeFeature config
    ) {
        for (int[] entry : TRUNK_OFFSETS) {
            placeLogAt(level, blockSetter, random, config, origin, entry[0], entry[1], entry[2], AXES[entry[3]]);
        }
        return List.of(new FoliagePlacer.FoliageAttachment(origin, 0, false));
    }

    private void placeLogAt(
            WorldGenLevel level,
            BiConsumer<BlockPos, BlockState> blockSetter,
            RandomSource random,
            TreeFeature config,
            BlockPos origin,
            int x,
            int y,
            int z,
            Direction.Axis axis
    ) {
        BlockPos logPos = origin.offset(x, y, z);
        if (y < 0) {
            BlockState state = withAxis(config.trunkProvider().value().getState(level, random, logPos), axis);
            blockSetter.accept(logPos, state);
            return;
        }
        placeLog(level, blockSetter, random, logPos, config, state -> withAxis(state, axis));
    }

    private static BlockState withAxis(BlockState state, Direction.Axis axis) {
        if (state.hasProperty(RotatedPillarBlock.AXIS)) {
            return state.setValue(RotatedPillarBlock.AXIS, axis);
        }
        return state;
    }
}
