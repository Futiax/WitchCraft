package com.witchatelier.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.permission.nodes.PermissionDynamicContext;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/// XaeroLib 1.9.0 predates the permissions of NeoForge 26.4.1.4, and stops the server as soon as someone joins.
/// Its own default answer is null: no special permission. Does nothing once Xaero's mods are up to date, or without them.
@Pseudo
@Mixin(targets = "xaero.lib.common.permission.system.NeoForgePermissionSystem", remap = false)
public abstract class XaeroPermissionsMixin {
    @WrapOperation(method = "get", require = 0, at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/server/permission/PermissionAPI;getPermission(Lnet/minecraft/server/level/ServerPlayer;Lnet/neoforged/neoforge/server/permission/nodes/PermissionNode;[Lnet/neoforged/neoforge/server/permission/nodes/PermissionDynamicContext;)Ljava/lang/Object;"))
    private Object witchAtelier$defaultAnswer(ServerPlayer player, PermissionNode<?> node, PermissionDynamicContext<?>[] context, Operation<Object> original) {
        try {
            return original.call(player, node, context);
        } catch (AbstractMethodError outdated) {
            return null;
        }
    }
}
