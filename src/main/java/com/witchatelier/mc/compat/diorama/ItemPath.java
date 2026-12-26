package com.witchatelier.mc.compat.diorama;

import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.client.codex.Demonstration.Motion;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** How the things around a seal go while the spell runs. */
final class ItemPath {
    private static final double FLOOR = 0.35;

    /** @param tick when it leaves */
    record Leg(int tick, int duration, Vec3 to) {
    }

    private ItemPath() {
    }

    static Vec3 start(Motion motion, double angle, Vec3 center, double ring) {
        return switch (motion) {
            case IN, TURNED_AWAY, PINNED, STILL, TELEPORTED -> at(center, angle, ring + 1.6, FLOOR);
            case OUT, WHIRL, BOB, DANCE, BUNDLE, VANISH -> at(center, angle, ring + 0.45, FLOOR);
            case LIFT, THROWN, HELD, SPARED, GROW, SHRINK, WORN -> at(center, 0.0, 0.0, FLOOR);
            case HANG -> at(center, angle, ring * 0.7, 3.2);
            case MIMIC -> at(center, angle, 0.7 * ring, FLOOR);
        };
    }

    static List<Leg> of(Motion motion, double angle, Vec3 center, double ring, SpellVisual.Shape shape) {
        int start = SealScene.START + 6;
        List<Leg> path = new ArrayList<>();
        switch (motion) {
            case IN -> path.add(new Leg(start, 60, at(center, angle, 0.25, 0.7)));
            case OUT -> {
                // All around, unless the signs agree on a side
                boolean aimed = Math.hypot(shape.aim().x(), shape.aim().z()) > 0.5;
                Vec3 from = start(motion, angle, center, ring);
                path.add(new Leg(start, 45, aimed ? from.add(shape.aim().x() * 1.7, 0.0, shape.aim().z() * 1.7) : at(center, angle, ring + 2.1, FLOOR)));
            }
            case WHIRL -> {
                int legs = 28;
                double radius = ring + 0.6;
                for (int i = 1; i <= legs; i++) {
                    path.add(new Leg(start + (i - 1) * 4, 4, at(center, angle + i * Math.PI / 6.0, radius, FLOOR + 0.02 * i)));
                }
            }
            case LIFT -> {
                double height = Math.min(4.5, shape.kind() == SpellVisual.Kind.ORB ? shape.size() : 2.0);
                path.add(new Leg(start, 40, at(center, 0.0, 0.0, FLOOR + height)));
                path.add(new Leg(SealScene.END, 26, at(center, 0.0, 0.0, FLOOR)));
            }
            case WORN -> {
                path.add(new Leg(SealScene.TAKE_OFF, SealScene.CLIMB, at(center, 0.0, 0.0, FLOOR + SealScene.FLIGHT)));
                path.add(new Leg(SealScene.END, SealScene.FALL, at(center, 0.0, 0.0, FLOOR)));
            }
            case HANG -> {
                path.add(new Leg(start, 12, at(center, angle, ring * 0.7, 1.3)));
                path.add(new Leg(SealScene.END, 6, at(center, angle, ring * 0.7, FLOOR)));
            }
            case PINNED -> {
                path.add(new Leg(start - 6, 30, at(center, angle, ring + 0.3, FLOOR)));
                path.add(new Leg(SealScene.END, 20, at(center, angle, 0.0, FLOOR)));
            }
            case THROWN -> {
                SpellVisual.Point aim = shape.aim();
                Vec3 top = center.add(aim.x() * 1.4, FLOOR + 1.0 + aim.y() * 2.5, aim.z() * 1.4);
                path.add(new Leg(start, 12, top));
                path.add(new Leg(start + 12, 18, center.add(aim.x() * 2.4, FLOOR, aim.z() * 2.4)));
            }
            case TURNED_AWAY -> {
                path.add(new Leg(start, 16, at(center, angle, ring + 0.6, FLOOR)));
                path.add(new Leg(start + 16, 16, at(center, angle, ring + 2.4, FLOOR)));
                path.add(new Leg(start + 45, 16, at(center, angle, ring + 0.6, FLOOR)));
                path.add(new Leg(start + 61, 16, at(center, angle, ring + 2.4, FLOOR)));
            }
            case STILL, SPARED, GROW, SHRINK, VANISH -> {
                // It stays where it is
            }
            case BOB -> {
                for (int i = 0; i < 5; i++) {
                    path.add(new Leg(start + i * 22, 11, at(center, angle, ring + 0.5 + 0.12 * i, FLOOR + 0.7)));
                    path.add(new Leg(start + i * 22 + 11, 11, at(center, angle, ring + 0.55 + 0.12 * i, FLOOR)));
                }
            }
            case TELEPORTED -> {
                path.add(new Leg(start - 6, 30, at(center, angle, 0.0, FLOOR)));
                path.add(new Leg(start + 26, 1, at(center, angle + Math.PI, ring + 1.6, FLOOR + 0.3)));
                path.add(new Leg(start + 28, 8, at(center, angle + Math.PI, ring + 1.6, FLOOR)));
            }
            case DANCE -> {
                for (int i = 1; i <= 18; i++) {
                    path.add(new Leg(start + (i - 1) * 6, 6, at(center, angle + i * Math.PI / 5.0, ring + 0.2, 1.4 + 0.5 * Math.sin(i * 1.3 + angle))));
                }
                path.add(new Leg(SealScene.END, 10, start(motion, angle, center, ring)));
            }
            case BUNDLE -> path.add(new Leg(start, 30, at(center, angle, 0.25, FLOOR).add(ring + 0.6, 0.0, 0.0)));
            case MIMIC -> {
                Vec3 from = start(motion, angle, center, ring);
                double[][] steps = {{0.6, 0.0, 0.0}, {0.6, 0.6, 0.0}, {0.6, 0.0, 0.0}, {0.6, 0.0, 0.6}, {0.0, 0.0, 0.6}, {0.0, 0.0, 0.0}};
                for (int i = 0; i < steps.length; i++) {
                    path.add(new Leg(start + i * 18, 12, from.add(steps[i][0], steps[i][1], steps[i][2])));
                }
            }
            case HELD -> {
                for (int i = 0; i < 4; i++) {
                    path.add(new Leg(start + i * 27, 15, at(center, angle + i * 1.7, ring + 0.5, FLOOR)));
                    path.add(new Leg(start + i * 27 + 15, 12, at(center, 0.0, 0.0, FLOOR)));
                }
            }
        }
        return path;
    }

    private static Vec3 at(Vec3 center, double angle, double distance, double height) {
        return center.add(Math.cos(angle) * distance, height, Math.sin(angle) * distance);
    }
}
