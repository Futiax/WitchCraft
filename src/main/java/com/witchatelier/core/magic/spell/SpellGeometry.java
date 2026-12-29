package com.witchatelier.core.magic.spell;

import java.util.ArrayList;
import java.util.List;

/** How far a seal's spell goes, in blocks. The engine, the visuals and the codex all measure it here. */
public record SpellGeometry(Seal seal, double power, double radius) {
    private static final double MAX_RANGE = 24.0;

    public SpellGeometry(Seal seal) {
        this(seal, seal.power(), Math.max(0.5, seal.side() / 64.0));
    }

    /** Unit vector the spell is aimed along; x and z along the drawing, y out of it. Rain falls down whatever this says. */
    public static SpellVisual.Point aim(Seal seal) {
        if (seal.feat() == Seal.Feat.RIBBON) {
            double[] way = seal.stretchWay();
            return way[0] == 0.0 && way[1] == 0.0 ? new SpellVisual.Point(1.0, 0.0, 0.0) : new SpellVisual.Point(way[0], 0.0, way[1]);
        }
        double[] drift = seal.aim();
        double length = Math.sqrt(1.0 + 4.0 * (drift[0] * drift[0] + drift[1] * drift[1]));
        return new SpellVisual.Point(2.0 * drift[0] / length, 1.0 / length, 2.0 * drift[1] / length);
    }

    /** Half width of what comes out of the seal, when it is aimed. */
    public double beam() {
        return (this.seal.sights() > 0 ? 0.6 : 1.0) * this.radius * this.seal.packing() / Math.sqrt(this.seal.stretch());
    }

    /** Whether the wind blows over the ring itself and leaves the middle alone. */
    public boolean standsOnRing() {
        return this.seal.element() != null && this.seal.element().kin() == SpellElement.WIND && this.seal.form() == Seal.Form.COLUMN && this.seal.overflow() == Seal.Overflow.NONE
                && !this.seal.reversed() && !this.seal.carries() && this.seal.feat() == null && this.seal.keepsToRing();
    }

    /** From the middle of the seal to its walls. */
    public double wallDistance() {
        return this.radius + 0.6;
    }

    public double wallHeight() {
        return Math.min(8.0, (1.5 + this.power) * this.seal.reach());
    }

    /** Half width of a wall on one side, or 0 when it goes all around. */
    public double wallHalfWidth() {
        return SpellVisual.Point.ZERO.equals(wallSide()) ? 0.0 : Math.min(8.0, (1.0 + this.power) * this.seal.reach());
    }

    /** Unit vector to the only side that has a wall, or zero when it goes all around. */
    private SpellVisual.Point wallSide() {
        if (this.seal.overflow() == Seal.Overflow.WALL) {
            return SpellVisual.Point.ZERO;
        }
        double[] drift = this.seal.drift();
        double length = Math.hypot(drift[0], drift[1]);
        return length < 0.5 ? SpellVisual.Point.ZERO : new SpellVisual.Point(drift[0] / length, 0.0, drift[1] / length);
    }

    /** Points of a wall at most half a block apart, from the ground up. */
    public List<SpellVisual.Point> wall() {
        SpellVisual.Point side = wallSide();
        double half = wallHalfWidth();
        double far = wallDistance();
        List<SpellVisual.Point> foot = new ArrayList<>();
        int around = (int) Math.ceil(4.0 * Math.PI * far);
        for (int i = 0; half == 0.0 && i < around; i++) {
            double angle = Math.PI * 2.0 * i / around;
            foot.add(new SpellVisual.Point(far * Math.cos(angle), 0.0, far * Math.sin(angle)));
        }
        for (double d = -half; half > 0.0 && d <= half + 1.0E-6; d += 0.5) {
            foot.add(new SpellVisual.Point(far * side.x() - d * side.z(), 0.0, far * side.z() + d * side.x()));
        }
        List<SpellVisual.Point> wall = new ArrayList<>();
        for (double y = 0.5; y < Math.max(1.0, wallHeight()); y++) {
            for (SpellVisual.Point point : foot) {
                wall.add(new SpellVisual.Point(point.x(), y, point.z()));
            }
        }
        return wall;
    }

    /** How high a surge of water carries things. */
    public double surgeHeight() {
        return Math.min(MAX_RANGE / 2.0, (2.0 + 1.5 * this.power) * this.seal.reach());
    }

    /** Middles of the blocks of the crystals that burst out around the ring, each one from the ground up. */
    public List<List<SpellVisual.Point>> spikes() {
        double foot = this.radius + 0.9;
        int count = (int) Math.clamp(Math.round(Math.PI * 2.0 * foot / 1.6), 4, 20);
        List<List<SpellVisual.Point>> spikes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            // Never the same height next to each other
            int height = (int) Math.clamp(Math.round((1.0 + this.power) * (i % 2 == 0 ? 1.0 : 0.5)), 1, 6);
            List<SpellVisual.Point> spike = new ArrayList<>();
            for (int j = 0; j < height; j++) {
                double far = foot + 0.35 * j;
                spike.add(new SpellVisual.Point(far * Math.cos(angle), 0.5 + j, far * Math.sin(angle)));
            }
            spikes.add(spike);
        }
        return spikes;
    }

    /** From the middle of the seal to the edge of the ground it raises. */
    public double plateauRadius() {
        return Math.min(4.0, this.radius * this.seal.expansion()) + 0.45;
    }

    /** In blocks, as is that of a pillar. */
    public int pillarHeight() {
        return Math.min(12, (int) Math.round(columnLength() / 2.0));
    }

    public int ribbonLength() {
        return (int) Math.min(MAX_RANGE, Math.round((4.0 + 4.0 * this.power) * this.seal.stretch()));
    }

    public int bridgeLength() {
        return (int) Math.round(columnLength());
    }

    /** What the spell looks like while nothing stands in its way. */
    public SpellVisual.Shape shape(SpellVisual.Point aim, Influence influence) {
        SpellElement element = this.seal.element();
        if (standsOnRing()) {
            // Drops, if there are any, are easier to see than the wind that holds them
            return new SpellVisual.Shape(SpellVisual.Kind.WALL, influence.isWet() ? SpellElement.WATER : element, this.radius, Math.min(wallHeight(), columnLength()), this.power, 0.0, 0.0,
                    SpellVisual.Point.UP, false, this.seal.figure(), SpellVisual.Hold.of(this.seal));
        }
        boolean surge = this.seal.carries();
        SpellVisual.Kind kind = element == null ? SpellVisual.Kind.BURST : this.seal.feat() == Seal.Feat.RIBBON ? SpellVisual.Kind.RIBBON : switch (this.seal.overflow()) {
            case WALL -> SpellVisual.Kind.WALL;
            case POUR -> SpellVisual.Kind.SPREAD;
            default -> SpellVisual.Kind.of(this.seal.form(), this.seal.reversed());
        };
        double size = switch (kind) {
            case JET -> surge ? surgeHeight() : this.seal.form() == Seal.Form.LAUNCH ? 1.5 + 0.5 * this.power : columnLength();
            case SPREAD -> element == SpellElement.SHELTER ? shelterReach() : spreadReach();
            case HALO -> haloReach();
            case ORB -> element.kin() == SpellElement.WIND ? levitationHeight() : focusHeight();
            case STREAM -> pullReach();
            case BALL -> orbRadius();
            case SHOT -> projectionLength();
            case BOLTS -> boltLength();
            case RIBBON -> ribbonLength();
            case STAR -> pointHeight();
            case RAIN -> rainReach();
            case WALL -> wallHeight();
            case BURST -> 2.0 + 2.0 * this.radius;
        };
        double spin = this.seal.form() == Seal.Form.PULL ? this.seal.spin() : Math.min(1.0, influence.swirl()) * turning();
        double inwards = switch (kind) {
            case JET -> tapers() ? 1.0 : 0.0;
            case BOLTS -> bolts();
            case WALL -> wallHalfWidth();
            case STREAM -> pullInwards();
            case ORB, SHOT -> this.seal.packing();
            default -> 0.0;
        };
        return new SpellVisual.Shape(kind, element, kind == SpellVisual.Kind.JET && !surge ? beam() : this.radius, size, this.power, spin, inwards,
                kind == SpellVisual.Kind.WALL ? wallSide() : surge ? SpellVisual.Point.UP : aim, false, this.seal.figure(), SpellVisual.Hold.of(this.seal));
    }

    /** 1 when it whirls clockwise on the drawing, -1 the other way. */
    public double turning() {
        return this.seal.spin() < 0.0 ? -1.0 : 1.0;
    }

    /** What is held stays close to the seal, like the shaft of a wand. */
    public double columnLength() {
        if (this.seal.count(SpellSign.HOLDING) > 0) {
            return Math.min(6.0, (1.0 + 0.8 * this.power) * this.seal.reach());
        }
        return Math.min(MAX_RANGE, (3.0 + 5.0 * this.power) * this.seal.reach());
    }

    public double spreadReach() {
        return Math.min(MAX_RANGE / 2.0, this.seal.form() == Seal.Form.RAW ? (1.0 + 0.5 * this.power) * this.seal.expansion() * this.seal.stretch() : (1.5 + 1.5 * this.power) * this.seal.reach() * this.seal.packing());
    }

    /** How far no rain gets in: no farther than the ring if signs of Regions say so. */
    public double shelterReach() {
        return this.seal.covers(4.0 * this.radius, 0.0) ? Math.min(MAX_RANGE / 2.0, (2.0 + 2.0 * this.power) * this.seal.expansion()) : this.radius;
    }

    public double haloReach() {
        return Math.min(MAX_RANGE / 2.0, (2.0 + 2.0 * this.power) * this.seal.reach());
    }

    public double levitationHeight() {
        return Math.min(MAX_RANGE, (1.5 + 2.0 * this.power) * this.seal.reach());
    }

    public double focusHeight() {
        return Math.min(levitationHeight(), (1.0 + 0.5 * this.power) * this.seal.reach());
    }

    public double pullReach() {
        return Math.min(MAX_RANGE / 2.0, (3.0 + 3.0 * this.power) * this.seal.reach());
    }

    /** 1 when it draws in, -1 when it pushes away, 0 when it only whirls. */
    public double pullInwards() {
        return Math.abs(this.seal.spin()) > 0.9 ? 0.0 : this.seal.reversed() ? -1.0 : 1.0;
    }

    public double rainReach() {
        return Math.min(MAX_RANGE / 2.0, (1.5 + this.power) * this.seal.expansion() * this.seal.stretch() * this.seal.packing());
    }

    public double orbRadius() {
        return Math.min(8.0, (1.0 + 0.7 * this.power) * this.seal.expansion() * this.seal.stretch() * this.seal.packing());
    }

    /** Size of what a shot leaves where it bursts out. */
    public double shotRadius() {
        return SpellVisual.shotRadius(this.power) * this.seal.packing();
    }

    /** From the middle of a floating ball to where it is felt. */
    public double focusRadius() {
        return (0.8 + 0.4 * this.power) * this.seal.packing();
    }

    public double projectionLength() {
        return Math.min(MAX_RANGE, (5.0 + 6.0 * this.power) * this.seal.reach());
    }

    /** Whether what leaves the seal narrows down to a point. */
    public boolean tapers() {
        return this.seal.count(SpellSign.POINTING) > 0;
    }

    /** Half width of a jet at a share of its length. */
    public double beamAt(double beam, double share) {
        return tapers() ? beam * (1.0 - 0.9 * share) : beam;
    }

    public int bolts() {
        return Math.min(12, this.seal.count(SpellSign.PIERCING));
    }

    public double boltLength() {
        return Math.min(MAX_RANGE, (6.0 + 5.0 * this.power) * this.seal.reach());
    }

    /** How far from the middle a bolt leaves: side by side across the ring. */
    public static double boltLane(int bolt, int bolts, double ring) {
        return bolts < 2 ? 0.0 : 1.4 * ring * (bolt / (bolts - 1.0) - 0.5);
    }

    public double pointHeight() {
        return 0.6 + 0.4 * this.power;
    }
}
