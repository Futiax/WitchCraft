package com.witchatelier.mc.block.entity;

import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.registry.ModBlockEntities;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class InkwellBlockEntity extends BlockEntity {
    public static final int MAX_INK = 4000;

    private int inkAmount;
    private Identifier inkItemId = BuiltInRegistries.ITEM.getKey(ModItems.MAGIC_INK.get());

    public InkwellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INKWELL.get(), pos, state);
    }

    public int getInkAmount() {
        return this.inkAmount;
    }

    public Identifier getInkItemId() {
        return this.inkItemId;
    }

    public MagicInkItem getStoredInkItem() {
        Item item = BuiltInRegistries.ITEM.getValue(this.inkItemId);
        if (item instanceof MagicInkItem magicInk) {
            return magicInk;
        }
        return ModItems.MAGIC_INK.get();
    }

    public boolean canAcceptInk(Item item) {
        if (!(item instanceof MagicInkItem)) {
            return false;
        }
        if (this.inkAmount <= 0) {
            return true;
        }
        return BuiltInRegistries.ITEM.getKey(item).equals(this.inkItemId);
    }

    public int addInk(Item item, int amount) {
        if (amount <= 0 || !canAcceptInk(item)) {
            return 0;
        }
        if (this.inkAmount <= 0) {
            this.inkItemId = BuiltInRegistries.ITEM.getKey(item);
        }
        int added = Math.min(MAX_INK - this.inkAmount, amount);
        if (added > 0) {
            this.inkAmount += added;
            syncLevelState();
        }
        return added;
    }

    public int addInk(int amount) {
        return addInk(getStoredInkItem(), amount);
    }

    public int drainInk(int amount) {
        if (amount <= 0) {
            return 0;
        }
        int drained = Math.min(this.inkAmount, amount);
        if (drained > 0) {
            this.inkAmount -= drained;
            if (this.inkAmount == 0) {
                this.inkItemId = BuiltInRegistries.ITEM.getKey(ModItems.MAGIC_INK.get());
            }
            syncLevelState();
        }
        return drained;
    }

    public void fillMax() {
        if (this.inkAmount != MAX_INK) {
            this.inkAmount = MAX_INK;
            syncLevelState();
        }
    }

    public int getVisualLevel() {
        if (this.inkAmount <= 0) {
            return 0;
        }
        return Math.min(4, (this.inkAmount + 999) / 1000);
    }

    private void syncLevelState() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            int visual = getVisualLevel();
            if (state.hasProperty(InkwellBlock.LEVEL) && state.getValue(InkwellBlock.LEVEL) != visual) {
                this.level.setBlock(this.worldPosition, state.setValue(InkwellBlock.LEVEL, visual), 3);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        Identifier previousInk = this.inkItemId;
        this.inkAmount = Math.max(0, Math.min(MAX_INK, input.getIntOr("ink_amount", 0)));
        String savedId = input.getStringOr("ink_item", "witch_atelier:magic_ink");
        Identifier parsed = Identifier.tryParse(savedId);
        this.inkItemId = (parsed != null) ? parsed : BuiltInRegistries.ITEM.getKey(ModItems.MAGIC_INK.get());

        // The ink tint is read from this block entity while the chunk section is meshed:
        // re-mesh it when the client learns about a different ink.
        if (this.level != null && this.level.isClientSide() && !this.inkItemId.equals(previousInk)) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_IMMEDIATE);
        }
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
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("ink_amount", this.inkAmount);
        output.putString("ink_item", this.inkItemId.toString());
    }
}
