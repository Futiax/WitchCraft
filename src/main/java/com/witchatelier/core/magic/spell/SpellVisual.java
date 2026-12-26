package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolShapes;
import java.util.Random;
import org.jspecify.annotations.Nullable;

public final class SpellVisual {
    public static final double BURST_TICKS = 22.0;
    public static final double OPENING_TICKS = 8.0;
    public static final double CLOSING_TICKS = 12.0;
    public static final int BOLT_INTERVAL = 20;
    private static final double TURN = Math.PI * 2;
    private static final double PIXEL = 0.0625;
    private static final double CLEARANCE = 0.03;
    public static final double RAIN_HEIGHT = 4.0;
    private static final SpellVisual.Palette FIRE = new SpellVisual.Palette(16775632, 16761402, 16741401, 13183500);
    private static final SpellVisual.Palette WATER = new SpellVisual.Palette(15137535, 7326709, 2917342, 1461416);
    private static final SpellVisual.Palette WIND = new SpellVisual.Palette(16777215, 14546414, 10869199, 7317928);
    private static final SpellVisual.Palette EARTH = new SpellVisual.Palette(14267002, 11107403, 8017458, 5125664);
    private static final SpellVisual.Palette LIGHT = new SpellVisual.Palette(16777215, 16774072, 16766822, 15178283);
    private static final SpellVisual.Palette ICE = new SpellVisual.Palette(16777215, 14218495, 10148085, 6201302);
    private static final SpellVisual.Palette LIGHTNING = new SpellVisual.Palette(16777215, 14933247, 10783743, 5980112);
    private static final SpellVisual.Palette PURIFICATION = new SpellVisual.Palette(16777215, 15007721, 10940608, 5815950);
    private static final SpellVisual.Palette AIR = new SpellVisual.Palette(16777215, 15136767, 12182261, 8829142);
    private static final SpellVisual.Palette UPDRAFT = new SpellVisual.Palette(16777215, 14942192, 11070408, 6863258);
    private static final SpellVisual.Palette WHIRLWIND = new SpellVisual.Palette(16056317, 13035236, 9289668, 5668754);
    private static final SpellVisual.Palette SAND = new SpellVisual.Palette(16774872, 15456674, 13875320, 11110992);
    private static final SpellVisual.Palette SMOKE = new SpellVisual.Palette(10724264, 8092546, 5592412, 3421242);
    private static final SpellVisual.Palette FLICKER = new SpellVisual.Palette(16776168, 16770458, 16758861, 13199902);
    private static final SpellVisual.Palette CLOUD = new SpellVisual.Palette(16777215, 16120060, 14477040, 11846612);
    private static final SpellVisual.Palette STEEL = new SpellVisual.Palette(16777215, 14870770, 11122124, 6714255);
    private static final SpellVisual.Palette SWELL = new SpellVisual.Palette(15925247, 12446702, 7652306, 3967654);
    private static final SpellVisual.Palette GUIDE = new SpellVisual.Palette(16777215, 14676991, 9425151, 4161504);
    private static final SpellVisual.Palette CALL = new SpellVisual.Palette(16777215, 16770032, 16754380, 13195923);
    private static final SpellVisual.Palette GLASS = new SpellVisual.Palette(16777215, 14546687, 10476786, 6005705);
    private static final SpellVisual.Palette DOOR = new SpellVisual.Palette(16777215, 15326207, 11834357, 6176696);
    private static final SpellVisual.Palette PAST = new SpellVisual.Palette(16774876, 15257492, 11899478, 8018995);
    private static final SpellVisual.Palette CHOICE = new SpellVisual.Palette(16777215, 15794130, 12906100, 7972922);
    private static final SpellVisual.Palette PETAL = new SpellVisual.Palette(16777215, 16767462, 16752059, 13063295);
    private static final SpellVisual.Palette WATER_PETAL = new SpellVisual.Palette(16777215, 13824511, 8833266, 4225476);
    private static final SpellVisual.Palette GOLDEN = new SpellVisual.Palette(16777215, 16773296, 16764764, 13666850);
    private static final SpellVisual.Palette BARE = new SpellVisual.Palette(16777215, 14476543, 11122928, 7240644);
    private final SpellVisual.Shape shape;
    private final double time;
    private final SpellVisual.Point camera;
    private final SpellVisual.Canvas canvas;
    private final SpellVisual.Palette palette;
    private final @Nullable SpellElement kin;
    private final double strength;
    private final double opening;

    private SpellVisual(SpellVisual.Shape shape, double time, double strength, int ground, SpellVisual.Point camera, SpellVisual.Canvas canvas) {
        this.shape = shape;
        this.time = time;
        this.strength = shape.element() == SpellElement.FLICKER ? strength * (0.35 + 0.65 * noise((int)(time / 3.0), 91)) : strength;
        this.camera = camera;
        this.canvas = canvas;
        this.opening = ease(time / 8.0);
        SpellVisual.Palette var10001;
        if (shape.element() == null) {
            var10001 = BARE;
        } else {
            switch (shape.element()) {
                case FIRE:
                    var10001 = FIRE;
                    break;
                case WATER:
                    var10001 = WATER;
                    break;
                case WIND:
                    var10001 = WIND;
                    break;
                case EARTH:
                    var10001 = ground < 0 ? EARTH : new SpellVisual.Palette(mix(ground, 16777215, 0.35), ground, mix(ground, 0, 0.2), mix(ground, 0, 0.45));
                    break;
                case LIGHT:
                    var10001 = LIGHT;
                    break;
                case ICE:
                    var10001 = ICE;
                    break;
                case LIGHTNING:
                    var10001 = LIGHTNING;
                    break;
                case PURIFICATION:
                    var10001 = PURIFICATION;
                    break;
                case AIR:
                    var10001 = AIR;
                    break;
                case UPDRAFT:
                    var10001 = UPDRAFT;
                    break;
                case WHIRLWIND:
                    var10001 = WHIRLWIND;
                    break;
                case SAND:
                    var10001 = SAND;
                    break;
                case SMOKE:
                    var10001 = SMOKE;
                    break;
                case FLICKER:
                    var10001 = FLICKER;
                    break;
                case CLOUD:
                    var10001 = CLOUD;
                    break;
                case SWORD:
                    var10001 = STEEL;
                    break;
                case WAVES:
                    var10001 = SWELL;
                    break;
                case GUIDANCE:
                    var10001 = GUIDE;
                    break;
                case CALLING:
                    var10001 = CALL;
                    break;
                case BRIDGE:
                    var10001 = GLASS;
                    break;
                case DOORWAY:
                    var10001 = DOOR;
                    break;
                case REPETITION:
                    var10001 = PAST;
                    break;
                case SELECTION:
                    var10001 = CHOICE;
                    break;
                case FLOWER:
                    var10001 = PETAL;
                    break;
                case WATER_DRAGON_FLOWER:
                case WATER_ROSE:
                    var10001 = WATER_PETAL;
                    break;
                case LIGHT_FLOWER:
                    var10001 = GOLDEN;
                    break;
                default:
                    throw new MatchException(null, null);
            }
        }

        this.palette = var10001;
        this.kin = shape.element() == null ? null : shape.element().kin();
    }

    public static void draw(SpellVisual.Shape shape, double time, double strength, int ground, SpellVisual.Point camera, SpellVisual.Canvas canvas) {
        if (!(strength <= 0.0) && !(time < 0.0)) {
            SpellVisual visual = new SpellVisual(shape, time, Math.min(1.0, strength), ground, camera, canvas);
            visual.seal();
            switch (shape.kind()) {
                case JET:
                    visual.jet();
                    break;
                case SPREAD:
                    if (shape.element() == null
                        || !shape.element().isFigure() && shape.element() != SpellElement.WAVES && shape.element() != SpellElement.DOORWAY) {
                        visual.spread();
                    }
                    break;
                case HALO:
                    visual.halo();
                    break;
                case ORB:
                    if (shape.element() == null || !shape.element().isFigure()) {
                        visual.orb();
                    }
                    break;
                case STREAM:
                    visual.stream();
                    break;
                case STAR:
                    visual.star();
                    break;
                case RAIN:
                    visual.rain();
                    break;
                case BALL:
                    visual.ball(SpellVisual.Point.UP.times(shape.size()), shape.size() * visual.opening);
                    break;
                case SHOT:
                    visual.shot();
                    break;
                case WALL:
                    visual.wall();
                    break;
                case BOLTS:
                    visual.bolts();
                    break;
                case RIBBON:
                    visual.ribbon();
                    break;
                case BURST:
                    visual.burst();
            }

            if (shape.element() != null && shape.kind() != SpellVisual.Kind.BURST) {
                visual.wonders(shape.element());
            }

            if (shape.element() == SpellElement.SMOKE || shape.element() == SpellElement.CLOUD) {
                visual.puffs();
            }

            if (shape.spin() != 0.0 && shape.kind() != SpellVisual.Kind.STREAM && shape.kind() != SpellVisual.Kind.BURST) {
                visual.eddies();
            }
        }
    }

    private boolean is(SpellElement element) {
        return this.kin == element;
    }

    private double opacity() {
        return this.is(SpellElement.WIND) ? 0.6 : (this.is(SpellElement.WATER) ? 0.8 : 0.94);
    }

    private void seal() {
        double ring = this.shape.ring();
        double pulse = 0.75 + 0.25 * Math.sin(this.time * 0.25);
        this.ink(SpellVisual.Point.ZERO.plus(SpellVisual.Point.UP, 0.02), SpellVisual.Point.UP, ring, 0.05 + 0.03 * ring, this.palette.body(), 0.7 * pulse);
        this.ink(SpellVisual.Point.ZERO.plus(SpellVisual.Point.UP, 0.015), SpellVisual.Point.UP, ring, 0.22 + 0.12 * ring, this.palette.edge(), 0.32 * pulse);
        double wave = this.time / 14.0;
        if (wave < 1.0) {
            this.hoop(
                SpellVisual.Point.ZERO.plus(SpellVisual.Point.UP, 0.03),
                SpellVisual.Point.UP,
                ring * (1.0 + 1.6 * ease(wave)),
                0.12 + 0.12 * ring,
                this.palette.heart(),
                0.9 * (1.0 - wave)
            );
        }
    }

    private void jet() {
        SpellVisual.Point aim = this.shape.aim();
        SpellVisual.Point side = sideOf(aim);
        SpellVisual.Point other = aim.cross(side);
        double length = this.shape.size() * this.opening;
        double ring = this.shape.ring();
        if (!(length < 0.005)) {
            if (this.is(SpellElement.EARTH)) {
                this.shards(18, ring * 1.5, 1.0 + 0.6 * this.shape.power(), 26.0);
                this.dust(12, ring * 1.8);
            } else {
                boolean fire = this.is(SpellElement.FIRE);
                boolean light = this.is(SpellElement.LIGHT);
                double flicker = 0.9 + 0.1 * Math.sin(this.time * 1.7) * Math.sin(this.time * 0.9 + 1.0);
                double heart = ring * (light ? 0.34 : (fire ? 0.36 : 0.42)) * flicker;
                if (!this.is(SpellElement.WIND)) {
                    for (double d = 0.0; d < length * (fire ? 0.8 : 1.0); d += heart * 1.5) {
                        double t = d / length;
                        double wide = heart * (fire ? 1.15 - 0.7 * t : 0.95) * (light ? 1.0 : 0.8 + 0.35 * Math.sin(d * 5.0 - this.time * 0.9));
                        this.cube(
                            aim.times(d + 0.1),
                            wide * this.narrowed(t),
                            this.palette.step(this.is(SpellElement.WATER) ? 0.45 + 0.2 * Math.sin(d * 3.0 - this.time * 0.6) : 0.05 + 0.5 * t),
                            1.0
                        );
                    }

                    for (double d = ring; d < length; d += 2.0 * ring) {
                        this.glow(
                            aim.times(d),
                            ring * 3.0 * flicker * this.narrowed(d / length),
                            this.palette.edge(),
                            (this.is(SpellElement.WATER) ? 0.2 : 0.4) * (1.0 - 0.6 * d / length)
                        );
                    }
                }

                int strands = fire ? 0 : (light ? 2 : (this.is(SpellElement.WIND) ? 5 : 4));
                double turns = (light ? 0.35 : 0.5) * length / Math.max(0.6, ring);

                for (int i = 0; i < strands; i++) {
                    SpellVisual.Strip strip = new SpellVisual.Strip(26);

                    for (int k = 0; k <= 26; k++) {
                        double t = k / 26.0;
                        double around = (Math.PI * 2) * ((double)i / strands + turns * t / (Math.PI * 2) * 2.0) - this.time * (light ? 0.12 : 0.32);
                        double wide = this.narrowed(t) * ring * (light ? 0.75 : 0.45 + 0.5 * Math.sin(Math.PI * Math.min(1.0, t * 1.15)));
                        SpellVisual.Point at = aim.times(length * t).plus(side, wide * Math.cos(around)).plus(other, wide * Math.sin(around));
                        double glide = 0.55 + 0.45 * Math.sin(t * 9.0 - this.time * 0.6 + i * 2.1);
                        strip.add(
                            at,
                            ring * (light ? 0.07 : 0.24) * (0.35 + 0.65 * Math.sin(Math.PI * t)),
                            this.palette.at(0.25 + 0.6 * t),
                            0.75 * glide * fade(t, 0.08, 0.25)
                        );
                    }

                    strip.draw();
                }

                int gouts = Math.min(this.is(SpellElement.FIRE) ? 64 : 40, (int)(8.0 + (fire ? 6.0 : 3.6) * length));

                for (int i = 0; i < gouts; i++) {
                    double period = 13.0 + 6.0 * noise(i, 1);
                    double life = this.life(period, noise(i, 2));
                    Random random = this.random(i, period, noise(i, 2));
                    double around = random.nextDouble() * (Math.PI * 2);
                    double from = ring * (0.15 + 0.6 * random.nextDouble()) * (1.0 - 0.35 * life * life) * this.narrowed(life);
                    SpellVisual.Point out = side.times(Math.cos(around)).plus(other, Math.sin(around));
                    SpellVisual.Point base = aim.times(length * 0.95 * Math.pow(life, 0.85)).plus(out, from * (1.0 + 0.5 * life));
                    double fades = fade(life, 0.12, 0.35);
                    if (fire) {
                        this.tongue(
                            base,
                            aim.plus(out, 0.22).unit(),
                            ring * (1.7 + 1.7 * random.nextDouble()) * (1.1 - 0.4 * life),
                            ring * (0.4 - 0.15 * life),
                            fades,
                            i,
                            life * 0.45
                        );
                    } else if (light) {
                        this.spark(base, 0.05 + 0.05 * random.nextDouble(), this.palette.heart(), fades);
                    } else if (this.is(SpellElement.WATER)) {
                        this.drop(base.plus(out, 0.3 * life), aim.plus(out, 0.3 * life).unit(), 0.09 + 0.07 * ring, fades);
                    } else if (this.is(SpellElement.EARTH)) {
                        this.shard(base.plus(out, 0.3 * life), 0.04 + 0.05 * noise(i, 8), i, fades);
                    }
                }

                if (this.is(SpellElement.WIND)) {
                    for (int i = 0; i < 5; i++) {
                        double t = this.life(22.0, i / 5.0);
                        this.hoop(
                            aim.times(length * t),
                            aim,
                            ring * (0.55 + 0.8 * t) * this.narrowed(t),
                            0.1 + 0.08 * ring,
                            this.palette.body(),
                            0.55 * fade(t, 0.15, 0.4)
                        );
                    }
                }

                if (fire) {
                    this.embers(aim, length, ring, Math.min(40, (int)(10.0 + 4.0 * length)));
                }

                SpellVisual.Point tip = aim.times(length);
                double splash = this.life(9.0, 0.0);
                if (this.shape.blocked()) {
                    this.hoop(tip.plus(aim, -0.04), aim, ring * (0.4 + 1.3 * splash), 0.1 + 0.15 * ring, this.palette.body(), 0.6 * (1.0 - splash));

                    for (int i = 0; i < 14; i++) {
                        double life = this.life(10.0, noise(i, 12));
                        double around = noise(i, 13) * (Math.PI * 2);
                        SpellVisual.Point out = side.times(Math.cos(around)).plus(other, Math.sin(around));
                        SpellVisual.Point at = tip.plus(aim, -0.08).plus(out, ring * (0.2 + 1.6 * life));
                        if (fire) {
                            this.tongue(at, out.plus(aim, -0.35).unit(), ring * 1.3, ring * 0.4, fade(life, 0.15, 0.5), i, 0.2 + 0.4 * life);
                        } else if (this.is(SpellElement.WATER)) {
                            this.drop(at.plus(aim, -0.5 * life), out, 0.08 + 0.06 * ring, fade(life, 0.1, 0.4));
                        }
                    }
                }

                if (light) {
                    this.glow(tip.plus(aim, -0.05), ring * 1.4 * flicker, this.palette.body(), 0.7);
                }

                this.glow(aim.times(0.12), ring * 1.5 * flicker, this.palette.body(), 0.6);
            }
        }
    }

    private double narrowed(double share) {
        return this.shape.inwards() > 0.0 ? 1.0 - 0.9 * clamp(share) : 1.0;
    }

    private void spread() {
        double reach = this.shape.size() * this.opening;
        double ring = this.shape.ring();

        for (int i = 0; i < 3 && !this.is(SpellElement.FIRE); i++) {
            double t = this.life(30.0, i / 3.0);
            this.hoop(
                SpellVisual.Point.UP.times(0.03 + 0.05 * t),
                SpellVisual.Point.UP,
                ring * 0.3 + (reach - ring * 0.3) * ease(t),
                0.15 + 0.12 * reach,
                this.palette.edge(),
                0.38 * fade(t, 0.1, 0.5)
            );
        }

        int count = Math.min(90, (int)(14.0 + 13.0 * reach));
        switch (this.kin) {
            case FIRE:
                for (int i = 0; i < count; i++) {
                    double period = 16.0 + 10.0 * noise(i, 3);
                    double life = this.life(period, noise(i, 4));
                    Random random = this.random(i, period, noise(i, 4));
                    double around = random.nextDouble() * (Math.PI * 2);
                    double far = Math.sqrt(random.nextDouble());
                    SpellVisual.Point out = around(around);
                    SpellVisual.Point base = out.times(reach * Math.min(1.0, far * (0.8 + 0.3 * life)));
                    double height = (0.55 + 0.75 * this.shape.power() * random.nextDouble()) * (1.4 - 0.8 * far) * (0.5 + 0.7 * ease(life * 2.0));
                    this.tongue(base, SpellVisual.Point.UP.plus(out, 0.35).unit(), height * 1.4, 0.08 + 0.13 * height, fade(life, 0.15, 0.45), i, life * 0.35);
                }

                double front = this.life(34.0, 0.0);
                int wall = Math.min(48, (int)(12.0 + 7.0 * reach));

                for (int i = 0; i < wall; i++) {
                    SpellVisual.Point out = around((Math.PI * 2) * (i + 0.6 * noise(i, 14)) / wall);
                    this.tongue(
                        out.times(reach * ease(front)),
                        SpellVisual.Point.UP.plus(out, 0.5).unit(),
                        (0.7 + 0.5 * noise(i, 15)) * (0.6 + 0.3 * this.shape.power()),
                        0.16,
                        0.9 * fade(front, 0.15, 0.4),
                        i + 200,
                        front * 0.5
                    );
                }

                this.embers(SpellVisual.Point.UP, 1.0 + 0.8 * reach, reach * 0.8, count / 2);
                this.glow(SpellVisual.Point.UP.times(0.3), reach * 1.1, this.palette.edge(), 0.5);
                break;
            case WATER:
                for (int i = 0; i < count; i++) {
                    double period = 18.0 + 6.0 * noise(i, 3);
                    double life = this.life(period, noise(i, 4));
                    Random random = this.random(i, period, noise(i, 4));
                    SpellVisual.Point out = around(random.nextDouble() * (Math.PI * 2));
                    double thrown = reach * (0.4 + 0.6 * random.nextDouble());
                    double high = 0.35 + 0.45 * this.shape.power() * random.nextDouble();
                    SpellVisual.Point at = out.times(thrown * life).plus(SpellVisual.Point.UP, 4.0 * high * life * (1.0 - life) + 0.05);
                    this.drop(
                        at, out.plus(SpellVisual.Point.UP, 2.0 * high * (1.0 - 2.0 * life)).unit(), 0.08 + 0.05 * random.nextDouble(), fade(life, 0.1, 0.2)
                    );
                }

                this.ripples(reach);
                break;
            case WIND:
                int arms = 6;

                for (int i = 0; i < arms * 2; i++) {
                    double level = i < arms ? 0.12 : 0.55;
                    this.whirl(reach * (i < arms ? 1.0 : 0.75), level, (Math.PI * 2) * i / arms + (i < arms ? 0.0 : 0.4), 0.14, 2.4, 0.09 + 0.04 * reach);
                }
                break;
            case EARTH:
                this.shards(count, reach, 0.7 + 0.5 * this.shape.power(), 24.0);
                this.dust(count / 2, reach);
                break;
            case LIGHT:
                for (int i = 0; i < 14; i++) {
                    double around = (Math.PI * 2) * i / 14.0 + this.time * 0.012 * (i % 2 == 0 ? 1.0 : -1.0);
                    double beat = 0.55 + 0.45 * Math.sin(this.time * 0.13 + i * 1.9);
                    this.ray(
                        SpellVisual.Point.UP.times(0.08),
                        around(around).plus(SpellVisual.Point.UP, 0.25 + 0.5 * noise(i, 5)).unit(),
                        reach * (0.6 + 0.4 * beat),
                        0.12 + 0.05 * reach,
                        0.55 * beat
                    );
                }

                this.glow(SpellVisual.Point.UP.times(0.15), 0.5 + 0.35 * reach, this.palette.body(), 0.8);
                this.motes(count, reach, 1.2 + 0.5 * reach);
        }
    }

    private void halo() {
        double reach = this.shape.size() * this.opening;

        for (int i = 0; i < 4; i++) {
            double t = this.life(64.0, i / 4.0);
            double wide = reach * ease(t);
            this.hoop(
                SpellVisual.Point.UP.times(0.05 + 0.35 * wide * (1.0 - t)),
                SpellVisual.Point.UP,
                wide,
                0.2 + 0.1 * reach,
                this.palette.body(),
                0.35 * fade(t, 0.2, 0.6)
            );
        }

        this.glow(SpellVisual.Point.UP.times(0.2), this.shape.ring() * (1.3 + 0.15 * Math.sin(this.time * 0.12)), this.palette.edge(), 0.55);
        this.motes(14, reach * 0.8, 1.6);
    }

    private void orb() {
        double height = this.shape.size() * this.opening;
        double wide = 0.22 + 0.2 * this.shape.power();
        SpellVisual.Point middle = SpellVisual.Point.UP.times(height + 0.06 * Math.sin(this.time * 0.11));
        switch (this.kin) {
            case FIRE:
                this.glow(middle, wide * 3.2, this.palette.edge(), 0.5);
                this.ember(middle, wide);

                for (int i = 0; i < 20; i++) {
                    double period = 11.0 + 6.0 * noise(i, 3);
                    double life = this.life(period, noise(i, 4));
                    Random random = this.random(i, period, noise(i, 4));
                    SpellVisual.Point out = ball(random);
                    SpellVisual.Point way = SpellVisual.Point.UP.plus(out, 0.75 * (1.0 - 0.6 * life)).unit();
                    this.tongue(
                        middle.plus(out, wide * 0.75).plus(SpellVisual.Point.UP, wide * life * 0.8),
                        way,
                        wide * (1.4 + 1.3 * random.nextDouble()),
                        wide * 0.36,
                        fade(life, 0.2, 0.45),
                        i,
                        life * 0.4
                    );
                }

                this.orbits(middle, wide * 1.9, 3);
                this.embers(SpellVisual.Point.UP, height + 1.6, wide * 2.0, 18);
                break;
            case WATER:
                this.ember(middle, wide * 1.15);
                this.glow(middle, wide * 3.0, this.palette.edge(), 0.3);
                this.orbits(middle, wide * 2.0, 3);

                for (int i = 0; i < 12; i++) {
                    double around = (Math.PI * 2) * i / 12.0 + this.time * 0.09;
                    double tilt = noise(i, 6) * (Math.PI * 2);
                    SpellVisual.Point at = middle.plus(around(around).times(wide * (1.8 + 0.5 * noise(i, 7))))
                        .plus(SpellVisual.Point.UP, Math.sin(around * 2.0 + tilt) * wide);
                    this.drop(at, SpellVisual.Point.UP, 0.05 + 0.04 * noise(i, 8), 0.8);
                }
                break;
            case WIND:
                double top = height;

                for (int i = 0; i < 6; i++) {
                    SpellVisual.Strip strip = new SpellVisual.Strip(30);
                    double start = this.life(26.0, i / 6.0);

                    for (int k = 0; k <= 30; k++) {
                        double t = k / 30.0;
                        double level = start + (t - 0.5) * 0.55;
                        double around = (Math.PI * 2) * (i / 6.0 + 0.9 * t) + this.time * 0.38;
                        double radius = this.shape.ring() * (0.55 + 0.65 * clamp(level));
                        strip.add(
                            around(around).times(radius).plus(SpellVisual.Point.UP, clamp(level) * top),
                            0.07 + 0.05 * this.shape.ring(),
                            this.palette.at(0.2 + 0.4 * t),
                            0.75 * fade(t, 0.3, 0.3) * fade(start, 0.2, 0.3)
                        );
                    }

                    strip.draw();
                }
                break;
            case EARTH:
                this.shards(16, this.shape.ring() * 1.6, height + 0.6, 40.0);
                this.dust(10, this.shape.ring() * 1.5);
                break;
            case LIGHT:
                this.glow(middle, wide * 4.5, this.palette.edge(), 0.4);
                this.glow(middle, wide * 2.0, this.palette.body(), 0.9);
                this.ember(middle, wide * 0.9);
                this.rays(middle, wide * 4.0, 12);
                this.orbits(middle, wide * 2.2, 2);
                this.motes(16, this.shape.ring() * 1.5, height + 1.0);
        }
    }

    private void stream() {
        double reach = this.shape.size() * this.opening;
        double spin = this.shape.spin();
        double way = this.shape.inwards();
        int count = Math.min(40, (int)(16.0 + 4.0 * reach));

        for (int i = 0; i < count; i++) {
            double period = 26.0 + 12.0 * noise(i, 3);
            double life = this.life(period, noise(i, 4));
            Random random = this.random(i, period, noise(i, 4));
            double start = random.nextDouble() * (Math.PI * 2);
            double lift = random.nextDouble() * 0.6;
            SpellVisual.Strip strip = new SpellVisual.Strip(14);
            SpellVisual.Point head = SpellVisual.Point.ZERO;

            for (int k = 0; k <= 14; k++) {
                double t = clamp(life * 1.45 - 0.45 * (1.0 - k / 14.0));
                double far = way == 0.0 ? 0.35 + 0.6 * noise(i, 9) : (way > 0.0 ? 1.0 - ease(t) : ease(t));
                double around = start + (way == 0.0 ? 4.5 * t : 1.1 * (1.0 - far)) * (spin == 0.0 ? 0.6 : 2.2 * spin);
                head = around(around).times(reach * far).plus(SpellVisual.Point.UP, 0.08 + reach * lift * far * far + (way == 0.0 ? lift * t : 0.0));
                strip.add(
                    head,
                    (0.07 + 0.03 * reach) * k / 14.0 * Math.min(1.0, (14.3 - k) / 3.0),
                    this.palette.at(1.0 - 0.85 * k / 14.0),
                    0.9 * (k / 14.0) * fade(life, 0.1, 0.2)
                );
            }

            strip.draw();
            if (this.is(SpellElement.EARTH)) {
                this.shard(head, 0.07 + 0.05 * noise(i, 8), i, fade(life, 0.1, 0.2));
            } else if (this.is(SpellElement.FIRE)) {
                this.tongue(head, SpellVisual.Point.UP, 0.35 + 0.25 * noise(i, 8), 0.12, fade(life, 0.1, 0.2), i, 0.1);
            } else {
                this.spark(head, 0.06, this.palette.heart(), fade(life, 0.1, 0.2));
            }
        }

        this.glow(SpellVisual.Point.UP.times(0.15), this.shape.ring() * 1.4, this.palette.body(), 0.6);
    }

    private void star() {
        SpellVisual.Point middle = SpellVisual.Point.UP.times(this.shape.size() * this.opening);
        double wide = 0.16 + 0.1 * this.shape.power();
        double beat = 1.0 + 0.12 * Math.sin(this.time * 0.7);

        for (int i = 0; i < 8; i++) {
            SpellVisual.Point foot = around((Math.PI * 2) * i / 8.0 + this.time * 0.02).times(this.shape.ring());
            SpellVisual.Strip strip = new SpellVisual.Strip(12);

            for (int k = 0; k <= 12; k++) {
                double t = k / 12.0;
                SpellVisual.Point at = foot.times(Math.pow(1.0 - t, 1.6)).plus(SpellVisual.Point.UP, middle.y() * t);
                double flow = 0.4 + 0.6 * Math.max(0.0, Math.sin(t * 7.0 - this.time * 0.5 + i));
                strip.add(at, 0.05 * (1.0 - 0.5 * t), this.palette.at(1.0 - t), 0.75 * flow * fade(t, 0.1, 0.05));
            }

            strip.draw();
        }

        this.glow(middle, wide * 4.5 * beat, this.palette.edge(), 0.45);
        this.glow(middle, wide * 2.0 * beat, this.palette.body(), 0.95);
        this.ember(middle, wide * 1.2 * beat);
        this.rays(middle, wide * 5.0, 10);

        for (int i = 0; i < 16; i++) {
            double t = this.life(16.0, noise(i, 2));
            SpellVisual.Point out = ball(this.random(i, 16.0, noise(i, 2)));
            this.spark(middle.plus(out, wide * 7.0 * (1.0 - ease(t))), 0.05, this.palette.at(1.0 - t), fade(t, 0.2, 0.1));
        }
    }

    private void rain() {
        SpellVisual.Point down = this.shape.aim();
        SpellVisual.Point side = sideOf(down);
        SpellVisual.Point other = down.cross(side);
        double reach = this.shape.size();
        SpellVisual.Point top = rainTop(down, reach);
        double fall = rainFall(down);
        int count = Math.min(110, (int)(18.0 + 14.0 * reach));

        for (int i = 0; i < count; i++) {
            double period = 14.0 + 8.0 * noise(i, 3);
            double life = this.life(period, noise(i, 4));
            Random random = this.random(i, period, noise(i, 4));
            double around = random.nextDouble() * (Math.PI * 2);
            double far = reach * Math.sqrt(random.nextDouble());
            SpellVisual.Point at = top.plus(side, far * Math.cos(around)).plus(other, far * Math.sin(around)).plus(down, fall * life * (0.4 + 0.6 * life));
            double fades = fade(life, 0.1, 0.1) * this.opening;
            if (this.is(SpellElement.FIRE)) {
                this.tongue(at, down.times(-1.0), 0.5 + 0.2 * this.shape.power(), 0.12, fades, i, 0.3 * life);
            } else if (this.is(SpellElement.EARTH)) {
                this.shard(at, 0.06 + 0.07 * noise(i, 8), i, fades);
            } else {
                this.drop(at, down, 0.05 + 0.03 * noise(i, 8), fades);
            }
        }

        for (int i = 0; i < 6; i++) {
            SpellVisual.Point at = top.plus(side, reach * 0.6 * Math.cos(i * 1.05 + this.time * 0.01))
                .plus(other, reach * 0.6 * Math.sin(i * 1.05 + this.time * 0.01));
            this.glow(at, 0.5 + 0.55 * reach, this.palette.edge(), 0.3 * this.opening);
        }
    }

    public static SpellVisual.Point rainTop(SpellVisual.Point down, double reach) {
        double facing = -down.y();
        SpellVisual.Point out = SpellVisual.Point.UP.times(reach * (1.0 - Math.abs(facing)));
        return facing < -0.5 ? out : out.plus(down, -4.0);
    }

    public static double rainFall(SpellVisual.Point down) {
        return -down.y() > 0.5 ? 4.0 : 8.0;
    }

    public static double shotRadius(double power) {
        return 1.0 + 0.5 * power;
    }

    private void shot() {
        SpellVisual.Point tip = this.shape.aim().times(this.shape.size());
        double wide = shotRadius(this.shape.power()) * this.opening;

        for (int i = 0; i < 5; i++) {
            double t = this.life(14.0, i / 5.0);
            this.spark(tip.times(t), 0.05, this.palette.heart(), 0.8 * fade(t, 0.2, 0.2));
        }

        this.glow(SpellVisual.Point.UP.times(0.12), this.shape.ring() * 1.4, this.palette.body(), 0.5);
        this.ball(tip, wide);
        this.glow(tip, wide * 1.4, this.palette.edge(), 0.4);
    }

    private void bolts() {
        int count = (int)Math.round(this.shape.inwards());
        SpellVisual.Point aim = this.shape.aim();
        SpellVisual.Point across = Math.hypot(aim.x(), aim.z()) < 0.001
            ? new SpellVisual.Point(1.0, 0.0, 0.0)
            : new SpellVisual.Point(-aim.z(), 0.0, aim.x()).unit();
        double length = this.shape.size();
        double flown = Math.min(1.0, this.time % 20.0 / 9.0);
        double fades = flown < 1.0 ? 1.0 : 1.0 - clamp((this.time % 20.0 / 20.0 - 0.45) / 0.2);
        double wide = 0.07 + 0.04 * this.shape.power();

        for (int i = 0; i < count; i++) {
            SpellVisual.Point foot = across.times(SpellGeometry.boltLane(i, count, this.shape.ring()));
            SpellVisual.Point head = foot.plus(aim, length * flown);

            for (int k = 0; k < 7 && fades > 0.0; k++) {
                double back = Math.min(length * flown, 0.22 * k);
                this.cube(head.plus(aim, -back), wide * (k == 0 ? 0.6 : 1.1 - 0.13 * k), this.palette.step(0.1 + 0.12 * k), fades * (1.0 - 0.1 * k));
            }

            this.glow(head, 6.0 * wide, this.palette.edge(), 0.45 * fades);
        }

        this.glow(SpellVisual.Point.UP.times(0.12), this.shape.ring() * 1.4, this.palette.body(), 0.5);
    }

    private void ribbon() {
        if (!this.shape.element().isSolid() && this.shape.element() != SpellElement.ICE) {
            SpellVisual.Point aim = this.shape.aim();
            SpellVisual.Point across = sideOf(aim);
            SpellVisual.Point up = aim.cross(across).unit();
            double length = this.shape.size() * this.opening;
            double wide = 0.12 + 0.1 * this.shape.ring();

            for (int band = -1; band <= 1; band++) {
                SpellVisual.Strip strip = new SpellVisual.Strip(40);

                for (int k = 0; k <= 40; k++) {
                    double t = k / 40.0;
                    strip.add(
                        this.onRibbon(aim, across, up, length, t).plus(across, 0.7 * wide * band),
                        wide,
                        this.palette.at(0.15 + 0.25 * Math.abs(band) + 0.4 * t),
                        0.85 * fade(t, 0.03, 0.12)
                    );
                }

                strip.draw();
            }

            int count = Math.min(70, (int)(10.0 + 5.0 * length));

            for (int i = 0; i < count; i++) {
                double life = this.life(14.0 + 8.0 * noise(i, 3), noise(i, 4));
                SpellVisual.Point at = this.onRibbon(aim, across, up, length, clamp(noise(i, 5) + 0.12 * life)).plus(across, wide * (2.0 * noise(i, 6) - 1.0));
                double fades = fade(life, 0.2, 0.4);
                if (this.is(SpellElement.FIRE)) {
                    this.tongue(at, SpellVisual.Point.UP.plus(aim, 0.6).unit(), 0.3 + 0.35 * noise(i, 7), 0.09, fades, i, 0.4 * life);
                } else if (this.is(SpellElement.WATER)) {
                    this.drop(at.plus(SpellVisual.Point.UP, -0.15 * life), aim, 0.06, fades);
                } else {
                    this.spark(at.plus(SpellVisual.Point.UP, 0.25 * life), 0.05, this.palette.heart(), fades);
                }
            }

            for (double d = 0.5; d < length; d++) {
                this.glow(this.onRibbon(aim, across, up, length, d / length), 0.9, this.palette.edge(), 0.3);
            }
        } else {
            this.dust(10, this.shape.ring() * 1.5);
        }
    }

    private SpellVisual.Point onRibbon(SpellVisual.Point aim, SpellVisual.Point across, SpellVisual.Point up, double length, double t) {
        double far = length * t;
        double loose = Math.min(1.0, 0.4 * far);
        return aim.times(far)
            .plus(SpellVisual.Point.UP, 0.4)
            .plus(across, 0.28 * loose * Math.sin(far * 0.9 - this.time * 0.16))
            .plus(up, 0.12 * loose * Math.sin(far * 1.3 - this.time * 0.21));
    }

    private void ball(SpellVisual.Point middle, double wide) {
        for (int i = 0; i < 3; i++) {
            SpellVisual.Point axis = new SpellVisual.Point(Math.sin(i * 2.1 + this.time * 0.03), 0.4 + 0.5 * i, Math.cos(i * 2.1 + this.time * 0.03)).unit();
            this.hoop(middle, axis, wide, 0.1 + 0.03 * wide, this.palette.body(), 0.5);
        }

        this.glow(middle, wide * 1.2, this.palette.edge(), 0.3);
        int count = Math.min(80, (int)(16.0 + 18.0 * wide));

        for (int i = 0; i < count; i++) {
            double period = 18.0 + 10.0 * noise(i, 3);
            double life = this.life(period, noise(i, 4));
            SpellVisual.Point out = ball(this.random(i, period, noise(i, 4)));
            out = out.length() < 0.001 ? SpellVisual.Point.UP : out.unit();
            SpellVisual.Point at = middle.plus(out, wide * (0.65 + 0.35 * life));
            double fades = fade(life, 0.2, 0.3);
            if (this.is(SpellElement.FIRE)) {
                this.tongue(at, out.plus(SpellVisual.Point.UP, 0.8).unit(), 0.3 + 0.2 * wide, 0.06 + 0.04 * wide, fades, i, 0.3 * life);
            } else if (this.is(SpellElement.WATER)) {
                this.drop(at, out, 0.05 + 0.03 * wide, fades);
            } else if (this.is(SpellElement.EARTH)) {
                this.shard(at, 0.05 + 0.06 * noise(i, 8), i, fades);
            } else {
                this.spark(at, 0.05, this.palette.at(0.7 * life), fades);
            }
        }
    }

    private void wall() {
        double height = this.shape.size() * this.opening;
        double half = this.shape.inwards();
        double far = this.shape.ring() + 0.6;
        SpellVisual.Point out = this.shape.aim();
        SpellVisual.Point along = new SpellVisual.Point(-out.z(), 0.0, out.x());
        double length = half > 0.0 ? 2.0 * half : (Math.PI * 2) * far;
        boolean blocks = this.shape.element().isSolid() || this.shape.element() == SpellElement.ICE;
        int count = Math.min(120, (int)((blocks ? 6.0 : 12.0) * length));

        for (int i = 0; i < count; i++) {
            double period = 16.0 + 12.0 * noise(i, 3);
            double life = this.life(period, noise(i, 4));
            Random random = this.random(i, period, noise(i, 4));
            double where = random.nextDouble();
            SpellVisual.Point outwards = half > 0.0 ? out : around((Math.PI * 2) * where);
            SpellVisual.Point foot = half > 0.0 ? out.times(far).plus(along, half * (2.0 * where - 1.0)) : outwards.times(far);
            double fades = fade(life, 0.15, 0.3);
            if (blocks) {
                this.cube(
                    foot.plus(outwards, 0.6).plus(SpellVisual.Point.UP, 0.1 + 0.4 * life), 0.05 + 0.06 * life, this.palette.step(0.3 + 0.5 * life), 0.5 * fades
                );
            } else if (this.is(SpellElement.FIRE)) {
                this.tongue(foot, SpellVisual.Point.UP, height * (0.6 + 0.5 * random.nextDouble()), 0.16, fades, i, 0.35 * life);
            } else if (this.is(SpellElement.WATER)) {
                this.drop(foot.plus(SpellVisual.Point.UP, height * (1.0 - life * life)), SpellVisual.Point.UP.times(-1.0), 0.09, fades);
            } else if (this.is(SpellElement.WIND)) {
                SpellVisual.Point ahead = half > 0.0 ? along : new SpellVisual.Point(-outwards.z(), 0.0, outwards.x());
                SpellVisual.Strip strip = new SpellVisual.Strip(8);

                for (int k = 0; k <= 8; k++) {
                    strip.add(
                        foot.plus(ahead, 0.18 * k).plus(SpellVisual.Point.UP, height * life + 0.05 * k),
                        0.07 * Math.sin(Math.PI * k / 8.0),
                        this.palette.at(0.2 + 0.07 * k),
                        0.8 * fades
                    );
                }

                strip.draw();
            } else {
                SpellVisual.Point top = foot.plus(SpellVisual.Point.UP, height * (0.5 + 0.5 * random.nextDouble()));
                SpellVisual.Strip strip = new SpellVisual.Strip(6);

                for (int k = 0; k <= 6; k++) {
                    strip.add(foot.plus(top.minus(foot), k / 6.0), 0.05, this.palette.at(0.1 + 0.12 * k), 0.7 * fades * (1.0 - k / 7.0));
                }

                strip.draw();
            }
        }

        for (int i = 0; i < 8 && half == 0.0; i++) {
            this.glow(around((Math.PI * 2) * i / 8.0).times(far).plus(SpellVisual.Point.UP, 0.4 * height), 0.6 * height, this.palette.edge(), 0.2);
        }

        for (int i = 0; i < 4 && half > 0.0; i++) {
            this.glow(out.times(far).plus(along, half * (i / 1.5 - 1.0)).plus(SpellVisual.Point.UP, 0.4 * height), 0.6 * height, this.palette.edge(), 0.25);
        }
    }

    private void wonders(SpellElement element) {
        if (element.isFigure()) {
            this.figure(element);
        } else {
            switch (element) {
                case SWORD:
                    this.blades();
                    break;
                case WAVES:
                    double reach = this.wonderReach();

                    for (int i = 0; i < 4; i++) {
                        double t = this.life(48.0, i / 4.0);
                        double crest = 0.25 + (0.3 + 0.15 * this.shape.power()) * Math.sin(Math.PI * t);
                        this.hoop(SpellVisual.Point.UP.times(crest), SpellVisual.Point.UP, 0.2 + reach * t, 0.22, this.palette.at(t), 0.9 * fade(t, 0.15, 0.3));
                        this.hoop(
                            SpellVisual.Point.UP.times(0.5 * crest),
                            SpellVisual.Point.UP,
                            0.35 + reach * t,
                            0.16,
                            this.palette.edge(),
                            0.6 * fade(t, 0.15, 0.3)
                        );
                    }
                    break;
                case GUIDANCE:
                    SpellVisual.Point way = new SpellVisual.Point(this.shape.aim().x(), 0.0, this.shape.aim().z());
                    SpellVisual.Point ahead = way.length() < 0.1 ? new SpellVisual.Point(0.0, 0.0, -1.0) : way.unit();
                    SpellVisual.Point side = new SpellVisual.Point(-ahead.z(), 0.0, ahead.x());

                    for (int i = 0; i < 3; i++) {
                        double t = this.life(30.0, i / 3.0);
                        SpellVisual.Point tip = ahead.times(this.wonderReach() * t).plus(SpellVisual.Point.UP, 0.35);

                        for (int k = 0; k <= 5; k++) {
                            double wing = 0.09 * k * (1.0 + 0.4 * this.shape.power());
                            this.cube(tip.plus(ahead, -wing).plus(side, wing), 0.06, this.palette.step(0.12 * k), fade(t, 0.1, 0.3));
                            this.cube(tip.plus(ahead, -wing).plus(side, -wing), 0.06, this.palette.step(0.12 * k), fade(t, 0.1, 0.3));
                        }
                    }
                    break;
                case CALLING:
                    for (int i = 0; i < 4; i++) {
                        double t = this.life(40.0, i / 4.0);
                        this.hoop(
                            SpellVisual.Point.UP.times(0.3 + 0.8 * t),
                            SpellVisual.Point.UP,
                            this.shape.ring() * (0.3 + 2.4 * ease(t)),
                            0.14,
                            this.palette.at(t),
                            0.8 * fade(t, 0.1, 0.5)
                        );
                    }
                case BRIDGE:
                default:
                    break;
                case DOORWAY:
                    double ring = this.shape.ring() * this.opening;

                    for (int i = 0; i < 7; i++) {
                        SpellVisual.Strip strip = new SpellVisual.Strip(16);

                        for (int k = 0; k <= 16; k++) {
                            double t = k / 16.0;
                            strip.add(
                                around((Math.PI * 2) * i / 7.0 + 2.6 * t - this.time * 0.08)
                                    .times(ring * (1.0 - 0.95 * t))
                                    .plus(SpellVisual.Point.UP, 0.1 + 0.25 * (1.0 - t)),
                                0.05 + 0.05 * ring,
                                this.palette.at(1.0 - 0.9 * t),
                                0.85 * fade(t, 0.1, 0.05)
                            );
                        }

                        strip.draw();
                    }

                    this.glow(SpellVisual.Point.UP.times(0.15), ring * 0.9, this.palette.heart(), 0.7);
            }
        }
    }

    private double wonderReach() {
        return switch (this.shape.kind()) {
            case SPREAD, STREAM, RAIN, BALL -> this.shape.size();
            default -> 1.0 + this.shape.ring();
        } * this.opening;
    }

    private void blades() {
        int count = Math.min(8, 3 + (int)this.shape.power());
        double blade = 0.7 + 0.25 * this.shape.power();
        double high = this.shape.kind() != SpellVisual.Kind.ORB && this.shape.kind() != SpellVisual.Kind.STAR ? 0.4 : this.shape.size() * this.opening;

        for (int i = 0; i < count; i++) {
            SpellVisual.Point out = around((Math.PI * 2) * i / count + this.time * 0.09);
            SpellVisual.Point across = new SpellVisual.Point(-out.z(), 0.0, out.x());
            SpellVisual.Point tip = out.times(this.shape.ring() * 0.9 + 0.2).plus(SpellVisual.Point.UP, high + 0.08 * Math.sin(this.time * 0.15 + i));

            for (double d = 0.0; d < blade; d += 0.0625) {
                this.cube(tip.plus(SpellVisual.Point.UP, d * this.opening), d < 0.1 ? 0.035 : 0.06, this.palette.step(0.1 + 0.4 * d / blade), 1.0);
            }

            SpellVisual.Point guard = tip.plus(SpellVisual.Point.UP, blade * this.opening);

            for (int k = -2; k <= 2; k++) {
                this.cube(guard.plus(across, k * 2.0 * 0.0625), 0.06, this.palette.step(0.9), 1.0);
            }

            this.cube(guard.plus(SpellVisual.Point.UP, 0.12), 0.045, this.palette.step(1.0), 1.0);
            this.cube(guard.plus(SpellVisual.Point.UP, 0.22), 0.045, this.palette.step(1.0), 1.0);
        }
    }

    private void figure(SpellElement element) {
        SymbolShapes.Pixels art = SymbolShapes.versions(element.symbolId()).getFirst();
        double cell = 0.0625 * Math.clamp(Math.round(1.0 + 0.5 * this.shape.power()), 1, 5);
        double lean = Math.sqrt(0.5);
        SpellVisual.Point up = new SpellVisual.Point(0.0, lean, -lean);
        SpellVisual.Point front = new SpellVisual.Point(0.0, lean, lean);
        double tall = art.height() * cell;

        double high = switch (this.shape.kind()) {
            case ORB, STAR -> this.shape.size();
            default -> 0.5;
            case BALL -> this.shape.size() - 0.5 * tall * lean;
        };
        SpellVisual.Point foot = SpellVisual.Point.UP.times((high + 0.06 * Math.sin(this.time * 0.1)) * this.opening);

        for (int v = 0; v < art.height(); v++) {
            for (int u = 0; u < art.width(); u++) {
                if (art.isSet(u, v)) {
                    double across = u + 0.5 - art.width() / 2.0;
                    double beat = 0.3 * Math.sin(this.time * 0.12 + 0.35 * across);
                    SpellVisual.Point at = foot.plus(up, (art.height() - v - 0.5) * cell)
                        .plus(new SpellVisual.Point(across * cell, 0.0, tall * lean * 0.5))
                        .plus(front, beat * cell);
                    this.cube(
                        at, 0.5 * cell, this.palette.step(0.15 + 0.55 * v / art.height() + 0.08 * noise(u * 31 + v, (int)(this.time / 6.0))), this.opening
                    );
                }
            }
        }

        this.glow(foot.plus(SpellVisual.Point.UP, 0.5 * tall * lean), 0.7 * tall, this.palette.edge(), 0.3);
    }

    private void puffs() {
        double size = this.shape.size() * this.opening;
        boolean along = this.shape.kind() == SpellVisual.Kind.JET;

        double wide = switch (this.shape.kind()) {
            case SPREAD, HALO, STREAM, RAIN, BALL -> size * 0.8;
            default -> this.shape.ring() * 0.8;
            case SHOT -> shotRadius(this.shape.power());
        };

        SpellVisual.Point middle = switch (this.shape.kind()) {
            case ORB, STAR, BALL -> SpellVisual.Point.UP.times(size);
            default -> SpellVisual.Point.UP.times(0.2);
            case RAIN -> rainTop(this.shape.aim(), this.shape.size());
            case SHOT -> this.shape.aim().times(size);
        };
        int count = Math.min(60, (int)(14.0 + 8.0 * (along ? size : wide)));

        for (int i = 0; i < count; i++) {
            double period = 34.0 + 20.0 * noise(i, 81);
            double life = this.life(period, noise(i, 82));
            Random random = this.random(i + 1100, period, noise(i, 82));
            SpellVisual.Point at = middle.plus(ball(random), wide * (0.5 + 0.5 * life)).plus(SpellVisual.Point.UP, 0.5 * life);
            if (along) {
                at = at.plus(this.shape.aim(), size * life);
            }

            if (at.y() > 0.05 || this.shape.kind() == SpellVisual.Kind.RAIN) {
                this.cube(at, 0.1 + 0.16 * life + 0.03 * wide, this.palette.step(random.nextDouble() * 0.8), 0.32 * fade(life, 0.2, 0.5));
            }
        }
    }

    private void eddies() {
        double wide = switch (this.shape.kind()) {
            case SPREAD, HALO, RAIN, BALL -> this.shape.size() * this.opening;
            default -> this.shape.ring() * 1.6;
        };

        for (int i = 0; i < 6; i++) {
            this.whirl(wide, 0.25 + 0.3 * i, (Math.PI * 2) * i / 6.0, 0.3 * this.shape.spin(), 2.2, 0.07 + 0.02 * wide);
        }
    }

    private void burst() {
        double t = this.time / 22.0;
        if (!(t >= 1.0)) {
            double reach = this.shape.size();
            double fades = (1.0 - t) * (1.0 - t);
            double out = 1.0 - Math.pow(1.0 - t, 3.0);

            for (int i = 0; i < 3; i++) {
                this.hoop(
                    SpellVisual.Point.UP.times(0.05 + 0.25 * i * out),
                    SpellVisual.Point.UP,
                    reach * out * (1.0 - 0.22 * i),
                    0.1 + 0.05 * reach,
                    i == 0 ? this.palette.heart() : this.palette.body(),
                    fades
                );
            }

            this.glow(SpellVisual.Point.UP.times(0.2), reach * (0.4 + 0.4 * out), this.palette.body(), 0.6 * fades * fades);

            for (int i = 0; i < 28; i++) {
                SpellVisual.Point way = around((Math.PI * 2) * (i + noise(i, 1)) / 28.0).plus(SpellVisual.Point.UP, 0.2 + 1.3 * noise(i, 2)).unit();
                double near = reach * out * 0.6;
                SpellVisual.Strip strip = new SpellVisual.Strip(4);

                for (int k = 0; k <= 4; k++) {
                    strip.add(way.times(near + reach * 0.45 * (1.0 - t) * k / 4.0), 0.07 * (1.0 - k / 4.0) + 0.01, this.palette.at(k / 5.0), fades);
                }

                strip.draw();
            }

            if (this.is(SpellElement.EARTH)) {
                for (int i = 0; i < 26; i++) {
                    SpellVisual.Point way = around(noise(i, 3) * (Math.PI * 2)).times(0.4 + noise(i, 4)).plus(SpellVisual.Point.UP, 1.0 + noise(i, 5));
                    SpellVisual.Point at = way.times(reach * 0.55 * out).plus(SpellVisual.Point.UP, -2.2 * t * t);
                    this.shard(at, 0.07 + 0.09 * noise(i, 6), i, 1.0 - t);
                }
            }
        }
    }

    private void tongue(SpellVisual.Point foot, SpellVisual.Point way, double height, double width, double alpha, int seed, double cold) {
        SpellVisual.Point side = sideOf(way);
        SpellVisual.Point other = way.cross(side);
        double phase = noise(seed, 11) * (Math.PI * 2);
        double at = 0.0;

        for (int k = 0; at < 1.0; k++) {
            double t = at;
            double wide = width * Math.pow(Math.sin(Math.PI * Math.pow(0.1 + 0.9 * t, 0.6)), 0.8) * Math.sqrt(clamp(alpha));
            double sway = height * 0.16 * t * t;
            SpellVisual.Point middle = foot.plus(way, height * t)
                .plus(side, sway * Math.sin(this.time * 0.45 + phase - t * 4.0))
                .plus(other, sway * Math.cos(this.time * 0.37 + phase * 1.7 - t * 3.0));
            this.cube(middle, wide, this.palette.step(0.75 * cold + 0.62 * t), alpha);
            double turn = phase + k * 2.4 + Math.floor(this.time / 4.0) * 0.8;
            this.cube(
                middle.plus(side, wide * Math.cos(turn)).plus(other, wide * Math.sin(turn)).plus(way, wide * 0.5),
                wide * 0.6,
                this.palette.step(0.75 * cold + 0.2 + 0.68 * t),
                alpha
            );
            at += Math.max(0.08, 1.7 * wide / height);
        }
    }

    private void embers(SpellVisual.Point way, double height, double wide, int count) {
        SpellVisual.Point side = sideOf(way);
        SpellVisual.Point other = way.cross(side);

        for (int i = 0; i < count; i++) {
            double period = 24.0 + 22.0 * noise(i, 21);
            double life = this.life(period, noise(i, 22));
            Random random = this.random(i + 500, period, noise(i, 22));
            double around = random.nextDouble() * (Math.PI * 2) + life * 2.0;
            double far = wide * (0.3 + random.nextDouble()) * (0.7 + 0.8 * life);
            SpellVisual.Point at = way.times(height * 1.15 * life * (0.5 + 0.5 * random.nextDouble()))
                .plus(side, far * Math.cos(around) + 0.12 * Math.sin(this.time * 0.3 + i))
                .plus(other, far * Math.sin(around));
            this.spark(at, 0.025 + 0.035 * random.nextDouble(), this.palette.at(0.15 + 0.7 * life), fade(life, 0.1, 0.5));
        }
    }

    private void motes(int count, double wide, double height) {
        for (int i = 0; i < count; i++) {
            double period = 50.0 + 40.0 * noise(i, 31);
            double life = this.life(period, noise(i, 32));
            Random random = this.random(i + 900, period, noise(i, 32));
            SpellVisual.Point at = around(random.nextDouble() * (Math.PI * 2) + 0.4 * life)
                .times(wide * Math.sqrt(random.nextDouble()))
                .plus(SpellVisual.Point.UP, 0.1 + height * life);
            double twinkle = 0.6 + 0.4 * Math.sin(this.time * 0.5 + i * 2.4);
            this.spark(at, 0.03 + 0.03 * random.nextDouble(), this.palette.at(0.4 * random.nextDouble()), twinkle * fade(life, 0.2, 0.3));
        }
    }

    private void whirl(double reach, double level, double start, double speed, double sweep, double width) {
        SpellVisual.Strip strip = new SpellVisual.Strip(20);

        for (int k = 0; k <= 20; k++) {
            double t = k / 20.0;
            SpellVisual.Point at = around(start - this.time * speed + sweep * t)
                .times(reach * (0.15 + 0.85 * t))
                .plus(SpellVisual.Point.UP, level + 0.12 * Math.sin(t * 5.0 + this.time * 0.2));
            strip.add(at, width * Math.sin(Math.PI * t), this.palette.at(0.2 + 0.6 * t), 0.7 * fade(t, 0.25, 0.4));
        }

        strip.draw();
    }

    private void orbits(SpellVisual.Point middle, double radius, int count) {
        for (int i = 0; i < count; i++) {
            SpellVisual.Point axis = new SpellVisual.Point(Math.sin(i * 2.1 + 0.5), 1.2, Math.cos(i * 2.1 + 0.5)).unit();
            SpellVisual.Point side = sideOf(axis);
            SpellVisual.Point other = axis.cross(side);
            SpellVisual.Strip strip = new SpellVisual.Strip(20);

            for (int k = 0; k <= 20; k++) {
                double t = k / 20.0;
                double around = this.time * 0.22 + i * 2.0 + t * 3.6;
                strip.add(
                    middle.plus(side, radius * Math.cos(around)).plus(other, radius * Math.sin(around)),
                    0.05 * t + 0.01,
                    this.palette.at(1.0 - 0.8 * t),
                    0.85 * t
                );
            }

            strip.draw();
        }
    }

    private void rays(SpellVisual.Point middle, double length, int count) {
        for (int i = 0; i < count; i++) {
            double tilt = Math.acos(1.0 - 2.0 * (i + 0.5) / count);
            double around = i * 2.4 + this.time * 0.03;
            SpellVisual.Point way = around(around).times(Math.sin(tilt)).plus(SpellVisual.Point.UP, Math.cos(tilt));
            double beat = 0.5 + 0.5 * Math.sin(this.time * 0.21 + i * 1.3);
            this.ray(middle, way, length * (0.6 + 0.4 * beat), 0.05 + 0.03 * length, 0.55 * (0.4 + 0.6 * beat));
        }
    }

    private void ray(SpellVisual.Point from, SpellVisual.Point way, double length, double width, double alpha) {
        SpellVisual.Strip strip = new SpellVisual.Strip(5);

        for (int k = 0; k <= 5; k++) {
            double t = k / 5.0;
            strip.add(from.plus(way, length * t), width * (0.25 + 0.75 * t), this.palette.at(0.2 + 0.6 * t), alpha * (1.0 - t));
        }

        strip.draw();
    }

    private void ripples(double reach) {
        for (int i = 0; i < 3; i++) {
            double t = this.life(26.0, i / 3.0 + 0.15);
            this.hoop(SpellVisual.Point.UP.times(0.06), SpellVisual.Point.UP, reach * t, 0.05, this.palette.heart(), 0.7 * (1.0 - t));
        }
    }

    private void shards(int count, double wide, double height, double pace) {
        for (int i = 0; i < count; i++) {
            double period = pace * (0.8 + 0.5 * noise(i, 41));
            double life = this.life(period, noise(i, 42));
            Random random = this.random(i + 300, period, noise(i, 42));
            double high = height * (0.4 + 0.6 * random.nextDouble());
            SpellVisual.Point at = around(random.nextDouble() * (Math.PI * 2))
                .times(wide * (0.45 + 0.55 * random.nextDouble()) * (0.75 + 0.35 * life))
                .plus(SpellVisual.Point.UP, 4.0 * high * life * (1.0 - life) * this.opening + 0.05);
            this.shard(at, 0.05 + 0.09 * random.nextDouble(), i, fade(life, 0.05, 0.1));
        }
    }

    private void dust(int count, double wide) {
        for (int i = 0; i < count; i++) {
            double period = 30.0 + 12.0 * noise(i, 51);
            double t = this.life(period, noise(i, 52));
            Random random = this.random(i + 700, period, noise(i, 52));
            SpellVisual.Point at = around(random.nextDouble() * (Math.PI * 2)).times(wide * (0.5 + 0.7 * t)).plus(SpellVisual.Point.UP, 0.15 + 0.35 * t);
            this.cube(at, 0.07 + 0.1 * t, mix(this.palette.heart(), 13483944, 0.5), 0.2 * fade(t, 0.2, 0.6));
        }
    }

    private void shard(SpellVisual.Point at, double size, int seed, double alpha) {
        this.cube(at, size, this.palette.step(0.2 + 0.6 * noise(seed, 62)), alpha);
    }

    private void cube(SpellVisual.Point at, double half, int color, double alpha) {
        double side = Math.round(2.0 * half / 0.0625) * 0.0625;
        if (!(side <= 0.0) && !(alpha < 0.06)) {
            double h = side / 2.0;
            SpellVisual.Point m = new SpellVisual.Point(snap(at.x() - h) + h, snap(at.y() - h) + h, snap(at.z() - h) + h);
            SpellVisual.Point eye = this.camera.minus(m);
            double opaque = this.opacity() * Math.min(1.0, alpha * 3.0);
            if (Math.abs(eye.x()) > h) {
                double x = Math.copySign(h, eye.x());
                this.face(
                    m,
                    new SpellVisual.Point(x, h, h),
                    new SpellVisual.Point(x, -h, h),
                    new SpellVisual.Point(x, -h, -h),
                    new SpellVisual.Point(x, h, -h),
                    this.argb(mix(color, this.palette.edge(), 0.22), opaque)
                );
            }

            if (Math.abs(eye.y()) > h) {
                double y = Math.copySign(h, eye.y());
                this.face(
                    m,
                    new SpellVisual.Point(h, y, h),
                    new SpellVisual.Point(-h, y, h),
                    new SpellVisual.Point(-h, y, -h),
                    new SpellVisual.Point(h, y, -h),
                    this.argb(mix(color, this.palette.heart(), 0.3), opaque)
                );
            }

            if (Math.abs(eye.z()) > h) {
                double z = Math.copySign(h, eye.z());
                this.face(
                    m,
                    new SpellVisual.Point(h, h, z),
                    new SpellVisual.Point(-h, h, z),
                    new SpellVisual.Point(-h, -h, z),
                    new SpellVisual.Point(h, -h, z),
                    this.argb(color, opaque)
                );
            }
        }
    }

    private void face(SpellVisual.Point m, SpellVisual.Point a, SpellVisual.Point b, SpellVisual.Point c, SpellVisual.Point d, int argb) {
        this.canvas.quad(m.plus(a), argb, m.plus(b), argb, m.plus(c), argb, m.plus(d), argb, false);
    }

    private static double snap(double value) {
        return Math.round(value / 0.0625) * 0.0625;
    }

    private void ember(SpellVisual.Point middle, double radius) {
        double cell = Math.max(2.0, Math.round(radius * 0.42 / 0.0625)) * 0.0625;
        int reach = (int)Math.ceil(radius / cell) + 1;
        int beat = (int)Math.floor(this.time / 3.0);

        for (int x = -reach; x <= reach; x++) {
            for (int y = -reach; y <= reach; y++) {
                for (int z = -reach; z <= reach; z++) {
                    double distance = Math.sqrt(x * x + y * y + z * z) * cell / radius;
                    int seed = (x * 31 + y) * 31 + z;
                    double rough = 1.0 + 0.3 * (noise(seed, beat) - 0.5);
                    if (distance <= rough && distance > 0.45) {
                        this.cube(
                            middle.plus(new SpellVisual.Point(x * cell, y * cell, z * cell)),
                            cell / 2.0,
                            this.palette.step(0.1 + 0.5 * noise(seed, beat + 7) * distance + 0.12 * y / reach),
                            1.0
                        );
                    }
                }
            }
        }
    }

    private void drop(SpellVisual.Point at, SpellVisual.Point way, double size, double alpha) {
        this.cube(at, size, this.palette.step(0.3), alpha);
        this.cube(at.plus(way, -1.6 * size), size * 0.6, this.palette.step(0.6), alpha);
    }

    private void spark(SpellVisual.Point at, double size, int color, double alpha) {
        this.cube(at, Math.max(size, 0.03125), color, alpha);
    }

    private SpellVisual.Point uncovered(SpellVisual.Point at) {
        return !(at.y() >= 0.03) && !(this.camera.y() <= 0.03) ? at.plus(this.camera.minus(at), (0.03 - at.y()) / (this.camera.y() - at.y())) : at;
    }

    private void glow(SpellVisual.Point at, double radius, int color, double alpha) {
        SpellVisual.Point toCamera = this.camera.minus(at).unit();
        SpellVisual.Point right = sideOf(toCamera);
        SpellVisual.Point up = toCamera.cross(right);
        int center = this.argb(color, alpha * 0.6);
        int middle = this.argb(color, alpha * 0.25);
        int edge = this.argb(color, 0.0);
        int sides = 12;

        for (int i = 0; i < sides; i++) {
            SpellVisual.Point a = right.times(Math.cos((Math.PI * 2) * i / sides)).plus(up, Math.sin((Math.PI * 2) * i / sides));
            SpellVisual.Point b = right.times(Math.cos((Math.PI * 2) * (i + 1) / sides)).plus(up, Math.sin((Math.PI * 2) * (i + 1) / sides));
            SpellVisual.Point heart = this.uncovered(at);
            SpellVisual.Point innerA = this.uncovered(at.plus(a, radius * 0.45));
            SpellVisual.Point innerB = this.uncovered(at.plus(b, radius * 0.45));
            this.canvas.quad(heart, center, innerA, middle, innerB, middle, heart, center, true);
            this.canvas.quad(innerA, middle, this.uncovered(at.plus(a, radius)), edge, this.uncovered(at.plus(b, radius)), edge, innerB, middle, true);
        }
    }

    private void hoop(SpellVisual.Point middle, SpellVisual.Point axis, double radius, double width, int color, double alpha) {
        if (!(radius <= 0.0) && !(alpha <= 0.0)) {
            SpellVisual.Point side = sideOf(axis);
            SpellVisual.Point other = axis.cross(side);
            double half = Math.max(0.03125, 0.28 * width * Math.sqrt(clamp(alpha)));
            int count = Math.clamp((int)((Math.PI * 2) * radius / (2.6 * half)), 8, 110);

            for (int i = 0; i < count; i++) {
                double angle = (Math.PI * 2) * i / count + this.time * 0.01;
                double far = radius + width * 0.5 * (noise(i, 71) - 0.5);
                this.cube(
                    middle.plus(side, far * Math.cos(angle)).plus(other, far * Math.sin(angle)),
                    half * (0.7 + 0.6 * noise(i, 72)),
                    i % 3 == 0 ? mix(color, this.palette.edge(), 0.4) : color,
                    alpha
                );
            }
        }
    }

    private void ink(SpellVisual.Point middle, SpellVisual.Point axis, double radius, double width, int color, double alpha) {
        SpellVisual.Point side = sideOf(axis);
        SpellVisual.Point other = axis.cross(side);
        int sides = Math.clamp((int)(18.0 + 10.0 * radius), 20, 72);
        int bright = this.argb(color, alpha);
        int none = this.argb(color, 0.0);
        double inner = Math.max(0.0, radius - width);
        double outer = radius + width;
        SpellVisual.Point before = side;

        for (int i = 1; i <= sides; i++) {
            SpellVisual.Point next = side.times(Math.cos((Math.PI * 2) * i / sides)).plus(other, Math.sin((Math.PI * 2) * i / sides));
            this.canvas
                .quad(
                    middle.plus(before, inner),
                    none,
                    middle.plus(before, radius),
                    bright,
                    middle.plus(next, radius),
                    bright,
                    middle.plus(next, inner),
                    none,
                    true
                );
            this.canvas
                .quad(
                    middle.plus(before, radius),
                    bright,
                    middle.plus(before, outer),
                    none,
                    middle.plus(next, outer),
                    none,
                    middle.plus(next, radius),
                    bright,
                    true
                );
            before = next;
        }
    }

    private int argb(int rgb, double alpha) {
        return (int)Math.round(255.0 * clamp(alpha * this.strength)) << 24 | rgb & 16777215;
    }

    private double life(double period, double offset) {
        double turns = this.time / period + offset;
        return turns - Math.floor(turns);
    }

    private Random random(int seed, double period, double offset) {
        Random random = new Random(seed * 7919L + (long)Math.floor(this.time / period + offset) * 104729L);
        random.nextInt();
        return random;
    }

    private static double noise(int seed, int salt) {
        long h = seed * -7046029254386353131L + salt * -4417276706812531889L;
        h = (h ^ h >>> 31) * -4658895280553007687L;
        return (h >>> 11) * 1.110223E-16F;
    }

    private static SpellVisual.Point around(double angle) {
        return new SpellVisual.Point(Math.cos(angle), 0.0, Math.sin(angle));
    }

    private static SpellVisual.Point ball(Random random) {
        double y = random.nextDouble() * 2.0 - 1.0;
        return around(random.nextDouble() * (Math.PI * 2)).times(Math.sqrt(1.0 - y * y)).plus(SpellVisual.Point.UP, y);
    }

    private static SpellVisual.Point sideOf(SpellVisual.Point way) {
        return way.cross(Math.abs(way.y()) < 0.9 ? SpellVisual.Point.UP : new SpellVisual.Point(1.0, 0.0, 0.0)).unit();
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
        int r = (int)Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * t);
        int g = (int)Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * t);
        int b = (int)Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return r << 16 | g << 8 | b;
    }

    public interface Canvas {
        void quad(
            SpellVisual.Point var1,
            int var2,
            SpellVisual.Point var3,
            int var4,
            SpellVisual.Point var5,
            int var6,
            SpellVisual.Point var7,
            int var8,
            boolean var9
        );
    }

    public enum Kind {
        JET,
        SPREAD,
        HALO,
        ORB,
        STREAM,
        STAR,
        RAIN,
        BALL,
        SHOT,
        WALL,
        BOLTS,
        RIBBON,
        BURST;

        public static SpellVisual.Kind of(Seal.Form form, boolean reversed) {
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

    private record Palette(int heart, int body, int edge, int tail) {
        private int step(double t) {
            return this.at(Math.round(SpellVisual.clamp(t) * 6.0) / 6.0);
        }

        private int at(double t) {
            double x = SpellVisual.clamp(t) * 3.0;
            return x < 1.0
                ? SpellVisual.mix(this.heart, this.body, x)
                : (x < 2.0 ? SpellVisual.mix(this.body, this.edge, x - 1.0) : SpellVisual.mix(this.edge, this.tail, x - 2.0));
        }
    }

    public record Point(double x, double y, double z) {
        public static final SpellVisual.Point ZERO = new SpellVisual.Point(0.0, 0.0, 0.0);
        static final SpellVisual.Point UP = new SpellVisual.Point(0.0, 1.0, 0.0);

        SpellVisual.Point plus(SpellVisual.Point o) {
            return new SpellVisual.Point(this.x + o.x, this.y + o.y, this.z + o.z);
        }

        SpellVisual.Point plus(SpellVisual.Point o, double times) {
            return new SpellVisual.Point(this.x + o.x * times, this.y + o.y * times, this.z + o.z * times);
        }

        SpellVisual.Point minus(SpellVisual.Point o) {
            return new SpellVisual.Point(this.x - o.x, this.y - o.y, this.z - o.z);
        }

        SpellVisual.Point times(double k) {
            return new SpellVisual.Point(this.x * k, this.y * k, this.z * k);
        }

        SpellVisual.Point cross(SpellVisual.Point o) {
            return new SpellVisual.Point(this.y * o.z - this.z * o.y, this.z * o.x - this.x * o.z, this.x * o.y - this.y * o.x);
        }

        double length() {
            return Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
        }

        SpellVisual.Point unit() {
            double length = this.length();
            return length < 1.0E-9 ? UP : this.times(1.0 / length);
        }
    }

    public record Shape(
        SpellVisual.Kind kind,
        @Nullable SpellElement element,
        double ring,
        double size,
        double power,
        double spin,
        double inwards,
        SpellVisual.Point aim,
        boolean blocked
    ) {
    }

    private final class Strip {
        private final SpellVisual.Point[] points;
        private final double[] widths;
        private final int[] colors;
        private final double[] alphas;
        private int size;

        private Strip(int segments) {
            this.points = new SpellVisual.Point[segments + 1];
            this.widths = new double[segments + 1];
            this.colors = new int[segments + 1];
            this.alphas = new double[segments + 1];
        }

        private void add(SpellVisual.Point at, double width, int color, double alpha) {
            this.points[this.size] = at;
            this.widths[this.size] = width;
            this.colors[this.size] = color;
            this.alphas[this.size++] = alpha;
        }

        private void draw() {
            for (int i = 1; i < this.size; i++) {
                double thick = Math.max(0.0625, this.widths[i - 1] + this.widths[i]);
                SpellVisual.Point along = this.points[i].minus(this.points[i - 1]);
                int steps = Math.clamp((int)Math.ceil(along.length() / thick), 1, 12);

                for (int k = 0; k < steps; k++) {
                    double t = (k + 0.5) / steps;
                    double alpha = this.alphas[i - 1] + (this.alphas[i] - this.alphas[i - 1]) * t;
                    double wide = this.widths[i - 1] + (this.widths[i] - this.widths[i - 1]) * t;
                    SpellVisual.this.cube(this.points[i - 1].plus(along, t), wide * Math.sqrt(SpellVisual.clamp(alpha)), this.colors[i], alpha);
                }
            }
        }
    }
}
