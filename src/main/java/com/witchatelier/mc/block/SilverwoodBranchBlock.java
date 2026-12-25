package com.witchatelier.mc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/// A Silverwood branch that grows away from its support: {@link #FACING} is the direction its tip points to
/// (UP on the ground, DOWN under foliage, sideways on a trunk).
public abstract class SilverwoodBranchBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    private final VoxelShape[] shapes = new VoxelShape[Direction.values().length];

    protected SilverwoodBranchBlock(BlockBehaviour.Properties properties, double inset, double length) {
        super(properties);
        double far = 16.0 - inset;
        double base = 16.0 - length;
        for (Direction facing : Direction.values()) {
            this.shapes[facing.ordinal()] = switch (facing) {
                case UP -> box(inset, 0, inset, far, length, far);
                case DOWN -> box(inset, base, inset, far, 16, far);
                case NORTH -> box(inset, inset, base, far, far, 16);
                case SOUTH -> box(inset, inset, 0, far, far, length);
                case WEST -> box(base, inset, inset, 16, far, far);
                case EAST -> box(0, inset, inset, length, far, far);
            };
        }
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes[state.getValue(FACING).ordinal()];
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }
}
