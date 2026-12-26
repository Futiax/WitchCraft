package com.diorama.api;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class DioramaSceneBuilder {
    private static final int DEFAULT_ACCENT = 0xFF7DD3FC;

    private final Identifier id;
    private Component title = Component.empty();
    private Supplier<ItemStack> iconSupplier = () -> ItemStack.EMPTY;
    private int sizeX = 5;
    private int sizeY = 5;
    private int sizeZ = 5;
    private int cursorTick = 0;
    private DioramaCameraDefaults cameraDefaults = DioramaCameraDefaults.DEFAULT;

    private final List<DioramaKeyframe> keyframes = new ArrayList<>();
    private final List<DioramaStep> steps = new ArrayList<>();

    public DioramaSceneBuilder(Identifier id) {
        this.id = id;
    }

    public DioramaSceneBuilder title(Component title) {
        this.title = title;
        return this;
    }

    public DioramaSceneBuilder icon(ItemLike item) {
        this.iconSupplier = () -> new ItemStack(item);
        return this;
    }

    public DioramaSceneBuilder icon(Supplier<ItemStack> stackSupplier) {
        this.iconSupplier = stackSupplier;
        return this;
    }

    public DioramaSceneBuilder icon(ItemStack stack) {
        ItemStack copy = stack.copy();
        this.iconSupplier = copy::copy;
        return this;
    }

    public DioramaSceneBuilder size(int sizeX, int sizeY, int sizeZ) {
        this.sizeX = Math.max(1, sizeX);
        this.sizeY = Math.max(1, sizeY);
        this.sizeZ = Math.max(1, sizeZ);
        return this;
    }

    public DioramaSceneBuilder camera(float yaw, float pitch, float zoom) {
        this.cameraDefaults = new DioramaCameraDefaults(yaw, pitch, zoom);
        return this;
    }

    public DioramaSceneBuilder basePlate(int width, int depth) {
        return basePlate(width, depth, Blocks.SMOOTH_STONE.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState());
    }

    public DioramaSceneBuilder basePlate(int width, int depth, BlockState lightTile, BlockState darkTile) {
        this.sizeX = Math.max(this.sizeX, width);
        this.sizeZ = Math.max(this.sizeZ, depth);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                BlockState tile = ((x + z) % 2 == 0) ? lightTile : darkTile;
                this.keyframes.add(new DioramaKeyframe(this.cursorTick, new DioramaAction.SetBlock(new BlockPos(x, 0, z), tile, false)));
            }
        }
        return this;
    }

    public DioramaSceneBuilder setBlock(int x, int y, int z, BlockState state) {
        return setBlock(x, y, z, state, this.cursorTick > 0);
    }

    public DioramaSceneBuilder setBlock(int x, int y, int z, BlockState state, boolean animate) {
        this.sizeX = Math.max(this.sizeX, x + 1);
        this.sizeY = Math.max(this.sizeY, y + 1);
        this.sizeZ = Math.max(this.sizeZ, z + 1);
        this.keyframes.add(new DioramaKeyframe(this.cursorTick, new DioramaAction.SetBlock(new BlockPos(x, y, z), state, animate)));
        return this;
    }

    public DioramaSceneBuilder removeBlock(int x, int y, int z) {
        return setBlock(x, y, z, Blocks.AIR.defaultBlockState(), false);
    }

    public DioramaSceneBuilder fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state, boolean animate) {
        int minX = Math.min(x0, x1);
        int minY = Math.min(y0, y1);
        int minZ = Math.min(z0, z1);
        int maxX = Math.max(x0, x1);
        int maxY = Math.max(y0, y1);
        int maxZ = Math.max(z0, z1);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    setBlock(x, y, z, state, animate);
                }
            }
        }
        return this;
    }

    public DioramaSceneBuilder floatingItem(String itemId, double x, double y, double z, ItemLike item) {
        return floatingItem(itemId, x, y, z, item, 0.75F);
    }

    public DioramaSceneBuilder floatingItem(String itemId, double x, double y, double z, ItemLike item, float scale) {
        return floatingItem(itemId, x, y, z, () -> new ItemStack(item), scale);
    }

    public DioramaSceneBuilder floatingItem(String itemId, double x, double y, double z, Supplier<ItemStack> stackSupplier) {
        return floatingItem(itemId, x, y, z, stackSupplier, 0.75F);
    }

    public DioramaSceneBuilder floatingItem(String itemId, double x, double y, double z, Supplier<ItemStack> stackSupplier, float scale) {
        this.keyframes.add(new DioramaKeyframe(this.cursorTick, new DioramaAction.PutItem(itemId, x, y, z, stackSupplier, scale)));
        return this;
    }

    public DioramaSceneBuilder floatingItem(String itemId, double x, double y, double z, ItemStack stack, float scale) {
        ItemStack copy = stack.copy();
        return floatingItem(itemId, x, y, z, copy::copy, scale);
    }

    /** The item reaches its new place after the given time; the cursor does not move. */
    public DioramaSceneBuilder moveItem(String itemId, double x, double y, double z, int durationTicks) {
        this.keyframes.add(new DioramaKeyframe(this.cursorTick, new DioramaAction.MoveItem(itemId, x, y, z, Math.max(1, durationTicks))));
        return this;
    }

    public DioramaSceneBuilder removeFloatingItem(String itemId) {
        this.keyframes.add(new DioramaKeyframe(this.cursorTick, new DioramaAction.RemoveItem(itemId)));
        return this;
    }

    public DioramaSceneBuilder highlight(int x, int y, int z, int argbColor, int durationTicks) {
        return highlight(x, y, z, x, y, z, argbColor, durationTicks);
    }

    public DioramaSceneBuilder highlight(int x0, int y0, int z0, int x1, int y1, int z1, int argbColor, int durationTicks) {
        BlockPos min = new BlockPos(Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1));
        BlockPos max = new BlockPos(Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1));
        this.keyframes.add(new DioramaKeyframe(this.cursorTick, new DioramaAction.AddHighlight(min, max, argbColor, Math.max(1, durationTicks))));
        return this;
    }

    public DioramaSceneBuilder overlay(Component text, double x, double y, double z, int durationTicks) {
        return overlay(text, x, y, z, DEFAULT_ACCENT, durationTicks);
    }

    public DioramaSceneBuilder overlay(Component text, double x, double y, double z, int accentArgb, int durationTicks) {
        this.keyframes.add(new DioramaKeyframe(this.cursorTick, new DioramaAction.AddCallout(text, x, y, z, accentArgb, Math.max(1, durationTicks))));
        return this;
    }

    public DioramaSceneBuilder step(Component label) {
        this.steps.add(new DioramaStep(this.cursorTick, label));
        return this;
    }

    public DioramaSceneBuilder idle(int ticks) {
        this.cursorTick += Math.max(0, ticks);
        return this;
    }

    public DioramaScene build() {
        int totalTicks = Math.max(20, this.cursorTick);
        if (this.steps.isEmpty()) {
            this.steps.add(new DioramaStep(0, this.title));
        }
        return new DioramaScene(
                this.id,
                this.title,
                this.iconSupplier,
                this.sizeX,
                this.sizeY,
                this.sizeZ,
                totalTicks,
                List.copyOf(this.keyframes),
                List.copyOf(this.steps),
                this.cameraDefaults
        );
    }
}
