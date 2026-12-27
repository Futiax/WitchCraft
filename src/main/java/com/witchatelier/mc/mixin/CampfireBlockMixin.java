package com.witchatelier.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.witchatelier.mc.magic.spell.Smoke;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// The smoke of a spell calms bees as that of a campfire does.
@Mixin(CampfireBlock.class)
public abstract class CampfireBlockMixin {
    @ModifyReturnValue(method = "isSmokeyPos", at = @At("RETURN"))
    private static boolean witchAtelier$smoke(boolean original, Level level, BlockPos pos) {
        return original || Smoke.isIn(level, pos);
    }
}
