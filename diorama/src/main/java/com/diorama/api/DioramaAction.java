package com.diorama.api;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

public sealed interface DioramaAction permits
        DioramaAction.SetBlock,
        DioramaAction.PutItem,
        DioramaAction.MoveItem,
        DioramaAction.RemoveItem,
        DioramaAction.AddHighlight,
        DioramaAction.AddCallout {

    record SetBlock(BlockPos pos, BlockState state, boolean animate) implements DioramaAction {
    }

    record PutItem(String id, double x, double y, double z, Supplier<ItemStack> stackSupplier, float scale) implements DioramaAction {
        public ItemStack stack() {
            ItemStack stack = this.stackSupplier.get();
            return stack == null ? ItemStack.EMPTY : stack;
        }
    }

    /** Slides a floating item from where it is to a new place. */
    record MoveItem(String id, double x, double y, double z, int durationTicks) implements DioramaAction {
    }

    record RemoveItem(String id) implements DioramaAction {
    }

    record AddHighlight(
            BlockPos min,
            BlockPos max,
            int argbColor,
            int durationTicks
    ) implements DioramaAction {
    }

    record AddCallout(
            Component text,
            double x,
            double y,
            double z,
            int accentArgb,
            int durationTicks
    ) implements DioramaAction {
    }
}
