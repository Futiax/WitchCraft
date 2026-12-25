package com.witchatelier.mc.client.magic;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.spell.SpellPath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "witch_atelier", value = Dist.CLIENT)
public final class SpellRenderer {
    private static final int FORGET_AFTER = 50;
    private static final double FOCUS_STRENGTH = 0.3;
    private static final int ORDER = 1;
    private static final Map<Integer, SpellRenderer.Spell> SPELLS = new HashMap<>();
    private static ClientLevel level = null;
    private static int ticks = 0;
    private static List<SpellRenderer.Frame> frames = List.of();

    private SpellRenderer() {
    }

    public static void handleVisual(InkNetwork.SpellVisualPayload payload, IPayloadContext context) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current != null) {
            if (current != level) {
                SPELLS.clear();
                level = current;
            }

            SpellRenderer.Spell spell = SPELLS.computeIfAbsent(payload.id(), id -> new SpellRenderer.Spell(payload));
            spell.shape = payload.shape();
            spell.lastNews = ticks;
            spell.end = Integer.MAX_VALUE;
        }
    }

    public static void handleEnd(InkNetwork.SpellEndPayload payload, IPayloadContext context) {
        SpellRenderer.Spell spell = SPELLS.get(payload.id());
        if (spell != null) {
            spell.end = Math.min(spell.end, ticks);
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            SPELLS.clear();
            level = mc.level;
        }

        if (level != null && !mc.isPaused()) {
            ticks++;
            SPELLS.values().removeIf(spell -> {
                if (ticks - spell.lastNews > 50) {
                    spell.end = Math.min(spell.end, ticks);
                }

                return spell.over();
            });
            SPELLS.values().forEach(SpellRenderer.Spell::measure);
        }
    }

    @SubscribeEvent
    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        if (SPELLS.isEmpty()) {
            frames = List.of();
        } else {
            double partial = event.getRenderState().worldPartialTicks;
            double visible = FocusModeController.isActive() ? 0.3 : 1.0;
            List<SpellRenderer.Frame> next = new ArrayList<>();

            for (SpellRenderer.Spell spell : SPELLS.values()) {
                SpellVisual.Shape shape = spell.shape;
                boolean burst = shape.kind() == SpellVisual.Kind.BURST;
                double end = burst && spell.end != Integer.MAX_VALUE ? Math.max(spell.end, spell.start + 22.0 - 12.0) : spell.end;
                double closing = (ticks + partial - end) / 12.0;
                double size = spell.previousSize + (spell.size - spell.previousSize) * partial;
                next.add(
                    new SpellRenderer.Frame(
                        spell.center,
                        spell.face,
                        new SpellVisual.Shape(
                            shape.kind(), shape.element(), shape.ring(), size, shape.power(), shape.spin(), shape.inwards(), shape.aim(), spell.blocked
                        ),
                        ticks + partial - spell.start,
                        visible * (1.0 - Math.clamp(closing, 0.0, 1.0))
                    )
                );
            }

            frames = List.copyOf(next);
        }
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        if (!frames.isEmpty()) {
            Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
            SpellRenderer.Mesh glowing = new SpellRenderer.Mesh();
            SpellRenderer.Mesh covering = new SpellRenderer.Mesh();

            for (SpellRenderer.Frame frame : frames) {
                Vec3 offset = frame.center().subtract(camera);
                Vec3 u = FaceProjection.uAxis(frame.face());
                Vec3 v = FaceProjection.vAxis(frame.face());
                Vec3 n = FaceProjection.normal(frame.face());
                SpellVisual.Point eye = new SpellVisual.Point(-offset.dot(u), -offset.dot(n), -offset.dot(v));
                SpellVisual.draw(frame.shape(), frame.time(), frame.strength(), eye, (a, colorA, b, colorB, c, colorC, d, colorD, glow) -> {
                    SpellRenderer.Mesh mesh = glow ? glowing : covering;
                    Vec3 pa = offset.add(toWorld(frame.face(), a));
                    Vec3 pb = offset.add(toWorld(frame.face(), b));
                    Vec3 pc = offset.add(toWorld(frame.face(), c));
                    Vec3 pd = offset.add(toWorld(frame.face(), d));
                    boolean front = pc.subtract(pa).cross(pd.subtract(pb)).dot(pa) < 0.0;
                    mesh.add(pa, colorA);
                    mesh.add(front ? pb : pd, front ? colorB : colorD);
                    mesh.add(pc, colorC);
                    mesh.add(front ? pd : pb, front ? colorD : colorB);
                });
            }

            if (covering.vertices > 0) {
                event.getSubmitNodeCollector().order(1).submitCustomGeometry(event.getPoseStack(), RenderTypes.debugQuads(), covering::draw);
            }

            if (glowing.vertices > 0) {
                event.getSubmitNodeCollector().order(1).submitCustomGeometry(event.getPoseStack(), SpellGlow.RENDER_TYPE, glowing::draw);
            }
        }
    }

    private static Vec3 toWorld(Direction face, SpellVisual.Point point) {
        Vec3 u = FaceProjection.uAxis(face);
        Vec3 v = FaceProjection.vAxis(face);
        Vec3 n = FaceProjection.normal(face);
        return new Vec3(
            u.x * point.x() + n.x * point.y() + v.x * point.z(),
            u.y * point.x() + n.y * point.y() + v.y * point.z(),
            u.z * point.x() + n.z * point.y() + v.z * point.z()
        );
    }

    private record Frame(Vec3 center, Direction face, SpellVisual.Shape shape, double time, double strength) {
    }

    private static final class Mesh {
        private float[] positions = new float[12288];
        private int[] colors = new int[4096];
        private int vertices = 0;

        private void add(Vec3 at, int color) {
            if (this.vertices == this.colors.length) {
                this.positions = Arrays.copyOf(this.positions, this.positions.length * 2);
                this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
            }

            this.positions[this.vertices * 3] = (float)at.x;
            this.positions[this.vertices * 3 + 1] = (float)at.y;
            this.positions[this.vertices * 3 + 2] = (float)at.z;
            this.colors[this.vertices++] = color;
        }

        private void draw(Pose pose, VertexConsumer buffer) {
            for (int i = 0; i < this.vertices; i++) {
                buffer.addVertex(pose, this.positions[i * 3], this.positions[i * 3 + 1], this.positions[i * 3 + 2]).setColor(this.colors[i]);
            }
        }
    }

    private static final class Spell {
        final Vec3 center;
        final Direction face;
        final int start;
        SpellVisual.Shape shape;
        double size;
        double previousSize;
        boolean blocked;
        int lastNews;
        int end = Integer.MAX_VALUE;

        Spell(InkNetwork.SpellVisualPayload payload) {
            this.center = payload.center();
            this.face = payload.face();
            this.start = SpellRenderer.ticks - payload.age();
            this.shape = payload.shape();
            this.measure();
            this.previousSize = this.size;
        }

        void measure() {
            this.previousSize = this.size;
            this.size = this.shape.size();
            this.blocked = false;
            boolean jet = this.shape.kind() == SpellVisual.Kind.JET && this.shape.element() != SpellElement.EARTH;
            if (jet || this.shape.kind() == SpellVisual.Kind.SHOT) {
                this.size = SpellPath.length(
                    SpellRenderer.level,
                    this.center,
                    SpellRenderer.toWorld(this.face, this.shape.aim()),
                    this.shape.size(),
                    (int)Math.round(this.shape.inwards())
                );
                this.blocked = this.size < this.shape.size() - 0.05;
            }
        }

        boolean over() {
            double lasting = this.shape.kind() == SpellVisual.Kind.BURST ? 22.0 : 0.0;
            return SpellRenderer.ticks > this.end + 12.0 && SpellRenderer.ticks > this.start + lasting;
        }
    }
}
