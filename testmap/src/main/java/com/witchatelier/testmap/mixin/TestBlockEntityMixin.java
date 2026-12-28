package com.witchatelier.testmap.mixin;

import com.witchatelier.testmap.TestVerdicts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.TestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// The game forgets a test as soon as another one starts: the verdict buttons of a stand must work all the same.
@Mixin(TestBlockEntity.class)
public abstract class TestBlockEntityMixin {
    @Inject(method = "trigger", at = @At("TAIL"))
    private void witchAtelier$judge(CallbackInfo ci) {
        TestBlockEntity self = (TestBlockEntity) (Object) this;
        if (self.getLevel() instanceof ServerLevel level) {
            TestVerdicts.onTriggered(level, self);
        }
    }
}
