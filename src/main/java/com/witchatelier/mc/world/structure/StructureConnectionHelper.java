package com.witchatelier.mc.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collection;

/**
 * Forces directional shape updates on fences, walls, iron bars, and fence gates placed during
 * worldgen (since {@code level.setBlock(..., 2)} skips neighbor updates), including seamless
 * stitching across chunk borders whenever the adjacent chunk is already writable.
 */
public final class StructureConnectionHelper {
    private StructureConnectionHelper() {
    }

    public static boolean needsConnectionUpdate(BlockState state) {
        return state.getBlock() instanceof CrossCollisionBlock
                || state.getBlock() instanceof WallBlock
                || state.getBlock() instanceof FenceGateBlock;
    }

    public static void connectAll(WorldGenLevel level, Collection<BlockPos> positions, RandomSource random) {
        if (positions.isEmpty()) {
            return;
        }
        for (BlockPos pos : positions) {
            BlockState state = level.getBlockState(pos);
            if (!needsConnectionUpdate(state)) {
                continue;
            }
            BlockState updated = refreshConnections(level, pos, state, random);
            if (updated != state) {
                level.setBlock(pos, updated, 2);
            }
            // Also stitch any already-generated neighboring fence/wall across chunk borders
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos neighborPos = pos.relative(dir);
                BlockState neighborState = level.getBlockState(neighborPos);
                if (needsConnectionUpdate(neighborState) && level.ensureCanWrite(neighborPos)) {
                    BlockState updatedNeighbor = neighborState.updateShape(
                            level,
                            level,
                            neighborPos,
                            dir.getOpposite(),
                            pos,
                            updated,
                            random
                    );
                    if (updatedNeighbor != neighborState) {
                        level.setBlock(neighborPos, updatedNeighbor, 2);
                    }
                }
            }
        }
    }

    private static BlockState refreshConnections(
            WorldGenLevel level,
            BlockPos pos,
            BlockState state,
            RandomSource random
    ) {
        BlockState current = state;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = pos.relative(dir);
            BlockState neighborState = level.getBlockState(neighborPos);
            current = current.updateShape(level, level, pos, dir, neighborPos, neighborState, random);
        }
        return current;
    }
}
