package com.witchatelier.mc.block;

import com.witchatelier.mc.block.entity.EvaporationFlaskBlockEntity;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.registry.ModBlockEntities;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public class EvaporationFlaskBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 6);
    public static final BooleanProperty BOILING = BooleanProperty.create("boiling");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 15.0, 15.0);

    public EvaporationFlaskBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, 0).setValue(BOILING, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(STAGE, BOILING, WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        boolean waterlogged = level.getFluidState(pos).getType() == Fluids.WATER;
        BlockState state = this.defaultBlockState().setValue(WATERLOGGED, waterlogged);
        return state.setValue(BOILING, canBoilAt(level, pos, state));
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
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
        if (state.getValue(WATERLOGGED)) {
            scheduledTickAccess.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }

        return direction != Direction.DOWN
            ? super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random)
            : state.setValue(BOILING, !state.getValue(WATERLOGGED) && isHeatSource(neighborState));
    }

    public static boolean canBoilAt(LevelReader level, BlockPos pos, BlockState state) {
        return state.getValue(WATERLOGGED) ? false : isHeatSource(level.getBlockState(pos.below()));
    }

    public static boolean isHeatSource(BlockState below) {
        if (below.is(Blocks.FIRE) || below.is(Blocks.SOUL_FIRE) || below.is(Blocks.LAVA) || below.is(Blocks.MAGMA_BLOCK)) {
            return true;
        } else {
            return !below.is(Blocks.CAMPFIRE) && !below.is(Blocks.SOUL_CAMPFIRE)
                ? false
                : below.hasProperty(CampfireBlock.LIT) && below.getValue(CampfireBlock.LIT);
        }
    }

    @Override
    protected InteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult
    ) {
        int stage = state.getValue(STAGE);
        if ((stage == 0 || stage == 2) && stack.is(Items.WATER_BUCKET)) {
            if (!level.isClientSide()) {
                int nextStage = stage == 0 ? 1 : 3;
                setStage(level, pos, state, nextStage);
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                }

                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            }

            return InteractionResult.SUCCESS;
        } else if ((stage == 0 || stage == 1) && stack.is((Item)ModItems.SILVERWOOD_FIBER.get())) {
            if (!level.isClientSide()) {
                int nextStage = stage == 0 ? 2 : 3;
                setStage(level, pos, state, nextStage);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                level.playSound(null, pos, SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 0.8F, 1.1F);
            }

            return InteractionResult.SUCCESS;
        } else if (stage == 6 && stack.is(Items.GLASS_BOTTLE)) {
            if (!level.isClientSide()) {
                setStage(level, pos, state, 0);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                giveOrDrop(player, new ItemStack((ItemLike)ModItems.MAGIC_INK.get()));
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            }

            return InteractionResult.SUCCESS;
        } else if (stage == 6 && stack.is((Item)ModItems.MAGIC_INK.get()) && MagicInkItem.getInk(stack) < 1000) {
            if (!level.isClientSide()) {
                setStage(level, pos, state, 0);
                MagicInkItem.setInk(stack, 1000);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.1F);
            }

            return InteractionResult.SUCCESS;
        } else if (stage == 6 && stack.is(Items.LEATHER)) {
            if (!level.isClientSide()) {
                setStage(level, pos, state, 0);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                giveOrDrop(player, new ItemStack((ItemLike)ModItems.WOOD_BLOOD_STICK.get()));
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.9F, 0.85F);
            }

            return InteractionResult.SUCCESS;
        } else {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (state.getValue(STAGE) == 4) {
            if (!level.isClientSide()) {
                setStage(level, pos, state, 5);
                giveOrDrop(player, new ItemStack((ItemLike)ModItems.SILVERWOOD_TWIG.get()));
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.0F);
            }

            return InteractionResult.SUCCESS;
        } else {
            return InteractionResult.PASS;
        }
    }

    private static void setStage(Level level, BlockPos pos, BlockState state, int nextStage) {
        level.setBlock(pos, state.setValue(STAGE, nextStage), 3);
        if (level.getBlockEntity(pos) instanceof EvaporationFlaskBlockEntity be) {
            be.resetTimers();
        }
    }

    private static void giveOrDrop(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(BOILING)) {
            int stage = state.getValue(STAGE);
            if (stage >= 1 && random.nextInt(3) == 0) {
                double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.25;
                double y = pos.getY() + 0.92;
                double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.25;
                level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.04, 0.0);
                if (stage == 3 || stage == 5) {
                    level.addParticle(ParticleTypes.BUBBLE_POP, x, pos.getY() + 0.45, z, 0.0, 0.02, 0.0);
                }
            }
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return state.getValue(STAGE) * 15 / 6;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EvaporationFlaskBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && type == ModBlockEntities.EVAPORATION_FLASK.get()
            ? (lvl, pos, st, be) -> EvaporationFlaskBlockEntity.serverTick(lvl, pos, st, (EvaporationFlaskBlockEntity)be)
            : null;
    }
}
