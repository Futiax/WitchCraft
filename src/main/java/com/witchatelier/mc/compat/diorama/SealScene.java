package com.witchatelier.mc.compat.diorama;

import com.diorama.api.DioramaScene;
import com.diorama.api.DioramaSceneBuilder;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellGeometry;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.client.codex.Demonstration;
import com.witchatelier.mc.client.codex.SealStudy;
import com.witchatelier.mc.magic.spell.EarthMatter;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An example of the codex played on a small floor: the seal is drawn, its ring closes, the spell runs and dies down.
 *
 * @param blocks what Diorama shows by itself
 * @param shape  the spell, or null if nothing happens
 * @param grinds whether the spell takes away the ground, and its own ink with it
 * @param ground color of the matter that Earth takes hold of, or -1
 * @param worn   whether all this is under a pair of boots
 */
public record SealScene(DioramaScene blocks, List<SymbolTrace.Pixel> trace, SpellVisual.@Nullable Shape shape, Vec3 center, boolean grinds, int ground, boolean worn) {
    static final int DRAWING = 6;
    /** Tick at which the ring closes. */
    static final int START = 50;
    static final int END = 170;
    private static final int TOTAL = 200;
    /** When the first blocks feel the spell. */
    private static final int FELT = 25;
    /** What Repetition brings back is broken, and is back, after that long. */
    private static final int BREAKS = 20;
    private static final int RESIZING_STEPS = 10;
    /** Of the boots, in blocks and ticks. */
    static final double FLIGHT = 2.2;
    static final int TAKE_OFF = START + 4;
    static final int CLIMB = 36;
    static final int FALL = 8;
    /** Between each foot and the middle, before they are put together. */
    private static final double APART = 0.35;
    private static final int JOINING = START - 10;
    private static final int MAX_HEIGHT = 8;
    private static final int MAX_HALF = 4;

    /**
     * What has to be visible, in blocks.
     *
     * @param half   of the width of the floor, without the block in the middle
     */
    public record Frame(int half, int height) {
        /** Large enough for all of these. */
        public static Frame around(List<SealStudy> studies, int roof) {
            double half = 2.0;
            double height = Math.max(2.0, roof + 1.0);
            for (SealStudy study : studies) {
                half = Math.max(half, study.sketch().radius() / 32.0 + 0.5);
                SpellVisual.Shape shape = study.shape();
                if (shape == null) {
                    continue;
                }
                double size = shape.size();
                half = Math.max(half, switch (shape.kind()) {
                    case JET, SHOT, BOLTS, RIBBON -> Math.abs(shape.aim().x()) * size;
                    case SPREAD, STREAM, BALL, RAIN -> size;
                    case HALO, ORB, STAR, BURST -> 0.0;
                    case WALL -> Math.max(shape.ring() + 1.2, shape.inwards());
                });
                height = Math.max(height, 1.0 + switch (shape.kind()) {
                    case JET, BOLTS -> roof > 0 ? roof : shape.aim().y() * size;
                    case SHOT -> shape.aim().y() * size + 1.0;
                    case ORB, STAR -> size + 0.7;
                    case WALL -> size;
                    case BALL -> 2.0 * size;
                    case RAIN -> SpellVisual.RAIN_HEIGHT;
                    case SPREAD, HALO, STREAM, BURST, RIBBON -> 1.5;
                });
            }
            return new Frame((int) Math.min(MAX_HALF, Math.ceil(half - 0.25)), (int) Math.min(MAX_HEIGHT, Math.ceil(height)));
        }
    }

    /** Where the middle of the seal is then. */
    public Vec3 centerAt(double time) {
        if (!this.worn || this.shape == null) {
            return this.center;
        }
        double climbed = Math.clamp((time - TAKE_OFF) / CLIMB, 0.0, 1.0) - Math.clamp((time - END) / FALL, 0.0, 1.0);
        return this.center.add(0.0, FLIGHT * climbed, 0.0);
    }

    /** What the spell looks like then: under boots it blows at the ground, which it leaves behind. */
    public SpellVisual.@Nullable Shape shapeAt(double time) {
        if (!this.worn || this.shape == null) {
            return this.shape;
        }
        double high = centerAt(time).y - this.center.y;
        return new SpellVisual.Shape(SpellVisual.Kind.JET, this.shape.element(), 0.6 * this.shape.ring(), Math.max(0.05, high), this.shape.power(),
                this.shape.spin(), 0.0, new SpellVisual.Point(0.0, -1.0, 0.0), true, this.shape.figure(), this.shape.hold());
    }

    /** How far each half of the drawing is from the other one's side, in blocks. */
    double gapAt(double time) {
        return !this.worn ? 0.0 : this.shape == null ? APART : APART * (1.0 - Math.clamp((time - JOINING) / (START - 2.0 - JOINING), 0.0, 1.0));
    }

    public static SealScene of(Demonstration demonstration, SealStudy study, Frame frame) {
        int middle = frame.half();
        int width = 2 * middle + 1;
        Vec3 center = new Vec3(middle + 0.5, 1.0, middle + 0.5);
        BlockState ground = floor(demonstration, study.seal());
        BlockState matter = ground == null ? null : EarthMatter.raised(ground, SpellElement.EARTH, false);
        DioramaSceneBuilder scene = DioramaScene.builder(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "codex"))
                .size(width, frame.height(), width)
                .camera(-28.0F, 32.0F, 1.0F);
        if (ground == null) {
            scene.basePlate(width, width);
        } else {
            scene.basePlate(width, width, ground, ground);
        }
        Seal seal = study.seal();
        SpellVisual.Shape shape = study.shape();
        double ring = study.sketch().radius() / 32.0;
        int beside = Math.min(middle, (int) Math.ceil(ring));

        for (Demonstration.Prop prop : demonstration.props()) {
            scene.setBlock(middle + prop.dirX() * beside, 1, middle + prop.dirZ() * beside, prop.before(), false);
        }
        if (demonstration.roof() > 0) {
            scene.setBlock(middle, demonstration.roof(), middle, Blocks.STONE_BRICKS.defaultBlockState(), false);
            if (shape != null && shape.kind() == SpellVisual.Kind.JET) {
                shape = new SpellVisual.Shape(shape.kind(), shape.element(), shape.ring(), Math.min(shape.size(), demonstration.roof() - 1.0),
                        shape.power(), shape.spin(), shape.inwards(), shape.aim(), true, shape.figure(), shape.hold());
            }
        }
        for (int i = 0; i < demonstration.movers().size(); i++) {
            Demonstration.Mover mover = demonstration.movers().get(i);
            Vec3 at = ItemPath.start(mover.motion(), angle(i), center, ring);
            scene.floatingItem("mover" + i, at.x, at.y, at.z, mover.item(), 0.9F);
        }

        boolean solid = seal != null && seal.element() != null && seal.element().isSolid();
        boolean bridge = solid && seal.element() == SpellElement.BRIDGE;
        boolean spans = bridge && seal.form() == Seal.Form.RAW;
        for (int x = middle + beside + 1; spans && x < width - 1; x++) {
            for (int z = 0; z < width; z++) {
                scene.removeBlock(x, 0, z);
            }
        }
        boolean grinds = solid && !bridge && seal.form() == Seal.Form.CRUSH && !seal.reversed();
        Map<Integer, Runnable> events = new LinkedHashMap<>();
        if (shape != null && seal.element() != null) {
            SpellVisual.Shape running = shape;
            events.put(START, () -> {
                if (seal.form() == Seal.Form.CRUSH && solid && !bridge) {
                    for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, width - 1, 0, width - 1)) {
                        // Every block the ring covers a good part of
                        double x = Math.max(0.0, Math.abs(pos.getX() - middle) - 0.5);
                        double z = Math.max(0.0, Math.abs(pos.getZ() - middle) - 0.5);
                        if (Math.hypot(x, z) > Math.max(0.0, ring - 0.25)) {
                            continue;
                        }
                        if (grinds) {
                            BlockState finer = ground == null ? null : EarthMatter.ground(ground);
                            if (finer == null) {
                                scene.removeBlock(pos.getX(), 0, pos.getZ());
                            } else {
                                scene.setBlock(pos.getX(), 0, pos.getZ(), finer, true);
                            }
                        } else if (ground != null && EarthMatter.packed(ground) != null) {
                            scene.setBlock(pos.getX(), 0, pos.getZ(), EarthMatter.packed(ground), false);
                        }
                    }
                }
            });
            if (solid && !bridge && seal.form() == Seal.Form.COLUMN && !seal.reversed() && seal.feat() != Seal.Feat.RIBBON) {
                SpellGeometry geometry = new SpellGeometry(seal);
                int height = Math.min(MAX_HEIGHT - 2, geometry.pillarHeight());
                double wide = seal.feat() == Seal.Feat.PLATEAU ? geometry.plateauRadius() : 0.0;
                List<BlockPos> layer = BlockPos.betweenClosedStream(0, 0, 0, width - 1, 0, width - 1).map(BlockPos::immutable)
                        .filter(p -> Math.hypot(p.getX() - middle, p.getZ() - middle) <= wide).toList();
                for (int i = 0; i < height; i++) {
                    int y = 1 + i;
                    events.put(START + 4 + 4 * i, () -> layer.forEach(p -> scene.setBlock(p.getX(), y, p.getZ(), conjured(seal, ground), true)));
                    events.put(END + i, () -> layer.forEach(p -> scene.removeBlock(p.getX(), y, p.getZ())));
                }
            } else if (solid && seal.form() == Seal.Form.LEVITATION) {
                int y = 1 + (int) Math.floor(1.5 + seal.power());
                int r = Math.min(middle, (int) Math.floor(seal.power()));
                events.put(START + 4, () -> scene.fill(middle - r, y, middle - r, middle + r, y, middle + r, conjured(seal, ground), true));
                events.put(END, () -> scene.fill(middle - r, y, middle - r, middle + r, y, middle + r, Blocks.AIR.defaultBlockState(), false));
            }
            if (seal.feat() == Seal.Feat.RIBBON && (solid || seal.element() == SpellElement.ICE)) {
                double[] way = seal.stretchWay();
                double first = ring + 0.5;
                for (int i = 0; i < new SpellGeometry(seal).ribbonLength(); i++) {
                    BlockPos at = BlockPos.containing(center.add(way[0] * (first + i), 0.4, way[1] * (first + i)));
                    if (at.getX() >= 0 && at.getZ() >= 0 && at.getX() < width && at.getZ() < width) {
                        events.put(START + 4 + 4 * i, () -> scene.setBlock(at.getX(), 1, at.getZ(), conjured(seal, ground), true));
                        events.put(END + i, () -> scene.removeBlock(at.getX(), 1, at.getZ()));
                    }
                }
            }
            for (int x = middle + beside + 1; spans && x < width - 1; x++) {
                int at = x;
                events.put(START + 4 * (x - middle), () -> scene.setBlock(at, 0, middle, conjured(seal, ground), true));
                events.put(END + at - middle, () -> scene.removeBlock(at, 0, middle));
            }
            if (seal.form() == Seal.Form.PARTITION && (solid || seal.element() == SpellElement.ICE)) {
                List<BlockPos> wall = new SpellGeometry(seal).wall().stream().map(p -> BlockPos.containing(center.add(p.x(), p.y(), p.z()))).distinct()
                        .filter(p -> p.getX() >= 0 && p.getZ() >= 0 && p.getX() < width && p.getZ() < width && p.getY() < frame.height()).toList();
                events.put(START + 4, () -> wall.forEach(p -> scene.setBlock(p.getX(), p.getY(), p.getZ(), conjured(seal, ground), true)));
                events.put(END, () -> wall.forEach(p -> scene.removeBlock(p.getX(), p.getY(), p.getZ())));
            }
            if (seal.overflow() == Seal.Overflow.SPIKES) {
                List<BlockPos> ice = new SpellGeometry(seal).spikes().stream().flatMap(List::stream).map(p -> BlockPos.containing(center.add(p.x(), p.y(), p.z()))).distinct()
                        .filter(p -> p.getX() >= 0 && p.getZ() >= 0 && p.getX() < width && p.getZ() < width && p.getY() < frame.height()).toList();
                events.put(START + 4, () -> ice.forEach(p -> scene.setBlock(p.getX(), p.getY(), p.getZ(), conjured(seal, ground), true)));
                events.put(END, () -> ice.forEach(p -> scene.removeBlock(p.getX(), p.getY(), p.getZ())));
            }
            events.put(START + FELT, () -> {
                for (Demonstration.Prop prop : demonstration.props()) {
                    BlockState after = prop.after().apply(study.influence());
                    if (after != prop.before() && running.size() >= beside - 0.5) {
                        scene.setBlock(middle + prop.dirX() * beside, 1, middle + prop.dirZ() * beside, after, false);
                    }
                }
            });
            if (seal.renews()) {
                for (Demonstration.Prop prop : demonstration.props()) {
                    int x = middle + prop.dirX() * beside;
                    int z = middle + prop.dirZ() * beside;
                    for (int broken = START + BREAKS; broken + BREAKS < END; broken += 2 * BREAKS) {
                        merge(events, broken, () -> scene.removeBlock(x, 1, z));
                        merge(events, broken + BREAKS, () -> scene.setBlock(x, 1, z, prop.before(), true));
                    }
                }
            }
            for (int i = 0; i < demonstration.movers().size(); i++) {
                Demonstration.Mover mover = demonstration.movers().get(i);
                String id = "mover" + i;
                List<ItemPath.Leg> path = ItemPath.of(mover.motion(), angle(i), center, ring, running);
                for (ItemPath.Leg leg : path) {
                    merge(events, leg.tick(), () -> scene.moveItem(id, leg.to().x, leg.to().y, leg.to().z, leg.duration()));
                }
                if (mover.motion() == Demonstration.Motion.VANISH) {
                    Vec3 at = ItemPath.start(mover.motion(), angle(i), center, ring);
                    merge(events, START + 12, () -> scene.removeFloatingItem(id));
                    merge(events, END + 6, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.item(), 0.9F));
                }
                if (mover.motion() == Demonstration.Motion.GROW || mover.motion() == Demonstration.Motion.SHRINK) {
                    Vec3 at = ItemPath.start(mover.motion(), angle(i), center, ring);
                    for (int step = 1; step <= RESIZING_STEPS; step++) {
                        float size = (float) (0.9 * Math.pow(seal.resizing(), step / (double) RESIZING_STEPS));
                        merge(events, START + 6 + 3 * step, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.item(), size));
                    }
                    merge(events, END + 6, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.item(), 0.9F));
                }
                if (mover.after() != mover.item()) {
                    Vec3 at = path.isEmpty() ? ItemPath.start(mover.motion(), angle(i), center, ring) : path.getLast().to();
                    merge(events, START + 85, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.after(), 0.9F));
                }
            }
        }
        int[] cursor = {0};
        events.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(event -> {
            scene.idle(event.getKey() - cursor[0]);
            cursor[0] = event.getKey();
            event.getValue().run();
        });
        scene.idle(TOTAL - cursor[0]);
        boolean worn = demonstration.underBoots();
        SealSketch sketch = study.sketch();
        if (worn && !sketch.closed()) {
            // Nothing is missing: the feet are only apart
            sketch = new SealSketch(sketch.sigil(), sketch.size(), sketch.radius(), sketch.signs(), true, sketch.shake(), sketch.seed());
        }
        return new SealScene(framed(scene.build(), width, frame.height()), sketch.trace(), shape, center, grinds, matter == null ? -1 : EarthMatter.color(matter), worn);
    }

    /** Blocks out of the frame must not make the rest smaller. */
    private static DioramaScene framed(DioramaScene scene, int width, int height) {
        return new DioramaScene(scene.id(), scene.title(), scene.iconSupplier(), width, height, width, scene.totalTicks(), scene.keyframes(), scene.steps(), scene.cameraDefaults());
    }

    private static void merge(Map<Integer, Runnable> events, int tick, Runnable event) {
        events.merge(tick, event, (first, second) -> () -> {
            first.run();
            second.run();
        });
    }

    /** The spells of Earth and Sand need the right ground to work at all. */
    private static @Nullable BlockState floor(Demonstration demonstration, @Nullable Seal seal) {
        if (demonstration.ground() != null || seal == null || seal.element() == null || seal.element().kin() != SpellElement.EARTH) {
            return demonstration.ground();
        }
        return (seal.element() == SpellElement.SAND ? Blocks.SAND : seal.form() == Seal.Form.CRUSH ? Blocks.STONE : Blocks.GRASS_BLOCK).defaultBlockState();
    }

    private static BlockState conjured(Seal seal, @Nullable BlockState ground) {
        BlockState raised = ground == null || seal.element().kin() != SpellElement.EARTH ? null
                : EarthMatter.raised(ground, seal.element(), Influence.of(seal).hardness() > 0.0);
        return raised != null ? raised : (seal.element() == SpellElement.BRIDGE ? Blocks.GLASS : Blocks.PACKED_ICE).defaultBlockState();
    }

    /** Things around the seal are not on the side of the props. */
    private static double angle(int index) {
        return Math.toRadians(20.0 + 65.0 * index - (index > 1 ? 150.0 : 0.0));
    }
}
