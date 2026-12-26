package com.witchatelier.mc.block.entity;

import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class EvaporationFlaskBlockEntity extends BlockEntity {
    public static final int COOK_TICKS = 600; // 30 seconds
    public static final int EVAP_TICKS = 400; // 20 seconds

    private int cookTicks;
    private int evapTicks;

    public EvaporationFlaskBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.EVAPORATION_FLASK.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EvaporationFlaskBlockEntity be) {
        boolean shouldBoil = EvaporationFlaskBlock.canBoilAt(level, pos, state);
        if (state.getValue(EvaporationFlaskBlock.BOILING) != shouldBoil) {
            state = state.setValue(EvaporationFlaskBlock.BOILING, shouldBoil);
            level.setBlock(pos, state, 3);
        }

        int stage = state.getValue(EvaporationFlaskBlock.STAGE);
        if (stage == 3) {
            if (shouldBoil) {
                be.cookTicks++;
                be.setChanged();
                if (be.cookTicks >= COOK_TICKS) {
                    be.cookTicks = 0;
                    level.setBlock(pos, state.setValue(EvaporationFlaskBlock.STAGE, 4), 3);
                    level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8F, 1.0F);
                    be.setChanged();
                }
            } else if (be.cookTicks > 0) {
                be.cookTicks--;
            }
        } else if (stage == 5) {
            if (shouldBoil) {
                be.evapTicks++;
                be.setChanged();
                if (be.evapTicks >= EVAP_TICKS) {
                    be.evapTicks = 0;
                    level.setBlock(pos, state.setValue(EvaporationFlaskBlock.STAGE, 6), 3);
                    level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8F, 1.2F);
                    be.setChanged();
                }
            } else if (be.evapTicks > 0) {
                be.evapTicks--;
            }
        } else {
            if (be.cookTicks != 0 || be.evapTicks != 0) {
                be.cookTicks = 0;
                be.evapTicks = 0;
                be.setChanged();
            }
        }
    }

    public void resetTimers() {
        this.cookTicks = 0;
        this.evapTicks = 0;
        this.setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.cookTicks = input.getIntOr("cook_ticks", 0);
        this.evapTicks = input.getIntOr("evap_ticks", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("cook_ticks", this.cookTicks);
        output.putInt("evap_ticks", this.evapTicks);
    }
}
