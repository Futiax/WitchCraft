package com.diorama.client;

import com.diorama.api.DioramaScene;
import com.diorama.api.DioramaStep;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class DioramaScreen extends Screen {
    private final List<DioramaScene> scenes;
    private final @Nullable Screen parentScreen;

    private int sceneIndex = 0;
    private DioramaScenePlayer player;

    private float yaw;
    private float pitch;
    private float zoom;
    private boolean draggingCamera = false;
    private boolean scrubbingTimeline = false;

    private Button playPauseButton;

    public DioramaScreen(List<DioramaScene> scenes, @Nullable Screen parentScreen) {
        super(scenes.getFirst().title());
        this.scenes = List.copyOf(scenes);
        this.parentScreen = parentScreen;
        loadScene(0);
    }

    private void loadScene(int index) {
        this.sceneIndex = Math.max(0, Math.min(this.scenes.size() - 1, index));
        DioramaScene scene = this.scenes.get(this.sceneIndex);
        this.player = new DioramaScenePlayer(scene);
        this.yaw = scene.cameraDefaults().yaw();
        this.pitch = scene.cameraDefaults().pitch();
        this.zoom = scene.cameraDefaults().zoom();
        updatePlayPauseLabel();
    }

    @Override
    protected void init() {
        super.init();

        int controlsY = this.height - 30;
        int centerX = this.width / 2;

        this.addRenderableWidget(Button.builder(Component.translatable("diorama.ui.prev_step"), btn -> this.player.previousStep())
                .bounds(centerX - 150, controlsY, 54, 20)
                .build());

        this.playPauseButton = this.addRenderableWidget(Button.builder(
                        Component.translatable(this.player.isPlaying() ? "diorama.ui.pause" : "diorama.ui.play"),
                        btn -> {
                            this.player.togglePlaying();
                            updatePlayPauseLabel();
                        })
                .bounds(centerX - 92, controlsY, 64, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.translatable("diorama.ui.next_step"), btn -> this.player.nextStep())
                .bounds(centerX - 24, controlsY, 54, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.translatable("diorama.ui.replay"), btn -> {
                    this.player.replay();
                    updatePlayPauseLabel();
                })
                .bounds(centerX + 34, controlsY, 60, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.translatable("diorama.ui.close"), btn -> onClose())
                .bounds(centerX + 98, controlsY, 54, 20)
                .build());

        if (this.scenes.size() > 1) {
            this.addRenderableWidget(Button.builder(Component.literal("<"), btn -> {
                        int prev = (this.sceneIndex - 1 + this.scenes.size()) % this.scenes.size();
                        loadScene(prev);
                    })
                    .bounds(this.width - 76, 12, 22, 20)
                    .build());

            this.addRenderableWidget(Button.builder(Component.literal(">"), btn -> {
                        int next = (this.sceneIndex + 1) % this.scenes.size();
                        loadScene(next);
                    })
                    .bounds(this.width - 34, 12, 22, 20)
                    .build());
        }
    }

    private void updatePlayPauseLabel() {
        if (this.playPauseButton != null) {
            this.playPauseButton.setMessage(Component.translatable(
                    this.player.isPlaying() ? "diorama.ui.pause" : "diorama.ui.play"
            ));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.scrubbingTimeline) {
            boolean wasPlaying = this.player.isPlaying();
            this.player.tick();
            if (wasPlaying != this.player.isPlaying()) {
                updatePlayPauseLabel();
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        // Dark atelier backdrop
        graphics.fill(0, 0, this.width, this.height, 0xCC0D111A);

        DioramaScene scene = this.player.scene();
        int viewX0 = 16;
        int viewY0 = 40;
        int viewX1 = this.width - 16;
        int viewY1 = this.height - 62;

        // Viewport frame
        graphics.fill(viewX0, viewY0, viewX1, viewY1, 0x88131A26);
        graphics.outline(viewX0, viewY0, viewX1 - viewX0, viewY1 - viewY0, 0xFF334155);

        float partialTicks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        DioramaScenePlayer.Snapshot snapshot = this.player.evaluate(partialTicks);

        float maxDim = Math.max(scene.sizeX(), Math.max(scene.sizeY(), scene.sizeZ()));
        int viewW = Math.max(1, viewX1 - viewX0);
        int viewH = Math.max(1, viewY1 - viewY0);
        float baseScale = Math.min(viewW, viewH) / (maxDim * 2.15F);
        float renderScale = Math.max(8.0F, baseScale * this.zoom);

        float centerX = scene.sizeX() * 0.5F;
        float centerY = scene.sizeY() * 0.42F;
        float centerZ = scene.sizeZ() * 0.5F;

        // Submit Vulkan-native 3D Picture-in-Picture render state
        graphics.submitPictureInPictureRenderState(new DioramaPipRenderState(
                snapshot.blocks(),
                snapshot.items(),
                snapshot.highlights(),
                null,
                snapshot.time(),
                centerX,
                centerY,
                centerZ,
                this.yaw,
                this.pitch,
                viewX0 + 1,
                viewY0 + 1,
                viewX1 - 1,
                viewY1 - 1,
                renderScale,
                null
        ));

        // Top header bar
        graphics.fill(0, 0, this.width, 36, 0xDD0B1018);
        ItemStack iconStack = scene.icon();
        if (!iconStack.isEmpty()) {
            graphics.item(iconStack, 14, 10);
        }
        int titleX = iconStack.isEmpty() ? 16 : 36;
        graphics.text(this.font, scene.title(), titleX, 8, 0xFFF8FAFC, true);

        List<DioramaStep> steps = scene.steps();
        int stepIdx = this.player.currentStepIndex();
        if (!steps.isEmpty()) {
            Component stepText = Component.literal((stepIdx + 1) + "/" + steps.size() + " — ")
                    .append(steps.get(stepIdx).label());
            graphics.text(this.font, stepText, titleX, 21, 0xFF7DD3FC, false);
        }

        if (this.scenes.size() > 1) {
            Component indexLabel = Component.translatable("diorama.ui.scene_index", this.sceneIndex + 1, this.scenes.size());
            int lw = this.font.width(indexLabel);
            graphics.text(this.font, indexLabel, this.width - 82 - lw, 18, 0xFFCBD5E1, false);
        }

        // Render projected 3D callout bubbles
        renderCallouts(graphics, snapshot.callouts(), centerX, centerY, centerZ, viewX0, viewY0, viewX1, viewY1, renderScale);

        // Timeline bar
        renderTimeline(graphics, scene, snapshot.time());

        // Controls hint
        Component hint = Component.translatable("diorama.ui.controls");
        int hintW = this.font.width(hint);
        graphics.text(this.font, hint, (this.width - hintW) / 2, this.height - 10, 0xFF94A3B8, false);

        super.extractRenderState(graphics);
    }

    private void renderCallouts(
            GuiGraphicsExtractor graphics,
            List<DioramaScenePlayer.CalloutEntry> callouts,
            float centerX,
            float centerY,
            float centerZ,
            int viewX0,
            int viewY0,
            int viewX1,
            int viewY1,
            float renderScale
    ) {
        if (callouts.isEmpty()) {
            return;
        }

        Matrix4f camMatrix = new Matrix4f()
                .scale(1.0F, -1.0F, -1.0F)
                .rotateX((float) Math.toRadians(this.pitch))
                .rotateY((float) Math.toRadians(this.yaw))
                .translate(-centerX, -centerY, -centerZ);

        float midX = (viewX0 + viewX1) * 0.5F;
        float midY = (viewY0 + viewY1) * 0.5F;

        for (DioramaScenePlayer.CalloutEntry callout : callouts) {
            if (callout.alpha() <= 0.05F) {
                continue;
            }
            Vector4f projected = new Vector4f((float) callout.x(), (float) callout.y(), (float) callout.z(), 1.0F)
                    .mul(camMatrix);

            int anchorX = Math.round(midX + projected.x * renderScale);
            int anchorY = Math.round(midY + projected.y * renderScale);

            int maxBubbleWidth = Math.min(200, Math.max(120, this.width / 3));
            List<FormattedCharSequence> lines = this.font.split(callout.text(), maxBubbleWidth);
            int textWidth = 0;
            for (FormattedCharSequence line : lines) {
                textWidth = Math.max(textWidth, this.font.width(line));
            }
            int bubbleW = textWidth + 14;
            int bubbleH = lines.size() * 10 + 10;

            boolean placeRight = anchorX < midX;
            int bx = placeRight ? anchorX + 18 : anchorX - bubbleW - 18;
            int by = anchorY - bubbleH / 2;

            bx = Math.max(viewX0 + 8, Math.min(viewX1 - bubbleW - 8, bx));
            by = Math.max(viewY0 + 8, Math.min(viewY1 - bubbleH - 8, by));

            int alphaByte = Math.max(16, Math.min(255, Math.round(callout.alpha() * 230.0F)));
            int bgColor = (alphaByte << 24) | 0x0F172A;
            int accentColor = (Math.min(255, Math.round(callout.alpha() * 255.0F)) << 24) | (callout.accentArgb() & 0x00FFFFFF);
            int textColor = (Math.min(255, Math.round(callout.alpha() * 255.0F)) << 24) | 0xF8FAFC;

            // Anchor dot & leader bar
            int dotX = Math.max(viewX0 + 4, Math.min(viewX1 - 4, anchorX));
            int dotY = Math.max(viewY0 + 4, Math.min(viewY1 - 4, anchorY));
            graphics.fill(dotX - 2, dotY - 2, dotX + 3, dotY + 3, accentColor);
            int lineStartX = placeRight ? dotX + 3 : bx + bubbleW;
            int lineEndX = placeRight ? bx : dotX - 2;
            if (lineEndX > lineStartX) {
                graphics.fill(lineStartX, dotY, lineEndX, dotY + 1, accentColor);
            }

            // Callout card
            graphics.fill(bx, by, bx + bubbleW, by + bubbleH, bgColor);
            graphics.fill(bx, by, bx + 3, by + bubbleH, accentColor);
            graphics.outline(bx, by, bubbleW, bubbleH, accentColor);

            int ty = by + 5;
            for (FormattedCharSequence line : lines) {
                graphics.text(this.font, line, bx + 8, ty, textColor, false);
                ty += 10;
            }
        }
    }

    private void renderTimeline(GuiGraphicsExtractor graphics, DioramaScene scene, float time) {
        int barX0 = 32;
        int barX1 = this.width - 32;
        int barY = this.height - 48;
        int barW = Math.max(1, barX1 - barX0);

        graphics.fill(barX0, barY, barX1, barY + 6, 0xFF1E293B);
        float progress = Math.max(0.0F, Math.min(1.0F, time / Math.max(1, scene.totalTicks())));
        int fillEnd = barX0 + Math.round(barW * progress);
        graphics.fill(barX0, barY, fillEnd, barY + 6, 0xFF38BDF8);

        // Step markers
        for (DioramaStep step : scene.steps()) {
            float p = Math.max(0.0F, Math.min(1.0F, step.startTick() / (float) Math.max(1, scene.totalTicks())));
            int mx = barX0 + Math.round(barW * p);
            graphics.fill(mx - 1, barY - 2, mx + 2, barY + 8, 0xFFF8FAFC);
        }

        // Playhead knob
        graphics.fill(fillEnd - 2, barY - 3, fillEnd + 3, barY + 9, 0xFF7DD3FC);
    }

    private boolean isInsideTimeline(double mouseX, double mouseY) {
        int barX0 = 28;
        int barX1 = this.width - 28;
        int barY = this.height - 48;
        return mouseX >= barX0 && mouseX <= barX1 && mouseY >= barY - 6 && mouseY <= barY + 12;
    }

    private void scrubToMouseX(double mouseX) {
        int barX0 = 32;
        int barX1 = this.width - 32;
        double ratio = (mouseX - barX0) / Math.max(1.0, barX1 - barX0);
        this.player.seek((float) (Math.max(0.0, Math.min(1.0, ratio)) * this.player.totalTicks()));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.isLeftMouse()) {
            if (isInsideTimeline(event.x(), event.y())) {
                this.scrubbingTimeline = true;
                scrubToMouseX(event.x());
                return true;
            }
            this.draggingCamera = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.isLeftMouse()) {
            this.draggingCamera = false;
            this.scrubbingTimeline = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.scrubbingTimeline) {
            scrubToMouseX(event.x());
            return true;
        }
        if (this.draggingCamera) {
            this.yaw += (float) dragX * 0.75F;
            this.pitch = Math.max(-75.0F, Math.min(80.0F, this.pitch + (float) dragY * 0.65F));
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.zoom = Math.max(0.55F, Math.min(2.4F, this.zoom + (float) scrollY * 0.12F));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_SPACE) {
            this.player.togglePlaying();
            updatePlayPauseLabel();
            return true;
        }
        if (key == InputConstants.KEY_LEFT) {
            this.player.previousStep();
            updatePlayPauseLabel();
            return true;
        }
        if (key == InputConstants.KEY_RIGHT) {
            this.player.nextStep();
            updatePlayPauseLabel();
            return true;
        }
        if (key == InputConstants.KEY_R) {
            this.player.replay();
            updatePlayPauseLabel();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
