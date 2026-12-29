package com.witchatelier.mc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Custom carved wooden spiral staircase step with outer turned balusters & handrail,
 * designed to wrap gracefully around the living Silverwood trunk inside the Starry Silverwood Shop.
 * <p>
 * {@code FACING} points uphill (direction of ascent). The outer railing stands on the left side when
 * climbing clockwise around a central pillar/trunk ({@code WEST} when facing {@code NORTH}), and
 * {@code CORNER} adds the perpendicular turn railing for 90-degree bends.
 * Sneak + right-click with an empty hand to cycle {@code SHAPE} ({@code straight -> corner -> open}).
 */
public class SilverwoodSpiralStairBlock extends Block {
    public enum SpiralShape implements StringRepresentable {
        STRAIGHT("straight"),
        CORNER("corner"),
        OPEN("open");

        private final String name;

        SpiralShape(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        public SpiralShape next() {
            return switch (this) {
                case STRAIGHT -> CORNER;
                case CORNER -> OPEN;
                case OPEN -> STRAIGHT;
            };
        }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;
    public static final EnumProperty<SpiralShape> SHAPE = EnumProperty.create("shape", SpiralShape.class);

    private static final VoxelShape STEP_BOTTOM = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);
    private static final VoxelShape STEP_TOP = Block.box(0.0, 8.0, 0.0, 16.0, 16.0, 16.0);

    // Outer balustrades (2px thick, 10px high above the step tread so the handrail rises smoothly)
    private static final VoxelShape RAIL_W_BOTTOM = Block.box(0.0, 8.0, 0.0, 2.0, 18.0, 16.0);
    private static final VoxelShape RAIL_N_BOTTOM = Block.box(0.0, 8.0, 0.0, 16.0, 18.0, 2.0);
    private static final VoxelShape RAIL_E_BOTTOM = Block.box(14.0, 8.0, 0.0, 16.0, 18.0, 16.0);
    private static final VoxelShape RAIL_S_BOTTOM = Block.box(0.0, 8.0, 14.0, 16.0, 18.0, 16.0);

    private static final VoxelShape RAIL_W_TOP = Block.box(0.0, 16.0, 0.0, 2.0, 24.0, 16.0);
    private static final VoxelShape RAIL_N_TOP = Block.box(0.0, 16.0, 0.0, 16.0, 24.0, 2.0);
    private static final VoxelShape RAIL_E_TOP = Block.box(14.0, 16.0, 0.0, 16.0, 24.0, 16.0);
    private static final VoxelShape RAIL_S_TOP = Block.box(0.0, 16.0, 14.0, 16.0, 24.0, 16.0);

    // Precomputed [halfIdx][facingIdx][shapeIdx] shapes
    private static final VoxelShape[][][] SHAPES = buildShapes();

    private static VoxelShape[][][] buildShapes() {
        VoxelShape[][][] out = new VoxelShape[2][4][3];
        for (int h = 0; h < 2; h++) {
            boolean top = (h == 1);
            VoxelShape step = top ? STEP_TOP : STEP_BOTTOM;
            VoxelShape railW = top ? RAIL_W_TOP : RAIL_W_BOTTOM;
            VoxelShape railN = top ? RAIL_N_TOP : RAIL_N_BOTTOM;
            VoxelShape railE = top ? RAIL_E_TOP : RAIL_E_BOTTOM;
            VoxelShape railS = top ? RAIL_S_TOP : RAIL_S_BOTTOM;

            // Index 0=NORTH, 1=EAST, 2=SOUTH, 3=WEST (clockwise order)
            VoxelShape[] outerSide = {railW, railN, railE, railS};
            VoxelShape[] frontTurn = {railN, railE, railS, railW};
            for (int f = 0; f < 4; f++) {
                out[h][f][SpiralShape.STRAIGHT.ordinal()] = Shapes.or(step, outerSide[f]);
                out[h][f][SpiralShape.CORNER.ordinal()] = Shapes.or(step, outerSide[f], frontTurn[f]);
                out[h][f][SpiralShape.OPEN.ordinal()] = step;
            }
        }
        return out;
    }

    private static int facingIndex(Direction dir) {
        return switch (dir) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    public SilverwoodSpiralStairBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(HALF, Half.BOTTOM)
                .setValue(SHAPE, SpiralShape.STRAIGHT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, SHAPE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int h = state.getValue(HALF) == Half.TOP ? 1 : 0;
        int f = facingIndex(state.getValue(FACING));
        int s = state.getValue(SHAPE).ordinal();
        return SHAPES[h][f][s];
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clickedFace = context.getClickedFace();
        double hitY = context.getClickLocation().y - context.getClickedPos().getY();
        Half half = (clickedFace == Direction.DOWN || (clickedFace != Direction.UP && hitY > 0.5))
                ? Half.TOP
                : Half.BOTTOM;
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection())
                .setValue(HALF, half)
                .setValue(SHAPE, SpiralShape.STRAIGHT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive()) {
            if (!level.isClientSide()) {
                SpiralShape next = state.getValue(SHAPE).next();
                level.setBlock(pos, state.setValue(SHAPE, next), 3);
                level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5F, 1.2F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
