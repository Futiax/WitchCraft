package com.diorama.client;

import com.diorama.api.DioramaAction;
import com.diorama.api.DioramaKeyframe;
import com.diorama.api.DioramaScene;
import com.diorama.api.DioramaStep;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DioramaScenePlayer {
    private static final float BLOCK_POP_TICKS = 8.0F;

    private final DioramaScene scene;
    private float currentTick = 0.0F;
    private boolean playing = true;

    public DioramaScenePlayer(DioramaScene scene) {
        this.scene = scene;
    }

    public DioramaScene scene() {
        return this.scene;
    }

    public float currentTick() {
        return this.currentTick;
    }

    public int totalTicks() {
        return this.scene.totalTicks();
    }

    public boolean isPlaying() {
        return this.playing;
    }

    public void setPlaying(boolean playing) {
        this.playing = playing;
    }

    public void togglePlaying() {
        if (this.currentTick >= this.scene.totalTicks()) {
            this.currentTick = 0.0F;
            this.playing = true;
            return;
        }
        this.playing = !this.playing;
    }

    public void replay() {
        this.currentTick = 0.0F;
        this.playing = true;
    }

    public void seek(float tick) {
        this.currentTick = Math.max(0.0F, Math.min(this.scene.totalTicks(), tick));
    }

    public void tick() {
        if (!this.playing) {
            return;
        }
        this.currentTick += 1.0F;
        if (this.currentTick >= this.scene.totalTicks()) {
            this.currentTick = this.scene.totalTicks();
            this.playing = false;
        }
    }

    public int currentStepIndex() {
        List<DioramaStep> steps = this.scene.steps();
        int idx = 0;
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).startTick() <= this.currentTick + 0.01F) {
                idx = i;
            }
        }
        return idx;
    }

    public void previousStep() {
        List<DioramaStep> steps = this.scene.steps();
        if (steps.isEmpty()) {
            return;
        }
        int currentIdx = currentStepIndex();
        DioramaStep current = steps.get(currentIdx);
        if (this.currentTick - current.startTick() > 12.0F) {
            seek(current.startTick());
        } else {
            seek(steps.get(Math.max(0, currentIdx - 1)).startTick());
        }
        this.playing = true;
    }

    public void nextStep() {
        List<DioramaStep> steps = this.scene.steps();
        if (steps.isEmpty()) {
            return;
        }
        int nextIdx = Math.min(steps.size() - 1, currentStepIndex() + 1);
        seek(steps.get(nextIdx).startTick());
        this.playing = true;
    }

    public Snapshot evaluate(float partialTicks) {
        float time = this.playing
                ? Math.min(this.scene.totalTicks(), this.currentTick + partialTicks)
                : this.currentTick;

        Map<BlockPos, BlockEntry> blocks = new LinkedHashMap<>();
        Map<String, ItemEntry> items = new LinkedHashMap<>();
        List<HighlightEntry> highlights = new ArrayList<>();
        List<CalloutEntry> callouts = new ArrayList<>();

        for (DioramaKeyframe kf : this.scene.keyframes()) {
            if (kf.tick() > time) {
                continue;
            }
            float age = time - kf.tick();
            switch (kf.action()) {
                case DioramaAction.SetBlock setBlock -> {
                    if (setBlock.state().isAir()) {
                        blocks.remove(setBlock.pos());
                    } else {
                        float progress = setBlock.animate()
                                ? Math.min(1.0F, age / BLOCK_POP_TICKS)
                                : 1.0F;
                        float eased = easeOutBack(progress);
                        float yOffset = setBlock.animate() ? (1.0F - eased) * 0.45F : 0.0F;
                        blocks.put(setBlock.pos(), new BlockEntry(setBlock.pos(), setBlock.state(), Math.max(0.05F, eased), yOffset));
                    }
                }
                case DioramaAction.PutItem putItem -> {
                    float bob = (float) Math.sin((time * 0.14F) + putItem.x()) * 0.08F;
                    float spin = (time * 3.0F) % 360.0F;
                    items.put(putItem.id(), new ItemEntry(putItem.x(), putItem.y() + bob, putItem.z(), putItem.stack(), putItem.scale(), spin));
                }
                case DioramaAction.MoveItem move -> items.computeIfPresent(move.id(), (id, item) -> {
                    double t = Math.min(1.0, age / move.durationTicks());
                    double bob = Math.sin((time * 0.14F) + move.x()) * 0.08F;
                    return new ItemEntry(
                            item.x() + (move.x() - item.x()) * t,
                            item.y() + (move.y() + bob - item.y()) * t,
                            item.z() + (move.z() - item.z()) * t,
                            item.stack(), item.scale(), item.spinDegrees()
                    );
                });
                case DioramaAction.RemoveItem removeItem -> items.remove(removeItem.id());
                case DioramaAction.AddHighlight highlight -> {
                    if (age <= highlight.durationTicks()) {
                        highlights.add(new HighlightEntry(highlight.min(), highlight.max(), highlight.argbColor()));
                    }
                }
                case DioramaAction.AddCallout callout -> {
                    if (age <= callout.durationTicks()) {
                        float fadeIn = Math.min(1.0F, age / 6.0F);
                        float fadeOut = Math.min(1.0F, (callout.durationTicks() - age) / 6.0F);
                        float alpha = Math.max(0.0F, Math.min(1.0F, Math.min(fadeIn, fadeOut)));
                        callouts.add(new CalloutEntry(callout.text(), callout.x(), callout.y(), callout.z(), callout.accentArgb(), alpha));
                    }
                }
            }
        }

        return new Snapshot(
                time,
                List.copyOf(blocks.values()),
                List.copyOf(items.values()),
                List.copyOf(highlights),
                List.copyOf(callouts)
        );
    }

    private static float easeOutBack(float t) {
        if (t >= 1.0F) {
            return 1.0F;
        }
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float inv = t - 1.0F;
        return 1.0F + c3 * inv * inv * inv + c1 * inv * inv;
    }

    public record BlockEntry(BlockPos pos, BlockState state, float scale, float yOffset) {
    }

    public record ItemEntry(double x, double y, double z, ItemStack stack, float scale, float spinDegrees) {
    }

    public record HighlightEntry(BlockPos min, BlockPos max, int argbColor) {
    }

    public record CalloutEntry(Component text, double x, double y, double z, int accentArgb, float alpha) {
    }

    public record Snapshot(
            float time,
            List<BlockEntry> blocks,
            List<ItemEntry> items,
            List<HighlightEntry> highlights,
            List<CalloutEntry> callouts
    ) {
    }
}
