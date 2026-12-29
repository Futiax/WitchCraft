package com.witchatelier.mc.block;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.entity.ApothecaryVialRackBlockEntity;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SelectableSlotContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Gridded 3x3 wooden pigeonhole apothecary cabinet that really stores up to 9 ink vials
 * (or other bottles in {@link #VIAL_RACK_ITEMS}), functioning like a Chiseled Bookshelf:
 * right-click any cubby on the front face to place, swap, or retrieve individual ink bottles.
 * Supports hoppers, redstone comparators (last interacted slot 1..9), and container components.
 */
public class ApothecaryVialRackBlock extends BaseEntityBlock implements SelectableSlotContainer {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final TagKey<Item> VIAL_RACK_ITEMS = TagKey.create(
            Registries.ITEM,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "vial_rack_items")
    );

    public ApothecaryVialRackBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public int getRows() {
        return 3;
    }

    @Override
    public int getColumns() {
        return 3;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ApothecaryVialRackBlockEntity(pos, state);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (!(level.getBlockEntity(pos) instanceof ApothecaryVialRackBlockEntity rack)) {
            return InteractionResult.PASS;
        }
        if (!rack.acceptsItemType(stack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        OptionalInt hitSlot = this.getHitSlot(hit, state.getValue(FACING));
        if (hitSlot.isEmpty()) {
            return InteractionResult.PASS;
        }
        int slot = hitSlot.getAsInt();
        ItemStack existing = rack.getItem(slot);
        if (existing.isEmpty()) {
            insertVial(level, pos, player, rack, stack, slot);
            return InteractionResult.SUCCESS;
        }
        if (stack.getCount() == 1) {
            swapVial(level, pos, player, hand, rack, stack, slot);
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
            BlockHitResult hit
    ) {
        if (!(level.getBlockEntity(pos) instanceof ApothecaryVialRackBlockEntity rack)) {
            return InteractionResult.PASS;
        }
        OptionalInt hitSlot = this.getHitSlot(hit, state.getValue(FACING));
        if (hitSlot.isEmpty()) {
            return InteractionResult.PASS;
        }
        int slot = hitSlot.getAsInt();
        if (rack.getItem(slot).isEmpty()) {
            return InteractionResult.CONSUME;
        }
        removeVial(level, pos, player, rack, slot);
        return InteractionResult.SUCCESS;
    }

    private static void insertVial(
            Level level,
            BlockPos pos,
            Player player,
            ApothecaryVialRackBlockEntity rack,
            ItemStack stack,
            int slot
    ) {
        if (!level.isClientSide()) {
            player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
            rack.setItem(slot, stack.consumeAndReturn(1, player));
            playInsertSound(level, pos);
        }
    }

    private static void swapVial(
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            ApothecaryVialRackBlockEntity rack,
            ItemStack held,
            int slot
    ) {
        if (!level.isClientSide()) {
            player.awardStat(Stats.ITEM_USED.get(held.getItem()));
            ItemStack previous = rack.removeItem(slot, 1);
            ItemStack inserted = held.consumeAndReturn(1, player);
            rack.setItem(slot, inserted);
            if (!player.hasInfiniteMaterials()) {
                if (player.getItemInHand(hand).isEmpty()) {
                    player.setItemInHand(hand, previous);
                } else if (!player.getInventory().add(previous)) {
                    player.drop(previous, false, Prediction.SERVER_ONLY);
                }
            }
            playSwapSound(level, pos);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
    }

    private static void removeVial(
            Level level,
            BlockPos pos,
            Player player,
            ApothecaryVialRackBlockEntity rack,
            int slot
    ) {
        if (!level.isClientSide()) {
            ItemStack removed = rack.removeItem(slot, 1);
            playPickupSound(level, pos);
            if (player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, removed);
            } else if (!player.getInventory().add(removed)) {
                player.drop(removed, false, Prediction.SERVER_ONLY);
            }
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
    }

    private static void playInsertSound(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.SHELF_PLACE_ITEM, SoundSource.BLOCKS, 0.85F, 1.15F);
    }

    private static void playSwapSound(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.SHELF_SINGLE_SWAP, SoundSource.BLOCKS, 0.85F, 1.15F);
    }

    private static void playPickupSound(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.SHELF_TAKE_ITEM, SoundSource.BLOCKS, 0.85F, 1.1F);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.isClientSide()) {
            return 0;
        }
        if (level.getBlockEntity(pos) instanceof ApothecaryVialRackBlockEntity rack) {
            return rack.getLastInteractedSlot() + 1;
        }
        return 0;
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
