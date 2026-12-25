package com.witchatelier.mc.client.magic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.magic.FaceProjection;
import java.util.Arrays;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** {@link SpellVisual}s turned into vertices, for the world as well as for the scenes of the codex. */
public final class SpellMesh {
    /** Cubes fainter than this let what is behind them through. */
    private static final int HIDING_ALPHA = 64;

    private final Vertices glowing = new Vertices();
    private final Vertices covering = new Vertices();

    private static final class Vertices {
        private float[] positions = new float[12 * 1024];
        private int[] colors = new int[4 * 1024];
        private int count = 0;

        private void add(Vec3 at, int color) {
            if (this.count == this.colors.length) {
                this.positions = Arrays.copyOf(this.positions, this.positions.length * 2);
                this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
            }
            this.positions[this.count * 3] = (float) at.x;
            this.positions[this.count * 3 + 1] = (float) at.y;
            this.positions[this.count * 3 + 2] = (float) at.z;
            this.colors[this.count++] = color;
        }

        private void draw(PoseStack.Pose pose, VertexConsumer buffer) {
            draw(pose, buffer, 0);
        }

        /** Without the quads whose first corner is fainter than {@code alpha}, out of 255. */
        private void draw(PoseStack.Pose pose, VertexConsumer buffer, int alpha) {
            for (int i = 0; i < this.count; i++) {
                if (this.colors[i & ~3] >>> 24 < alpha) {
                    continue;
                }
                buffer.addVertex(pose, this.positions[i * 3], this.positions[i * 3 + 1], this.positions[i * 3 + 2]).setColor(this.colors[i]);
            }
        }
    }

    /**
     * @param ground see {@link SpellVisual#draw}
     * @param center of the seal; like the eye, in the coordinates the mesh is drawn in
     * @param face   side of the block the seal is drawn on
     * @param eye    where it is looked at from
     */
    public void add(SpellVisual.Shape shape, double time, double strength, int ground, Vec3 center, Direction face, Vec3 eye) {
        Vec3 toEye = eye.subtract(center);
        SpellVisual.Point local = new SpellVisual.Point(toEye.dot(FaceProjection.uAxis(face)), toEye.dot(FaceProjection.normal(face)), toEye.dot(FaceProjection.vAxis(face)));
        SpellVisual.draw(shape, time, strength, ground, local, (a, colorA, b, colorB, c, colorC, d, colorD, glow) -> {
            Vertices vertices = glow ? this.glowing : this.covering;
            Vec3 pa = center.add(toWorld(face, a));
            Vec3 pb = center.add(toWorld(face, b));
            Vec3 pc = center.add(toWorld(face, c));
            Vec3 pd = center.add(toWorld(face, d));
            // Only one side of a quad is drawn: turn it to the eye
            boolean front = pc.subtract(pa).cross(pd.subtract(pb)).dot(pa.subtract(eye)) < 0.0;
            vertices.add(pa, colorA);
            vertices.add(front ? pb : pd, front ? colorB : colorD);
            vertices.add(pc, colorC);
            vertices.add(front ? pd : pb, front ? colorD : colorB);
        });
    }

    public void submit(PoseStack poseStack, OrderedSubmitNodeCollector collector) {
        if (this.covering.count > 0) {
            collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), this.covering::draw);
        }
        if (this.glowing.count > 0) {
            collector.submitCustomGeometry(poseStack, SpellGlow.RENDER_TYPE, this.glowing::draw);
        }
    }

    /** To be drawn after the rest: the cubes then hide the glass, water and clouds behind them, which the game draws later. */
    public void submitDepth(PoseStack poseStack, OrderedSubmitNodeCollector collector) {
        if (this.covering.count > 0) {
            collector.submitCustomGeometry(poseStack, SpellGlow.DEPTH_TYPE, (pose, buffer) -> this.covering.draw(pose, buffer, HIDING_ALPHA));
        }
    }

    static Vec3 toWorld(Direction face, SpellVisual.Point point) {
        return FaceProjection.uAxis(face).scale(point.x())
                .add(FaceProjection.normal(face).scale(point.y()))
                .add(FaceProjection.vAxis(face).scale(point.z()));
    }
}
