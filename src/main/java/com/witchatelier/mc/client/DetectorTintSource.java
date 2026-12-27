package com.witchatelier.mc.client;

import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.block.entity.SpellDetectorBlockEntity;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;

/** Color of the last element that a spell detector felt. */
public final class DetectorTintSource implements BlockTintSource {
    @Override
    public int color(BlockState state) {
        return -1;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SpellDetectorBlockEntity detector && detector.shown() != null ? ARGB.opaque(SpellVisual.color(detector.shown())) : -1;
    }
}
