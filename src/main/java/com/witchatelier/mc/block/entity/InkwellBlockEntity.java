package com.witchatelier.mc.block.entity;

import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class InkwellBlockEntity extends BlockEntity {
    public static final int MAX_INK = 4000;
    private int inkAmount;

    public InkwellBlockEntity(BlockPos pos, BlockState state) {
        super((BlockEntityType<?>)ModBlockEntities.INKWELL.get(), pos, state);
    }

    public int getInkAmount() {
        return this.inkAmount;
    }

    public int addInk(int amount) {
        if (amount <= 0) {
            return 0;
        }

        int added = Math.min(4000 - this.inkAmount, amount);
        if (added > 0) {
            this.inkAmount += added;
            this.syncLevelState();
        }

        return added;
    }

    public int drainInk(int amount) {
        if (amount <= 0) {
            return 0;
        }

        int drained = Math.min(this.inkAmount, amount);
        if (drained > 0) {
            this.inkAmount -= drained;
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
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("ink_amount", this.inkAmount);
    }
}
