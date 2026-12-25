package com.witchatelier.mc.block;

import com.witchatelier.mc.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public class SilverwoodBranchYoungBlock extends SilverwoodBranchBlock {
    private static final float MATURE_CHANCE = 0.05F;

    public SilverwoodBranchYoungBlock(BlockBehaviour.Properties properties) {
        super(properties, 3, 13);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        if (random.nextFloat() < MATURE_CHANCE) {
            level.setBlock(pos, ModBlocks.SILVERWOOD_BRANCH_MATURE.get().defaultBlockState()
                    .setValue(FACING, state.getValue(FACING)), 3);
        }
    }
}
