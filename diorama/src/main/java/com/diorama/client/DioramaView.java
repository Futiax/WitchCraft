package com.diorama.client;

import com.diorama.api.DioramaScene;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A scene to embed in any screen: no controls nor captions, it just plays over and over. The screen forwards ticks,
 * drags and scrolls to it.
 */
public final class DioramaView {
    private static final float FILL = 0.94F;

    private final DioramaScenePlayer player;
    private final @Nullable DioramaPainter painter;
    private float yaw;
    private float pitch;
    private float zoom = 1.0F;

    /** @param painter custom geometry to add, if any */
    public DioramaView(DioramaScene scene, @Nullable DioramaPainter painter) {
        this.player = new DioramaScenePlayer(scene);
        this.painter = painter;
        this.yaw = scene.cameraDefaults().yaw();
        this.pitch = scene.cameraDefaults().pitch();
    }

    public DioramaScenePlayer player() {
        return this.player;
    }

    public void tick() {
        this.player.tick();
        if (!this.player.isPlaying()) {
            this.player.replay();
        }
    }

    public void rotate(double dragX, double dragY) {
        this.yaw += (float) dragX * 0.75F;
        this.pitch = Math.clamp(this.pitch + (float) dragY * 0.65F, -20.0F, 85.0F);
    }

    public void zoom(double scroll) {
        this.zoom = Math.clamp(this.zoom + (float) scroll * 0.12F, 0.55F, 3.0F);
    }

    /** Looks at it from the same place as another view. */
    public void lookLike(DioramaView other) {
        this.yaw = other.yaw;
        this.pitch = other.pitch;
        this.zoom = other.zoom;
    }

    public void extractRenderState(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float partialTicks) {
        DioramaScene scene = this.player.scene();
        DioramaScenePlayer.Snapshot snapshot = this.player.evaluate(partialTicks);
        graphics.submitPictureInPictureRenderState(new DioramaPipRenderState(
                snapshot.blocks(),
                snapshot.items(),
                snapshot.highlights(),
                this.painter,
                snapshot.time(),
                scene.sizeX() * 0.5F,
                scene.sizeY() * 0.5F,
                scene.sizeZ() * 0.5F,
                this.yaw,
                this.pitch,
                x0,
                y0,
                x1,
                y1,
                fit(scene, x1 - x0, y1 - y0) * scene.cameraDefaults().zoom() * this.zoom,
                graphics.peekScissorStack()
        ));
    }

    /** Scale at which the whole scene is visible from its default point of view. */
    static float fit(DioramaScene scene, int width, int height) {
        Matrix4f camera = new Matrix4f()
                .rotateX((float) Math.toRadians(scene.cameraDefaults().pitch()))
                .rotateY((float) Math.toRadians(scene.cameraDefaults().yaw()));
        float halfWidth = 0.5F;
        float halfHeight = 0.5F;
        for (int corner = 0; corner < 4; corner++) {
            Vector3f at = camera.transformPosition(new Vector3f(
                    scene.sizeX() * 0.5F * ((corner & 1) == 0 ? 1 : -1),
                    scene.sizeY() * 0.5F,
                    scene.sizeZ() * 0.5F * ((corner & 2) == 0 ? 1 : -1)));
            halfWidth = Math.max(halfWidth, Math.abs(at.x));
            halfHeight = Math.max(halfHeight, Math.abs(at.y));
        }
        // The other four corners are the opposites of these
        return FILL * Math.min(width / (2.0F * halfWidth), height / (2.0F * halfHeight));
    }
}
