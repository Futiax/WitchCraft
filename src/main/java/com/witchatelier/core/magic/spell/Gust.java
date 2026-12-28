package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.spell.SpellVisual.Point;

/**
 * Wind that blows over the flames of a spell. It pushes on the flames themselves: they still rise from where they burn, and bend more
 * and more once they are in it.
 *
 * @param from   where the wind leaves
 * @param way    unit vector along which it blows, or null if it blows away from there on all sides
 * @param radius how far from its middle it blows in full
 * @param reach  how far from its middle it is still felt
 * @param length how far it goes
 * @param far    how far it takes what it carries
 */
public record Gust(Point from, Point way, double radius, double reach, double length, double far) {
    /** From the foot of a flame to where it is entirely in the wind's hands, in blocks. */
    private static final double FLAME = 1.4;
    /** A flame stays together: it goes less far than what flies away from it. */
    private static final double HELD = 0.6;
    /** How much of the way to its middle the wind draws things in. */
    private static final double DRAWN_IN = 0.6;
    private static final int STEPS = 8;

    /** @param height over the surface that burns */
    public Point bend(Point at, double height) {
        double t = Math.clamp(height / FLAME, 0.0, 1.0);
        return push(at, HELD * t * t, t);
    }

    /** Where a grain of the fire is: once the wind has it, it keeps its speed. Null if it is not on its way. */
    public Point carry(SpellGrains.Grain grain, double time) {
        Point now = grain.at(time);
        double age = grain.age(time);
        if (now == null || age <= 0.0) {
            return now;
        }
        double start = grain.times()[0];
        double step = age / STEPS;
        Point moved = Point.ZERO;
        Point speed = Point.ZERO;
        for (int i = 1; i <= STEPS; i++) {
            Point then = grain.at(start + (time - start) * i / STEPS);
            if (then == null) {
                break;
            }
            Point at = then.plus(moved);
            // Where it blows in full, it goes all the way by the end
            speed = speed.plus(push(at, 2.0 * step, 0.0).minus(at));
            moved = moved.plus(speed, step).plus(push(at, 0.0, 2.0 * step).minus(at));
        }
        return now.plus(moved);
    }

    private Point push(Point at, double along, double drawn) {
        Point off = at.minus(this.from);
        if (this.way == null) {
            double share = Math.clamp(1.0 - off.length() / this.length, 0.0, 1.0);
            return off.length() < 1.0E-3 ? at : at.plus(off.unit(), this.far * along * share);
        }
        double passed = off.dot(this.way);
        if (passed < 0.0 || passed > this.length) {
            return at;
        }
        Point aside = this.way.times(passed).minus(off);
        double share = Math.clamp((this.reach - aside.length()) / Math.max(0.01, this.reach - this.radius), 0.0, 1.0);
        return at.plus(this.way, this.far * along * share).plus(aside, DRAWN_IN * drawn * share);
    }
}
