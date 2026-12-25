package com.witchatelier.mc.block;

import com.witchatelier.mc.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public class SilverwoodLogBlock extends RotatedPillarBlock {
    private static final float BRANCH_GROW_CHANCE = 0.005F;

    public SilverwoodLogBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        tryGrowBranch(level, pos, Direction.WEST, random);
        tryGrowBranch(level, pos, Direction.EAST, random);
        tryGrowBranch(level, pos, Direction.NORTH, random);
        tryGrowBranch(level, pos, Direction.SOUTH, random);
    }

    private static void tryGrowBranch(ServerLevel level, BlockPos logPos, Direction side, RandomSource random) {
        BlockPos targetPos = logPos.relative(side);
        if (random.nextFloat() < BRANCH_GROW_CHANCE && level.getBlockState(targetPos).is(Blocks.AIR)) {
            level.setBlock(targetPos, ModBlocks.SILVERWOOD_BRANCH_YOUNG.get().defaultBlockState()
                    .setValue(SilverwoodBranchBlock.FACING, side), 3);
        }
    }
}
