package com.witchatelier.mc.block;

import com.witchatelier.mc.block.entity.InkwellBlockEntity;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public class InkwellBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 4);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 10.0, 12.0);

    public InkwellBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(LEVEL, 0)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean waterlogged = context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER;
        return this.defaultBlockState().setValue(WATERLOGGED, waterlogged);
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
        return super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (!(level.getBlockEntity(pos) instanceof InkwellBlockEntity inkwell)) {
            return InteractionResult.PASS;
        }

        // Creative Ink fills inkwell completely
        if (stack.is(ModItems.CREATIVE_INK.get())) {
            if (!level.isClientSide()) {
                inkwell.fillMax();
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.2F);
                sendLevelMessage(player, inkwell);
            }
            return InteractionResult.SUCCESS;
        }

        // Any Magic Ink variant: pour into inkwell, or crouch to refill bottle from matching inkwell
        if (stack.getItem() instanceof MagicInkItem magicInk) {
            if (!level.isClientSide()) {
                if (!inkwell.canAcceptInk(magicInk)) {
                    player.sendOverlayMessage(Component.translatable(
                            "block.witch_atelier.inkwell.mismatch",
                            inkwell.getStoredInkItem().getName(new ItemStack(inkwell.getStoredInkItem()))
                    ).withStyle(ChatFormatting.YELLOW));
                    return InteractionResult.SUCCESS;
                }
                if (player.isShiftKeyDown()) {
                    int needed = MagicInkItem.MAX_INK - MagicInkItem.getInk(stack);
                    int drained = inkwell.drainInk(needed);
                    if (drained > 0) {
                        MagicInkItem.addInk(stack, drained);
                        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                    }
                } else {
                    int bottleInk = MagicInkItem.getInk(stack);
                    int transferred = inkwell.addInk(magicInk, bottleInk);
                    if (transferred > 0) {
                        if (!player.getAbilities().instabuild) {
                            int remaining = bottleInk - transferred;
                            if (remaining <= 0) {
                                player.setItemInHand(hand, new ItemStack(Items.GLASS_BOTTLE));
                            } else {
                                MagicInkItem.setInk(stack, remaining);
                            }
                        }
                        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                    }
                }
                sendLevelMessage(player, inkwell);
            }
            return InteractionResult.SUCCESS;
        }

        // Glass Bottle: draw 1 full bottle (1000 ink) of the inkwell's stored ink variant
        if (stack.is(Items.GLASS_BOTTLE) && inkwell.getInkAmount() >= MagicInkItem.MAX_INK) {
            if (!level.isClientSide()) {
                MagicInkItem storedInk = inkwell.getStoredInkItem();
                inkwell.drainInk(MagicInkItem.MAX_INK);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                ItemStack filled = new ItemStack(storedInk);
                if (!player.getInventory().add(filled)) {
                    player.drop(filled, false, Prediction.SERVER_ONLY);
                }
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                sendLevelMessage(player, inkwell);
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof InkwellBlockEntity inkwell) {
            sendLevelMessage(player, inkwell);
        }
        return InteractionResult.SUCCESS;
    }

    private static void sendLevelMessage(Player player, InkwellBlockEntity inkwell) {
        MagicInkItem stored = inkwell.getStoredInkItem();
        if (inkwell.getInkAmount() <= 0) {
            player.sendOverlayMessage(
                    Component.translatable(
                            "block.witch_atelier.inkwell.tooltip",
                            0,
                            InkwellBlockEntity.MAX_INK
                    ).withStyle(ChatFormatting.AQUA)
            );
        } else {
            player.sendOverlayMessage(
                    Component.translatable(
                            "block.witch_atelier.inkwell.tooltip_typed",
                            stored.getName(new ItemStack(stored)),
                            inkwell.getInkAmount(),
                            InkwellBlockEntity.MAX_INK
                    ).withStyle(stored.getAccentColor())
            );
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof InkwellBlockEntity inkwell) {
            return (inkwell.getInkAmount() * 15) / InkwellBlockEntity.MAX_INK;
        }
        return 0;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new InkwellBlockEntity(pos, state);
    }
}
