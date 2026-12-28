package com.witchatelier.mc.client.magic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.magic.FaceProjection;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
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
    private double fogStart = Double.MAX_VALUE;
    private double fogEnd = Double.MAX_VALUE;

    /** What is drawn from now on fades away between these distances from the origin, which must then be the eye. */
    void fog(double start, double end) {
        this.fogStart = start;
        this.fogEnd = end;
    }

    private int faded(Vec3 at, int color) {
        double far = at.length();
        if (far <= this.fogStart) {
            return color;
        }
        double left = far >= this.fogEnd ? 0.0 : (this.fogEnd - far) / (this.fogEnd - this.fogStart);
        return (int) Math.round((color >>> 24) * left) << 24 | color & 0xFFFFFF;
    }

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
        add(shape, time, strength, ground, center, face, eye, at -> true);
    }

    /** @param reached whether the spell gets to a place, in the coordinates the mesh is drawn in */
    public void add(SpellVisual.Shape shape, double time, double strength, int ground, Vec3 center, Direction face, Vec3 eye, Predicate<Vec3> reached) {
        add(shape, time, strength, ground, center, face, eye, reached, (at, height) -> at);
    }

    /** Moves what is drawn there, so high over the seal. */
    interface Wind {
        Vec3 bend(Vec3 at, double height);
    }

    void add(SpellVisual.Shape shape, double time, double strength, int ground, Vec3 center, Direction face, Vec3 eye, Predicate<Vec3> reached, Wind wind) {
        SpellVisual.draw(shape, time, strength, ground, toLocal(face, eye.subtract(center)), new Sheet(center, face, eye, reached, wind));
    }

    /** @param ages how far each grain is on its way, 0 to 1 */
    void addGrains(SpellVisual.Shape shape, List<Vec3> places, List<Double> ages, double time, double strength, int ground, Vec3 center, Direction face, Vec3 eye) {
        SpellVisual.grains(shape, places.stream().map(at -> toLocal(face, at.subtract(center))).toList(), ages.stream().mapToDouble(Double::doubleValue).toArray(),
                time, strength, ground, toLocal(face, eye.subtract(center)), new Sheet(center, face, eye, at -> true, (at, height) -> at));
    }

    static SpellVisual.Point toLocal(Direction face, Vec3 at) {
        return new SpellVisual.Point(at.dot(FaceProjection.uAxis(face)), at.dot(FaceProjection.normal(face)), at.dot(FaceProjection.vAxis(face)));
    }

    private final class Sheet implements SpellVisual.Canvas {
        private final Vec3 center;
        private final Direction face;
        private final Vec3 eye;
        private final Predicate<Vec3> reached;
        private final Wind wind;

        private Sheet(Vec3 center, Direction face, Vec3 eye, Predicate<Vec3> reached, Wind wind) {
            this.center = center;
            this.face = face;
            this.eye = eye;
            this.reached = reached;
            this.wind = wind;
        }

        @Override
        public SpellVisual.Point carried(SpellVisual.Point at) {
            Vec3 there = this.center.add(toWorld(this.face, at));
            Vec3 blown = this.wind.bend(there, at.y());
            return blown == there ? at : toLocal(this.face, blown.subtract(this.center));
        }

        @Override
        public boolean reaches(SpellVisual.Point at) {
            return this.reached.test(this.center.add(toWorld(this.face, at)));
        }

        @Override
        public void quad(SpellVisual.Point a, int colorA, SpellVisual.Point b, int colorB, SpellVisual.Point c, int colorC, SpellVisual.Point d, int colorD, boolean glow) {
            Vertices vertices = glow ? SpellMesh.this.glowing : SpellMesh.this.covering;
            Vec3 pa = this.center.add(toWorld(this.face, a));
            Vec3 pb = this.center.add(toWorld(this.face, b));
            Vec3 pc = this.center.add(toWorld(this.face, c));
            Vec3 pd = this.center.add(toWorld(this.face, d));
            // Only one side of a quad is drawn: turn it to the eye
            boolean front = pc.subtract(pa).cross(pd.subtract(pb)).dot(pa.subtract(this.eye)) < 0.0;
            vertices.add(pa, faded(pa, colorA));
            vertices.add(front ? pb : pd, front ? faded(pb, colorB) : faded(pd, colorD));
            vertices.add(pc, faded(pc, colorC));
            vertices.add(front ? pd : pb, front ? faded(pd, colorD) : faded(pb, colorB));
        }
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
