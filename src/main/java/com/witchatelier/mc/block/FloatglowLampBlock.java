package com.witchatelier.mc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Canon Floatglow Lamp: a small circular bronze tray topped with a tapered perforated cone.
 * When switched off, the conical shade rests flush on the tray; when switched on, the shade
 * levitates above a hovering orb of warm light. Can be placed on desks/floors or mounted as a wall sconce.
 */
public class FloatglowLampBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WALL = BooleanProperty.create("wall");
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final VoxelShape FLOOR_OFF = Block.box(4.5, 0.0, 4.5, 11.5, 7.0, 11.5);
    private static final VoxelShape FLOOR_ON = Block.box(4.5, 0.0, 4.5, 11.5, 12.0, 11.5);
    private static final VoxelShape WALL_NORTH = Block.box(4.5, 2.0, 7.5, 11.5, 14.0, 16.0);
    private static final VoxelShape WALL_SOUTH = Block.box(4.5, 2.0, 0.0, 11.5, 14.0, 8.5);
    private static final VoxelShape WALL_WEST = Block.box(7.5, 2.0, 4.5, 16.0, 14.0, 11.5);
    private static final VoxelShape WALL_EAST = Block.box(0.0, 2.0, 4.5, 8.5, 14.0, 11.5);

    public FloatglowLampBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(WALL, false)
                .setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WALL, LIT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        if (clicked.getAxis().isHorizontal()) {
            return this.defaultBlockState()
                    .setValue(WALL, true)
                    .setValue(FACING, clicked)
                    .setValue(LIT, true);
        }
        return this.defaultBlockState()
                .setValue(WALL, false)
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LIT, true);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            boolean nowLit = !state.getValue(LIT);
            level.setBlock(pos, state.setValue(LIT, nowLit), Block.UPDATE_ALL);
            level.playSound(
                    null,
                    pos,
                    nowLit ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.COPPER_BULB_TURN_OFF,
                    SoundSource.BLOCKS,
                    0.55F,
                    nowLit ? 1.45F : 0.9F
            );
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(WALL)) {
            return state.getValue(LIT) ? FLOOR_ON : FLOOR_OFF;
        }
        return switch (state.getValue(FACING)) {
            case SOUTH -> WALL_SOUTH;
            case WEST -> WALL_WEST;
            case EAST -> WALL_EAST;
            default -> WALL_NORTH;
        };
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || random.nextInt(5) != 0) {
            return;
        }
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + (state.getValue(WALL) ? 0.52 : 0.30);
        double cz = pos.getZ() + 0.5;
        if (state.getValue(WALL)) {
            Direction facing = state.getValue(FACING);
            cx -= facing.getStepX() * 0.14;
            cz -= facing.getStepZ() * 0.14;
        }
        level.addParticle(
                ParticleTypes.END_ROD,
                cx + (random.nextDouble() - 0.5) * 0.12,
                cy,
                cz + (random.nextDouble() - 0.5) * 0.12,
                0.0, 0.008, 0.0
        );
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
