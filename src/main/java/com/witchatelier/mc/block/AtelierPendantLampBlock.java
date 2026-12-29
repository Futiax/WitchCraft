package com.witchatelier.mc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Wide flared bronze-shade pendant lamp hanging on a slender chain with a glowing glass globe,
 * hanging from Silverwood branches, studio beams, vaulted Carn street arches, and upper slabs.
 * <p>
 * Automatically sets {@link #EXTENDED} to {@code true} when hanging directly beneath a top slab
 * (or any upper half-block whose center underside sits at Y=8), extending its chain by 8 pixels
 * to connect flush with the underside of the slab.
 */
public class AtelierPendantLampBlock extends Block {
    public static final BooleanProperty EXTENDED = BooleanProperty.create("extended");

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(7.0, 10.0, 7.0, 9.0, 16.0, 9.0),
            Block.box(3.0, 6.0, 3.0, 13.0, 10.0, 13.0),
            Block.box(5.0, 2.0, 5.0, 11.0, 6.0, 11.0)
    );

    private static final VoxelShape SHAPE_EXTENDED = Shapes.or(
            Block.box(7.0, 10.0, 7.0, 9.0, 24.0, 9.0),
            Block.box(3.0, 6.0, 3.0, 13.0, 10.0, 13.0),
            Block.box(5.0, 2.0, 5.0, 11.0, 6.0, 11.0)
    );

    private static final VoxelShape LOWER_CENTER_PROBE = Block.box(7.0, 0.0, 7.0, 9.0, 7.9, 9.0);
    private static final VoxelShape UPPER_SLAB_PROBE = Block.box(7.0, 8.0, 7.0, 9.0, 10.0, 9.0);

    public AtelierPendantLampBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(EXTENDED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(EXTENDED);
    }

    public static boolean shouldExtend(LevelReader level, BlockPos pos) {
        BlockPos abovePos = pos.above();
        BlockState above = level.getBlockState(abovePos);
        if (above.hasProperty(SlabBlock.TYPE) && above.getValue(SlabBlock.TYPE) == SlabType.TOP) {
            return true;
        }
        VoxelShape shape = above.getCollisionShape(level, abovePos);
        if (shape.isEmpty()) {
            return false;
        }
        boolean hasLowerCenter = Shapes.joinIsNotEmpty(shape, LOWER_CENTER_PROBE, BooleanOp.AND);
        boolean hasUpperUnderside = Shapes.joinIsNotEmpty(shape, UPPER_SLAB_PROBE, BooleanOp.AND);
        return !hasLowerCenter && hasUpperUnderside;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(EXTENDED, shouldExtend(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            LevelReader level,
            ScheduledTickAccess scheduledTickAccess,
            BlockPos pos,
            Direction direction,
            BlockPos neighborPos,
            BlockState neighborState,
            RandomSource random
    ) {
        if (direction == Direction.UP) {
            return state.setValue(EXTENDED, shouldExtend(level, pos));
        }
        return super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(EXTENDED) ? SHAPE_EXTENDED : SHAPE;
    }
}
