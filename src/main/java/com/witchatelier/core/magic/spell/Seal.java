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

    public Seal.Form form() {
        Map<SpellSign, Double> weights = new EnumMap<>(SpellSign.class);

        for (Seal.Sign sign : this.signs) {
            if (sign.type().manifests()) {
                weights.merge(sign.type(), sign.length(), Double::sum);
            }
        }

        if (weights.isEmpty()) {
            return Seal.Form.RAW;
        }

        if (weights.containsKey(SpellSign.CRUSH)) {
            return Seal.Form.CRUSH;
        }

        if (weights.size() > 1) {
            weights.remove(SpellSign.CONVERGENCE);
        }

        return Seal.Form.of(weights.entrySet().stream().max(Entry.comparingByValue()).orElseThrow().getKey());
    }

    private List<Seal.Sign> mainSigns() {
        Seal.Form form = this.form();
        return this.signs.stream().filter(s -> s.type().manifests() && Seal.Form.of(s.type()) == form).toList();
    }

    public boolean reversed() {
        if (!this.form().isDirected()) {
            return false;
        }

        double inwards = 0.0;
        double total = 0.0;

        for (Seal.Sign sign : this.mainSigns()) {
            inwards += sign.length() * this.towardsCenter(sign);
            total += sign.length();
        }

        return inwards < -0.5 * total;
    }

    public Seal.Overflow overflow() {
        if (this.element != null && this.form() == Seal.Form.COLUMN && this.reversed()) {
            return switch (this.element) {
                case WATER -> Seal.Overflow.SURGE;
                case WIND, AIR, WHIRLWIND -> Seal.Overflow.WALL;
                case ICE -> Seal.Overflow.SPIKES;
                default -> Seal.Overflow.HELD;
            };
        } else {
            return Seal.Overflow.NONE;
        }
    }

    private double towardsCenter(Seal.Sign sign) {
        double du = this.centerU - sign.u();
        double dv = this.centerV - sign.v();
        double distance = Math.max(1.0E-6, Math.hypot(du, dv));
        return (sign.dirU() * du + sign.dirV() * dv) / distance;
    }

    public double spin() {
        if (!this.form().isDirected()) {
            return 0.0;
        }

        double spin = 0.0;
        double total = 0.0;

        for (Seal.Sign sign : this.mainSigns()) {
            double ru = sign.u() - this.centerU;
            double rv = sign.v() - this.centerV;
            spin += sign.length() * (ru * sign.dirV() - rv * sign.dirU()) / Math.max(1.0E-6, Math.hypot(ru, rv));
            total += sign.length();
        }

        return total == 0.0 ? 0.0 : clean(spin / total);
    }

    public double[] drift() {
        if (!this.form().isDirected()) {
            return new double[]{0.0, 0.0};
        }

        double[] drift = drift(this.mainSigns());
        boolean leans = this.form() == Seal.Form.COLUMN && this.mainSigns().stream().allMatch(s -> this.towardsCenter(s) > 0.5);
        return leans ? new double[]{0.0 - drift[0], 0.0 - drift[1]} : drift;
    }

    public double[] aim() {
        List<Seal.Sign> sights = this.signs.stream().filter(s -> s.type() == SpellSign.SIGHTS).toList();
        double[] aimed = drift(sights);
        return Math.hypot(aimed[0], aimed[1]) > 0.0 && this.isAimable() ? aimed : this.drift();
    }

    public boolean follows() {
        if (this.count(SpellSign.CROSSHAIR) + this.count(SpellSign.POINTING) > 0) {
            switch (this.form()) {
                case COLUMN:
                    if (!this.reversed()) {
                        return true;
                    }
                    break;
                case LAUNCH:
                case PROJECTION:
                    return true;
            }
        }

        return false;
    }

    public boolean covers(double u, double v) {
        List<Seal.Sign> regions = this.signs.stream().filter(s -> s.type() == SpellSign.REGIONS).toList();
        if (regions.isEmpty()) {
            return true;
        } else {
            double[] drift = drift(regions);
            if (!(Math.hypot(drift[0], drift[1]) > 0.5) || regions.size() <= 1 && this.towardsCenter(regions.getFirst()) != 0.0) {
                boolean outside = regions.stream().mapToDouble(this::towardsCenter).sum() < 0.0;
                return Math.hypot(u, v) > this.side / 64.0 == outside;
            } else {
                return drift[0] * u + drift[1] * v > 0.0;
            }
        }
    }

    private boolean isAimable() {
        return switch (this.form()) {
            case COLUMN, LEVITATION, REFUSE, LAUNCH, PROJECTION -> true;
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
        if (this.element == SpellElement.EARTH && this.form() == Seal.Form.RAW && this.count(SpellSign.STRETCH) > 0) {
            return Seal.Feat.RIBBON;
        } else if (this.element == SpellElement.EARTH && this.form() == Seal.Form.COLUMN && !this.reversed() && this.count(SpellSign.STABILITY) > 0) {
            double[] aim = this.aim();
            return Math.hypot(aim[0], aim[1]) < 0.5 ? Seal.Feat.PLATEAU : null;
        } else if (this.count(SpellSign.EXPANSION) > 0) {
            return this.element == SpellElement.SELECTION ? Seal.Feat.GROWTH : (this.element == SpellElement.REPETITION ? Seal.Feat.REDUCTION : null);
        } else {
            return null;
        }
    }

    public double resizing() {
        double times = Math.min(4.0, 1.0 + 0.25 * Math.min(4, this.count(SpellSign.EXPANSION)) * Math.sqrt(this.power()));
        return this.feat() == Seal.Feat.GROWTH ? times : (this.feat() == Seal.Feat.REDUCTION ? 1.0 / times : 1.0);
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

    public boolean renews() {
        return this.feat() != Seal.Feat.REDUCTION && this.element == SpellElement.REPETITION || this.element != null && this.count(SpellSign.REPETITION) > 0;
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
        return 1.0 + 0.35 * Math.min(4, this.count(SpellSign.EXPANSION));
    }

    public double stretch() {
        return 1.0 + 0.4 * Math.min(4, this.count(SpellSign.STRETCH));
    }

    double thinning() {
        return Math.pow(0.88, Math.min(4, this.count(SpellSign.STRETCH)));
    }

    public double reach() {
        double length = this.mainSigns().stream().mapToDouble(Seal.Sign::length).average().orElse(this.side * 0.21875);
        return Math.clamp(length / (this.side * 0.21875), 0.5, 2.0) * this.expansion() * this.stretch() * (1.0 + 0.25 * this.sights());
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
        REFUSE,
        LAUNCH,
        PROJECTION,
        RAIN,
        ORB,
        PARTITION;

        private static Seal.Form of(SpellSign sign) {
            return valueOf(sign.name());
        }

        private boolean isDirected() {
            return this != RAW && SpellSign.valueOf(this.name()).isDirected();
        }
    }

    public enum Overflow {
        NONE,
        HELD,
        WALL,
        SURGE,
        SPIKES;
    }

    public record Sign(SpellSign type, double u, double v, double dirU, double dirV, double length, double score) {
    }
}
