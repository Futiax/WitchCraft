package com.witchatelier.mc.block.entity;

import com.witchatelier.mc.block.ApothecaryVialRackBlock;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ListBackedContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Storage block entity for {@link ApothecaryVialRackBlock}, holding up to 9 individual ink vials
 * or apothecary bottles in a 3x3 pigeonhole grid (modeled after the Chiseled Bookshelf & Shelf).
 */
public class ApothecaryVialRackBlockEntity extends BlockEntity implements ListBackedContainer, ItemOwner {
    public static final int SLOT_COUNT = 9;
    private static final String LAST_INTERACTED_SLOT_TAG = "last_interacted_slot";

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int lastInteractedSlot = -1;

    public ApothecaryVialRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.APOTHECARY_VIAL_RACK.get(), pos, state);
    }

    public static boolean isValidVial(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.getItem() instanceof MagicInkItem || stack.is(ApothecaryVialRackBlock.VIAL_RACK_ITEMS));
    }

    @Override
    public NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean acceptsItemType(ItemStack stack) {
        return isValidVial(stack);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= 0 && slot < SLOT_COUNT && this.items.get(slot).isEmpty() && acceptsItemType(stack);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        if (slot < 0 || slot >= SLOT_COUNT || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack existing = this.items.get(slot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = existing.split(count);
        if (existing.isEmpty()) {
            this.items.set(slot, ItemStack.EMPTY);
        }
        onSlotChanged(slot);
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_COUNT) {
            return;
        }
        if (stack.isEmpty() || acceptsItemType(stack)) {
            this.items.set(slot, stack);
            onSlotChanged(slot);
        }
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.lastInteractedSlot = -1;
        syncToClient();
    }

    public int getLastInteractedSlot() {
        return this.lastInteractedSlot;
    }

    private void onSlotChanged(int slot) {
        this.lastInteractedSlot = slot;
        syncToClient();
    }

    private void syncToClient() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
            this.level.gameEvent(GameEvent.BLOCK_CHANGE, this.worldPosition, GameEvent.Context.of(state));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input, this.items);
        this.lastInteractedSlot = input.getIntOr(LAST_INTERACTED_SLOT_TAG, -1);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items, true);
        output.putInt(LAST_INTERACTED_SLOT_TAG, this.lastInteractedSlot);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(this.items);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(this.items));
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("Items");
    }

    @Override
    public @Nullable Level level() {
        return this.level;
    }

    @Override
    public Vec3 position() {
        return Vec3.atCenterOf(this.worldPosition);
    }

    @Override
    public float getVisualRotationYInDegrees() {
        BlockState state = this.getBlockState();
        if (state.hasProperty(ApothecaryVialRackBlock.FACING)) {
            return state.getValue(ApothecaryVialRackBlock.FACING).getOpposite().toYRot();
        }
        return 0.0F;
    }
}
