package com.witchatelier.mc.world.tree;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.mc.registry.ModTreePlacers;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;

public final class SilverwoodFoliagePlacer extends FoliagePlacer {
    public static final MapCodec<SilverwoodFoliagePlacer> CODEC = RecordCodecBuilder.mapCodec(
            instance -> foliagePlacerParts(instance).apply(instance, SilverwoodFoliagePlacer::new)
    );

    private static final int[][] LEAF_OFFSETS = {
            // y = 4
            {0, 4, -1}, {1, 4, -1}, {-1, 4, 0}, {2, 4, 0}, {-1, 4, 1}, {0, 4, 1}, {2, 4, 1}, {0, 4, 2}, {1, 4, 2},
            // y = 5
            {0, 5, -2}, {1, 5, -2}, {-1, 5, -1}, {0, 5, -1}, {1, 5, -1}, {2, 5, -1}, {-2, 5, 0}, {-1, 5, 0},
            {2, 5, 0}, {3, 5, 0}, {-2, 5, 1}, {-1, 5, 1}, {2, 5, 1}, {3, 5, 1}, {-2, 5, 2}, {0, 5, 2},
            {1, 5, 2}, {2, 5, 2}, {-1, 5, 3},
            // y = 6
            {-1, 6, -4}, {-2, 6, -3}, {-1, 6, -3}, {0, 6, -3}, {2, 6, -3}, {3, 6, -3}, {-3, 6, -2}, {-2, 6, -2},
            {-1, 6, -2}, {0, 6, -2}, {1, 6, -2}, {2, 6, -2}, {3, 6, -2}, {4, 6, -2}, {-2, 6, -1}, {0, 6, -1},
            {1, 6, -1}, {3, 6, -1}, {4, 6, -1}, {-3, 6, 0}, {-2, 6, 0}, {-1, 6, 0}, {2, 6, 0}, {3, 6, 0},
            {-2, 6, 1}, {-1, 6, 1}, {2, 6, 1}, {3, 6, 1}, {-3, 6, 2}, {-2, 6, 2}, {-1, 6, 2}, {0, 6, 2},
            {1, 6, 2}, {2, 6, 2}, {3, 6, 2}, {-3, 6, 3}, {-1, 6, 3}, {0, 6, 3}, {1, 6, 3}, {2, 6, 3},
            {3, 6, 3}, {-3, 6, 4}, {-2, 6, 4}, {-1, 6, 4}, {0, 6, 4},
            // y = 7
            {-2, 7, -4}, {-1, 7, -4}, {0, 7, -4}, {2, 7, -4}, {3, 7, -4}, {-3, 7, -3}, {-2, 7, -3}, {-1, 7, -3},
            {0, 7, -3}, {1, 7, -3}, {2, 7, -3}, {3, 7, -3}, {4, 7, -3}, {-3, 7, -2}, {-1, 7, -2}, {0, 7, -2},
            {1, 7, -2}, {2, 7, -2}, {4, 7, -2}, {5, 7, -2}, {-4, 7, -1}, {-3, 7, -1}, {-2, 7, -1}, {-1, 7, -1},
            {0, 7, -1}, {1, 7, -1}, {2, 7, -1}, {3, 7, -1}, {4, 7, -1}, {5, 7, -1}, {-4, 7, 0}, {-3, 7, 0},
            {-2, 7, 0}, {-1, 7, 0}, {0, 7, 0}, {2, 7, 0}, {3, 7, 0}, {4, 7, 0}, {-3, 7, 1}, {-2, 7, 1},
            {0, 7, 1}, {1, 7, 1}, {2, 7, 1}, {3, 7, 1}, {4, 7, 1}, {-3, 7, 2}, {-2, 7, 2}, {-1, 7, 2},
            {0, 7, 2}, {1, 7, 2}, {3, 7, 2}, {4, 7, 2}, {5, 7, 2}, {-3, 7, 3}, {-2, 7, 3}, {-1, 7, 3},
            {0, 7, 3}, {1, 7, 3}, {4, 7, 3}, {5, 7, 3}, {-2, 7, 4}, {-1, 7, 4}, {1, 7, 4}, {2, 7, 4},
            {3, 7, 4}, {4, 7, 4},
            // y = 8
            {-2, 8, -3}, {-1, 8, -3}, {0, 8, -3}, {1, 8, -3}, {2, 8, -3}, {3, 8, -3}, {-3, 8, -2}, {-2, 8, -2},
            {-1, 8, -2}, {0, 8, -2}, {1, 8, -2}, {2, 8, -2}, {3, 8, -2}, {4, 8, -2}, {-3, 8, -1}, {-2, 8, -1},
            {-1, 8, -1}, {0, 8, -1}, {1, 8, -1}, {2, 8, -1}, {3, 8, -1}, {4, 8, -1}, {-3, 8, 0}, {-2, 8, 0},
            {0, 8, 0}, {1, 8, 0}, {2, 8, 0}, {3, 8, 0}, {-2, 8, 1}, {-1, 8, 1}, {0, 8, 1}, {2, 8, 1},
            {3, 8, 1}, {-3, 8, 2}, {-2, 8, 2}, {-1, 8, 2}, {0, 8, 2}, {1, 8, 2}, {2, 8, 2}, {3, 8, 2},
            {4, 8, 2}, {-2, 8, 3}, {-1, 8, 3}, {0, 8, 3}, {1, 8, 3}, {2, 8, 3}, {3, 8, 3}, {4, 8, 3},
            {-1, 8, 4}, {2, 8, 4}, {3, 8, 4},
            // y = 9
            {-2, 9, -2}, {-1, 9, -2}, {0, 9, -2}, {1, 9, -2}, {2, 9, -2}, {3, 9, -2}, {-2, 9, -1}, {-1, 9, -1},
            {0, 9, -1}, {1, 9, -1}, {2, 9, -1}, {3, 9, -1}, {-2, 9, 0}, {-1, 9, 0}, {0, 9, 0}, {1, 9, 0},
            {2, 9, 0}, {-2, 9, 1}, {-1, 9, 1}, {0, 9, 1}, {1, 9, 1}, {2, 9, 1}, {-2, 9, 2}, {-1, 9, 2},
            {0, 9, 2}, {1, 9, 2}, {2, 9, 2}, {3, 9, 2}, {-1, 9, 3}, {0, 9, 3}, {2, 9, 3}, {3, 9, 3},
            // y = 10
            {-1, 10, -1}, {0, 10, -1}, {1, 10, -1}, {2, 10, -1}, {-1, 10, 0}, {0, 10, 0}, {1, 10, 0}, {2, 10, 0},
            {-1, 10, 1}, {0, 10, 1}, {1, 10, 1}, {2, 10, 1}, {-1, 10, 2}, {0, 10, 2}, {1, 10, 2}, {2, 10, 2},
    };

    public SilverwoodFoliagePlacer(IntProvider radius, IntProvider offset) {
        super(radius, offset);
    }

    @Override
    protected FoliagePlacerType<?> type() {
        return ModTreePlacers.SILVERWOOD_FOLIAGE_PLACER.get();
    }

    @Override
    protected void createFoliage(
            WorldGenLevel level,
            FoliageSetter blockSetter,
            RandomSource random,
            TreeFeature config,
            int maxFreeTreeHeight,
            FoliageAttachment attachment,
            int foliageHeight,
            int foliageRadius,
            int offset
    ) {
        BlockPos origin = attachment.pos();
        for (int[] p : LEAF_OFFSETS) {
            tryPlaceLeaf(level, blockSetter, random, config, origin.offset(p[0], p[1], p[2]));
        }
    }

    @Override
    public int foliageHeight(RandomSource random, int height, TreeFeature config) {
        return 7;
    }

    @Override
    protected boolean shouldSkipLocation(RandomSource random, int localX, int localY, int localZ, int range, boolean large) {
        return false;
    }
}
