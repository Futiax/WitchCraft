package com.witchatelier.mc.block.entity;

import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.registry.ModBlockEntities;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class InkwellBlockEntity extends BlockEntity {
    public static final int MAX_INK = 4000;
    private int inkAmount;
    private Identifier inkItemId = BuiltInRegistries.ITEM.getKey((Item)ModItems.MAGIC_INK.get());

    public InkwellBlockEntity(BlockPos pos, BlockState state) {
        super((BlockEntityType<?>)ModBlockEntities.INKWELL.get(), pos, state);
    }

    public int getInkAmount() {
        return this.inkAmount;
    }

    public Identifier getInkItemId() {
        return this.inkItemId;
    }

    public MagicInkItem getStoredInkItem() {
        Item item = BuiltInRegistries.ITEM.getValue(this.inkItemId);
        return item instanceof MagicInkItem magicInk ? magicInk : (MagicInkItem)ModItems.MAGIC_INK.get();
    }

    public boolean canAcceptInk(Item item) {
        if (!(item instanceof MagicInkItem)) {
            return false;
        } else {
            return this.inkAmount <= 0 ? true : BuiltInRegistries.ITEM.getKey(item).equals(this.inkItemId);
        }
    }

    public int addInk(Item item, int amount) {
        if (amount > 0 && this.canAcceptInk(item)) {
            if (this.inkAmount <= 0) {
                this.inkItemId = BuiltInRegistries.ITEM.getKey(item);
            }

            int added = Math.min(4000 - this.inkAmount, amount);
            if (added > 0) {
                this.inkAmount += added;
                this.syncLevelState();
            }

            return added;
        } else {
            return 0;
        }
    }

    public int addInk(int amount) {
        return this.addInk(this.getStoredInkItem(), amount);
    }

    public int drainInk(int amount) {
        if (amount <= 0) {
            return 0;
        }

        int drained = Math.min(this.inkAmount, amount);
        if (drained > 0) {
            this.inkAmount -= drained;
            if (this.inkAmount == 0) {
                this.inkItemId = BuiltInRegistries.ITEM.getKey((Item)ModItems.MAGIC_INK.get());
            }

            this.syncLevelState();
        }

        return drained;
    }

    public void fillMax() {
        if (this.inkAmount != 4000) {
            this.inkAmount = 4000;
            this.syncLevelState();
        }
    }

    public int getVisualLevel() {
        return this.inkAmount <= 0 ? 0 : Math.min(4, (this.inkAmount + 999) / 1000);
    }

    private void syncLevelState() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            int visual = this.getVisualLevel();
            if (state.hasProperty(InkwellBlock.LEVEL) && state.getValue(InkwellBlock.LEVEL) != visual) {
                this.level.setBlock(this.worldPosition, state.setValue(InkwellBlock.LEVEL, visual), 3);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.inkAmount = Math.max(0, Math.min(4000, input.getIntOr("ink_amount", 0)));
        String savedId = input.getStringOr("ink_item", "witch_atelier:magic_ink");
        Identifier parsed = Identifier.tryParse(savedId);
        this.inkItemId = parsed != null ? parsed : BuiltInRegistries.ITEM.getKey((Item)ModItems.MAGIC_INK.get());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("ink_amount", this.inkAmount);
        output.putString("ink_item", this.inkItemId.toString());
    }
}
