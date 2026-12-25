package com.witchatelier.mc.compat.diorama;

import com.witchatelier.core.magic.spell.SpellVisual.Kind;
import com.witchatelier.core.magic.spell.SpellVisual.Point;
import com.witchatelier.core.magic.spell.SpellVisual.Shape;
import com.witchatelier.mc.client.codex.Demonstration;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

final class ItemPath {
    private static final double FLOOR = 0.35;

    private ItemPath() {
    }

    static Vec3 start(Demonstration.Motion motion, double angle, Vec3 center, double ring) {
        return switch (motion) {
            case IN, TURNED_AWAY, PINNED, STILL, TELEPORTED -> at(center, angle, ring + 1.6, 0.35);
            case OUT, WHIRL, BOB, DANCE, BUNDLE, VANISH -> at(center, angle, ring + 0.45, 0.35);
            case LIFT, THROWN, HELD, SPARED, WORN -> at(center, 0.0, 0.0, 0.35);
            case HANG -> at(center, angle, ring * 0.7, 3.2);
            case MIMIC -> at(center, angle, 0.7 * ring, 0.35);
        };
    }

    static List<ItemPath.Leg> of(Demonstration.Motion motion, double angle, Vec3 center, double ring, Shape shape) {
        int start = 56;
        List<ItemPath.Leg> path = new ArrayList<>();
        switch (motion) {
            case IN:
                path.add(new ItemPath.Leg(start, 60, at(center, angle, 0.25, 0.7)));
                break;
            case TURNED_AWAY:
                path.add(new ItemPath.Leg(start, 16, at(center, angle, ring + 0.6, 0.35)));
                path.add(new ItemPath.Leg(start + 16, 16, at(center, angle, ring + 2.4, 0.35)));
                path.add(new ItemPath.Leg(start + 45, 16, at(center, angle, ring + 0.6, 0.35)));
                path.add(new ItemPath.Leg(start + 61, 16, at(center, angle, ring + 2.4, 0.35)));
                break;
            case PINNED:
                path.add(new ItemPath.Leg(start - 6, 30, at(center, angle, ring + 0.3, 0.35)));
                path.add(new ItemPath.Leg(170, 20, at(center, angle, 0.0, 0.35)));
            case STILL:
            case VANISH:
            case SPARED:
            default:
                break;
            case TELEPORTED:
                path.add(new ItemPath.Leg(start - 6, 30, at(center, angle, 0.0, 0.35)));
                path.add(new ItemPath.Leg(start + 26, 1, at(center, angle + Math.PI, ring + 1.6, 0.6499999999999999)));
                path.add(new ItemPath.Leg(start + 28, 8, at(center, angle + Math.PI, ring + 1.6, 0.35)));
                break;
            case OUT: {
                boolean aimed = Math.hypot(shape.aim().x(), shape.aim().z()) > 0.5;
                Vec3 from = start(motion, angle, center, ring);
                path.add(new ItemPath.Leg(start, 45, aimed ? from.add(shape.aim().x() * 1.7, 0.0, shape.aim().z() * 1.7) : at(center, angle, ring + 2.1, 0.35)));
                break;
            }
            case WHIRL:
                int legs = 28;
                double radius = ring + 0.6;

                for (int i = 1; i <= legs; i++) {
                    path.add(new ItemPath.Leg(start + (i - 1) * 4, 4, at(center, angle + i * Math.PI / 6.0, radius, 0.35 + 0.02 * i)));
                }
                break;
            case BOB:
                for (int i = 0; i < 5; i++) {
                    path.add(new ItemPath.Leg(start + i * 22, 11, at(center, angle, ring + 0.5 + 0.12 * i, 1.0499999999999998)));
                    path.add(new ItemPath.Leg(start + i * 22 + 11, 11, at(center, angle, ring + 0.55 + 0.12 * i, 0.35)));
                }
                break;
            case DANCE:
                for (int i = 1; i <= 18; i++) {
                    path.add(new ItemPath.Leg(start + (i - 1) * 6, 6, at(center, angle + i * Math.PI / 5.0, ring + 0.2, 1.4 + 0.5 * Math.sin(i * 1.3 + angle))));
                }

                path.add(new ItemPath.Leg(170, 10, start(motion, angle, center, ring)));
                break;
            case BUNDLE:
                path.add(new ItemPath.Leg(start, 30, at(center, angle, 0.25, 0.35).add(ring + 0.6, 0.0, 0.0)));
                break;
            case LIFT:
                double height = Math.min(4.5, shape.kind() == Kind.ORB ? shape.size() : 2.0);
                path.add(new ItemPath.Leg(start, 40, at(center, 0.0, 0.0, 0.35 + height)));
                path.add(new ItemPath.Leg(170, 26, at(center, 0.0, 0.0, 0.35)));
                break;
            case THROWN:
                Point aim = shape.aim();
                Vec3 top = center.add(aim.x() * 1.4, 1.35 + aim.y() * 2.5, aim.z() * 1.4);
                path.add(new ItemPath.Leg(start, 12, top));
                path.add(new ItemPath.Leg(start + 12, 18, center.add(aim.x() * 2.4, 0.35, aim.z() * 2.4)));
                break;
            case HELD:
                for (int i = 0; i < 4; i++) {
                    path.add(new ItemPath.Leg(start + i * 27, 15, at(center, angle + i * 1.7, ring + 0.5, 0.35)));
                    path.add(new ItemPath.Leg(start + i * 27 + 15, 12, at(center, 0.0, 0.0, 0.35)));
                }
                break;
            case WORN:
                path.add(new ItemPath.Leg(54, 36, at(center, 0.0, 0.0, 2.5500000000000003)));
                path.add(new ItemPath.Leg(170, 8, at(center, 0.0, 0.0, 0.35)));
                break;
            case HANG:
                path.add(new ItemPath.Leg(start, 12, at(center, angle, ring * 0.7, 1.3)));
                path.add(new ItemPath.Leg(170, 6, at(center, angle, ring * 0.7, 0.35)));
                break;
            case MIMIC: {
                Vec3 from = start(motion, angle, center, ring);
                double[][] steps = new double[][]{{0.6, 0.0, 0.0}, {0.6, 0.6, 0.0}, {0.6, 0.0, 0.0}, {0.6, 0.0, 0.6}, {0.0, 0.0, 0.6}, {0.0, 0.0, 0.0}};

                for (int i = 0; i < steps.length; i++) {
                    path.add(new ItemPath.Leg(start + i * 18, 12, from.add(steps[i][0], steps[i][1], steps[i][2])));
                }
            }
        }

        return path;
    }

    private static Vec3 at(Vec3 center, double angle, double distance, double height) {
        return center.add(Math.cos(angle) * distance, height, Math.sin(angle) * distance);
    }

    record Leg(int tick, int duration, Vec3 to) {
    }
}
