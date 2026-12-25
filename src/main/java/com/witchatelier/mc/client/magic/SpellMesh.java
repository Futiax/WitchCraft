package com.witchatelier.mc.client.magic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.core.magic.spell.SpellVisual.Point;
import com.witchatelier.core.magic.spell.SpellVisual.Shape;
import com.witchatelier.mc.magic.FaceProjection;
import java.util.Arrays;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class SpellMesh {
    private final SpellMesh.Vertices glowing = new SpellMesh.Vertices();
    private final SpellMesh.Vertices covering = new SpellMesh.Vertices();

    public void add(Shape shape, double time, double strength, Vec3 center, Direction face, Vec3 eye) {
        Vec3 toEye = eye.subtract(center);
        Point local = new Point(toEye.dot(FaceProjection.uAxis(face)), toEye.dot(FaceProjection.normal(face)), toEye.dot(FaceProjection.vAxis(face)));
        SpellVisual.draw(shape, time, strength, local, (a, colorA, b, colorB, c, colorC, d, colorD, glow) -> {
            SpellMesh.Vertices vertices = glow ? this.glowing : this.covering;
            Vec3 pa = center.add(toWorld(face, a));
            Vec3 pb = center.add(toWorld(face, b));
            Vec3 pc = center.add(toWorld(face, c));
            Vec3 pd = center.add(toWorld(face, d));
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

    static Vec3 toWorld(Direction face, Point point) {
        return FaceProjection.uAxis(face).scale(point.x()).add(FaceProjection.normal(face).scale(point.y())).add(FaceProjection.vAxis(face).scale(point.z()));
    }

    private static final class Vertices {
        private float[] positions = new float[12288];
        private int[] colors = new int[4096];
        private int count = 0;

        private void add(Vec3 at, int color) {
            if (this.count == this.colors.length) {
                this.positions = Arrays.copyOf(this.positions, this.positions.length * 2);
                this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
            }

            this.positions[this.count * 3] = (float)at.x;
            this.positions[this.count * 3 + 1] = (float)at.y;
            this.positions[this.count * 3 + 2] = (float)at.z;
            this.colors[this.count++] = color;
        }

        private void draw(Pose pose, VertexConsumer buffer) {
            for (int i = 0; i < this.count; i++) {
                buffer.addVertex(pose, this.positions[i * 3], this.positions[i * 3 + 1], this.positions[i * 3 + 2]).setColor(this.colors[i]);
            }
        }
    }
}
