package com.witchatelier.mc.mixin;

import com.witchatelier.mc.magic.spell.SealManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Sand and gravel do not fall while a spell with the sign of Binding holds them.
@Mixin(FallingBlock.class)
public abstract class FallingBlockMixin {
    /** Ticks before it tries to fall again: nothing else would tell it that the spell is over. */
    private static final int WITCH_ATELIER$AGAIN = 10;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void witchAtelier$bound(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (FallingBlock.isFree(level.getBlockState(pos.below())) && SealManager.binds(level, pos)) {
            level.scheduleTick(pos, (Block) (Object) this, WITCH_ATELIER$AGAIN);
            ci.cancel();
        }
    }
}
