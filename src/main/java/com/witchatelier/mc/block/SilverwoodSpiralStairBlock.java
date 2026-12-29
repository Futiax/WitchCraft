package com.witchatelier.mc.block;

import com.witchatelier.mc.registry.ModItems;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A step of the carved stairs that wind around the Silverwood trunk of the Starry Shop, half a block high.
 * It comes bare: a railing goes on any of its four sides, with a right click of a {@code silverwood_railing} near that side,
 * and comes off with an empty hand while sneaking. Railings climb by themselves along a side that leads to a higher step
 * and stay level otherwise; the model joins those of two sides with a post.
 */
public class SilverwoodSpiralStairBlock extends Block {
    /** The railing of one side. Left and right are those of someone who looks out from the middle of the step. */
    public enum Railing implements StringRepresentable {
        NONE("none"),
        FLAT("flat"),
        /** Climbs towards the left. */
        LEFT("left"),
        /** Climbs towards the right. */
        RIGHT("right");

        private final String name;

        Railing(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        private Railing mirrored() {
            return this == LEFT ? RIGHT : this == RIGHT ? LEFT : this;
        }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;
    public static final Map<Direction, EnumProperty<Railing>> RAILINGS = Map.of(
            Direction.NORTH, EnumProperty.create("north", Railing.class),
            Direction.EAST, EnumProperty.create("east", Railing.class),
            Direction.SOUTH, EnumProperty.create("south", Railing.class),
            Direction.WEST, EnumProperty.create("west", Railing.class));

    /** By half, then by the sides that have a railing, one bit each. */
    private static final VoxelShape[][] SHAPES = {shapes(0.0, 18.0), shapes(8.0, 24.0)};

    private static VoxelShape[] shapes(double low, double high) {
        double tread = low + 8.0;
        Map<Direction, VoxelShape> railings = Map.of(
                Direction.NORTH, Block.box(0.0, tread, 0.0, 16.0, high, 2.0),
                Direction.EAST, Block.box(14.0, tread, 0.0, 16.0, high, 16.0),
                Direction.SOUTH, Block.box(0.0, tread, 14.0, 16.0, high, 16.0),
                Direction.WEST, Block.box(0.0, tread, 0.0, 2.0, high, 16.0));
        VoxelShape[] shapes = new VoxelShape[16];
        for (int sides = 0; sides < shapes.length; sides++) {
            shapes[sides] = Block.box(0.0, low, 0.0, 16.0, tread, 16.0);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if ((sides & 1 << side.get2DDataValue()) != 0) {
                    shapes[sides] = Shapes.or(shapes[sides], railings.get(side));
                }
            }
        }
        return shapes;
    }

    public SilverwoodSpiralStairBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState bare = this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.BOTTOM);
        for (EnumProperty<Railing> railing : RAILINGS.values()) {
            bare = bare.setValue(railing, Railing.NONE);
        }
        this.registerDefaultState(bare);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
        RAILINGS.values().forEach(builder::add);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int sides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(RAILINGS.get(side)) != Railing.NONE) {
                sides |= 1 << side.get2DDataValue();
            }
        }
        return SHAPES[state.getValue(HALF) == Half.TOP ? 1 : 0][sides];
    }

    /**
     * A step of stairs that climb clockwise, with its railing on the outside.
     *
     * @param turns whether the next step is on the right and not ahead
     */
    public static BlockState climbing(BlockState step, boolean turns) {
        Direction facing = step.getValue(FACING);
        BlockState railed = step.setValue(RAILINGS.get(facing.getCounterClockWise()), turns ? Railing.FLAT : Railing.RIGHT);
        return turns ? railed.setValue(RAILINGS.get(facing), Railing.RIGHT) : railed;
    }

    /** Whether there is a step half a block higher on that side. */
    private static boolean climbs(LevelReader level, BlockPos pos, Half half, Direction side) {
        BlockState next = level.getBlockState(half == Half.TOP ? pos.relative(side).above() : pos.relative(side));
        return next.getBlock() instanceof SilverwoodSpiralStairBlock && next.getValue(HALF) != half;
    }

    private static Railing railing(LevelReader level, BlockPos pos, Half half, Direction side) {
        boolean left = climbs(level, pos, half, side.getCounterClockWise());
        boolean right = climbs(level, pos, half, side.getClockWise());
        return left == right ? Railing.FLAT : left ? Railing.LEFT : Railing.RIGHT;
    }

    /** The same railings, as the steps around want them. */
    private static BlockState connected(LevelReader level, BlockPos pos, BlockState state) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(RAILINGS.get(side)) != Railing.NONE) {
                state = state.setValue(RAILINGS.get(side), railing(level, pos, state.getValue(HALF), side));
            }
        }
        return state;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        boolean high = context.getClickLocation().y - context.getClickedPos().getY() > 0.5;
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection())
                .setValue(HALF, face == Direction.DOWN || face != Direction.UP && high ? Half.TOP : Half.BOTTOM);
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
        return super.updateShape(connected(level, pos, state), level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
    }

    /** The game only tells the blocks that touch this one, but an upper half climbs to a step that is higher and beside. */
    private static void refreshBelow(Level level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos below = pos.relative(side).below();
            BlockState state = level.getBlockState(below);
            if (state.getBlock() instanceof SilverwoodSpiralStairBlock) {
                BlockState connected = connected(level, below, state);
                if (connected != state) {
                    level.setBlock(below, connected, Block.UPDATE_ALL);
                }
            }
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this)) {
            refreshBelow(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        refreshBelow(level, pos);
    }

    /** The side that was clicked, or the closest one to a click on the tread. */
    private static Direction side(BlockPos pos, BlockHitResult hit) {
        Vec3 at = hit.getLocation().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        Direction face = hit.getDirection();
        if (face.getAxis().isHorizontal() && at.x * face.getStepX() + at.z * face.getStepZ() > 0.499) {
            return face;
        }
        return Direction.getApproximateNearest(at.x, 0.0, at.z);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.SILVERWOOD_RAILING.get())) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        Direction side = side(pos, hit);
        if (state.getValue(RAILINGS.get(side)) != Railing.NONE) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(RAILINGS.get(side), railing(level, pos, state.getValue(HALF), side)), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 1.1F);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Direction side = side(pos, hit);
        if (!player.isSecondaryUseActive() || state.getValue(RAILINGS.get(side)) == Railing.NONE) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(RAILINGS.get(side), Railing.NONE), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, 1.2F);
            if (!player.hasInfiniteMaterials()) {
                player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.SILVERWOOD_RAILING.get()), Prediction.SERVER_ONLY);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(RAILINGS.get(rotation.rotate(side)), state.getValue(RAILINGS.get(side)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        BlockState mirrored = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            mirrored = mirrored.setValue(RAILINGS.get(mirror.mirror(side)), state.getValue(RAILINGS.get(side)).mirrored());
        }
        return mirrored;
    }
}
