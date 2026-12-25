package com.witchatelier.mc.mixin;

import com.witchatelier.mc.magic.spell.SoleFlight;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Without wings there is no lift: only gravity is left of the elytra's flight. The seal under the feet does the rest.
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    protected abstract double getEffectiveGravity();

    @Inject(method = "updateFallFlyingMovement", at = @At("HEAD"), cancellable = true)
    private void witchAtelier$flyWithoutWings(Vec3 movement, CallbackInfoReturnable<Vec3> callback) {
        if (SoleFlight.isWingless((LivingEntity) (Object) this)) {
            callback.setReturnValue(movement.add(0.0, -this.getEffectiveGravity(), 0.0));
        }
    }
}
