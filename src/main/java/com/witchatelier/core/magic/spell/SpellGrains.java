package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.spell.SpellVisual.Point;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The matter that a spell throws. Each grain flies until it meets something, then stops or slides along it depending on
 * its element. The spell acts where its grains have been, and nowhere else: what is shut in stays out of reach.
 * <p>
 * Which way a grain goes only depends on its number, so that the server, for the effects, and clients, for the drawing,
 * throw the same ones without telling each other. Its whole path is worked out when it leaves.
 */
public final class SpellGrains {
    /** What stands in the way. */
    public interface Space {
        /** The first thing met on the way from one point to the other, or null. */
        @Nullable Hit cast(Point from, Point to);
    }

    /** @param normal unit vector out of what was met */
    public record Hit(Point at, Point normal) {
    }

    public interface Visitor {
        void visit(int x, int y, int z);
    }

    /**
     * Where the seal is, in the world.
     *
     * @param right  along the drawing
     * @param out    straight out of the surface
     * @param down   along the drawing
     * @param lift   how far from the surface grains leave
     * @param column how high the element carries things, for a spell that floats
     * @param focus  how high the middle of that element is
     * @param target who the matter runs over, if it wraps someone
     */
    public record Frame(Point center, Point right, Point out, Point down, double lift, double column, double focus, @Nullable Box target) {
        Point turn(Point local) {
            return this.right.times(local.x()).plus(this.out, local.y()).plus(this.down, local.z());
        }

        Point world(Point local) {
            return this.center.plus(turn(local));
        }
    }

    /** From its least corner to its greatest. */
    public record Box(Point least, Point most) {
    }

    /** One grain on its way: corners of its path, and when it gets to each one. */
    public record Grain(List<Point> corners, double[] times, int number) {
        /** Null before it leaves and once it is spent. */
        public @Nullable Point at(double time) {
            for (int i = 1; i < this.times.length; i++) {
                if (time >= this.times[i - 1] && time < this.times[i]) {
                    double t = (time - this.times[i - 1]) / (this.times[i] - this.times[i - 1]);
                    return this.corners.get(i - 1).times(1.0 - t).plus(this.corners.get(i), t);
                }
            }
            return null;
        }

        /** Whether it is still on its first way, before any turn. */
        public boolean isLeaving(double time) {
            return time < this.times[1];
        }

        public double age(double time) {
            return (time - this.times[0]) / Math.max(1.0E-6, this.times[this.times.length - 1] - this.times[0]);
        }
    }

    /** For how long a spell is felt where a grain went by, in ticks. */
    private static final int LASTS = 40;
    /** Grains thrown at once at the start, in ticks of the usual flow. */
    private static final int FIRST = 40;
    /** How much faster those go: the spell is there almost at once. */
    private static final double RUSH = 4.0;
    /** How many times each block of the zone is met on average while that lasts. */
    private static final double DENSITY = 4.0;
    private static final int MOST = 24;
    private static final int TURNS = 3;
    /** How many times longer bound matter stays where it stopped. */
    private static final int STAYS = 3;
    /** How far matter runs over what it wraps, in blocks, and in how long steps. */
    private static final double CLINGS = 5.0;
    private static final double STEP = 0.6;
    /** Between that matter and the surface. */
    private static final double SKIN = 0.06;
    /** How many are remembered to be drawn. */
    private static final int SHOWN = 160;
    private static final Point DOWN = new Point(0.0, -1.0, 0.0);

    private final CellTimes passed = new CellTimes();
    private final CellTimes struck = new CellTimes();
    private final Deque<Grain> flying = new ArrayDeque<>();
    private final boolean drawn;
    private int thrown;
    private boolean started;

    /** @param drawn whether {@link #flying} will be asked for */
    public SpellGrains(boolean drawn) {
        this.drawn = drawn;
    }

    /** Whether spells of that kind act through grains. Bolts and ribbons find their own way, bursts are over at once. */
    public static boolean throwsAny(SpellVisual.Shape shape) {
        if (shape.element() == null) {
            return false;
        }
        boolean matter = switch (shape.element()) {
            case GUIDANCE, CALLING, DOORWAY, REPETITION, SELECTION, SHELTER, CONCEALMENT, BEARER, BRIDGE -> false;
            default -> true;
        };
        return matter && switch (shape.kind()) {
            case BOLTS, RIBBON, BURST -> false;
            default -> true;
        };
    }

    /** Blocks covered in a tick. */
    private static double pace(SpellElement element) {
        return switch (element) {
            case LIGHT, LIGHTNING, FLICKER, PURIFICATION, SWORD -> 8.0;
            default -> element.kin() == SpellElement.WIND ? 1.2 : element.kin() == SpellElement.LIGHT ? 8.0 : 0.9;
        };
    }

    /** How far it goes on along what it meets, in blocks. Earth, ice and light stop dead. */
    private static double slide(SpellElement element) {
        return switch (element) {
            case ICE -> 0.0;
            case FIRE -> 1.5;
            default -> switch (element.kin()) {
                case WIND -> 8.0;
                case WATER -> 3.0;
                default -> 0.0;
            };
        };
    }

    public void clear() {
        this.passed.clear();
        this.struck.clear();
        this.flying.clear();
        this.started = false;
    }

    /**
     * Throws the grains of one tick.
     *
     * @param share of the usual number, 1 unless there is too much to do
     * @return how many there were
     */
    public int tick(SpellVisual.Shape shape, Frame frame, int now, double share, Space space) {
        if (!throwsAny(shape)) {
            return 0;
        }
        if (now % LASTS == 0) {
            this.passed.prune(now);
            this.struck.prune(now);
        }
        double usual = Math.clamp(DENSITY * volume(shape, frame) / (Math.max(1.0, length(shape, frame)) * LASTS), 1.0, MOST);
        int count = (int) Math.ceil(usual * share);
        double rush = this.started ? 1.0 : RUSH;
        if (!this.started) {
            this.started = true;
            count *= FIRST;
        }
        for (int i = 0; i < count; i++) {
            fly(shape, frame, now, rush, space);
        }
        while (this.flying.size() > SHOWN) {
            this.flying.removeFirst();
        }
        return count;
    }

    private static double volume(SpellVisual.Shape shape, Frame frame) {
        double r = shape.size();
        return switch (shape.kind()) {
            case JET -> Math.PI * Math.pow(shape.ring() + 0.5, 2.0) * r;
            case ORB -> Math.PI * Math.pow(shape.ring() + 0.8, 2.0) * frame.column() + 4.2 * Math.pow(0.8 + 0.4 * shape.power(), 3.0);
            case STAR -> 4.2 * Math.pow(1.0 + shape.power(), 3.0);
            case SHOT -> 4.2 * Math.pow(0.5 + SpellVisual.shotRadius(shape.power()), 3.0) + r;
            case RAIN -> Math.PI * r * r * (SpellVisual.RAIN_HEIGHT + 2.0);
            case WALL -> (shape.inwards() > 0.0 ? 2.0 * shape.inwards() : 6.3 * SpellVisual.wallDistance(shape)) * r * 2.0;
            case BALL -> 4.2 * r * r * r;
            default -> 2.1 * r * r * r;
        };
    }

    private static double length(SpellVisual.Shape shape, Frame frame) {
        return switch (shape.kind()) {
            case ORB -> frame.column();
            case STAR, SHOT -> 2.0;
            case RAIN -> SpellVisual.RAIN_HEIGHT;
            default -> shape.size();
        };
    }

    /** The n-th grain spreads evenly with all the others, whatever n. */
    private static double spread(int number, double step) {
        double x = 0.5 + number * step;
        return x - Math.floor(x);
    }

    private static Point ball(double a, double b, double c) {
        double y = 2.0 * b - 1.0;
        double flat = Math.sqrt(1.0 - y * y);
        return new Point(flat * Math.cos(Math.PI * 2.0 * c), y, flat * Math.sin(Math.PI * 2.0 * c)).times(Math.cbrt(a));
    }

    private void fly(SpellVisual.Shape shape, Frame frame, int now, double rush, Space space) {
        int number = this.thrown++;
        double a = spread(number, 0.8191725133961645);
        double b = spread(number, 0.6710436067037893);
        double c = spread(number, 0.5497004779019703);
        double size = shape.size();
        Point aim = frame.turn(shape.aim());
        Point start = frame.center().plus(frame.out(), frame.lift());
        Flight flight = new Flight(space, shape.element(), shape.hold(), now, rush, number);
        if (frame.target() != null) {
            flight.start(start);
            flight.over(frame.target(), a, b);
            flight.land();
            return;
        }
        if (shape.hold() == SpellVisual.Hold.WRAPPED && (shape.kind() == SpellVisual.Kind.SPREAD || shape.kind() == SpellVisual.Kind.HALO)) {
            // Nobody there: it runs over what the seal is drawn on
            double angle = Math.PI * 2.0 * b;
            flight.start(frame.center().plus(frame.out(), SKIN));
            flight.crawl(frame.out(), frame.turn(new Point(Math.cos(angle), 0.0, Math.sin(angle))), (shape.ring() + Math.min(2.0 * size, 2.0 * CLINGS)) * Math.sqrt(a));
            flight.land();
            return;
        }
        switch (shape.kind()) {
            case JET -> {
                Point side = SpellVisual.sideOf(aim);
                Point off = side.times(Math.cos(Math.PI * 2.0 * b)).plus(aim.cross(side), Math.sin(Math.PI * 2.0 * b)).times(0.95 * shape.ring() * Math.sqrt(a));
                flight.start(start.plus(off));
                flight.to(start.plus(off, shape.inwards() > 0.0 ? 0.1 : 1.0).plus(aim, size), true);
            }
            case ORB -> {
                if (number % 4 == 0) {
                    flight.start(start);
                    flight.to(frame.center().plus(aim, frame.focus()), false);
                    flight.to(frame.center().plus(aim, frame.focus()).plus(ball(a, b, c).times((0.8 + 0.4 * shape.power()) * (shape.inwards() > 0.0 ? shape.inwards() : 1.0))), true);
                } else {
                    double angle = Math.PI * 2.0 * b;
                    double far = (shape.ring() + 0.3) * Math.sqrt(a);
                    Point off = frame.turn(new Point(far * Math.cos(angle), 0.0, far * Math.sin(angle)));
                    flight.start(start.plus(off));
                    flight.to(start.plus(off).plus(frame.out(), frame.column()), false);
                }
            }
            case BALL -> {
                flight.start(start);
                flight.to(frame.center().plus(frame.out(), size).plus(ball(a, b, c).times(size)), true);
                settle(flight, frame, size, number);
            }
            case STAR -> {
                flight.start(start);
                flight.to(frame.center().plus(frame.out(), size), false);
                flight.to(frame.center().plus(frame.out(), size).plus(ball(a, b, c).times(1.0 + shape.power())), true);
            }
            case SHOT -> {
                flight.start(start);
                flight.to(start.plus(aim, size), false);
                // It bursts out where it was stopped
                flight.back(0.1);
                flight.to(flight.at.plus(ball(a, b, c).times(SpellVisual.shotRadius(shape.power()) * (shape.inwards() > 0.0 ? shape.inwards() : 1.0) + 0.3)), true);
            }
            case RAIN -> {
                Point top = frame.world(SpellVisual.rainTop(shape.aim(), size));
                double far = size * Math.sqrt(a);
                flight.start(start);
                flight.to(top.plus(new Point(far * Math.cos(Math.PI * 2.0 * b), 0.0, far * Math.sin(Math.PI * 2.0 * b))), false);
                flight.back(0.05);
                flight.to(flight.at.plus(DOWN, SpellVisual.rainFall(shape.aim()) + 1.0), true);
            }
            case WALL -> {
                Point foot;
                if (shape.inwards() > 0.0) {
                    double aside = (2.0 * a - 1.0) * shape.inwards();
                    foot = shape.aim().times(shape.ring() + 0.6).plus(new Point(-shape.aim().z(), 0.0, shape.aim().x()), aside);
                } else {
                    foot = new Point(Math.cos(Math.PI * 2.0 * a), 0.0, Math.sin(Math.PI * 2.0 * a)).times(SpellVisual.wallDistance(shape));
                }
                flight.start(start);
                flight.to(frame.world(foot).plus(frame.out(), frame.lift() + 0.2), false);
                if (!flight.stopped) {
                    flight.to(flight.at.plus(frame.out(), size), false);
                }
            }
            default -> {
                Point way = ball(a, b, c).times(size);
                flight.start(start);
                flight.to(frame.world(new Point(way.x(), Math.abs(way.y()), way.z())), true);
                settle(flight, frame, size, number);
            }
        }
        flight.land();
    }

    /** What was thrown out falls back, on the surface or to the ground. */
    private static void settle(Flight flight, Frame frame, double size, int number) {
        if (flight.hold == SpellVisual.Hold.BOUND) {
            return;
        }
        flight.back(0.02);
        Point way = number % 2 == 0 ? frame.out().times(-1.0) : DOWN;
        // No farther than the spell reaches
        Point from = flight.at.minus(frame.center());
        double along = from.dot(way);
        double left = size * size - from.length() * from.length() + along * along;
        double far = left <= 0.0 ? 0.0 : Math.sqrt(left) - along;
        if (far > 0.05) {
            flight.to(flight.at.plus(way, far), false);
        }
    }

    /** Works out a path, and leaves its trace. */
    private final class Flight {
        private final Space space;
        private final SpellVisual.Hold hold;
        private final double pace;
        private final double slide;
        private final int number;
        private final List<Point> corners = new ArrayList<>();
        private final List<Double> times = new ArrayList<>();
        private Point at = Point.ZERO;
        private Point normal = Point.ZERO;
        private double time;
        private boolean stopped;

        private Flight(Space space, SpellElement element, SpellVisual.Hold hold, int now, double rush, int number) {
            this.space = space;
            this.hold = hold;
            this.pace = rush * pace(element);
            this.slide = hold == SpellVisual.Hold.FREE ? slide(element) : 0.0;
            this.number = number;
            // Those of one tick do not leave all together
            this.time = now + spread(number, 0.6180339887498949);
        }

        private void start(Point from) {
            this.at = from;
            this.corners.add(from);
            this.times.add(this.time);
        }

        private void to(Point target, boolean slides) {
            this.stopped = false;
            leg(target);
            if (slides && this.stopped && this.hold == SpellVisual.Hold.WRAPPED) {
                Point on = this.normal;
                back(SKIN);
                Point side = SpellVisual.sideOf(on);
                double angle = Math.PI * 2.0 * spread(this.number, 0.7548776662466927);
                crawl(on, side.times(Math.cos(angle)).plus(on.cross(side), Math.sin(angle)), CLINGS * spread(this.number, 0.5698402909980532));
                return;
            }
            double left = this.slide;
            for (int turn = 0; slides && this.stopped && left > 0.2 && turn < TURNS; turn++) {
                // Along what it met, then on again to where it was going if there is a way round
                back(0.02);
                Point way = target.minus(this.at);
                Point along = way.minus(this.normal.times(way.dot(this.normal)));
                if (along.length() < 0.3 * way.length()) {
                    Point side = SpellVisual.sideOf(this.normal);
                    double angle = Math.PI * 2.0 * spread(this.number + turn, 0.7548776662466927);
                    along = along.plus(side.times(Math.cos(angle)).plus(this.normal.cross(side), Math.sin(angle)), way.length());
                }
                double far = Math.min(left, 0.3 + this.slide * spread(this.number + turn, 0.5698402909980532));
                left -= far;
                this.stopped = false;
                leg(this.at.plus(along.unit(), far));
                if (!this.stopped) {
                    Point again = target.minus(this.at);
                    double most = Math.min(again.length(), left);
                    left -= most;
                    leg(this.at.plus(again.unit(), most));
                }
            }
        }

        /** Up one side of someone, and down the other. */
        private void over(Box box, double a, double b) {
            Point least = box.least();
            Point most = box.most();
            double angle = Math.PI * 2.0 * b;
            double wide = 0.5 * (most.x() - least.x());
            double deep = 0.5 * (most.z() - least.z());
            // On the edge of a square
            double out = 1.0 / Math.max(Math.abs(Math.cos(angle)), Math.abs(Math.sin(angle)));
            Point side = new Point(wide * out * Math.cos(angle), 0.0, deep * out * Math.sin(angle));
            Point foot = new Point(0.5 * (least.x() + most.x()), least.y() + 0.12, 0.5 * (least.z() + most.z()));
            Point up = new Point(0.0, most.y() - foot.y(), 0.0);
            Point[] way = {foot.plus(side), foot.plus(side).plus(up), foot.plus(up).plus(side, -a), foot.plus(up, 1.0 - a).plus(side, -1.0)};
            for (Point corner : way) {
                this.stopped = false;
                leg(corner);
                if (this.stopped) {
                    return;
                }
            }
        }

        /**
         * Along a surface, up what stands on it and round its edges.
         *
         * @param out unit vector out of the surface
         * @param way unit vector along it
         */
        private void crawl(Point out, Point way, double far) {
            Point normal = out;
            Point along = way;
            for (double left = far; left > 0.05; left -= STEP) {
                this.stopped = false;
                leg(this.at.plus(along, Math.min(left, STEP)));
                if (this.stopped) {
                    Point up = normal;
                    normal = this.normal;
                    back(SKIN);
                    along = up;
                    continue;
                }
                Hit under = this.space.cast(this.at, this.at.plus(normal, -4.0 * SKIN));
                if (under != null) {
                    strike(under, (int) Math.ceil(this.time));
                    continue;
                }
                // Past the edge: down the next side, if there is one
                Point below = this.at.plus(normal, -4.0 * SKIN);
                Hit beside = this.space.cast(below, below.plus(along, -1.5 * STEP));
                if (beside == null) {
                    return;
                }
                leg(below);
                leg(beside.at().plus(beside.normal(), SKIN));
                Point down = normal.times(-1.0);
                normal = beside.normal();
                along = down;
            }
        }

        private void strike(Hit hit, int when) {
            Point inside = hit.at().plus(hit.normal(), -0.001);
            SpellGrains.this.struck.add((int) Math.floor(inside.x()), (int) Math.floor(inside.y()), (int) Math.floor(inside.z()), when, when + lasts());
        }

        private int lasts() {
            return this.hold == SpellVisual.Hold.BOUND ? STAYS * LASTS : LASTS;
        }

        /** A little away from what stopped it. */
        private void back(double far) {
            if (this.stopped) {
                this.at = this.at.plus(this.normal, far);
            }
        }

        private void leg(Point target) {
            if (target.minus(this.at).length() < 1.0E-4) {
                return;
            }
            Hit hit = this.space.cast(this.at, target);
            Point end = hit == null ? target : hit.at();
            trace(this.at, end, hit);
            this.time += end.minus(this.at).length() / this.pace;
            this.at = end;
            this.corners.add(end);
            this.times.add(this.time);
            if (hit != null) {
                this.normal = hit.normal();
                this.stopped = true;
            }
        }

        /** Every block of space on the way, and the one that was hit. */
        private void trace(Point from, Point to, @Nullable Hit hit) {
            Point way = to.minus(from);
            double length = way.length();
            int hx = 0;
            int hy = 0;
            int hz = 0;
            if (hit != null) {
                Point inside = hit.at().plus(hit.normal(), -0.001);
                hx = (int) Math.floor(inside.x());
                hy = (int) Math.floor(inside.y());
                hz = (int) Math.floor(inside.z());
                int when = (int) Math.ceil(this.time + length / this.pace);
                SpellGrains.this.struck.add(hx, hy, hz, when, when + lasts());
            }
            int x = (int) Math.floor(from.x());
            int y = (int) Math.floor(from.y());
            int z = (int) Math.floor(from.z());
            double done = 0.0;
            while (true) {
                if (hit == null || x != hx || y != hy || z != hz) {
                    int when = (int) Math.ceil(this.time + done * length / this.pace);
                    SpellGrains.this.passed.add(x, y, z, when, when + lasts());
                }
                double nextX = next(from.x(), way.x(), x);
                double nextY = next(from.y(), way.y(), y);
                double nextZ = next(from.z(), way.z(), z);
                done = Math.min(nextX, Math.min(nextY, nextZ));
                if (done >= 1.0) {
                    return;
                }
                if (done == nextX) {
                    x += way.x() > 0.0 ? 1 : -1;
                } else if (done == nextY) {
                    y += way.y() > 0.0 ? 1 : -1;
                } else {
                    z += way.z() > 0.0 ? 1 : -1;
                }
            }
        }

        /** Share of the way at which it leaves that block along one axis. */
        private static double next(double from, double way, int cell) {
            return way == 0.0 ? Double.MAX_VALUE : ((way > 0.0 ? cell + 1 : cell) - from) / way;
        }

        private void land() {
            if (SpellGrains.this.drawn && this.corners.size() > 1) {
                SpellGrains.this.flying.add(new Grain(List.copyOf(this.corners), this.times.stream().mapToDouble(Double::doubleValue).toArray(), this.number));
            }
        }
    }

    // ------------------------------------------------------------------ what they reach

    /** Whether grains fly through there. */
    public boolean passes(int x, int y, int z, int now) {
        return this.passed.has(x, y, z, now);
    }

    /** Whether grains hit what is there. */
    public boolean strikes(int x, int y, int z, int now) {
        return this.struck.has(x, y, z, now);
    }

    /** Each block of space that grains fly through or hit. */
    public void forEach(int now, Visitor visitor) {
        this.passed.forEach(now, visitor::visit);
        this.struck.forEach(now, (x, y, z) -> {
            if (!this.passed.has(x, y, z, now)) {
                visitor.visit(x, y, z);
            }
        });
    }

    public List<Grain> flying() {
        return List.copyOf(this.flying);
    }
}
