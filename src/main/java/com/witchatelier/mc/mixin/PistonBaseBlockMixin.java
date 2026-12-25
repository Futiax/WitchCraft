package com.witchatelier.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.witchatelier.mc.magic.InkMover;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Moves ink along with pushed and pulled blocks. NeoForge's piston events come too early (the head is still in the way
/// of what is pulled) or too late (the blocks are already gone) to know which blocks move.
@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {
    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"))
    private boolean witchAtelier$moveInk(PistonStructureResolver resolver, Operation<Boolean> original,
                                         Level level, BlockPos pistonPos, Direction direction, boolean extending) {
        boolean resolved = original.call(resolver);
        if (resolved && level instanceof ServerLevel serverLevel) {
            InkMover.onPistonMove(serverLevel, resolver, pistonPos, direction, extending);
        }
        return resolved;
    }
}
