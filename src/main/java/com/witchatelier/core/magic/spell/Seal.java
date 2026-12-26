package com.witchatelier.core.magic.spell;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

public record Seal(
    int[] ring,
    int[] content,
    double centerU,
    double centerV,
    double side,
    @Nullable SpellElement element,
    double sigilScore,
    double sigilSide,
    List<Seal.Sign> signs,
    boolean empty,
    int linked
) {
    private static final double NOMINAL_SHARE = 0.21875;
    private static final double NEAT = 95.0;
    private static final double SCRIBBLED = 0.4;
    private static final double LINK_GAIN = 0.45;
    private static final int MAX_LINKED = 9;
    private static final double WHIRLING_LOSS = 0.4;
    private static final double MAX_IMBALANCE = 1.25;

    Seal linkedTo(int alike) {
        return new Seal(
            this.ring, this.content, this.centerU, this.centerV, this.side, this.element, this.sigilScore, this.sigilSide, this.signs, this.empty, alike
        );
    }

    Seal with(Seal outer) {
        List<Seal.Sign> all = new ArrayList<>(this.signs);

        for (Seal.Sign sign : outer.signs) {
            all.add(
                new Seal.Sign(
                    sign.type(),
                    sign.u() - outer.centerU + this.centerU,
                    sign.v() - outer.centerV + this.centerV,
                    sign.dirU(),
                    sign.dirV(),
                    sign.length(),
                    sign.score()
                )
            );
        }

        return new Seal(
            this.ring,
            join(this.content, outer.content),
            this.centerU,
            this.centerV,
            this.side,
            this.element,
            this.sigilScore,
            this.sigilSide,
            List.copyOf(all),
            this.empty,
            this.linked
        );
    }

    private static int[] join(int[] first, int[] second) {
        return IntStream.concat(Arrays.stream(first), Arrays.stream(second)).toArray();
    }

    private @Nullable SpellSign leading() {
        Map<SpellSign, Double> weights = new EnumMap<>(SpellSign.class);

        for (Seal.Sign sign : this.signs) {
            if (sign.type().manifests()) {
                weights.merge(sign.type(), sign.length(), Double::sum);
            }
        }

        if (weights.containsKey(SpellSign.CRUSH)) {
            return SpellSign.CRUSH;
        }

        if (weights.size() > 1) {
            weights.remove(SpellSign.CONVERGENCE);
        }

        if (weights.containsKey(SpellSign.RAIN)
            || weights.containsKey(SpellSign.ORB)
            || weights.containsKey(SpellSign.PIERCING)
            || this.count(SpellSign.HOLDING) > 0) {
            weights.remove(SpellSign.COLUMN);
        }

        if (this.element == SpellElement.REPETITION) {
            weights.remove(SpellSign.COLUMN);
        }

        if (weights.containsKey(SpellSign.COLUMN)) {
            weights.remove(SpellSign.LEVITATION);
        }

        return weights.entrySet().stream().max(Entry.comparingByValue()).map(Entry::getKey).orElse(null);
    }

    public Seal.Form form() {
        SpellSign leading = this.leading();
        return leading == null ? Seal.Form.RAW : (this.hovers() ? Seal.Form.LEVITATION : Seal.Form.of(leading));
    }

    private boolean hovers() {
        return this.element != null && !this.element.isSolid() && !this.element.pushes() && this.isRaisedLevel();
    }

    private boolean isRaisedLevel() {
        return this.leading() == SpellSign.COLUMN && this.count(SpellSign.STABILITY) > 0 && !this.reversed() && this.isBalanced();
    }

    private List<Seal.Sign> mainSigns() {
        SpellSign leading = this.leading();
        return this.signs.stream().filter(s -> s.type() == leading).toList();
    }

    private boolean isBalanced() {
        double[] drift = this.drift();
        return Math.hypot(drift[0], drift[1]) < 0.5;
    }

    public boolean reversed() {
        SpellSign leading = this.leading();
        List<Seal.Sign> main = this.mainSigns();
        if (leading != null && leading.isDirected() && (leading != SpellSign.COLUMN || main.size() != 1)) {
            double inwards = 0.0;
            double total = 0.0;

            for (Seal.Sign sign : main) {
                inwards += sign.length() * this.towardsCenter(sign);
                total += sign.length();
            }

            return inwards < -0.5 * total;
        } else {
            return false;
        }
    }

    public Seal.Overflow overflow() {
        if (this.element == null || this.leading() != SpellSign.COLUMN || !this.reversed()) {
            return Seal.Overflow.NONE;
        } else if (this.count(SpellSign.BINDING) > 0) {
            return Seal.Overflow.HELD;
        } else if (!this.element.isGround() && this.element != SpellElement.ICE) {
            return this.count(SpellSign.CONVERGENCE) > 0 ? Seal.Overflow.WALL : Seal.Overflow.POUR;
        } else {
            return Seal.Overflow.SPIKES;
        }
    }

    public boolean carries() {
        return this.element != null
            && this.element.pushes()
            && this.leading() == SpellSign.COLUMN
            && this.count(SpellSign.LEVITATION) > 0
            && !this.reversed()
            && this.isBalanced();
    }

    private double towardsCenter(Seal.Sign sign) {
        double du = this.centerU - sign.u();
        double dv = this.centerV - sign.v();
        double distance = Math.max(1.0E-6, Math.hypot(du, dv));
        return (sign.dirU() * du + sign.dirV() * dv) / distance;
    }

    public double spin() {
        SpellSign leading = this.leading();
        if (leading != null && leading.isDirected()) {
            double spin = 0.0;
            double total = 0.0;

            for (Seal.Sign sign : this.mainSigns()) {
                double ru = sign.u() - this.centerU;
                double rv = sign.v() - this.centerV;
                spin += sign.length() * (ru * sign.dirV() - rv * sign.dirU()) / Math.max(1.0E-6, Math.hypot(ru, rv));
                total += sign.length();
            }

            return total == 0.0 ? 0.0 : clean(spin / total);
        } else {
            return 0.0;
        }
    }

    public double[] drift() {
        SpellSign leading = this.leading();
        if (leading != null && leading.isDirected()) {
            List<Seal.Sign> main = this.mainSigns();
            if (leading == SpellSign.COLUMN || leading == SpellSign.LEVITATION) {
                double[] side = this.side(main);
                if (Math.hypot(side[0], side[1]) > 0.0) {
                    return side;
                }
            }

            return drift(main);
        } else {
            return new double[]{0.0, 0.0};
        }
    }

    public double[] aim() {
        if (this.isAimable()) {
            double[] sights = drift(this.signs.stream().filter(s -> s.type() == SpellSign.SIGHTS).toList());
            if (Math.hypot(sights[0], sights[1]) > 0.0) {
                return sights;
            }

            double[] regions = drift(this.signs.stream().filter(s -> s.type() == SpellSign.REGIONS).toList());
            if (this.count(SpellSign.REGIONS) > 1 && Math.hypot(regions[0], regions[1]) > 0.9 && this.isBalanced()) {
                return regions;
            }
        }

        return this.drift();
    }

    private double[] side(List<Seal.Sign> signs) {
        double u = 0.0;
        double v = 0.0;
        double total = 0.0;

        for (Seal.Sign sign : signs) {
            double du = sign.u() - this.centerU;
            double dv = sign.v() - this.centerV;
            double distance = Math.max(1.0E-6, Math.hypot(du, dv));
            u += sign.length() * du / distance;
            v += sign.length() * dv / distance;
            total += sign.length();
        }

        return total == 0.0 ? new double[]{0.0, 0.0} : new double[]{clean(u / total), clean(v / total)};
    }

    public boolean follows() {
        if (this.count(SpellSign.CROSSHAIR) > 0) {
            switch (this.form()) {
                case COLUMN:
                    if (!this.reversed() && !this.carries() && this.feat() == null) {
                        return true;
                    }
                    break;
                case LAUNCH:
                case PROJECTION:
                case PIERCING:
                    return true;
            }
        }

        return false;
    }

    public boolean covers(double u, double v) {
        List<Seal.Sign> regions = this.signs.stream().filter(s -> s.type() == SpellSign.REGIONS).toList();
        if (regions.isEmpty()) {
            return true;
        }

        double[] drift = drift(regions);
        if (!(Math.hypot(drift[0], drift[1]) > 0.5) || regions.size() <= 1 && this.towardsCenter(regions.getFirst()) != 0.0) {
            long inwards = regions.stream().filter(sign -> this.towardsCenter(sign) > 0.5).count();
            long outwards = regions.stream().filter(sign -> this.towardsCenter(sign) < -0.5).count();
            if (Math.min(inwards, outwards) * 2L > Math.max(inwards, outwards)) {
                return Math.abs(Math.hypot(u, v) - this.side / 64.0) <= Math.max(0.75, this.side / 256.0);
            }

            boolean outside = regions.stream().mapToDouble(this::towardsCenter).sum() < 0.0;
            return Math.hypot(u, v) > this.side / 64.0 == outside;
        } else {
            return drift[0] * u + drift[1] * v > 0.0;
        }
    }

    private boolean isAimable() {
        return switch (this.form()) {
            case COLUMN, LEVITATION, LAUNCH, PROJECTION, PIERCING -> true;
            default -> false;
        };
    }

    private static double[] drift(List<Seal.Sign> signs) {
        double u = 0.0;
        double v = 0.0;
        double total = 0.0;

        for (Seal.Sign sign : signs) {
            u += sign.length() * sign.dirU();
            v += sign.length() * sign.dirV();
            total += sign.length();
        }

        return total == 0.0 ? new double[]{0.0, 0.0} : new double[]{clean(u / total), clean(v / total)};
    }

    private static double clean(double value) {
        return Math.abs(value) < 0.08 ? 0.0 : value;
    }

    public int count(SpellSign type) {
        return (int)this.signs.stream().filter(s -> s.type() == type).count();
    }

    private double neatness() {
        double precision = Math.min(1.0, this.precision() / 95.0);
        return this.element == null ? 1.0 : 0.4 + 0.6 * precision * precision;
    }

    public Seal.@Nullable Feat feat() {
        SpellSign leading = this.leading();
        if (this.count(SpellSign.STRETCH) <= 0
            || this.element == null
            || !this.element.isMatter()
            || leading != null && (leading != SpellSign.COLUMN || this.reversed())) {
            if (this.element != null && this.element.isGround() && this.isRaisedLevel()) {
                return Seal.Feat.PLATEAU;
            }

            double times = this.resizing();
            return times > 1.0 ? Seal.Feat.GROWTH : (times < 1.0 ? Seal.Feat.REDUCTION : null);
        } else {
            return Seal.Feat.RIBBON;
        }
    }

    private int growth() {
        return this.signs.stream().filter(s -> s.type() == SpellSign.EXPANSION).mapToInt(s -> s.shrinks() ? -1 : 1).sum();
    }

    public double resizing() {
        if (this.growth() != 0 && (this.element == SpellElement.SELECTION || this.count(SpellSign.SELECTION) + this.count(SpellSign.DIAMOND) != 0)) {
            double times = Math.min(4.0, 1.0 + 0.25 * Math.min(4, Math.abs(this.growth())) * Math.sqrt(this.power()));
            return this.growth() > 0 ? times : 1.0 / times;
        } else {
            return 1.0;
        }
    }

    public double[] stretchWay() {
        double u = 0.0;
        double v = 0.0;

        for (Seal.Sign sign : this.signs) {
            if (sign.type() == SpellSign.STRETCH) {
                u += sign.u() - this.centerU;
                v += sign.v() - this.centerV;
            }
        }

        double length = Math.hypot(u, v);
        return length < 0.1 * this.side ? new double[]{0.0, 0.0} : new double[]{u / length, v / length};
    }

    public double[] wasteWay() {
        List<Seal.Sign> refuse = this.signs.stream().filter(s -> s.type() == SpellSign.REFUSE).toList();
        double[] drift = drift(refuse);
        return refuse.size() > 1 && Math.hypot(drift[0], drift[1]) > 0.5
            ? new double[]{drift[0], drift[1], 0.0}
            : new double[]{0.0, 0.0, refuse.stream().mapToDouble(this::towardsCenter).sum() < 0.0 ? -1.0 : 1.0};
    }

    public boolean renews() {
        return this.resizing() == 1.0 && this.element == SpellElement.REPETITION || this.element != null && this.count(SpellSign.REPETITION) > 0;
    }

    public double power() {
        double sigil = Math.clamp(0.5 + 0.5 * this.sigilSide / (this.side * 0.21875), 0.6, 1.6);
        int convergence = this.form() == Seal.Form.CONVERGENCE ? 0 : this.count(SpellSign.CONVERGENCE);
        return this.side
            / 32.0
            * this.neatness()
            * sigil
            * (1.0 + 0.45 * Math.clamp(this.linked - 1, 0, 8))
            * (1.0 + 0.15 * Math.min(4, convergence) + 0.25 * Math.min(4, this.count(SpellSign.STRENGTHENING)));
    }

    public double expansion() {
        double wider = 1.0 + 0.35 * Math.min(4, Math.abs(this.growth()));
        return this.growth() < 0 ? 1.0 / wider : wider;
    }

    public double stretch() {
        return 1.0 + 0.4 * Math.min(4, this.count(SpellSign.STRETCH));
    }

    double thinning() {
        return Math.pow(0.88, Math.min(4, this.count(SpellSign.STRETCH)));
    }

    public double reach() {
        double length = this.mainSigns().stream().mapToDouble(Seal.Sign::length).average().orElse(this.side * 0.21875);
        return Math.clamp(length / (this.side * 0.21875), 0.5, 2.0)
            * this.expansion()
            * this.stretch()
            * (1.0 + 0.25 * this.sights())
            * (this.form() == Seal.Form.LEVITATION ? 1.0 : 1.0 - 0.4 * Math.abs(this.spin()));
    }

    public int sights() {
        return Math.min(4, this.count(SpellSign.SIGHTS));
    }

    public double precision() {
        double sum = this.sigilScore;

        for (Seal.Sign sign : this.signs) {
            sum += sign.score();
        }

        return sum / (1 + this.signs.size());
    }

    public double balance() {
        double u = 0.0;
        double v = 0.0;
        double total = 0.0;

        for (Seal.Sign sign : this.signs) {
            if (sign.type().isDirected()) {
                double du = sign.u() - this.centerU;
                double dv = sign.v() - this.centerV;
                u += du;
                v += dv;
                total += Math.hypot(du, dv);
            }
        }

        return total == 0.0 ? 1.0 : 1.0 - Math.min(1.0, Math.hypot(u, v) / total);
    }

    public boolean opposes(Seal other) {
        return this.resizing() != 1.0 && other.resizing() != 1.0
            ? this.resizing() > 1.0 != other.resizing() > 1.0 && Math.max(this.power(), other.power()) <= 1.25 * Math.min(this.power(), other.power())
            : this.element != null
                && this.element == other.element
                && this.form() == other.form()
                && this.form() != Seal.Form.CRUSH
                && this.reversed() != other.reversed()
                && Math.abs(this.spin()) < 0.5
                && Math.abs(other.spin()) < 0.5
                && Math.max(this.power(), other.power()) <= 1.25 * Math.min(this.power(), other.power());
    }

    public boolean sameSpell(Seal other) {
        return this.element == other.element && this.empty == other.empty && this.signs.equals(other.signs) && this.linked == other.linked;
    }

    public enum Feat {
        RIBBON,
        PLATEAU,
        GROWTH,
        REDUCTION;
    }

    public enum Form {
        RAW,
        COLUMN,
        DISPERSION,
        LEVITATION,
        PULL,
        CONVERGENCE,
        CRUSH,
        LAUNCH,
        PROJECTION,
        RAIN,
        ORB,
        PARTITION,
        PIERCING;

        private static Seal.Form of(SpellSign sign) {
            return valueOf(sign.name());
        }
    }

    public enum Overflow {
        NONE,
        HELD,
        WALL,
        POUR,
        SPIKES;
    }

    public record Sign(SpellSign type, double u, double v, double dirU, double dirV, double length, double score) {
        private boolean shrinks() {
            return this.type == SpellSign.EXPANSION && this.dirV > 0.0;
        }
    }
}
