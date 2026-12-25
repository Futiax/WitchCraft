package com.witchatelier.mc.mixin;

import com.witchatelier.mc.client.magic.FocusModeController;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Moves the camera in front of the drawn face in Focus Mode. NeoForge's camera event only covers the angles:
/// vanilla puts the camera back on the player's eyes right after it.
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    public abstract Vec3 position();

    @Shadow
    public abstract float xRot();

    @Shadow
    public abstract float yRot();

    @Shadow
    protected abstract void setRotation(float yRot, float xRot, float roll);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void witchAtelier$focusCamera(float partialTicks, CallbackInfo ci) {
        FocusModeController.CameraPose pose = FocusModeController.updateCameraPose(this.position(), this.yRot(), this.xRot());
        if (pose != null) {
            this.setRotation(pose.yaw(), pose.pitch(), 0.0F);
            this.setPosition(pose.position());
            // Not detached: the player's own body is not drawn, so it cannot hide the face.
            this.detached = false;
        }
    }
}
