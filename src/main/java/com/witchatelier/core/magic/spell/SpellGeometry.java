package com.witchatelier.core.magic.spell;

import java.util.ArrayList;
import java.util.List;

public record SpellGeometry(Seal seal, double power, double radius) {
    private static final double MAX_RANGE = 24.0;

    public SpellGeometry(Seal seal) {
        this(seal, seal.power(), Math.max(0.5, seal.side() / 64.0));
    }

    public static SpellVisual.Point aim(Seal seal) {
        if (seal.feat() != Seal.Feat.RIBBON) {
            double[] drift = seal.aim();
            double length = Math.sqrt(1.0 + 4.0 * (drift[0] * drift[0] + drift[1] * drift[1]));
            return new SpellVisual.Point(2.0 * drift[0] / length, 1.0 / length, 2.0 * drift[1] / length);
        } else {
            double[] way = seal.stretchWay();
            return way[0] == 0.0 && way[1] == 0.0 ? new SpellVisual.Point(1.0, 0.0, 0.0) : new SpellVisual.Point(way[0], 0.0, way[1]);
        }
    }

    public double beam() {
        return (this.seal.sights() > 0 ? 0.6 : 1.0) * this.radius / Math.sqrt(this.seal.stretch());
    }

    public double wallDistance() {
        return this.radius + 0.6;
    }

    public double wallHeight() {
        return Math.min(8.0, (1.5 + this.power) * this.seal.reach());
    }

    public double wallHalfWidth() {
        return SpellVisual.Point.ZERO.equals(this.wallSide()) ? 0.0 : Math.min(8.0, (1.0 + this.power) * this.seal.reach());
    }

    private SpellVisual.Point wallSide() {
        if (this.seal.overflow() == Seal.Overflow.WALL) {
            return SpellVisual.Point.ZERO;
        }

        double[] drift = this.seal.drift();
        double length = Math.hypot(drift[0], drift[1]);
        return length < 0.5 ? SpellVisual.Point.ZERO : new SpellVisual.Point(drift[0] / length, 0.0, drift[1] / length);
    }

    public List<SpellVisual.Point> wall() {
        SpellVisual.Point side = this.wallSide();
        double half = this.wallHalfWidth();
        double far = this.wallDistance();
        List<SpellVisual.Point> foot = new ArrayList<>();
        int around = (int)Math.ceil((Math.PI * 4) * far);

        for (int i = 0; half == 0.0 && i < around; i++) {
            double angle = (Math.PI * 2) * i / around;
            foot.add(new SpellVisual.Point(far * Math.cos(angle), 0.0, far * Math.sin(angle)));
        }

        for (double d = -half; half > 0.0 && d <= half + 1.0E-6; d += 0.5) {
            foot.add(new SpellVisual.Point(far * side.x() - d * side.z(), 0.0, far * side.z() + d * side.x()));
        }

        List<SpellVisual.Point> wall = new ArrayList<>();

        for (double y = 0.5; y < Math.max(1.0, this.wallHeight()); y++) {
            for (SpellVisual.Point point : foot) {
                wall.add(new SpellVisual.Point(point.x(), y, point.z()));
            }
        }

        return wall;
    }

    public double surgeHeight() {
        return Math.min(12.0, (2.0 + 1.5 * this.power) * this.seal.reach());
    }

    public List<List<SpellVisual.Point>> spikes() {
        double foot = this.radius + 0.9;
        int count = Math.clamp(Math.round((Math.PI * 2) * foot / 1.6), 4, 20);
        List<List<SpellVisual.Point>> spikes = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2) * i / count;
            int height = Math.clamp(Math.round((1.0 + this.power) * (i % 2 == 0 ? 1.0 : 0.5)), 1, 6);
            List<SpellVisual.Point> spike = new ArrayList<>();

            for (int j = 0; j < height; j++) {
                double far = foot + 0.35 * j;
                spike.add(new SpellVisual.Point(far * Math.cos(angle), 0.5 + j, far * Math.sin(angle)));
            }

            spikes.add(spike);
        }

        return spikes;
    }

    public double plateauRadius() {
        return Math.min(4.0, this.radius * this.seal.expansion()) + 0.45;
    }

    public int pillarHeight() {
        return Math.min(12, (int)Math.round(this.columnLength() / 2.0));
    }

    public int ribbonLength() {
        return (int)Math.min(24.0, Math.round((4.0 + 4.0 * this.power) * this.seal.stretch()));
    }

    public int bridgeLength() {
        return (int)Math.round(this.columnLength());
    }

    public SpellVisual.Shape shape(SpellVisual.Point aim, Influence influence) {
        SpellElement element = this.seal.element();
        boolean surge = this.seal.carries();
        SpellVisual.Kind var10000;
        if (element == null) {
            var10000 = SpellVisual.Kind.BURST;
        } else if (this.seal.feat() == Seal.Feat.RIBBON) {
            var10000 = SpellVisual.Kind.RIBBON;
        } else {
            switch (this.seal.overflow()) {
                case WALL:
                    var10000 = SpellVisual.Kind.WALL;
                    break;
                case POUR:
                    var10000 = SpellVisual.Kind.SPREAD;
                    break;
                default:
                    var10000 = SpellVisual.Kind.of(this.seal.form(), this.seal.reversed());
            }
        }

        SpellVisual.Kind kind = var10000;

        double size = switch (kind) {
            case JET -> surge ? this.surgeHeight() : (this.seal.form() == Seal.Form.LAUNCH ? 1.5 + 0.5 * this.power : this.columnLength());
            case SPREAD -> this.spreadReach();
            case HALO -> this.haloReach();
            case ORB -> element.kin() == SpellElement.WIND ? this.levitationHeight() : this.focusHeight();
            case STREAM -> this.pullReach();
            case BALL -> this.orbRadius();
            case SHOT -> this.projectionLength();
            case BOLTS -> this.boltLength();
            case RIBBON -> this.ribbonLength();
            case STAR -> this.pointHeight();
            case RAIN -> this.rainReach();
            case WALL -> this.wallHeight();
            case BURST -> 2.0 + 2.0 * this.radius;
        };
        double spin = this.seal.form() == Seal.Form.PULL ? this.seal.spin() : Math.min(1.0, influence.swirl());

        double inwards = switch (kind) {
            case JET -> this.tapers() ? 1.0 : 0.0;
            case STREAM -> this.pullInwards();
            case BOLTS -> this.bolts();
            case WALL -> this.wallHalfWidth();
            default -> 0.0;
        };
        return new SpellVisual.Shape(
            kind,
            element,
            kind == SpellVisual.Kind.JET && !surge ? this.beam() : this.radius,
            size,
            this.power,
            spin,
            inwards,
            kind == SpellVisual.Kind.WALL ? this.wallSide() : (surge ? SpellVisual.Point.UP : aim),
            false
        );
    }

    public double columnLength() {
        return Math.min(24.0, (3.0 + 5.0 * this.power) * this.seal.reach());
    }

    public double spreadReach() {
        return Math.min(
            12.0,
            this.seal.form() == Seal.Form.RAW
                ? (1.0 + 0.5 * this.power) * this.seal.expansion() * this.seal.stretch()
                : (1.5 + 1.5 * this.power) * this.seal.reach()
        );
    }

    public double haloReach() {
        return (2.0 + 2.0 * this.power) * this.seal.reach();
    }

    public double levitationHeight() {
        return Math.min(24.0, (1.5 + 2.0 * this.power) * this.seal.reach());
    }

    public double focusHeight() {
        return Math.min(this.levitationHeight(), 1.0 + 0.5 * this.power);
    }

    public double pullReach() {
        return Math.min(12.0, (3.0 + 3.0 * this.power) * this.seal.reach());
    }

    public double pullInwards() {
        return Math.abs(this.seal.spin()) > 0.9 ? 0.0 : (this.seal.reversed() ? -1.0 : 1.0);
    }

    public double rainReach() {
        return Math.min(12.0, (1.5 + this.power) * this.seal.expansion() * this.seal.stretch());
    }

    public double orbRadius() {
        return Math.min(8.0, (1.0 + 0.7 * this.power) * this.seal.expansion() * this.seal.stretch());
    }

    public double projectionLength() {
        return Math.min(24.0, (5.0 + 6.0 * this.power) * this.seal.reach());
    }

    public boolean tapers() {
        return this.seal.count(SpellSign.POINTING) > 0;
    }

    public double beamAt(double beam, double share) {
        return this.tapers() ? beam * (1.0 - 0.9 * share) : beam;
    }

    public int bolts() {
        return Math.min(12, this.seal.count(SpellSign.PIERCING));
    }

    public double boltLength() {
        return Math.min(24.0, (6.0 + 5.0 * this.power) * this.seal.reach());
    }

    public static double boltLane(int bolt, int bolts, double ring) {
        return bolts < 2 ? 0.0 : 1.4 * ring * (bolt / (bolts - 1.0) - 0.5);
    }

    public double pointHeight() {
        return 0.6 + 0.4 * this.power;
    }
}
