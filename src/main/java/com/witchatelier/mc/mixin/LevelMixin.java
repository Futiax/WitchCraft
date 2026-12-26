package com.witchatelier.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.witchatelier.mc.magic.spell.RainShelter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// No rain gets into a shelter: nobody is wet there, and fires keep burning.
@Mixin(Level.class)
public abstract class LevelMixin {
    @ModifyReturnValue(method = "precipitationAt", at = @At("RETURN"))
    private Biome.Precipitation witchAtelier$shelter(Biome.Precipitation original, BlockPos pos) {
        return original == Biome.Precipitation.RAIN && RainShelter.covers((Level) (Object) this, pos) ? Biome.Precipitation.NONE : original;
    }
}
