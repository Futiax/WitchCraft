package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.magic.InkNetwork.SpellEndPayload;
import com.witchatelier.mc.magic.InkNetwork.SpellVisualPayload;
import com.witchatelier.mc.magic.spell.EarthMatter;
import com.witchatelier.mc.magic.spell.SpellPath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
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
    private static final double SOLE_HEIGHT = 0.05;
    private static final Map<Integer, SpellRenderer.Spell> SPELLS = new HashMap<>();
    private static ClientLevel level = null;
    private static int ticks = 0;
    private static List<SpellRenderer.Frame> frames = List.of();

    private SpellRenderer() {
    }

    public static void handleVisual(SpellVisualPayload payload, IPayloadContext context) {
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

    public static void handleEnd(SpellEndPayload payload, IPayloadContext context) {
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
                        spell.centerAt((float)partial),
                        spell.face,
                        new SpellVisual.Shape(
                            shape.kind(), shape.element(), shape.ring(), size, shape.power(), shape.spin(), shape.inwards(), shape.aim(), spell.blocked
                        ),
                        ticks + partial - spell.start,
                        visible * (1.0 - Math.clamp(closing, 0.0, 1.0)),
                        spell.ground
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
            SpellMesh mesh = new SpellMesh();

            for (SpellRenderer.Frame frame : frames) {
                mesh.add(frame.shape(), frame.time(), frame.strength(), frame.ground(), frame.center().subtract(camera), frame.face(), Vec3.ZERO);
            }

            mesh.submit(event.getPoseStack(), event.getSubmitNodeCollector().order(1));
            if (!Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
                mesh.submitDepth(event.getPoseStack(), event.getSubmitNodeCollector().order(2));
            }
        }
    }

    private record Frame(Vec3 center, Direction face, SpellVisual.Shape shape, double time, double strength, int ground) {
    }

    private static final class Spell {
        Vec3 center;
        final int wearer;
        final Direction face;
        final int start;
        SpellVisual.Shape shape;
        final int ground;
        double size;
        double previousSize;
        boolean blocked;
        int lastNews;
        int end = Integer.MAX_VALUE;

        Spell(SpellVisualPayload payload) {
            this.center = payload.center();
            this.wearer = payload.wearer();
            this.face = payload.face();
            this.start = SpellRenderer.ticks - payload.age();
            this.shape = payload.shape();
            this.measure();
            this.previousSize = this.size;
            BlockState matter = this.shape.element() == SpellElement.EARTH
                ? EarthMatter.under(SpellRenderer.level, this.center, this.face, SpellElement.EARTH, false)
                : null;
            this.ground = matter == null ? -1 : EarthMatter.color(matter);
        }

        Vec3 centerAt(float partial) {
            Entity entity = this.wearer >= 0 && SpellRenderer.level != null ? SpellRenderer.level.getEntity(this.wearer) : null;
            return entity == null ? this.center : entity.getPosition(partial).add(0.0, 0.05, 0.0);
        }

        void measure() {
            this.center = this.centerAt(1.0F);
            this.previousSize = this.size;
            this.size = this.shape.size();
            this.blocked = false;
            boolean jet = this.shape.kind() == SpellVisual.Kind.JET && !this.shape.element().isGround();
            if (jet
                || this.shape.kind() == SpellVisual.Kind.SHOT
                || this.shape.kind() == SpellVisual.Kind.BOLTS
                || this.shape.kind() == SpellVisual.Kind.RIBBON) {
                Vec3 from = this.shape.kind() == SpellVisual.Kind.RIBBON
                    ? this.center.add(SpellMesh.toWorld(this.face, new SpellVisual.Point(0.0, 0.4, 0.0)))
                    : this.center;
                this.size = SpellPath.length(SpellRenderer.level, from, SpellMesh.toWorld(this.face, this.shape.aim()), this.shape.size());
                this.blocked = this.size < this.shape.size() - 0.05;
            }
        }

        boolean over() {
            double lasting = this.shape.kind() == SpellVisual.Kind.BURST ? 22.0 : 0.0;
            return SpellRenderer.ticks > this.end + 12.0 && SpellRenderer.ticks > this.start + lasting;
        }
    }
}
