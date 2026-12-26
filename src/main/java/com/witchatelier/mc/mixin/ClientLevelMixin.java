package com.witchatelier.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.witchatelier.mc.magic.spell.RainShelter;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// The rain that is seen and heard asks here, rather than {@link net.minecraft.world.level.Level#precipitationAt}.
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @ModifyReturnValue(method = "getPrecipitationAt", at = @At("RETURN"))
    private Biome.Precipitation witchAtelier$shelter(Biome.Precipitation original, BlockPos pos) {
        return original == Biome.Precipitation.RAIN && RainShelter.onClient.test(pos) ? Biome.Precipitation.NONE : original;
    }
}
