package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolShapes;
import java.util.List;
import java.util.Random;
import org.jspecify.annotations.Nullable;

/**
 * Animated shape of a running spell: cubes on Minecraft's pixel grid, with a soft glow around them. Everything is computed from the time,
 * so that nothing has to be remembered between two frames.
 * <p>
 * Coordinates are blocks from the center of the seal: x and z along the drawing, y straight out of the surface.
 */
public final class SpellVisual {
    /** Ticks a burst takes, and those a spell needs to unfold and to die down. */
    public static final double BURST_TICKS = 22.0;
    public static final double OPENING_TICKS = 8.0;
    public static final double CLOSING_TICKS = 12.0;

    /** Ticks between two volleys. */
    public static final int BOLT_INTERVAL = 20;

    private static final double TURN = Math.PI * 2.0;

    /** Receives quads whose colors are ARGB, blended smoothly between corners. */
    public interface Canvas {
        /** @param glow adds light to what is behind it, instead of covering it */
        void quad(Point a, int colorA, Point b, int colorB, Point c, int colorC, Point d, int colorD, boolean glow);

        /** Whether the spell gets there: what is behind a wall is not drawn. */
        default boolean reaches(Point at) {
            return true;
        }

        /** Where something that should be there really is, if it is blown away. */
        default Point carried(Point at) {
            return at;
        }
    }

    public record Point(double x, double y, double z) {
        public static final Point ZERO = new Point(0.0, 0.0, 0.0);
        static final Point UP = new Point(0.0, 1.0, 0.0);

        public Point plus(Point o) {
            return new Point(this.x + o.x, this.y + o.y, this.z + o.z);
        }

        Point plus(Point o, double times) {
            return new Point(this.x + o.x * times, this.y + o.y * times, this.z + o.z * times);
        }

        public Point minus(Point o) {
            return new Point(this.x - o.x, this.y - o.y, this.z - o.z);
        }

        Point times(double k) {
            return new Point(this.x * k, this.y * k, this.z * k);
        }

        double dot(Point o) {
            return this.x * o.x + this.y * o.y + this.z * o.z;
        }

        Point cross(Point o) {
            return new Point(this.y * o.z - this.z * o.y, this.z * o.x - this.x * o.z, this.x * o.y - this.y * o.x);
        }

        double length() {
            return Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
        }

        Point unit() {
            double length = length();
            return length < 1.0E-9 ? UP : times(1.0 / length);
        }
    }

    /** What the element does, seen from outside. */
    public enum Kind {
        /** Along the aim. */
        JET,
        /** Over the surface, all around. */
        SPREAD,
        /** Held in: rings of influence. */
        HALO,
        /** Floats over the seal. */
        ORB,
        /** Drawn towards the seal, thrown away from it, or whirling. */
        STREAM,
        /** Gathered in a point. */
        STAR,
        /** Falls from above over a disc. */
        RAIN,
        /** Fills a sphere standing on the seal. */
        BALL,
        /** Bursts out at the end of the aim, with nothing in between. */
        SHOT,
        /** Stands around the seal or on one side of it. */
        WALL,
        /** Volleys side by side along the aim. */
        BOLTS,
        /** A long, supple band along the aim, over the surface. */
        RIBBON,
        /** Once, at the start. */
        BURST;

        public static Kind of(Seal.Form form, boolean reversed) {
            return switch (form) {
                case COLUMN -> reversed ? HALO : JET;
                case LAUNCH -> JET;
                case PROJECTION -> SHOT;
                case ORB -> BALL;
                case RAW, DISPERSION -> SPREAD;
                case LEVITATION -> ORB;
                case PULL -> STREAM;
                case PIERCING -> BOLTS;
                case CONVERGENCE -> STAR;
                case CRUSH -> BURST;
                case RAIN -> RAIN;
                case PARTITION -> WALL;
            };
        }
    }

    /**
     * @param element null for a seal that discharges with nothing in it
     * @param ring    radius of the drawn ring
     * @param size    height of a wall, length of a jet, distance of a shot, height of an orb, star or whirlwind, radius of the others
     * @param power   strength of the seal, about 1 for a ring of one block
     * @param spin    how much it whirls, -1..1
     * @param inwards 1 when a stream comes in, -1 when it goes out, 0 when it only whirls; for a jet, 1 when it narrows down to a point; for bolts, how many there are;
     *                for an orb, how much smaller it is packed; for a wall, its half width when it stands on one side only
     * @param aim     unit vector along which a jet or a shot goes, or rain falls; for a wall, the side it stands on, or up when it is over the ring itself
     * @param blocked whether something stops the jet
     * @param figure  what it is shaped like, or null
     * @param hold    what the matter does once it lands
     */
    public record Shape(Kind kind, @Nullable SpellElement element, double ring, double size, double power,
                        double spin, double inwards, Point aim, boolean blocked, @Nullable SpellElement figure, Hold hold) {
        public Shape(Kind kind, @Nullable SpellElement element, double ring, double size, double power, double spin, double inwards, Point aim, boolean blocked, @Nullable SpellElement figure) {
            this(kind, element, ring, size, power, spin, inwards, aim, blocked, figure, Hold.FREE);
        }
    }

    /** What the matter of a spell holds on to. */
    public enum Hold {
        /** It slides, falls back and scatters, each element in its own way. */
        FREE,
        /** Binding: it sticks to itself, and stays where it stopped. */
        BOUND,
        /** Envelopment: it runs all over its target. */
        WRAPPED;

        public static Hold of(Seal seal) {
            return seal.count(SpellSign.ENVELOPMENT) > 0 ? WRAPPED : seal.count(SpellSign.BINDING) > 0 ? BOUND : FREE;
        }
    }

    /** Colors from the heart of the element to its edge. */
    private record Palette(int heart, int body, int edge, int tail) {
        /** Few flat shades, as in pixel art. */
        private int step(double t) {
            return at(Math.round(clamp(t) * 6.0) / 6.0);
        }

        private int at(double t) {
            double x = clamp(t) * 3.0;
            return x < 1.0 ? mix(this.heart, this.body, x) : x < 2.0 ? mix(this.body, this.edge, x - 1.0) : mix(this.edge, this.tail, x - 2.0);
        }
    }

    /** Side of a pixel of Minecraft's textures, in blocks. */
    private static final double PIXEL = 1.0 / 16.0;
    /** Least distance between a halo and the surface of the seal. */
    private static final double CLEARANCE = 0.03;
    /** How far above a seal its rain starts. */
    public static final double RAIN_HEIGHT = 4.0;
    /** Of the dome that rain slides on. */
    private static final double SHELTER_HEIGHT = 2.6;

    private static final Palette FIRE = new Palette(0xFFF9D0, 0xFFC23A, 0xFF7419, 0xC92A0C);
    private static final Palette WATER = new Palette(0xE6FAFF, 0x6FCBF5, 0x2C83DE, 0x164CA8);
    private static final Palette WIND = new Palette(0xFFFFFF, 0xDDF5EE, 0xA5D9CF, 0x6FA9A8);
    private static final Palette EARTH = new Palette(0xD9B27A, 0xA97C4B, 0x7A5632, 0x4E3620);
    private static final Palette LIGHT = new Palette(0xFFFFFF, 0xFFF3B8, 0xFFD766, 0xE79A2B);
    private static final Palette ICE = new Palette(0xFFFFFF, 0xD8F4FF, 0x9AD8F5, 0x5E9FD6);
    private static final Palette LIGHTNING = new Palette(0xFFFFFF, 0xE3DCFF, 0xA48BFF, 0x5B3FD0);
    private static final Palette PURIFICATION = new Palette(0xFFFFFF, 0xE4FFE9, 0xA6F0C0, 0x58BE8E);
    private static final Palette AIR = new Palette(0xFFFFFF, 0xE6F7FF, 0xB9E2F5, 0x86B8D6);
    private static final Palette UPDRAFT = new Palette(0xFFFFFF, 0xE3FFF0, 0xA8EBC8, 0x68B99A);
    private static final Palette WHIRLWIND = new Palette(0xF4FFFD, 0xC6E6E4, 0x8DBFC4, 0x567F92);
    private static final Palette SAND = new Palette(0xFFF6D8, 0xEBD9A2, 0xD3B878, 0xA98A50);
    private static final Palette SMOKE = new Palette(0xA3A3A8, 0x7B7B82, 0x55555C, 0x34343A);
    private static final Palette FLICKER = new Palette(0xFFFBE8, 0xFFE59A, 0xFFB84D, 0xC96A1E);
    private static final Palette CLOUD = new Palette(0xFFFFFF, 0xF5F8FC, 0xDCE6F0, 0xB4C3D4);
    private static final Palette STEEL = new Palette(0xFFFFFF, 0xE2E8F2, 0xA9B5CC, 0x66738F);
    private static final Palette SWELL = new Palette(0xF2FFFF, 0xBDEBEE, 0x74C3D2, 0x3C8AA6);
    private static final Palette GUIDE = new Palette(0xFFFFFF, 0xDFF3FF, 0x8FD0FF, 0x3F7FE0);
    private static final Palette CALL = new Palette(0xFFFFFF, 0xFFE3F0, 0xFFA6CC, 0xC95A93);
    private static final Palette GLASS = new Palette(0xFFFFFF, 0xDDF6FF, 0x9FDCF2, 0x5BA3C9);
    private static final Palette DOOR = new Palette(0xFFFFFF, 0xE9DBFF, 0xB493F5, 0x5E3FB8);
    private static final Palette PAST = new Palette(0xFFF6DC, 0xE8CF94, 0xB59256, 0x7A5C33);
    private static final Palette CHOICE = new Palette(0xFFFFFF, 0xF0FFD2, 0xC4EE74, 0x79A83A);
    private static final Palette PETAL = new Palette(0xFFFFFF, 0xFFD9E6, 0xFF9DBB, 0xC7547F);
    private static final Palette WATER_PETAL = new Palette(0xFFFFFF, 0xD2F1FF, 0x86C8F2, 0x4079C4);
    private static final Palette GOLDEN = new Palette(0xFFFFFF, 0xFFF0B0, 0xFFCF5C, 0xD08A22);
    private static final Palette SHADE = new Palette(0x8A84A8, 0x5A5478, 0x383350, 0x201C32);
    private static final Palette BARE = new Palette(0xFFFFFF, 0xDCE4FF, 0xA9B8F0, 0x6E7BC4);

    private final Shape shape;
    private final double time;
    private final Point camera;
    private final Canvas canvas;
    private final Palette palette;
    /** Element that moves the same way: some only differ by their colors. */
    private final @Nullable SpellElement kin;
    private final double strength;
    /** 0..1, how far the spell has unfolded. */
    private final double opening;

    /** The color that tells an element from the others at first sight, as 0xRRGGBB. */
    public static int color(SpellElement element) {
        return palette(element, -1).edge();
    }

    private static Palette palette(SpellElement element, int ground) {
        return switch (element) {
            case FIRE -> FIRE;
            case WATER -> WATER;
            case WIND -> WIND;
            case EARTH -> ground < 0 ? EARTH : new Palette(mix(ground, 0xFFFFFF, 0.35), ground, mix(ground, 0x000000, 0.2), mix(ground, 0x000000, 0.45));
            case LIGHT -> LIGHT;
            case ICE -> ICE;
            case LIGHTNING -> LIGHTNING;
            case PURIFICATION -> PURIFICATION;
            case AIR -> AIR;
            case UPDRAFT -> UPDRAFT;
            case WHIRLWIND -> WHIRLWIND;
            case SAND -> SAND;
            case SMOKE -> SMOKE;
            case FLICKER -> FLICKER;
            case CLOUD -> CLOUD;
            case SWORD -> STEEL;
            case WAVES -> SWELL;
            case GUIDANCE -> GUIDE;
            case CALLING -> CALL;
            case BRIDGE -> GLASS;
            case DOORWAY -> DOOR;
            case REPETITION -> PAST;
            case SELECTION -> CHOICE;
            case SHELTER -> WATER;
            case CONCEALMENT -> SHADE;
            case BEARER -> BARE;
            case FLOWER -> PETAL;
            case WATER_DRAGON_FLOWER, WATER_ROSE -> WATER_PETAL;
            case LIGHT_FLOWER -> GOLDEN;
        };
    }

    private SpellVisual(Shape shape, double time, double strength, int ground, Point camera, Canvas canvas) {
        this.shape = shape;
        this.time = time;
        // Never quite the same brightness from one moment to the next
        this.strength = shape.element() == SpellElement.FLICKER ? strength * (0.35 + 0.65 * noise((int) (time / 3.0), 91)) : strength;
        this.camera = camera;
        this.canvas = canvas;
        this.opening = ease(time / OPENING_TICKS);
        this.palette = shape.element() == null ? BARE : palette(shape.element(), ground);
        this.kin = shape.element() == null ? null : shape.element().kin();
    }

    /**
     * @param time     ticks since the spell started, with the fraction of the current one
     * @param strength 1 normally, less as the spell dies down
     * @param ground   color of the matter that Earth takes hold of, or -1 if unknown
     * @param camera   where it is looked at from, in the same coordinates
     */
    public static void draw(Shape shape, double time, double strength, int ground, Point camera, Canvas canvas) {
        if (strength <= 0.0 || time < 0.0) {
            return;
        }
        SpellVisual visual = new SpellVisual(shape, time, Math.min(1.0, strength), ground, camera, canvas);
        visual.seal();
        switch (shape.kind()) {
            case JET -> visual.jet();
            case SPREAD -> {
                // These have a look of their own, that anything else would hide
                if (shape.element() == null || shape.figure() == null && shape.element() != SpellElement.WAVES && shape.element() != SpellElement.DOORWAY
                        && shape.element() != SpellElement.SHELTER) {
                    visual.spread();
                }
            }
            case HALO -> visual.halo();
            case ORB -> {
                if (shape.figure() == null) {
                    visual.orb();
                }
            }
            case STREAM -> visual.stream();
            case STAR -> visual.star();
            case RAIN -> visual.rain();
            case BURST -> visual.burst();
            case BALL -> visual.ball(Point.UP.times(shape.size()), shape.size() * visual.opening);
            case SHOT -> visual.shot();
            case WALL -> visual.wall();
            case BOLTS -> visual.bolts();
            case RIBBON -> visual.ribbon();
        }
        if (shape.element() != null && shape.kind() != Kind.BURST) {
            visual.wonders(shape.element());
            if (shape.figure() != null) {
                visual.figure(shape.figure());
            }
        }
        if (shape.element() == SpellElement.SMOKE || shape.element() == SpellElement.CLOUD || shape.element() == SpellElement.CONCEALMENT) {
            visual.puffs();
        }
        if (shape.spin() != 0.0 && shape.kind() != Kind.STREAM && shape.kind() != Kind.BURST) {
            visual.eddies();
        }
    }

    /** The grains that do the work, see {@link SpellGrains}, at some places of their way: {@code ages} go from 0 to 1. */
    public static void grains(Shape shape, List<Point> places, double[] ages, double time, double strength, int ground, Point camera, Canvas canvas) {
        if (strength <= 0.0) {
            return;
        }
        SpellVisual visual = new SpellVisual(shape, time, Math.min(1.0, strength), ground, camera, canvas);
        for (int i = 0; i < places.size(); i++) {
            visual.cube(places.get(i), 0.09 - 0.05 * ages[i], visual.palette.step(0.15 + 0.6 * ages[i]), 0.9 * fade(ages[i], 0.05, 0.2));
        }
    }

    private boolean is(SpellElement element) {
        return this.kin == element;
    }

    /** How much of what is behind an element's cubes they hide. */
    private double opacity() {
        return is(SpellElement.WIND) ? 0.6 : is(SpellElement.WATER) ? 0.8 : 0.94;
    }

    // ------------------------------------------------------------------ the seal itself

    /** The ink lights up, and a wave runs out of the ring when the spell starts. */
    private void seal() {
        double ring = this.shape.ring();
        double pulse = 0.75 + 0.25 * Math.sin(this.time * 0.25);
        ink(Point.ZERO.plus(Point.UP, 0.02), Point.UP, ring, 0.05 + 0.03 * ring, this.palette.body(), 0.7 * pulse);
        ink(Point.ZERO.plus(Point.UP, 0.015), Point.UP, ring, 0.22 + 0.12 * ring, this.palette.edge(), 0.32 * pulse);
        double wave = this.time / 14.0;
        if (wave < 1.0) {
            hoop(Point.ZERO.plus(Point.UP, 0.03), Point.UP, ring * (1.0 + 1.6 * ease(wave)), 0.12 + 0.12 * ring, this.palette.heart(), 0.9 * (1.0 - wave));
        }
    }

    // ------------------------------------------------------------------ kinds

    private void jet() {
        Point aim = this.shape.aim();
        Point side = sideOf(aim);
        Point other = aim.cross(side);
        double length = this.shape.size() * this.opening;
        double ring = this.shape.ring();
        if (length < 0.005) {
            return;
        }
        if (is(SpellElement.EARTH)) {
            // The pillar itself is made of blocks: only the ground around it stirs
            shards(18, ring * 1.5, 1.0 + 0.6 * this.shape.power(), 26.0);
            dust(12, ring * 1.8);
            return;
        }
        boolean fire = is(SpellElement.FIRE);
        boolean light = is(SpellElement.LIGHT);
        double flicker = 0.9 + 0.1 * Math.sin(this.time * 1.7) * Math.sin(this.time * 0.9 + 1.0);

        // Heart of the jet
        double heart = ring * (light ? 0.34 : fire ? 0.36 : 0.42) * flicker;
        if (!is(SpellElement.WIND)) {
            for (double d = 0.0; d < length * (fire ? 0.8 : 1.0); d += heart * 1.5) {
                double t = d / length;
                double wide = heart * (fire ? 1.15 - 0.7 * t : 0.95) * (light ? 1.0 : 0.8 + 0.35 * Math.sin(d * 5.0 - this.time * 0.9));
                cube(aim.times(d + 0.1), wide * narrowed(t), this.palette.step(is(SpellElement.WATER) ? 0.45 + 0.2 * Math.sin(d * 3.0 - this.time * 0.6) : 0.05 + 0.5 * t), 1.0);
            }
            for (double d = ring; d < length; d += 2.0 * ring) {
                glow(aim.times(d), ring * 3.0 * flicker * narrowed(d / length), this.palette.edge(), (is(SpellElement.WATER) ? 0.2 : 0.4) * (1.0 - 0.6 * d / length));
            }
        }

        // Strands coiled around it
        int strands = fire ? 0 : light ? 2 : is(SpellElement.WIND) ? 5 : 4;
        double turns = (light ? 0.35 : 0.5) * length / Math.max(0.6, ring);
        for (int i = 0; i < strands; i++) {
            Strip strip = new Strip(26);
            for (int k = 0; k <= 26; k++) {
                double t = k / 26.0;
                double around = TURN * (i / (double) strands + turns * t / TURN * 2.0) - this.time * (light ? 0.12 : 0.32);
                double wide = narrowed(t) * ring * (light ? 0.75 : 0.45 + 0.5 * Math.sin(Math.PI * Math.min(1.0, t * 1.15)));
                Point at = aim.times(length * t).plus(side, wide * Math.cos(around)).plus(other, wide * Math.sin(around));
                double glide = 0.55 + 0.45 * Math.sin(t * 9.0 - this.time * 0.6 + i * 2.1);
                strip.add(at, ring * (light ? 0.07 : 0.24) * (0.35 + 0.65 * Math.sin(Math.PI * t)),
                        this.palette.at(0.25 + 0.6 * t), 0.75 * glide * fade(t, 0.08, 0.25));
            }
            strip.draw();
        }

        // Gouts thrown along the jet
        int gouts = Math.min(is(SpellElement.FIRE) ? 64 : 40, (int) (8 + (fire ? 6.0 : 3.6) * length));
        for (int i = 0; i < gouts; i++) {
            double period = 13.0 + 6.0 * noise(i, 1);
            double life = life(period, noise(i, 2));
            Random random = random(i, period, noise(i, 2));
            double around = random.nextDouble() * TURN;
            double from = ring * (0.15 + 0.6 * random.nextDouble()) * (1.0 - 0.35 * life * life) * narrowed(life);
            Point out = side.times(Math.cos(around)).plus(other, Math.sin(around));
            Point base = aim.times(length * 0.95 * Math.pow(life, 0.85)).plus(out, from * (1.0 + 0.5 * life));
            double fades = fade(life, 0.12, 0.35);
            if (fire) {
                tongue(base, aim.plus(out, 0.22).unit(), ring * (1.7 + 1.7 * random.nextDouble()) * (1.1 - 0.4 * life), ring * (0.4 - 0.15 * life), fades, i, life * 0.45);
            } else if (light) {
                spark(base, 0.05 + 0.05 * random.nextDouble(), this.palette.heart(), fades);
            } else if (is(SpellElement.WATER)) {
                drop(base.plus(out, 0.3 * life), aim.plus(out, 0.3 * life).unit(), 0.09 + 0.07 * ring, fades);
            } else if (is(SpellElement.EARTH)) {
                shard(base.plus(out, 0.3 * life), 0.04 + 0.05 * noise(i, 8), i, fades);
            }
        }

        if (is(SpellElement.WIND)) {
            for (int i = 0; i < 5; i++) {
                double t = life(22.0, i / 5.0);
                hoop(aim.times(length * t), aim, ring * (0.55 + 0.8 * t) * narrowed(t), 0.1 + 0.08 * ring, this.palette.body(), 0.55 * fade(t, 0.15, 0.4));
            }
        }
        if (fire) {
            embers(aim, length, ring, Math.min(40, (int) (10 + 4 * length)));
        }

        // Where it hits, or thins out
        Point tip = aim.times(length);
        double splash = life(9.0, 0.0);
        if (this.shape.blocked()) {
            hoop(tip.plus(aim, -0.04), aim, ring * (0.4 + 1.3 * splash), 0.1 + 0.15 * ring, this.palette.body(), 0.6 * (1.0 - splash));
            // The element runs along whatever stops it
            for (int i = 0; i < 14; i++) {
                double life = life(10.0, noise(i, 12));
                double around = noise(i, 13) * TURN;
                Point out = side.times(Math.cos(around)).plus(other, Math.sin(around));
                Point at = tip.plus(aim, -0.08).plus(out, ring * (0.2 + 1.6 * life));
                if (fire) {
                    tongue(at, out.plus(aim, -0.35).unit(), ring * 1.3, ring * 0.4, fade(life, 0.15, 0.5), i, 0.2 + 0.4 * life);
                } else if (is(SpellElement.WATER)) {
                    drop(at.plus(aim, -0.5 * life), out, 0.08 + 0.06 * ring, fade(life, 0.1, 0.4));
                }
            }
        }
        if (light) {
            glow(tip.plus(aim, -0.05), ring * 1.4 * flicker, this.palette.body(), 0.7);
        }
        // Mouth of the jet
        glow(aim.times(0.12), ring * 1.5 * flicker, this.palette.body(), 0.6);
    }

    /** What is left of a jet's width at a share of its length. */
    private double narrowed(double share) {
        return this.shape.inwards() > 0.0 ? 1.0 - 0.9 * clamp(share) : 1.0;
    }

    private void spread() {
        double reach = this.shape.size() * this.opening;
        double ring = this.shape.ring();
        for (int i = 0; i < 3 && !is(SpellElement.FIRE); i++) {
            double t = life(30.0, i / 3.0);
            hoop(Point.UP.times(0.03 + 0.05 * t), Point.UP, ring * 0.3 + (reach - ring * 0.3) * ease(t), 0.15 + 0.12 * reach, this.palette.edge(), 0.38 * fade(t, 0.1, 0.5));
        }
        int count = Math.min(90, (int) (14 + 13 * reach));
        switch (this.kin) {
            case FIRE -> {
                for (int i = 0; i < count; i++) {
                    double period = 16.0 + 10.0 * noise(i, 3);
                    double life = life(period, noise(i, 4));
                    Random random = random(i, period, noise(i, 4));
                    double around = random.nextDouble() * TURN;
                    double far = Math.sqrt(random.nextDouble());
                    Point out = around(around);
                    // Flames roll outwards while they burn
                    Point base = out.times(reach * Math.min(1.0, far * (0.8 + 0.3 * life)));
                    double height = (0.55 + 0.75 * this.shape.power() * random.nextDouble()) * (1.4 - 0.8 * far) * (0.5 + 0.7 * ease(life * 2.0));
                    tongue(base, Point.UP.plus(out, 0.35).unit(), height * 1.4, 0.08 + 0.13 * height, fade(life, 0.15, 0.45), i, life * 0.35);
                }
                // Wall of fire sweeping outwards
                double front = life(34.0, 0.0);
                int wall = Math.min(48, (int) (12 + 7 * reach));
                for (int i = 0; i < wall; i++) {
                    Point out = around(TURN * (i + 0.6 * noise(i, 14)) / wall);
                    tongue(out.times(reach * ease(front)), Point.UP.plus(out, 0.5).unit(), (0.7 + 0.5 * noise(i, 15)) * (0.6 + 0.3 * this.shape.power()), 0.16, 0.9 * fade(front, 0.15, 0.4), i + 200, front * 0.5);
                }
                embers(Point.UP, 1.0 + 0.8 * reach, reach * 0.8, count / 2);
                glow(Point.UP.times(0.3), reach * 1.1, this.palette.edge(), 0.5);
            }
            case WATER -> {
                for (int i = 0; i < count; i++) {
                    double period = 18.0 + 6.0 * noise(i, 3);
                    double life = life(period, noise(i, 4));
                    Random random = random(i, period, noise(i, 4));
                    Point out = around(random.nextDouble() * TURN);
                    double thrown = reach * (0.4 + 0.6 * random.nextDouble());
                    double high = 0.35 + 0.45 * this.shape.power() * random.nextDouble();
                    Point at = out.times(thrown * life).plus(Point.UP, 4.0 * high * life * (1.0 - life) + 0.05);
                    drop(at, out.plus(Point.UP, 2.0 * high * (1.0 - 2.0 * life)).unit(), 0.08 + 0.05 * random.nextDouble(), fade(life, 0.1, 0.2));
                }
                ripples(reach);
            }
            case WIND -> {
                int arms = 6;
                for (int i = 0; i < arms * 2; i++) {
                    double level = i < arms ? 0.12 : 0.55;
                    whirl(reach * (i < arms ? 1.0 : 0.75), level, TURN * i / arms + (i < arms ? 0.0 : 0.4), 0.14, 2.4, 0.09 + 0.04 * reach);
                }
            }
            case EARTH -> {
                shards(count, reach, 0.7 + 0.5 * this.shape.power(), 24.0);
                dust(count / 2, reach);
            }
            case LIGHT -> {
                for (int i = 0; i < 14; i++) {
                    double around = TURN * i / 14.0 + this.time * 0.012 * (i % 2 == 0 ? 1.0 : -1.0);
                    double beat = 0.55 + 0.45 * Math.sin(this.time * 0.13 + i * 1.9);
                    ray(Point.UP.times(0.08), around(around).plus(Point.UP, 0.25 + 0.5 * noise(i, 5)).unit(), reach * (0.6 + 0.4 * beat), 0.12 + 0.05 * reach, 0.55 * beat);
                }
                glow(Point.UP.times(0.15), 0.5 + 0.35 * reach, this.palette.body(), 0.8);
                motes(count, reach, 1.2 + 0.5 * reach);
            }
        }
    }

    private void halo() {
        double reach = this.shape.size() * this.opening;
        for (int i = 0; i < 4; i++) {
            double t = life(64.0, i / 4.0);
            // Dome slowly swelling and dissolving
            double wide = reach * ease(t);
            hoop(Point.UP.times(0.05 + 0.35 * wide * (1.0 - t)), Point.UP, wide, 0.2 + 0.1 * reach, this.palette.body(), 0.35 * fade(t, 0.2, 0.6));
        }
        glow(Point.UP.times(0.2), this.shape.ring() * (1.3 + 0.15 * Math.sin(this.time * 0.12)), this.palette.edge(), 0.55);
        motes(14, reach * 0.8, 1.6);
    }

    private void orb() {
        double height = this.shape.size() * this.opening;
        double wide = (0.22 + 0.2 * this.shape.power()) * packed();
        // A sign on its own pushes it to where it points
        Point middle = this.shape.aim().times(height).plus(Point.UP, 0.06 * Math.sin(this.time * 0.11));
        switch (this.kin) {
            case WIND -> {
                // A whirlwind to ride on
                double top = height;
                for (int i = 0; i < 6; i++) {
                    Strip strip = new Strip(30);
                    double start = life(26.0, i / 6.0);
                    for (int k = 0; k <= 30; k++) {
                        double t = k / 30.0;
                        double level = start + (t - 0.5) * 0.55;
                        double around = TURN * (i / 6.0 + 0.9 * t) + this.time * 0.38;
                        double radius = this.shape.ring() * (0.55 + 0.65 * clamp(level));
                        strip.add(around(around).times(radius).plus(Point.UP, clamp(level) * top), 0.07 + 0.05 * this.shape.ring(),
                                this.palette.at(0.2 + 0.4 * t), 0.75 * fade(t, 0.3, 0.3) * fade(start, 0.2, 0.3));
                    }
                    strip.draw();
                }
            }
            case EARTH -> {
                shards(16, this.shape.ring() * 1.6, height + 0.6, 40.0);
                dust(10, this.shape.ring() * 1.5);
            }
            case FIRE -> {
                glow(middle, wide * 3.2, this.palette.edge(), 0.5);
                ember(middle, wide);
                for (int i = 0; i < 20; i++) {
                    double period = 11.0 + 6.0 * noise(i, 3);
                    double life = life(period, noise(i, 4));
                    Random random = random(i, period, noise(i, 4));
                    Point out = ball(random);
                    Point way = Point.UP.plus(out, 0.75 * (1.0 - 0.6 * life)).unit();
                    tongue(middle.plus(out, wide * 0.75).plus(Point.UP, wide * life * 0.8), way, wide * (1.4 + 1.3 * random.nextDouble()), wide * 0.36, fade(life, 0.2, 0.45), i, life * 0.4);
                }
                orbits(middle, wide * 1.9, 3);
                embers(Point.UP, height + 1.6, wide * 2.0, 18);
            }
            case WATER -> {
                ember(middle, wide * 1.15);
                glow(middle, wide * 3.0, this.palette.edge(), 0.3);
                orbits(middle, wide * 2.0, 3);
                for (int i = 0; i < 12; i++) {
                    double around = TURN * i / 12.0 + this.time * 0.09;
                    double tilt = noise(i, 6) * TURN;
                    Point at = middle.plus(around(around).times(wide * (1.8 + 0.5 * noise(i, 7)))).plus(Point.UP, Math.sin(around * 2.0 + tilt) * wide);
                    drop(at, Point.UP, 0.05 + 0.04 * noise(i, 8), 0.8);
                }
            }
            case LIGHT -> {
                glow(middle, wide * 4.5, this.palette.edge(), 0.4);
                glow(middle, wide * 2.0, this.palette.body(), 0.9);
                ember(middle, wide * 0.9);
                rays(middle, wide * 4.0, 12);
                orbits(middle, wide * 2.2, 2);
                motes(16, this.shape.ring() * 1.5, height + 1.0);
            }
        }
    }

    private void stream() {
        double reach = this.shape.size() * this.opening;
        double spin = this.shape.spin();
        double way = this.shape.inwards();
        int count = Math.min(40, (int) (16 + 4 * reach));
        for (int i = 0; i < count; i++) {
            double period = 26.0 + 12.0 * noise(i, 3);
            double life = life(period, noise(i, 4));
            Random random = random(i, period, noise(i, 4));
            double start = random.nextDouble() * TURN;
            double lift = random.nextDouble() * 0.6;
            Strip strip = new Strip(14);
            Point head = Point.ZERO;
            for (int k = 0; k <= 14; k++) {
                // The tail lags behind the head
                double t = clamp(life * 1.45 - 0.45 * (1.0 - k / 14.0));
                double far = way == 0.0 ? 0.35 + 0.6 * noise(i, 9) : way > 0.0 ? 1.0 - ease(t) : ease(t);
                double around = start + (way == 0.0 ? 4.5 * t : 1.1 * (1.0 - far)) * (spin == 0.0 ? 0.6 : 2.2 * spin);
                head = around(around).times(reach * far).plus(Point.UP, 0.08 + reach * lift * far * far + (way == 0.0 ? lift * t : 0.0));
                strip.add(head, (0.07 + 0.03 * reach) * k / 14.0 * Math.min(1.0, (14.3 - k) / 3.0), this.palette.at(1.0 - 0.85 * k / 14.0), 0.9 * (k / 14.0) * fade(life, 0.1, 0.2));
            }
            strip.draw();
            if (is(SpellElement.EARTH)) {
                shard(head, 0.07 + 0.05 * noise(i, 8), i, fade(life, 0.1, 0.2));
            } else if (is(SpellElement.FIRE)) {
                tongue(head, Point.UP, 0.35 + 0.25 * noise(i, 8), 0.12, fade(life, 0.1, 0.2), i, 0.1);
            } else {
                spark(head, 0.06, this.palette.heart(), fade(life, 0.1, 0.2));
            }
        }
        glow(Point.UP.times(0.15), this.shape.ring() * 1.4, this.palette.body(), 0.6);
    }

    private void star() {
        Point middle = Point.UP.times(this.shape.size() * this.opening);
        double wide = 0.16 + 0.1 * this.shape.power();
        double beat = 1.0 + 0.12 * Math.sin(this.time * 0.7);
        // Threads from the ring feed the point
        for (int i = 0; i < 8; i++) {
            Point foot = around(TURN * i / 8.0 + this.time * 0.02).times(this.shape.ring());
            Strip strip = new Strip(12);
            for (int k = 0; k <= 12; k++) {
                double t = k / 12.0;
                Point at = foot.times(Math.pow(1.0 - t, 1.6)).plus(Point.UP, middle.y() * t);
                double flow = 0.4 + 0.6 * Math.max(0.0, Math.sin(t * 7.0 - this.time * 0.5 + i));
                strip.add(at, 0.05 * (1.0 - 0.5 * t), this.palette.at(1.0 - t), 0.75 * flow * fade(t, 0.1, 0.05));
            }
            strip.draw();
        }
        glow(middle, wide * 4.5 * beat, this.palette.edge(), 0.45);
        glow(middle, wide * 2.0 * beat, this.palette.body(), 0.95);
        ember(middle, wide * 1.2 * beat);
        rays(middle, wide * 5.0, 10);
        for (int i = 0; i < 16; i++) {
            double t = life(16.0, noise(i, 2));
            Point out = ball(random(i, 16.0, noise(i, 2)));
            spark(middle.plus(out, wide * 7.0 * (1.0 - ease(t))), 0.05, this.palette.at(1.0 - t), fade(t, 0.2, 0.1));
        }
    }

    /** Real rain falls down, whatever the surface: from above a floor, in front of a wall, from under a ceiling. */
    private void rain() {
        Point down = this.shape.aim();
        Point side = sideOf(down);
        Point other = down.cross(side);
        double reach = this.shape.size();
        Point top = rainTop(down, reach);
        double fall = rainFall(down);
        int count = Math.min(110, (int) (18 + 14 * reach));
        for (int i = 0; i < count; i++) {
            double period = 14.0 + 8.0 * noise(i, 3);
            double life = life(period, noise(i, 4));
            Random random = random(i, period, noise(i, 4));
            double around = random.nextDouble() * TURN;
            // Some of it always falls on the seal, however wide the cloud is
            double far = (i % 4 == 0 ? Math.min(reach, this.shape.ring()) : reach) * Math.sqrt(random.nextDouble());
            Point at = top.plus(side, far * Math.cos(around)).plus(other, far * Math.sin(around)).plus(down, fall * life * (0.4 + 0.6 * life));
            double fades = fade(life, 0.1, 0.1) * this.opening;
            if (is(SpellElement.FIRE)) {
                tongue(at, down.times(-1.0), 0.5 + 0.2 * this.shape.power(), 0.12, fades, i, 0.3 * life);
            } else if (is(SpellElement.EARTH)) {
                shard(at, 0.06 + 0.07 * noise(i, 8), i, fades);
            } else {
                drop(at, down, 0.05 + 0.03 * noise(i, 8), fades);
            }
        }
        // The cloud it falls from
        for (int i = 0; i < 6; i++) {
            Point at = top.plus(side, reach * 0.6 * Math.cos(i * 1.05 + this.time * 0.01)).plus(other, reach * 0.6 * Math.sin(i * 1.05 + this.time * 0.01));
            glow(at, 0.5 + 0.55 * reach, this.palette.edge(), 0.3 * this.opening);
        }
    }

    /** Middle of the disc that rain falls from. */
    public static Point rainTop(Point down, double reach) {
        double facing = -down.y();
        Point out = Point.UP.times(reach * (1.0 - Math.abs(facing)));
        return facing < -0.5 ? out : out.plus(down, -RAIN_HEIGHT);
    }

    /** From above a floor, it has as far to go as it was raised; elsewhere the ground is farther. */
    public static double rainFall(Point down) {
        return -down.y() > 0.5 ? RAIN_HEIGHT : 2.0 * RAIN_HEIGHT;
    }

    /** Whether what stands there does so over the ring itself, which it shows by pointing up. */
    static boolean isOnRing(Shape shape) {
        return shape.kind() == Kind.WALL && shape.aim().y() > 0.5;
    }

    /** From the middle of the seal to a wall. */
    static double wallDistance(Shape shape) {
        return isOnRing(shape) ? shape.ring() : shape.ring() + 0.6;
    }

    /** Size of what a shot leaves where it bursts out. */
    public static double shotRadius(double power) {
        return 1.0 + 0.5 * power;
    }

    /** Share of its size that is left of a ball once packed. */
    private double packed() {
        return this.shape.inwards() > 0.0 ? this.shape.inwards() : 1.0;
    }

    private void shot() {
        Point tip = this.shape.aim().times(this.shape.size());
        double wide = shotRadius(this.shape.power()) * packed() * this.opening;
        // Sparks are all that shows on the way
        for (int i = 0; i < 5; i++) {
            double t = life(14.0, i / 5.0);
            spark(tip.times(t), 0.05, this.palette.heart(), 0.8 * fade(t, 0.2, 0.2));
        }
        glow(Point.UP.times(0.12), this.shape.ring() * 1.4, this.palette.body(), 0.5);
        ball(tip, wide);
        glow(tip, wide * 1.4, this.palette.edge(), 0.4);
    }

    /** A volley, over and over: heads first, each with its trail. */
    private void bolts() {
        int count = (int) Math.round(this.shape.inwards());
        Point aim = this.shape.aim();
        Point across = Math.hypot(aim.x(), aim.z()) < 1.0E-3 ? new Point(1.0, 0.0, 0.0) : new Point(-aim.z(), 0.0, aim.x()).unit();
        double length = this.shape.size();
        double flown = Math.min(1.0, (this.time % BOLT_INTERVAL) / (0.45 * BOLT_INTERVAL));
        double fades = flown < 1.0 ? 1.0 : 1.0 - clamp((this.time % BOLT_INTERVAL / BOLT_INTERVAL - 0.45) / 0.2);
        double wide = 0.07 + 0.04 * this.shape.power();
        for (int i = 0; i < count; i++) {
            Point foot = across.times(SpellGeometry.boltLane(i, count, this.shape.ring()));
            Point head = foot.plus(aim, length * flown);
            for (int k = 0; k < 7 && fades > 0.0; k++) {
                double back = Math.min(length * flown, 0.22 * k);
                cube(head.plus(aim, -back), wide * (k == 0 ? 0.6 : 1.1 - 0.13 * k), this.palette.step(0.1 + 0.12 * k), fades * (1.0 - 0.1 * k));
            }
            glow(head, 6.0 * wide, this.palette.edge(), 0.45 * fades);
        }
        glow(Point.UP.times(0.12), this.shape.ring() * 1.4, this.palette.body(), 0.5);
    }

    /** It sways like cloth in the wind. Solid matter is made of blocks: only dust shows there. */
    private void ribbon() {
        if (this.shape.element().isSolid() || this.shape.element() == SpellElement.ICE) {
            dust(10, this.shape.ring() * 1.5);
            return;
        }
        Point aim = this.shape.aim();
        Point across = sideOf(aim);
        Point up = aim.cross(across).unit();
        double length = this.shape.size() * this.opening;
        double wide = 0.12 + 0.1 * this.shape.ring();
        for (int band = -1; band <= 1; band++) {
            Strip strip = new Strip(40);
            for (int k = 0; k <= 40; k++) {
                double t = k / 40.0;
                strip.add(onRibbon(aim, across, up, length, t).plus(across, 0.7 * wide * band), wide, this.palette.at(0.15 + 0.25 * Math.abs(band) + 0.4 * t), 0.85 * fade(t, 0.03, 0.12));
            }
            strip.draw();
        }
        int count = Math.min(70, (int) (10 + 5 * length));
        for (int i = 0; i < count; i++) {
            double life = life(14.0 + 8.0 * noise(i, 3), noise(i, 4));
            Point at = onRibbon(aim, across, up, length, clamp(noise(i, 5) + 0.12 * life)).plus(across, wide * (2.0 * noise(i, 6) - 1.0));
            double fades = fade(life, 0.2, 0.4);
            if (is(SpellElement.FIRE)) {
                tongue(at, Point.UP.plus(aim, 0.6).unit(), 0.3 + 0.35 * noise(i, 7), 0.09, fades, i, 0.4 * life);
            } else if (is(SpellElement.WATER)) {
                drop(at.plus(Point.UP, -0.15 * life), aim, 0.06, fades);
            } else {
                spark(at.plus(Point.UP, 0.25 * life), 0.05, this.palette.heart(), fades);
            }
        }
        for (double d = 0.5; d < length; d++) {
            glow(onRibbon(aim, across, up, length, d / length), 0.9, this.palette.edge(), 0.3);
        }
    }

    private Point onRibbon(Point aim, Point across, Point up, double length, double t) {
        double far = length * t;
        double loose = Math.min(1.0, 0.4 * far);
        return aim.times(far).plus(Point.UP, 0.4).plus(across, 0.28 * loose * Math.sin(far * 0.9 - this.time * 0.16)).plus(up, 0.12 * loose * Math.sin(far * 1.3 - this.time * 0.21));
    }

    /** The element runs over a sphere, inside hoops that turn. */
    private void ball(Point middle, double wide) {
        for (int i = 0; i < 3; i++) {
            Point axis = new Point(Math.sin(i * 2.1 + this.time * 0.03), 0.4 + 0.5 * i, Math.cos(i * 2.1 + this.time * 0.03)).unit();
            hoop(middle, axis, wide, 0.1 + 0.03 * wide, this.palette.body(), 0.5);
        }
        glow(middle, wide * 1.2, this.palette.edge(), 0.3);
        int count = Math.min(80, (int) (16 + 18 * wide));
        for (int i = 0; i < count; i++) {
            double period = 18.0 + 10.0 * noise(i, 3);
            double life = life(period, noise(i, 4));
            Point out = ball(random(i, period, noise(i, 4)));
            out = out.length() < 1.0E-3 ? Point.UP : out.unit();
            Point at = middle.plus(out, wide * (0.65 + 0.35 * life));
            double fades = fade(life, 0.2, 0.3);
            if (is(SpellElement.FIRE)) {
                tongue(at, out.plus(Point.UP, 0.8).unit(), 0.3 + 0.2 * wide, 0.06 + 0.04 * wide, fades, i, 0.3 * life);
            } else if (is(SpellElement.WATER)) {
                drop(at, out, 0.05 + 0.03 * wide, fades);
            } else if (is(SpellElement.EARTH)) {
                shard(at, 0.05 + 0.06 * noise(i, 8), i, fades);
            } else {
                spark(at, 0.05, this.palette.at(0.7 * life), fades);
            }
        }
    }

    /** The element rises along a wall, or runs around its edge when the wall itself is made of blocks. */
    private void wall() {
        double height = this.shape.size() * this.opening;
        double half = this.shape.inwards();
        double far = wallDistance(this.shape);
        Point out = this.shape.aim();
        Point along = new Point(-out.z(), 0.0, out.x());
        double length = half > 0.0 ? 2.0 * half : TURN * far;
        boolean blocks = this.shape.element().isSolid() || this.shape.element() == SpellElement.ICE;
        int count = Math.min(120, (int) ((blocks ? 6.0 : 12.0) * length));
        for (int i = 0; i < count; i++) {
            double period = 16.0 + 12.0 * noise(i, 3);
            double life = life(period, noise(i, 4));
            Random random = random(i, period, noise(i, 4));
            double where = random.nextDouble();
            Point outwards = half > 0.0 ? out : around(TURN * where);
            Point foot = half > 0.0 ? out.times(far).plus(along, half * (2.0 * where - 1.0)) : outwards.times(far);
            double fades = fade(life, 0.15, 0.3);
            if (blocks) {
                cube(foot.plus(outwards, 0.6).plus(Point.UP, 0.1 + 0.4 * life), 0.05 + 0.06 * life, this.palette.step(0.3 + 0.5 * life), 0.5 * fades);
            } else if (is(SpellElement.FIRE)) {
                tongue(foot, Point.UP, height * (0.6 + 0.5 * random.nextDouble()), 0.16, fades, i, 0.35 * life);
            } else if (is(SpellElement.WATER) && isOnRing(this.shape)) {
                double drift = 0.15 * Math.sin(this.time * 0.08 + TURN * noise(i, 5));
                drop(foot.plus(Point.UP, 0.3 + (height - 0.3) * random.nextDouble() + drift), Point.UP, 0.07 + 0.05 * noise(i, 8), fades);
            } else if (is(SpellElement.WATER)) {
                drop(foot.plus(Point.UP, height * (1.0 - life * life)), Point.UP.times(-1.0), 0.09, fades);
            } else if (is(SpellElement.WIND)) {
                Point ahead = half > 0.0 ? along : new Point(-outwards.z(), 0.0, outwards.x());
                Strip strip = new Strip(8);
                for (int k = 0; k <= 8; k++) {
                    strip.add(foot.plus(ahead, 0.18 * k).plus(Point.UP, height * life + 0.05 * k), 0.07 * Math.sin(Math.PI * k / 8.0), this.palette.at(0.2 + 0.07 * k), 0.8 * fades);
                }
                strip.draw();
            } else {
                Point top = foot.plus(Point.UP, height * (0.5 + 0.5 * random.nextDouble()));
                Strip strip = new Strip(6);
                for (int k = 0; k <= 6; k++) {
                    strip.add(foot.plus(top.minus(foot), k / 6.0), 0.05, this.palette.at(0.1 + 0.12 * k), 0.7 * fades * (1.0 - k / 7.0));
                }
                strip.draw();
            }
        }
        for (int i = 0; i < 8 && half == 0.0; i++) {
            glow(around(TURN * i / 8.0).times(far).plus(Point.UP, 0.4 * height), 0.6 * height, this.palette.edge(), 0.2);
        }
        for (int i = 0; i < 4 && half > 0.0; i++) {
            glow(out.times(far).plus(along, half * (i / 1.5 - 1.0)).plus(Point.UP, 0.4 * height), 0.6 * height, this.palette.edge(), 0.25);
        }
    }

    /** What some sigils show besides their form. */
    private void wonders(SpellElement element) {
        switch (element) {
            case SWORD -> blades();
            case WAVES -> {
                double reach = wonderReach();
                for (int i = 0; i < 4; i++) {
                    double t = life(48.0, i / 4.0);
                    double crest = 0.25 + (0.3 + 0.15 * this.shape.power()) * Math.sin(Math.PI * t);
                    hoop(Point.UP.times(crest), Point.UP, 0.2 + reach * t, 0.22, this.palette.at(t), 0.9 * fade(t, 0.15, 0.3));
                    hoop(Point.UP.times(0.5 * crest), Point.UP, 0.35 + reach * t, 0.16, this.palette.edge(), 0.6 * fade(t, 0.15, 0.3));
                }
            }
            case GUIDANCE -> {
                // An arrowhead that keeps running ahead, the way the spell goes
                Point way = new Point(this.shape.aim().x(), 0.0, this.shape.aim().z());
                Point ahead = way.length() < 0.1 ? new Point(0.0, 0.0, -1.0) : way.unit();
                Point side = new Point(-ahead.z(), 0.0, ahead.x());
                for (int i = 0; i < 3; i++) {
                    double t = life(30.0, i / 3.0);
                    Point tip = ahead.times(wonderReach() * t).plus(Point.UP, 0.35);
                    for (int k = 0; k <= 5; k++) {
                        double wing = 0.09 * k * (1.0 + 0.4 * this.shape.power());
                        cube(tip.plus(ahead, -wing).plus(side, wing), 0.06, this.palette.step(0.12 * k), fade(t, 0.1, 0.3));
                        cube(tip.plus(ahead, -wing).plus(side, -wing), 0.06, this.palette.step(0.12 * k), fade(t, 0.1, 0.3));
                    }
                }
            }
            case SHELTER -> {
                // Drops that slide down a dome nobody sees
                double reach = this.shape.size() * this.opening;
                int count = Math.min(60, (int) (16 + 8 * reach));
                for (int i = 0; i < count; i++) {
                    double period = 22.0 + 12.0 * noise(i, 3);
                    double life = life(period, noise(i, 4));
                    double around = random(i, period, noise(i, 4)).nextDouble() * TURN;
                    double slope = 0.25 * TURN * ease(life);
                    Point out = around(around);
                    drop(out.times(reach * Math.sin(slope)).plus(Point.UP, 0.1 + SHELTER_HEIGHT * Math.cos(slope)),
                            out.times(Math.cos(slope)).plus(Point.UP, -Math.sin(slope)), 0.04 + 0.03 * noise(i, 8), 0.8 * fade(life, 0.15, 0.1));
                }
                hoop(Point.UP.times(0.04), Point.UP, reach, 0.12, this.palette.edge(), 0.5 * this.opening);
            }
            case CALLING -> {
                for (int i = 0; i < 4; i++) {
                    double t = life(40.0, i / 4.0);
                    hoop(Point.UP.times(0.3 + 0.8 * t), Point.UP, this.shape.ring() * (0.3 + 2.4 * ease(t)), 0.14, this.palette.at(t), 0.8 * fade(t, 0.1, 0.5));
                }
            }
            case DOORWAY -> {
                // A whirlpool as wide as the ring, sinking in its middle
                double ring = this.shape.ring() * this.opening;
                for (int i = 0; i < 7; i++) {
                    Strip strip = new Strip(16);
                    for (int k = 0; k <= 16; k++) {
                        double t = k / 16.0;
                        strip.add(around(TURN * i / 7.0 + 2.6 * t - this.time * 0.08).times(ring * (1.0 - 0.95 * t)).plus(Point.UP, 0.1 + 0.25 * (1.0 - t)),
                                0.05 + 0.05 * ring, this.palette.at(1.0 - 0.9 * t), 0.85 * fade(t, 0.1, 0.05));
                    }
                    strip.draw();
                }
                glow(Point.UP.times(0.15), ring * 0.9, this.palette.heart(), 0.7);
            }
            default -> {
            }
        }
    }

    private double wonderReach() {
        return switch (this.shape.kind()) {
            case SPREAD, STREAM, BALL, RAIN -> this.shape.size();
            default -> 1.0 + this.shape.ring();
        } * this.opening;
    }

    /** Swords going round, points down, over the seal. */
    private void blades() {
        int count = Math.min(8, 3 + (int) this.shape.power());
        double blade = 0.7 + 0.25 * this.shape.power();
        double high = this.shape.kind() == Kind.ORB || this.shape.kind() == Kind.STAR ? this.shape.size() * this.opening : 0.4;
        for (int i = 0; i < count; i++) {
            Point out = around(TURN * i / count + this.time * 0.09);
            Point across = new Point(-out.z(), 0.0, out.x());
            Point tip = out.times(this.shape.ring() * 0.9 + 0.2).plus(Point.UP, high + 0.08 * Math.sin(this.time * 0.15 + i));
            for (double d = 0.0; d < blade; d += PIXEL) {
                cube(tip.plus(Point.UP, d * this.opening), d < 0.1 ? 0.035 : 0.06, this.palette.step(0.1 + 0.4 * d / blade), 1.0);
            }
            Point guard = tip.plus(Point.UP, blade * this.opening);
            for (int k = -2; k <= 2; k++) {
                cube(guard.plus(across, k * 2.0 * PIXEL), 0.06, this.palette.step(0.9), 1.0);
            }
            cube(guard.plus(Point.UP, 0.12), 0.045, this.palette.step(1.0), 1.0);
            cube(guard.plus(Point.UP, 0.22), 0.045, this.palette.step(1.0), 1.0);
        }
    }

    /** The drawing itself comes off the surface, leaning back so that it can be seen from above as well as from the front. */
    private void figure(SpellElement element) {
        SymbolShapes.Pixels art = SymbolShapes.versions(element.symbolId()).getFirst();
        double cell = PIXEL * Math.clamp(Math.round(1.0 + 0.5 * this.shape.power()), 1, 5);
        double lean = Math.sqrt(0.5);
        Point up = new Point(0.0, lean, -lean);
        Point front = new Point(0.0, lean, lean);
        double tall = art.height() * cell;
        double high = switch (this.shape.kind()) {
            case ORB, STAR -> this.shape.size();
            case BALL -> this.shape.size() - 0.5 * tall * lean;
            default -> 0.5;
        };
        Point foot = Point.UP.times((high + 0.06 * Math.sin(this.time * 0.1)) * this.opening);
        for (int v = 0; v < art.height(); v++) {
            for (int u = 0; u < art.width(); u++) {
                if (!art.isSet(u, v)) {
                    continue;
                }
                double across = u + 0.5 - art.width() / 2.0;
                double beat = 0.3 * Math.sin(this.time * 0.12 + 0.35 * across);
                Point at = foot.plus(up, (art.height() - v - 0.5) * cell).plus(new Point(across * cell, 0.0, tall * lean * 0.5)).plus(front, beat * cell);
                cube(at, 0.5 * cell, this.palette.step(0.15 + 0.55 * v / art.height() + 0.08 * noise(u * 31 + v, (int) (this.time / 6.0))), this.opening);
            }
        }
        glow(foot.plus(Point.UP, 0.5 * tall * lean), 0.7 * tall, this.palette.edge(), 0.3);
    }

    /** Soft lumps that swell and thin out, wherever the element goes. */
    private void puffs() {
        double size = this.shape.size() * this.opening;
        boolean along = this.shape.kind() == Kind.JET;
        double wide = switch (this.shape.kind()) {
            case SPREAD, HALO, STREAM, RAIN, BALL -> size * 0.8;
            case SHOT -> shotRadius(this.shape.power()) * packed();
            default -> this.shape.ring() * 0.8;
        };
        Point middle = switch (this.shape.kind()) {
            case STAR, BALL -> Point.UP.times(size);
            case ORB, SHOT -> this.shape.aim().times(size);
            case RAIN -> rainTop(this.shape.aim(), this.shape.size());
            default -> Point.UP.times(0.2);
        };
        int count = Math.min(60, (int) (14 + 8 * (along ? size : wide)));
        for (int i = 0; i < count; i++) {
            double period = 34.0 + 20.0 * noise(i, 81);
            double life = life(period, noise(i, 82));
            Random random = random(i + 1100, period, noise(i, 82));
            Point at = middle.plus(ball(random), wide * (0.5 + 0.5 * life)).plus(Point.UP, 0.5 * life);
            if (along) {
                at = at.plus(this.shape.aim(), size * life);
            }
            if (at.y() > 0.05 || this.shape.kind() == Kind.RAIN) {
                cube(at, 0.1 + 0.16 * life + 0.03 * wide, this.palette.step(random.nextDouble() * 0.8), 0.32 * fade(life, 0.2, 0.5));
            }
        }
    }

    /** Streaks going round what whirls. */
    private void eddies() {
        if (this.shape.kind() == Kind.JET) {
            coils();
            return;
        }
        double wide = switch (this.shape.kind()) {
            case SPREAD, HALO, RAIN, BALL -> this.shape.size() * this.opening;
            default -> this.shape.ring() * 1.6;
        };
        for (int i = 0; i < 6; i++) {
            whirl(wide, 0.25 + 0.3 * i, TURN * i / 6.0, 0.3 * this.shape.spin(), 2.2, 0.07 + 0.02 * wide);
        }
    }

    /** The same around a jet, whichever way it goes. */
    private void coils() {
        Point aim = this.shape.aim();
        Point side = sideOf(aim);
        Point other = aim.cross(side);
        double length = this.shape.size() * this.opening;
        double wide = this.shape.ring() * 1.4;
        double turns = Math.max(TURN, 0.9 * length / Math.max(0.5, wide));
        for (int i = 0; i < 3; i++) {
            Strip strip = new Strip(48);
            for (int k = 0; k <= 48; k++) {
                double t = k / 48.0;
                double around = this.shape.spin() * (TURN * i / 3.0 + turns * t - 0.45 * this.time);
                double far = wide * (0.7 + 0.3 * t);
                Point at = aim.times(0.1 + length * t).plus(side, far * Math.cos(around)).plus(other, far * Math.sin(around));
                strip.add(at, (0.12 + 0.05 * wide) * (0.3 + 0.7 * Math.sin(Math.PI * t)), this.palette.at(0.2 + 0.6 * t), 0.9 * fade(t, 0.1, 0.3));
                if (k % 4 == 2) {
                    cube(at, (0.05 + 0.04 * wide) * (1.0 - 0.4 * t), this.palette.step(0.1 + 0.6 * t), fade(t, 0.1, 0.3));
                }
            }
            strip.draw();
        }
    }

    private void burst() {
        double t = this.time / BURST_TICKS;
        if (t >= 1.0) {
            return;
        }
        double reach = this.shape.size();
        double fades = (1.0 - t) * (1.0 - t);
        double out = 1.0 - Math.pow(1.0 - t, 3.0);
        for (int i = 0; i < 3; i++) {
            hoop(Point.UP.times(0.05 + 0.25 * i * out), Point.UP, reach * out * (1.0 - 0.22 * i), 0.1 + 0.05 * reach, i == 0 ? this.palette.heart() : this.palette.body(), fades);
        }
        glow(Point.UP.times(0.2), reach * (0.4 + 0.4 * out), this.palette.body(), 0.6 * fades * fades);
        for (int i = 0; i < 28; i++) {
            Point way = around(TURN * (i + noise(i, 1)) / 28.0).plus(Point.UP, 0.2 + 1.3 * noise(i, 2)).unit();
            double near = reach * out * 0.6;
            Strip strip = new Strip(4);
            for (int k = 0; k <= 4; k++) {
                strip.add(way.times(near + reach * 0.45 * (1.0 - t) * k / 4.0), 0.07 * (1.0 - k / 4.0) + 0.01, this.palette.at(k / 5.0), fades);
            }
            strip.draw();
        }
        if (is(SpellElement.EARTH)) {
            for (int i = 0; i < 26; i++) {
                Point way = around(noise(i, 3) * TURN).times(0.4 + noise(i, 4)).plus(Point.UP, 1.0 + noise(i, 5));
                Point at = way.times(reach * 0.55 * out).plus(Point.UP, -2.2 * t * t);
                shard(at, 0.07 + 0.09 * noise(i, 6), i, 1.0 - t);
            }
        }
    }

    // ------------------------------------------------------------------ pieces

    /** A flame: wide near its foot, pointed and wavering at its tip. {@code cold} 0..1 shifts it towards the tail colors. */
    private void tongue(Point foot, Point way, double height, double width, double alpha, int seed, double cold) {
        Point side = sideOf(way);
        Point other = way.cross(side);
        double phase = noise(seed, 11) * TURN;
        // Cubes piled up along the flame, each with a smaller and cooler one at its side
        double at = 0.0;
        for (int k = 0; at < 1.0; k++) {
            double t = at;
            double wide = width * Math.pow(Math.sin(Math.PI * Math.pow(0.1 + 0.9 * t, 0.6)), 0.8) * Math.sqrt(clamp(alpha));
            double sway = height * 0.16 * t * t;
            Point middle = foot.plus(way, height * t)
                    .plus(side, sway * Math.sin(this.time * 0.45 + phase - t * 4.0))
                    .plus(other, sway * Math.cos(this.time * 0.37 + phase * 1.7 - t * 3.0));
            cube(middle, wide, this.palette.step(0.75 * cold + 0.62 * t), alpha);
            double turn = phase + k * 2.4 + Math.floor(this.time / 4.0) * 0.8;
            cube(middle.plus(side, wide * Math.cos(turn)).plus(other, wide * Math.sin(turn)).plus(way, wide * 0.5), wide * 0.6, this.palette.step(0.75 * cold + 0.2 + 0.68 * t), alpha);
            at += Math.max(0.08, 1.7 * wide / height);
        }
    }

    /** Glowing specks carried up by the heat. */
    private void embers(Point way, double height, double wide, int count) {
        Point side = sideOf(way);
        Point other = way.cross(side);
        for (int i = 0; i < count; i++) {
            double period = 24.0 + 22.0 * noise(i, 21);
            double life = life(period, noise(i, 22));
            Random random = random(i + 500, period, noise(i, 22));
            double around = random.nextDouble() * TURN + life * 2.0;
            double far = wide * (0.3 + random.nextDouble()) * (0.7 + 0.8 * life);
            Point at = way.times(height * 1.15 * life * (0.5 + 0.5 * random.nextDouble()))
                    .plus(side, far * Math.cos(around) + 0.12 * Math.sin(this.time * 0.3 + i))
                    .plus(other, far * Math.sin(around));
            spark(at, 0.025 + 0.035 * random.nextDouble(), this.palette.at(0.15 + 0.7 * life), fade(life, 0.1, 0.5));
        }
    }

    /** Specks hanging in the air and drifting upwards. */
    private void motes(int count, double wide, double height) {
        for (int i = 0; i < count; i++) {
            double period = 50.0 + 40.0 * noise(i, 31);
            double life = life(period, noise(i, 32));
            Random random = random(i + 900, period, noise(i, 32));
            Point at = around(random.nextDouble() * TURN + 0.4 * life).times(wide * Math.sqrt(random.nextDouble())).plus(Point.UP, 0.1 + height * life);
            double twinkle = 0.6 + 0.4 * Math.sin(this.time * 0.5 + i * 2.4);
            spark(at, 0.03 + 0.03 * random.nextDouble(), this.palette.at(0.4 * random.nextDouble()), twinkle * fade(life, 0.2, 0.3));
        }
    }

    private void whirl(double reach, double level, double start, double speed, double sweep, double width) {
        Strip strip = new Strip(20);
        for (int k = 0; k <= 20; k++) {
            double t = k / 20.0;
            // Clockwise on the drawing if speed is above 0, as what it carries; the outer end lags behind
            Point at = around(start + this.time * speed - Math.signum(speed) * sweep * t).times(reach * (0.15 + 0.85 * t)).plus(Point.UP, level + 0.12 * Math.sin(t * 5.0 + this.time * 0.2));
            strip.add(at, width * Math.sin(Math.PI * t), this.palette.at(0.2 + 0.6 * t), 0.7 * fade(t, 0.25, 0.4));
        }
        strip.draw();
    }

    private void orbits(Point middle, double radius, int count) {
        for (int i = 0; i < count; i++) {
            Point axis = new Point(Math.sin(i * 2.1 + 0.5), 1.2, Math.cos(i * 2.1 + 0.5)).unit();
            Point side = sideOf(axis);
            Point other = axis.cross(side);
            Strip strip = new Strip(20);
            for (int k = 0; k <= 20; k++) {
                double t = k / 20.0;
                double around = this.time * 0.22 + i * 2.0 + t * 3.6;
                strip.add(middle.plus(side, radius * Math.cos(around)).plus(other, radius * Math.sin(around)), 0.05 * t + 0.01, this.palette.at(1.0 - 0.8 * t), 0.85 * t);
            }
            strip.draw();
        }
    }

    private void rays(Point middle, double length, int count) {
        for (int i = 0; i < count; i++) {
            double tilt = Math.acos(1.0 - 2.0 * (i + 0.5) / count);
            double around = i * 2.4 + this.time * 0.03;
            Point way = around(around).times(Math.sin(tilt)).plus(Point.UP, Math.cos(tilt));
            double beat = 0.5 + 0.5 * Math.sin(this.time * 0.21 + i * 1.3);
            ray(middle, way, length * (0.6 + 0.4 * beat), 0.05 + 0.03 * length, 0.55 * (0.4 + 0.6 * beat));
        }
    }

    private void ray(Point from, Point way, double length, double width, double alpha) {
        Strip strip = new Strip(5);
        for (int k = 0; k <= 5; k++) {
            double t = k / 5.0;
            strip.add(from.plus(way, length * t), width * (0.25 + 0.75 * t), this.palette.at(0.2 + 0.6 * t), alpha * (1.0 - t));
        }
        strip.draw();
    }

    private void ripples(double reach) {
        for (int i = 0; i < 3; i++) {
            double t = life(26.0, i / 3.0 + 0.15);
            hoop(Point.UP.times(0.06), Point.UP, reach * t, 0.05, this.palette.heart(), 0.7 * (1.0 - t));
        }
    }

    /** Bits of rock thrown up around the seal, falling back. */
    private void shards(int count, double wide, double height, double pace) {
        for (int i = 0; i < count; i++) {
            double period = pace * (0.8 + 0.5 * noise(i, 41));
            double life = life(period, noise(i, 42));
            Random random = random(i + 300, period, noise(i, 42));
            double high = height * (0.4 + 0.6 * random.nextDouble());
            Point at = around(random.nextDouble() * TURN).times(wide * (0.45 + 0.55 * random.nextDouble()) * (0.75 + 0.35 * life))
                    .plus(Point.UP, 4.0 * high * life * (1.0 - life) * this.opening + 0.05);
            shard(at, 0.05 + 0.09 * random.nextDouble(), i, fade(life, 0.05, 0.1));
        }
    }

    private void dust(int count, double wide) {
        for (int i = 0; i < count; i++) {
            double period = 30.0 + 12.0 * noise(i, 51);
            double t = life(period, noise(i, 52));
            Random random = random(i + 700, period, noise(i, 52));
            Point at = around(random.nextDouble() * TURN).times(wide * (0.5 + 0.7 * t)).plus(Point.UP, 0.15 + 0.35 * t);
            cube(at, 0.07 + 0.1 * t, mix(this.palette.heart(), 0xCDBFA8, 0.5), 0.2 * fade(t, 0.2, 0.6));
        }
    }

    private void shard(Point at, double size, int seed, double alpha) {
        cube(at, size, this.palette.step(0.2 + 0.6 * noise(seed, 62)), alpha);
    }

    /** Snapped to the pixel grid; only the faces turned to the camera are needed. */
    private void cube(Point at, double half, int color, double alpha) {
        double side = Math.round(2.0 * half / PIXEL) * PIXEL;
        if (side <= 0.0 || alpha < 0.06 || !this.canvas.reaches(at)) {
            return;
        }
        double h = side / 2.0;
        at = this.canvas.carried(at);
        Point m = new Point(snap(at.x() - h) + h, snap(at.y() - h) + h, snap(at.z() - h) + h);
        Point eye = this.camera.minus(m);
        double opaque = opacity() * Math.min(1.0, alpha * 3.0);
        if (Math.abs(eye.x()) > h) {
            double x = Math.copySign(h, eye.x());
            face(m, new Point(x, h, h), new Point(x, -h, h), new Point(x, -h, -h), new Point(x, h, -h), argb(mix(color, this.palette.edge(), 0.22), opaque));
        }
        if (Math.abs(eye.y()) > h) {
            double y = Math.copySign(h, eye.y());
            face(m, new Point(h, y, h), new Point(-h, y, h), new Point(-h, y, -h), new Point(h, y, -h), argb(mix(color, this.palette.heart(), 0.3), opaque));
        }
        if (Math.abs(eye.z()) > h) {
            double z = Math.copySign(h, eye.z());
            face(m, new Point(h, h, z), new Point(-h, h, z), new Point(-h, -h, z), new Point(h, -h, z), argb(color, opaque));
        }
    }

    private void face(Point m, Point a, Point b, Point c, Point d, int argb) {
        this.canvas.quad(m.plus(a), argb, m.plus(b), argb, m.plus(c), argb, m.plus(d), argb, false);
    }

    private static double snap(double value) {
        return Math.round(value / PIXEL) * PIXEL;
    }

    /** Ball of cubes whose surface keeps crumbling and growing back. */
    private void ember(Point middle, double radius) {
        double cell = Math.max(2.0, Math.round(radius * 0.42 / PIXEL)) * PIXEL;
        int reach = (int) Math.ceil(radius / cell) + 1;
        int beat = (int) Math.floor(this.time / 3.0);
        for (int x = -reach; x <= reach; x++) {
            for (int y = -reach; y <= reach; y++) {
                for (int z = -reach; z <= reach; z++) {
                    double distance = Math.sqrt(x * x + y * y + z * z) * cell / radius;
                    int seed = (x * 31 + y) * 31 + z;
                    double rough = 1.0 + 0.3 * (noise(seed, beat) - 0.5);
                    // The inside cannot be seen
                    if (distance <= rough && distance > 0.45) {
                        cube(middle.plus(new Point(x * cell, y * cell, z * cell)), cell / 2.0,
                                this.palette.step(0.1 + 0.5 * noise(seed, beat + 7) * distance + 0.12 * y / reach), 1.0);
                    }
                }
            }
        }
    }

    private void drop(Point at, Point way, double size, double alpha) {
        cube(at, size, this.palette.step(0.3), alpha);
        cube(at.plus(way, -1.6 * size), size * 0.6, this.palette.step(0.6), alpha);
    }

    private void spark(Point at, double size, int color, double alpha) {
        cube(at, Math.max(size, PIXEL / 2.0), color, alpha);
    }

    /**
     * Brings what is behind the surface in front of it, along the line of sight: it looks the same from the camera,
     * but the surface does not cut through it.
     */
    private Point uncovered(Point at) {
        if (at.y() >= CLEARANCE || this.camera.y() <= CLEARANCE) {
            return at;
        }
        return at.plus(this.camera.minus(at), (CLEARANCE - at.y()) / (this.camera.y() - at.y()));
    }

    /** Soft halo facing the camera. */
    private void glow(Point at, double radius, int color, double alpha) {
        if (!this.canvas.reaches(at)) {
            return;
        }
        Point toCamera = this.camera.minus(at).unit();
        Point right = sideOf(toCamera);
        Point up = toCamera.cross(right);
        int center = argb(color, alpha * 0.6);
        int middle = argb(color, alpha * 0.25);
        int edge = argb(color, 0.0);
        int sides = 12;
        for (int i = 0; i < sides; i++) {
            Point a = right.times(Math.cos(TURN * i / sides)).plus(up, Math.sin(TURN * i / sides));
            Point b = right.times(Math.cos(TURN * (i + 1) / sides)).plus(up, Math.sin(TURN * (i + 1) / sides));
            Point heart = uncovered(at);
            Point innerA = uncovered(at.plus(a, radius * 0.45));
            Point innerB = uncovered(at.plus(b, radius * 0.45));
            this.canvas.quad(heart, center, innerA, middle, innerB, middle, heart, center, true);
            this.canvas.quad(innerA, middle, uncovered(at.plus(a, radius)), edge, uncovered(at.plus(b, radius)), edge, innerB, middle, true);
        }
    }

    /** Circle of cubes around an axis, slowly turning. */
    private void hoop(Point middle, Point axis, double radius, double width, int color, double alpha) {
        if (radius <= 0.0 || alpha <= 0.0) {
            return;
        }
        Point side = sideOf(axis);
        Point other = axis.cross(side);
        double half = Math.max(PIXEL / 2.0, 0.28 * width * Math.sqrt(clamp(alpha)));
        int count = Math.clamp((int) (TURN * radius / (2.6 * half)), 8, 110);
        for (int i = 0; i < count; i++) {
            double angle = TURN * i / count + this.time * 0.01;
            double far = radius + width * 0.5 * (noise(i, 71) - 0.5);
            cube(middle.plus(side, far * Math.cos(angle)).plus(other, far * Math.sin(angle)), half * (0.7 + 0.6 * noise(i, 72)), i % 3 == 0 ? mix(color, this.palette.edge(), 0.4) : color, alpha);
        }
    }

    /** Glow of the drawn ring, brightest on its line. */
    private void ink(Point middle, Point axis, double radius, double width, int color, double alpha) {
        Point side = sideOf(axis);
        Point other = axis.cross(side);
        int sides = Math.clamp((int) (18 + 10 * radius), 20, 72);
        int bright = argb(color, alpha);
        int none = argb(color, 0.0);
        double inner = Math.max(0.0, radius - width);
        double outer = radius + width;
        Point before = side;
        for (int i = 1; i <= sides; i++) {
            Point next = side.times(Math.cos(TURN * i / sides)).plus(other, Math.sin(TURN * i / sides));
            this.canvas.quad(middle.plus(before, inner), none, middle.plus(before, radius), bright, middle.plus(next, radius), bright, middle.plus(next, inner), none, true);
            this.canvas.quad(middle.plus(before, radius), bright, middle.plus(before, outer), none, middle.plus(next, outer), none, middle.plus(next, radius), bright, true);
            before = next;
        }
    }

    /** Row of cubes along a curve. */
    private final class Strip {
        private final Point[] points;
        private final double[] widths;
        private final int[] colors;
        private final double[] alphas;
        private int size;

        private Strip(int segments) {
            this.points = new Point[segments + 1];
            this.widths = new double[segments + 1];
            this.colors = new int[segments + 1];
            this.alphas = new double[segments + 1];
        }

        private void add(Point at, double width, int color, double alpha) {
            this.points[this.size] = at;
            this.widths[this.size] = width;
            this.colors[this.size] = color;
            this.alphas[this.size++] = alpha;
        }

        private void draw() {
            for (int i = 1; i < this.size; i++) {
                double thick = Math.max(PIXEL, this.widths[i - 1] + this.widths[i]);
                Point along = this.points[i].minus(this.points[i - 1]);
                int steps = Math.clamp((int) Math.ceil(along.length() / thick), 1, 12);
                for (int k = 0; k < steps; k++) {
                    double t = (k + 0.5) / steps;
                    double alpha = this.alphas[i - 1] + (this.alphas[i] - this.alphas[i - 1]) * t;
                    double wide = this.widths[i - 1] + (this.widths[i] - this.widths[i - 1]) * t;
                    cube(this.points[i - 1].plus(along, t), wide * Math.sqrt(clamp(alpha)), this.colors[i], alpha);
                }
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private int argb(int rgb, double alpha) {
        return (int) Math.round(255.0 * clamp(alpha * this.strength)) << 24 | rgb & 0xFFFFFF;
    }

    /** Progress 0..1 of something that starts again every {@code period} ticks. */
    private double life(double period, double offset) {
        double turns = this.time / period + offset;
        return turns - Math.floor(turns);
    }

    /** Different each time the thing starts again, but the same all along its life. */
    private Random random(int seed, double period, double offset) {
        Random random = new Random(seed * 7919L + (long) Math.floor(this.time / period + offset) * 104729L);
        random.nextInt();
        return random;
    }

    private static double noise(int seed, int salt) {
        long h = seed * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static Point around(double angle) {
        return new Point(Math.cos(angle), 0.0, Math.sin(angle));
    }

    private static Point ball(Random random) {
        double y = random.nextDouble() * 2.0 - 1.0;
        return around(random.nextDouble() * TURN).times(Math.sqrt(1.0 - y * y)).plus(Point.UP, y);
    }

    /** Some unit vector at right angles. */
    static Point sideOf(Point way) {
        return way.cross(Math.abs(way.y()) < 0.9 ? Point.UP : new Point(1.0, 0.0, 0.0)).unit();
    }

    private static double fade(double t, double in, double out) {
        return clamp(t / in) * clamp((1.0 - t) / out);
    }

    private static double ease(double t) {
        double x = clamp(t);
        return x * x * (3.0 - 2.0 * x);
    }

    private static double clamp(double t) {
        return Math.clamp(t, 0.0, 1.0);
    }

    private static int mix(int from, int to, double t) {
        int r = (int) Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * t);
        int g = (int) Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * t);
        int b = (int) Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return r << 16 | g << 8 | b;
    }
}
