package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.spell.Gust;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellGrains;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.spell.EarthMatter;
import com.witchatelier.mc.magic.spell.RainShelter;
import com.witchatelier.mc.magic.spell.SpellPath;
import com.witchatelier.mc.magic.spell.SpellSpace;
import com.witchatelier.mc.magic.spell.ActiveSeal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Draws the running spells around the player, see {@link SpellVisual} for their shapes. */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID, value = Dist.CLIENT)
public final class SpellRenderer {
    /** Ticks without news after which a spell is taken for ended. */
    private static final double FANNED_FROM = 0.6;
    private static final int FORGET_AFTER = ActiveSeal.VISUAL_INTERVAL * 5 / 2;
    /** In Focus Mode the camera hangs right over the seal: the drawing has to stay visible. */
    private static final double FOCUS_STRENGTH = 0.3;

    /** After the ink, which is submitted at 0: neither writes depth, so the last one drawn is the one on top. */
    private static final int ORDER = 1;
    /** Of a seal under boots, over the ground. */
    private static final double SOLE_HEIGHT = 0.05;

    /** How long what is in sight stays so, in ticks. */
    private static final int SIGHT_LASTS = 40;
    /** One grain in so many is drawn. */
    private static final int DRAWN_GRAINS = 3;

    private static final Map<Integer, Spell> SPELLS = new HashMap<>();
    private static ClientLevel level = null;
    private static int ticks = 0;
    /** What the next frame shows. */
    private static List<Frame> frames = List.of();

    static {
        RainShelter.onClient = SpellRenderer::shelters;
    }

    private static boolean shelters(BlockPos pos) {
        for (Spell spell : SPELLS.values()) {
            if (spell.shape.element() == SpellElement.SHELTER && spell.end == Integer.MAX_VALUE && RainShelter.covers(spell.center, spell.shape.size(), pos)) {
                return true;
            }
        }
        return false;
    }

    private static final class Spell {
        Vec3 center;
        /** Who takes it along under their feet, or -1. */
        final int wearer;
        final Direction face;
        final int start;
        SpellVisual.Shape shape;
        /** Color of the matter behind the seal, for the spells that take hold of it, or -1. */
        final int ground;
        /** Length of a jet up to what stops it; the size of the shape otherwise. */
        double size;
        double previousSize;
        boolean blocked;
        int lastNews;
        final SpellGrains grains = new SpellGrains(true);
        /** Blocks of space already looked at, and whether the middle of the seal is in sight from there. */
        final Map<Long, Boolean> inSight = new HashMap<>();
        int end = Integer.MAX_VALUE;

        Spell(InkNetwork.SpellVisualPayload payload) {
            this.center = payload.center();
            this.wearer = payload.wearer();
            this.face = payload.face();
            this.start = ticks - payload.age();
            this.shape = payload.shape();
            measure();
            this.previousSize = this.size;
            this.ground = this.shape.element() == SpellElement.EARTH
                    ? EarthMatter.under(level, this.center, this.face, this.shape.ring(), 1.0, SpellElement.EARTH, false).color(EarthMatter::color) : -1;
        }

        /** Where it is in between two ticks. */
        Vec3 centerAt(float partial) {
            Entity entity = this.wearer < 0 || level == null ? null : level.getEntity(this.wearer);
            return entity == null ? this.center : entity.getPosition(partial).add(0.0, SOLE_HEIGHT, 0.0);
        }

        void measure() {
            this.center = centerAt(1.0F);
            this.previousSize = this.size;
            this.size = this.shape.size();
            this.blocked = false;
            boolean jet = this.shape.kind() == SpellVisual.Kind.JET && !this.shape.element().isGround();
            if (!jet && this.shape.kind() != SpellVisual.Kind.SHOT && this.shape.kind() != SpellVisual.Kind.BOLTS && this.shape.kind() != SpellVisual.Kind.RIBBON) {
                return;
            }
            // A ribbon runs just over the surface
            Vec3 from = this.shape.kind() == SpellVisual.Kind.RIBBON ? this.center.add(SpellMesh.toWorld(this.face, new SpellVisual.Point(0.0, 0.4, 0.0))) : this.center;
            this.size = SpellPath.length(level, from, SpellMesh.toWorld(this.face, this.shape.aim()), this.shape.size());
            this.blocked = this.size < this.shape.size() - 0.05;
        }

        void throwGrains() {
            if (ticks > this.end || !SpellGrains.throwsAny(this.shape)) {
                return;
            }
            if (ticks % SIGHT_LASTS == 0 || this.wearer >= 0) {
                this.inSight.clear();
            }
            this.grains.tick(this.shape, SpellSpace.frame(this.center, this.face, this.wearer >= 0, this.shape.size(), this.shape.size(), SpellSpace.target(level, this.center, this.face, this.shape)), ticks, 0.5, new SpellSpace(level, source()::equals));
        }

        /** Whether the spell gets there: grains do, or nothing stands in the way. */
        boolean reaches(Vec3 at) {
            if (!SpellGrains.throwsAny(this.shape)) {
                return true;
            }
            BlockPos pos = BlockPos.containing(at);
            if (this.grains.passes(pos.getX(), pos.getY(), pos.getZ(), ticks) || this.grains.strikes(pos.getX(), pos.getY(), pos.getZ(), ticks)) {
                return true;
            }
            // It may have made a block right on the seal
            return this.inSight.computeIfAbsent(pos.asLong(), k -> level != null && (!level.getBlockState(source()).getCollisionShape(level, source()).isEmpty()
                    || SpellSpace.sees(level, from(), Vec3.atCenterOf(pos))));
        }

        /** Where its grains leave. */
        private Vec3 from() {
            return this.center.add(SpellMesh.toWorld(this.face, new SpellVisual.Point(0.0, 0.15, 0.0)));
        }

        private BlockPos source() {
            return BlockPos.containing(from());
        }

        boolean over() {
            double lasting = this.shape.kind() == SpellVisual.Kind.BURST ? SpellVisual.BURST_TICKS : 0.0;
            return ticks > this.end + SpellVisual.CLOSING_TICKS && ticks > this.start + lasting;
        }
    }

    private record Frame(Vec3 center, Direction face, SpellVisual.Shape shape, double time, double strength, int ground, Spell spell, double now) {
    }

    private SpellRenderer() {
    }

    public static void handleVisual(InkNetwork.SpellVisualPayload payload, IPayloadContext context) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null) {
            return;
        }
        if (current != level) {
            SPELLS.clear();
            level = current;
        }
        Spell spell = SPELLS.computeIfAbsent(payload.id(), id -> new Spell(payload));
        spell.shape = payload.shape();
        spell.lastNews = ticks;
        spell.end = Integer.MAX_VALUE;
    }

    public static void handleEnd(InkNetwork.SpellEndPayload payload, IPayloadContext context) {
        Spell spell = SPELLS.get(payload.id());
        if (spell != null) {
            spell.end = Math.min(spell.end, ticks);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            SPELLS.clear();
            level = mc.level;
        }
        if (level == null || mc.isPaused()) {
            return;
        }
        ticks++;
        SPELLS.values().removeIf(spell -> {
            if (ticks - spell.lastNews > FORGET_AFTER) {
                spell.end = Math.min(spell.end, ticks);
            }
            return spell.over();
        });
        SPELLS.values().forEach(Spell::measure);
        SPELLS.values().forEach(Spell::throwGrains);
    }

    @SubscribeEvent
    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        if (SPELLS.isEmpty()) {
            frames = List.of();
            return;
        }
        double partial = event.getRenderState().worldPartialTicks;
        double visible = FocusModeController.isActive() ? FOCUS_STRENGTH : 1.0;
        List<Frame> next = new ArrayList<>();
        for (Spell spell : SPELLS.values()) {
            SpellVisual.Shape shape = spell.shape;
            boolean burst = shape.kind() == SpellVisual.Kind.BURST;
            // A burst runs its course even if the spell behind it is already over
            double end = burst && spell.end != Integer.MAX_VALUE ? Math.max(spell.end, spell.start + SpellVisual.BURST_TICKS - SpellVisual.CLOSING_TICKS) : spell.end;
            double closing = (ticks + partial - end) / SpellVisual.CLOSING_TICKS;
            double size = spell.previousSize + (spell.size - spell.previousSize) * partial;
            next.add(new Frame(spell.centerAt((float) partial), spell.face, new SpellVisual.Shape(shape.kind(), shape.element(), shape.ring(), size, shape.power(),
                    shape.spin(), shape.inwards(), shape.aim(), spell.blocked, shape.figure(), shape.hold()), ticks + partial - spell.start, visible * (1.0 - Math.clamp(closing, 0.0, 1.0)), spell.ground, spell, ticks + partial));
        }
        frames = List.copyOf(next);
    }

    /** The winds that blow over a fire: its flames go where they take them, as they do on the server. */
    private static List<Gust> gusts(Frame fire) {
        if (level == null || fire.shape().element() != SpellElement.FIRE) {
            return List.of();
        }
        List<Gust> gusts = new ArrayList<>();
        Vec3 start = fire.center().add(SpellMesh.toWorld(fire.face(), new SpellVisual.Point(0.0, FANNED_FROM, 0.0)));
        for (Frame wind : frames) {
            SpellVisual.Shape shape = wind.shape();
            if (shape.element() == null || shape.element().kin() != SpellElement.WIND) {
                continue;
            }
            Vec3 from = start.subtract(wind.center());
            double most = wind.strength() * Math.min(8.0, 3.0 + 2.0 * shape.power());
            if (shape.kind() == SpellVisual.Kind.JET) {
                Vec3 way = SpellMesh.toWorld(wind.face(), shape.aim());
                double along = from.dot(way);
                double reach = shape.ring() + fire.shape().ring() + 0.5;
                if (along >= 0.0 && along <= shape.size() && from.subtract(way.scale(along)).length() <= reach) {
                    // From the middle of the wind, where it takes them
                    double far = SpellPath.length(level, wind.center().add(way.scale(along)), way, most);
                    gusts.add(new Gust(SpellSpace.point(wind.center()), SpellSpace.point(way), shape.ring(), reach, shape.size(), far));
                }
            } else if (shape.kind() == SpellVisual.Kind.SPREAD && from.length() > 0.5 && from.length() < shape.size() + fire.shape().ring()) {
                double far = SpellPath.length(level, start, from.normalize(), most);
                gusts.add(new Gust(SpellSpace.point(wind.center()), null, 0.0, 0.0, shape.size() + fire.shape().ring(), far));
            }
        }
        return gusts;
    }

    private static boolean isInside(Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        if (frames.isEmpty()) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        SpellMesh mesh = new SpellMesh();
        // Blindness, darkness, water and lava hide spells as they hide the rest
        FogData fog = event.getLevelRenderState().cameraRenderState.fogData;
        if (fog != null) {
            mesh.fog(Math.min(fog.environmentalStart, fog.renderDistanceStart), Math.min(fog.environmentalEnd, fog.renderDistanceEnd));
        }
        for (Frame frame : frames) {
            List<Gust> gusts = gusts(frame);
            mesh.add(frame.shape(), frame.time(), frame.strength(), frame.ground(), frame.center().subtract(camera), frame.face(), Vec3.ZERO,
                    at -> frame.spell().reaches(at.add(camera)), (at, height) -> {
                        if (gusts.isEmpty()) {
                            return at;
                        }
                        SpellVisual.Point bent = SpellSpace.point(at.add(camera));
                        for (Gust gust : gusts) {
                            bent = gust.bend(bent, height);
                        }
                        return new Vec3(bent.x(), bent.y(), bent.z()).subtract(camera);
                    });
            List<Vec3> places = new ArrayList<>();
            List<Double> ages = new ArrayList<>();
            for (SpellGrains.Grain grain : frame.spell().grains.flying()) {
                // Rain is seen falling, not going up to its cloud
                if (grain.number() % DRAWN_GRAINS != 0 && gusts.isEmpty() || frame.shape().kind() == SpellVisual.Kind.RAIN && grain.isLeaving(frame.now())) {
                    continue;
                }
                SpellVisual.Point at = grain.at(frame.now());
                if (at == null) {
                    continue;
                }
                double age = grain.age(frame.now());
                SpellVisual.Point free = at;
                for (Gust gust : gusts) {
                    at = at.plus(gust.carry(grain, frame.now()).minus(free));
                }
                Vec3 there = new Vec3(at.x(), at.y(), at.z());
                if (gusts.isEmpty() || !isInside(there)) {
                    places.add(there.subtract(camera));
                    ages.add(age);
                }
            }
            mesh.addGrains(frame.shape(), places, ages, frame.time(), frame.strength(), frame.ground(), frame.center().subtract(camera), frame.face(), Vec3.ZERO);
        }
        mesh.submit(event.getPoseStack(), event.getSubmitNodeCollector().order(ORDER));
        if (!Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
            mesh.submitDepth(event.getPoseStack(), event.getSubmitNodeCollector().order(ORDER + 1));
        }
    }
}
