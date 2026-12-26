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
import com.witchatelier.mc.client.codex.Demonstration;
import com.witchatelier.mc.client.codex.SealStudy;
import com.witchatelier.mc.client.codex.Demonstration.Motion;
import com.witchatelier.mc.client.codex.Demonstration.Mover;
import com.witchatelier.mc.client.codex.Demonstration.Prop;
import com.witchatelier.mc.compat.diorama.ItemPath.Leg;
import com.witchatelier.mc.magic.spell.EarthMatter;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public record SealScene(
    DioramaScene blocks, List<SymbolTrace.Pixel> trace, SpellVisual.@Nullable Shape shape, Vec3 center, boolean grinds, int ground, boolean worn
) {
    static final int DRAWING = 6;
    static final int START = 50;
    static final int END = 170;
    private static final int TOTAL = 200;
    private static final int FELT = 25;
    private static final int BREAKS = 20;
    private static final int RESIZING_STEPS = 10;
    static final double FLIGHT = 2.2;
    static final int TAKE_OFF = 54;
    static final int CLIMB = 36;
    static final int FALL = 8;
    private static final double APART = 0.35;
    private static final int JOINING = 40;
    private static final int MAX_HEIGHT = 8;
    private static final int MAX_HALF = 4;

    public Vec3 centerAt(double time) {
        if (this.worn && this.shape != null) {
            double climbed = Math.clamp((time - 54.0) / 36.0, 0.0, 1.0) - Math.clamp((time - 170.0) / 8.0, 0.0, 1.0);
            return this.center.add(0.0, 2.2 * climbed, 0.0);
        } else {
            return this.center;
        }
    }

    public SpellVisual.@Nullable Shape shapeAt(double time) {
        if (this.worn && this.shape != null) {
            double high = this.centerAt(time).y - this.center.y;
            return new SpellVisual.Shape(
                SpellVisual.Kind.JET,
                this.shape.element(),
                0.6 * this.shape.ring(),
                Math.max(0.05, high),
                this.shape.power(),
                this.shape.spin(),
                0.0,
                new SpellVisual.Point(0.0, -1.0, 0.0),
                true
            );
        } else {
            return this.shape;
        }
    }

    double gapAt(double time) {
        return !this.worn ? 0.0 : (this.shape == null ? 0.35 : 0.35 * (1.0 - Math.clamp((time - 40.0) / 8.0, 0.0, 1.0)));
    }

    public static SealScene of(Demonstration demonstration, SealStudy study, SealScene.Frame frame) {
        int middle = frame.half();
        int width = 2 * middle + 1;
        Vec3 center = new Vec3(middle + 0.5, 1.0, middle + 0.5);
        BlockState ground = floor(demonstration, study.seal());
        BlockState matter = ground == null ? null : EarthMatter.raised(ground, SpellElement.EARTH, false);
        DioramaSceneBuilder scene = DioramaScene.builder(Identifier.fromNamespaceAndPath("witch_atelier", "codex"))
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
        int beside = Math.min(middle, (int)Math.ceil(ring));

        for (Prop prop : demonstration.props()) {
            scene.setBlock(middle + prop.dirX() * beside, 1, middle + prop.dirZ() * beside, prop.before(), false);
        }

        if (demonstration.roof() > 0) {
            scene.setBlock(middle, demonstration.roof(), middle, Blocks.STONE_BRICKS.defaultBlockState(), false);
            if (shape != null && shape.kind() == SpellVisual.Kind.JET && shape.inwards() == 0.0) {
                shape = new SpellVisual.Shape(
                    shape.kind(),
                    shape.element(),
                    shape.ring(),
                    Math.min(shape.size(), demonstration.roof() - 1.0),
                    shape.power(),
                    shape.spin(),
                    shape.inwards(),
                    shape.aim(),
                    true
                );
            }
        }

        for (int i = 0; i < demonstration.movers().size(); i++) {
            Mover mover = demonstration.movers().get(i);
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
            events.put(50, () -> {
                if (seal.form() == Seal.Form.CRUSH && solid && !bridge) {
                    for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, width - 1, 0, width - 1)) {
                        double x = Math.max(0.0, Math.abs(pos.getX() - middle) - 0.5);
                        double z = Math.max(0.0, Math.abs(pos.getZ() - middle) - 0.5);
                        if (!(Math.hypot(x, z) > Math.max(0.0, ring - 0.25))) {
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
                }
            });
            if (solid && !bridge && seal.form() == Seal.Form.COLUMN && !seal.reversed()) {
                SpellGeometry geometry = new SpellGeometry(seal);
                int height = Math.min(6, geometry.pillarHeight());
                double wide = seal.feat() == Seal.Feat.PLATEAU ? geometry.plateauRadius() : 0.0;
                List<BlockPos> layer = BlockPos.betweenClosedStream(0, 0, 0, width - 1, 0, width - 1)
                    .map(BlockPos::immutable)
                    .filter(p -> Math.hypot(p.getX() - middle, p.getZ() - middle) <= wide)
                    .toList();

                for (int i = 0; i < height; i++) {
                    int y = 1 + i;
                    events.put(54 + 4 * i, () -> layer.forEach(p -> scene.setBlock(p.getX(), y, p.getZ(), conjured(seal, ground), true)));
                    events.put(170 + i, () -> layer.forEach(p -> scene.removeBlock(p.getX(), y, p.getZ())));
                }
            } else if (solid && seal.form() == Seal.Form.LEVITATION) {
                int y = 1 + (int)Math.floor(1.5 + seal.power());
                int r = Math.min(middle, (int)Math.floor(seal.power()));
                events.put(54, () -> scene.fill(middle - r, y, middle - r, middle + r, y, middle + r, conjured(seal, ground), true));
                events.put(170, () -> scene.fill(middle - r, y, middle - r, middle + r, y, middle + r, Blocks.AIR.defaultBlockState(), false));
            }

            if (seal.feat() == Seal.Feat.RIBBON) {
                double[] way = seal.stretchWay();
                double first = ring + 0.5;

                for (int i = 0; i < new SpellGeometry(seal).ribbonLength(); i++) {
                    BlockPos at = BlockPos.containing(center.add(way[0] * (first + i), 0.4, way[1] * (first + i)));
                    if (at.getX() >= 0 && at.getZ() >= 0 && at.getX() < width && at.getZ() < width) {
                        events.put(54 + 4 * i, () -> scene.setBlock(at.getX(), 1, at.getZ(), conjured(seal, ground), true));
                        events.put(170 + i, () -> scene.removeBlock(at.getX(), 1, at.getZ()));
                    }
                }
            }

            for (int x = middle + beside + 1; spans && x < width - 1; x++) {
                int at = x;
                events.put(50 + 4 * (x - middle), () -> scene.setBlock(at, 0, middle, conjured(seal, ground), true));
                events.put(170 + at - middle, () -> scene.removeBlock(at, 0, middle));
            }

            if (seal.form() == Seal.Form.PARTITION && (solid || seal.element() == SpellElement.ICE)) {
                List<BlockPos> wall = new SpellGeometry(seal)
                    .wall()
                    .stream()
                    .map(p -> BlockPos.containing(center.add(p.x(), p.y(), p.z())))
                    .distinct()
                    .filter(p -> p.getX() >= 0 && p.getZ() >= 0 && p.getX() < width && p.getZ() < width && p.getY() < frame.height())
                    .toList();
                events.put(54, () -> wall.forEach(p -> scene.setBlock(p.getX(), p.getY(), p.getZ(), conjured(seal, ground), true)));
                events.put(170, () -> wall.forEach(p -> scene.removeBlock(p.getX(), p.getY(), p.getZ())));
            }

            if (seal.overflow() == Seal.Overflow.SPIKES) {
                List<BlockPos> ice = new SpellGeometry(seal)
                    .spikes()
                    .stream()
                    .flatMap(Collection::stream)
                    .map(p -> BlockPos.containing(center.add(p.x(), p.y(), p.z())))
                    .distinct()
                    .filter(p -> p.getX() >= 0 && p.getZ() >= 0 && p.getX() < width && p.getZ() < width && p.getY() < frame.height())
                    .toList();
                events.put(54, () -> ice.forEach(p -> scene.setBlock(p.getX(), p.getY(), p.getZ(), conjured(seal, ground), true)));
                events.put(170, () -> ice.forEach(p -> scene.removeBlock(p.getX(), p.getY(), p.getZ())));
            }

            events.put(75, () -> {
                for (Prop prop : demonstration.props()) {
                    BlockState after = prop.after().apply(study.influence());
                    if (after != prop.before() && running.size() >= beside - 0.5) {
                        scene.setBlock(middle + prop.dirX() * beside, 1, middle + prop.dirZ() * beside, after, false);
                    }
                }
            });
            if (seal.renews()) {
                for (Prop prop : demonstration.props()) {
                    int x = middle + prop.dirX() * beside;
                    int z = middle + prop.dirZ() * beside;

                    for (int broken = 70; broken + 20 < 170; broken += 40) {
                        merge(events, broken, () -> scene.removeBlock(x, 1, z));
                        merge(events, broken + 20, () -> scene.setBlock(x, 1, z, prop.before(), true));
                    }
                }
            }

            for (int i = 0; i < demonstration.movers().size(); i++) {
                Mover mover = demonstration.movers().get(i);
                String id = "mover" + i;
                List<Leg> path = ItemPath.of(mover.motion(), angle(i), center, ring, running);

                for (Leg leg : path) {
                    merge(events, leg.tick(), () -> scene.moveItem(id, leg.to().x, leg.to().y, leg.to().z, leg.duration()));
                }

                if (mover.motion() == Motion.VANISH) {
                    Vec3 at = ItemPath.start(mover.motion(), angle(i), center, ring);
                    merge(events, 62, () -> scene.removeFloatingItem(id));
                    merge(events, 176, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.item(), 0.9F));
                }

                if (mover.motion() == Motion.GROW || mover.motion() == Motion.SHRINK) {
                    Vec3 at = ItemPath.start(mover.motion(), angle(i), center, ring);

                    for (int step = 1; step <= 10; step++) {
                        float size = (float)(0.9 * Math.pow(seal.resizing(), step / 10.0));
                        merge(events, 56 + 3 * step, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.item(), size));
                    }

                    merge(events, 176, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.item(), 0.9F));
                }

                if (mover.after() != mover.item()) {
                    Vec3 at = path.isEmpty() ? ItemPath.start(mover.motion(), angle(i), center, ring) : path.getLast().to();
                    merge(events, 135, () -> scene.floatingItem(id, at.x, at.y, at.z, mover.after(), 0.9F));
                }
            }
        }

        int[] cursor = new int[]{0};
        events.entrySet().stream().sorted(Entry.comparingByKey()).forEach(event -> {
            scene.idle(event.getKey() - cursor[0]);
            cursor[0] = event.getKey();
            event.getValue().run();
        });
        scene.idle(200 - cursor[0]);
        boolean worn = demonstration.underBoots();
        SealSketch sketch = study.sketch();
        if (worn && !sketch.closed()) {
            sketch = new SealSketch(sketch.sigil(), sketch.size(), sketch.radius(), sketch.signs(), true, sketch.shake(), sketch.seed());
        }

        return new SealScene(
            framed(scene.build(), width, frame.height()), sketch.trace(), shape, center, grinds, matter == null ? -1 : EarthMatter.color(matter), worn
        );
    }

    private static DioramaScene framed(DioramaScene scene, int width, int height) {
        return new DioramaScene(
            scene.id(), scene.title(), scene.iconSupplier(), width, height, width, scene.totalTicks(), scene.keyframes(), scene.steps(), scene.cameraDefaults()
        );
    }

    private static void merge(Map<Integer, Runnable> events, int tick, Runnable event) {
        events.merge(tick, event, (first, second) -> () -> {
            first.run();
            second.run();
        });
    }

    private static @Nullable BlockState floor(Demonstration demonstration, @Nullable Seal seal) {
        return demonstration.ground() == null && seal != null && seal.element() != null && seal.element().kin() == SpellElement.EARTH
            ? (seal.element() == SpellElement.SAND ? Blocks.SAND : (seal.form() == Seal.Form.CRUSH ? Blocks.STONE : Blocks.GRASS_BLOCK)).defaultBlockState()
            : demonstration.ground();
    }

    private static BlockState conjured(Seal seal, @Nullable BlockState ground) {
        BlockState raised = ground != null && seal.element().kin() == SpellElement.EARTH
            ? EarthMatter.raised(ground, seal.element(), Influence.of(seal).hardness() > 0.0)
            : null;
        return raised != null ? raised : (seal.element() == SpellElement.BRIDGE ? Blocks.GLASS : Blocks.PACKED_ICE).defaultBlockState();
    }

    private static double angle(int index) {
        return Math.toRadians(20.0 + 65.0 * index - (index > 1 ? 150.0 : 0.0));
    }

    public record Frame(int half, int height) {
        public static SealScene.Frame around(List<SealStudy> studies, int roof) {
            double half = 2.0;
            double height = Math.max(2.0, roof + 1.0);

            for (SealStudy study : studies) {
                half = Math.max(half, study.sketch().radius() / 32.0 + 0.5);
                SpellVisual.Shape shape = study.shape();
                if (shape != null) {
                    double size = shape.size();

                    half = Math.max(half, switch (shape.kind()) {
                        case JET, SHOT -> Math.abs(shape.aim().x()) * size;
                        case SPREAD, STREAM, BALL, RAIN -> size;
                        case HALO, ORB, STAR, BURST -> 0.0;
                        case WALL -> Math.max(shape.ring() + 1.2, shape.inwards());
                    });

                    height = Math.max(height, 1.0 + switch (shape.kind()) {
                        case JET -> roof > 0 ? roof : shape.aim().y() * size;
                        case SHOT -> shape.aim().y() * size + 1.0;
                        case SPREAD, STREAM, HALO, BURST -> 1.5;
                        case BALL -> 2.0 * size;
                        case RAIN -> 4.0;
                        case ORB, STAR -> size + 0.7;
                        case WALL -> size;
                    });
                }
            }

            return new SealScene.Frame((int)Math.min(4.0, Math.ceil(half - 0.25)), (int)Math.min(8.0, Math.ceil(height)));
        }
    }
}
