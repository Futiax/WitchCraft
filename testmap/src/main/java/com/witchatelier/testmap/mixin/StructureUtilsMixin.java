package com.witchatelier.testmap.mixin;

import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.magic.spell.Traces;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// A test that runs again where it stood must not find the seals and the traces of the last time.
@Mixin(StructureUtils.class)
public abstract class StructureUtilsMixin {
    @Inject(method = "clearSpaceForStructure", at = @At("HEAD"))
    private static void witchAtelier$wipe(BoundingBox box, ServerLevel level, CallbackInfo ci) {
        // Spells first: they take back what they made before the ground is laid again
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            SealManager.eraseInk(level, pos.immutable());
            Traces.forget(level, pos);
        }
    }
}
