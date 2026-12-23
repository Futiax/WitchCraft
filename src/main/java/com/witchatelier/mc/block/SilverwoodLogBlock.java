package com.witchatelier.mc.block;

import com.witchatelier.mc.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

public class SilverwoodLogBlock extends RotatedPillarBlock {
    private static final float BRANCH_GROW_CHANCE = 0.005F;

    public SilverwoodLogBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        tryGrowBranch(level, pos.west(), random);
        tryGrowBranch(level, pos.east(), random);
        tryGrowBranch(level, pos.north(), random);
        tryGrowBranch(level, pos.south(), random);
    }

    private static void tryGrowBranch(ServerLevel level, BlockPos targetPos, RandomSource random) {
        if (random.nextFloat() < 0.005F && level.getBlockState(targetPos).is(Blocks.AIR)) {
            level.setBlock(targetPos, ((SilverwoodBranchYoungBlock)ModBlocks.SILVERWOOD_BRANCH_YOUNG.get()).defaultBlockState(), 3);
        }
    }
}
