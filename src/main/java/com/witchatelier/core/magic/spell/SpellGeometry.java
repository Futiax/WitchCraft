package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.spell.Seal.Form;
import com.witchatelier.core.magic.spell.SpellVisual.Kind;
import com.witchatelier.core.magic.spell.SpellVisual.Point;
import com.witchatelier.core.magic.spell.SpellVisual.Shape;

public record SpellGeometry(Seal seal, double power, double radius) {
    private static final double MAX_RANGE = 24.0;

    public SpellGeometry(Seal seal) {
        this(seal, seal.power(), Math.max(0.5, seal.side() / 64.0));
    }

    public static Point aim(Seal seal) {
        double[] drift = seal.aim();
        double length = Math.sqrt(1.0 + 4.0 * (drift[0] * drift[0] + drift[1] * drift[1]));
        return new Point(2.0 * drift[0] / length, 1.0 / length, 2.0 * drift[1] / length);
    }

    public double beam() {
        return this.seal.sights() > 0 ? 0.6 * this.radius : this.radius;
    }

    public Shape shape(Point aim, Influence influence) {
        SpellElement element = this.seal.element();
        Kind kind = element == null ? Kind.BURST : Kind.of(this.seal.form(), this.seal.reversed());

        double size = switch (kind) {
            case JET -> this.seal.form() == Form.LAUNCH ? 1.5 + 0.5 * this.power : this.columnLength();
            case SPREAD -> this.spreadReach();
            case HALO -> this.haloReach();
            case ORB -> element.kin() == SpellElement.WIND ? this.levitationHeight() : this.focusHeight();
            case STREAM -> this.pullReach();
            case BALL -> this.orbRadius();
            case SHOT -> this.projectionLength();
            case STAR -> this.pointHeight();
            case RAIN -> this.rainReach();
            case BURST -> 2.0 + 2.0 * this.radius;
        };
        double spin = this.seal.form() == Form.PULL ? this.seal.spin() : Math.min(1.0, influence.swirl());

        double inwards = switch (kind) {
            case JET, SHOT -> this.pierced();
            case STREAM -> this.seal.form() == Form.REFUSE ? -1.0 : this.pullInwards();
            default -> 0.0;
        };
        return new Shape(kind, element, kind == Kind.JET ? this.beam() : this.radius, size, this.power, spin, inwards, aim, false);
    }

    public double columnLength() {
        return Math.min(24.0, (3.0 + 5.0 * this.power) * this.seal.reach());
    }

    public double spreadReach() {
        return Math.min(12.0, this.seal.form() == Form.RAW ? (1.0 + 0.5 * this.power) * this.seal.expansion() : (1.5 + 1.5 * this.power) * this.seal.reach());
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
        return Math.min(12.0, (1.5 + this.power) * this.seal.expansion());
    }

    public double orbRadius() {
        return Math.min(8.0, (1.0 + 0.7 * this.power) * this.seal.expansion());
    }

    public double projectionLength() {
        return Math.min(24.0, (5.0 + 6.0 * this.power) * this.seal.reach());
    }

    public int pierced() {
        return 3 * Math.min(4, this.seal.count(SpellSign.PIERCING));
    }

    public double pointHeight() {
        return 0.6 + 0.4 * this.power;
    }
}
