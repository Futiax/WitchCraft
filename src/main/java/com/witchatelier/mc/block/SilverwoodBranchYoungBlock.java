package com.witchatelier.mc.block;

import com.witchatelier.mc.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SilverwoodBranchYoungBlock extends Block {
    private static final float MATURE_CHANCE = 0.05F;
    private static final VoxelShape SHAPE = box(3.0, 0.0, 3.0, 13.0, 13.0, 13.0);

    public SilverwoodBranchYoungBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        if (random.nextFloat() < 0.05F) {
            level.setBlock(pos, ((SilverwoodBranchMatureBlock)ModBlocks.SILVERWOOD_BRANCH_MATURE.get()).defaultBlockState(), 3);
        }
    }
}
