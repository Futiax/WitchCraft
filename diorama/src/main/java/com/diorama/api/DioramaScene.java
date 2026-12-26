package com.diorama.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

public record DioramaScene(
        Identifier id,
        Component title,
        Supplier<ItemStack> iconSupplier,
        int sizeX,
        int sizeY,
        int sizeZ,
        int totalTicks,
        List<DioramaKeyframe> keyframes,
        List<DioramaStep> steps,
        DioramaCameraDefaults cameraDefaults
) {
    public ItemStack icon() {
        ItemStack stack = this.iconSupplier.get();
        return stack == null ? ItemStack.EMPTY : stack;
    }

    public static DioramaSceneBuilder builder(Identifier id) {
        return new DioramaSceneBuilder(id);
    }
}
