package com.witchatelier.core.magic.spell;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/**
 * A closed ring and the symbols read inside it. Coordinates are drawing pixels, u to the right and v down.
 *
 * @param ring     pixels of the ring, as {@code v * width + u} of the drawing it was read from
 * @param content  all the ink inside the ring, in the same form
 * @param side     mean of the ring's width and height
 * @param sigilScore how well the sigil is drawn (0..100)
 * @param sigilSide  largest side of the sigil
 * @param sigilAngle how far the sigil is turned clockwise from upright, in radians
 * @param empty    nothing at all is drawn inside
 * @param linked   how many seals of the same element are linked together, this one included; 0 if it is only inside one of them
 * @param ringScore how round, or square, the ring is (0..100)
 */
public record Seal(int[] ring, int[] content, double centerU, double centerV, double side,
                   @Nullable SpellElement element, double sigilScore, double sigilSide, double sigilAngle,
                   List<Sign> signs, boolean empty, int linked, double ringScore) {
    /** Of a cloud of dust or sand: 64 grains in each block of space. */
    public static final double CLOUD_DENSITY = 1.0 / 64.0;
    /** Size at which a symbol has its nominal strength, relative to the ring: 7 pixels in a one-block ring. */
    private static final double NOMINAL_SHARE = 7.0 / 32.0;
    /** Precision that is as good as perfect, and what is left of the strength of a scribble. */
    private static final double NEAT = 95.0;
    private static final double SCRIBBLED = 0.4;
    /** How much the ring counts for how neat a seal is, next to its symbols. */
    private static final double RING_SHARE = 0.25;
    /** Added by each linked seal: enough for several small ones to beat a large one that takes as much room. */
    private static final double LINK_GAIN = 0.45;
    private static final int MAX_LINKED = 9;
    /** Share of its reach that a spell loses when it does nothing but whirl. */
    private static final double WHIRLING_LOSS = 0.4;
    private static final double NEGLIGIBLE = 0.08;
    /** How far from straight a sigil still counts as straight. */
    private static final double ASKEW = Math.toRadians(15.0);
    /** How much stronger one of two opposite spells may be before it wins. */
    private static final double MAX_IMBALANCE = 1.25;

    /**
     * @param dirU   unit vector the sign points along
     * @param length size along that direction
     */
    public record Sign(SpellSign type, double u, double v, double dirU, double dirV, double length, double score) {
        /** Whether its corners are turned to the middle: only drawn that way for signs that point nowhere. */
        private boolean shrinks() {
            return this.type == SpellSign.EXPANSION && this.dirV > 0.0;
        }
    }

    Seal linkedTo(int alike) {
        return new Seal(this.ring, this.content, this.centerU, this.centerV, this.side, this.element, this.sigilScore, this.sigilSide, this.sigilAngle, this.signs, this.empty, alike, this.ringScore);
    }

    /** This seal with the signs, and their ink, of a ring around it. */
    Seal with(Seal outer) {
        List<Sign> all = new ArrayList<>(this.signs);
        for (Sign sign : outer.signs) {
            // As seen from the middle of their own ring
            all.add(new Sign(sign.type(), sign.u() - outer.centerU + this.centerU, sign.v() - outer.centerV + this.centerV, sign.dirU(), sign.dirV(), sign.length(), sign.score()));
        }
        return new Seal(this.ring, join(this.content, outer.content), this.centerU, this.centerV, this.side, this.element, this.sigilScore, this.sigilSide, this.sigilAngle,
                List.copyOf(all), this.empty, this.linked, this.ringScore);
    }

    private static int[] join(int[] first, int[] second) {
        return IntStream.concat(Arrays.stream(first), Arrays.stream(second)).toArray();
    }

    /** How the element manifests. */
    public enum Form {
        /** No sign: the bare element, barely contained. */
        RAW, COLUMN, DISPERSION, LEVITATION, PULL, CONVERGENCE, CRUSH, LAUNCH, PROJECTION, RAIN, ORB, PARTITION, PIERCING;

        private static Form of(SpellSign sign) {
            return valueOf(sign.name());
        }
    }

    /**
     * Sign that decides on the form: the one with the most weight, except that crushing always wins and convergence only
     * counts when alone. Those that shape matter win over columns, which are then a mere push.
     */
    private @Nullable SpellSign leading() {
        Map<SpellSign, Double> weights = new EnumMap<>(SpellSign.class);
        for (Sign sign : this.signs) {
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
        if (weights.containsKey(SpellSign.RAIN) || weights.containsKey(SpellSign.ORB) || weights.containsKey(SpellSign.PIERCING)) {
            weights.remove(SpellSign.COLUMN);
        }
        if (this.element == SpellElement.REPETITION) {
            weights.remove(SpellSign.COLUMN); // there is nothing in Time to push
        }
        if (this.element == SpellElement.SHELTER) {
            weights.clear(); // nor in the absence of rain
        }
        if (weights.containsKey(SpellSign.COLUMN)) {
            // What the columns push up, levitation carries
            weights.remove(SpellSign.LEVITATION);
        }
        return weights.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    public Form form() {
        SpellSign leading = leading();
        return leading == null ? Form.RAW : hovers() ? Form.LEVITATION : Form.of(leading);
    }

    /** Columns raise, and stability keeps level what is raised: an element that pushes nothing stays there. */
    private boolean hovers() {
        return this.element != null && !this.element.isSolid() && !this.element.pushes() && isRaisedLevel();
    }

    private boolean isRaisedLevel() {
        return leading() == SpellSign.COLUMN && count(SpellSign.STABILITY) > 0 && !reversed() && isBalanced();
    }

    private List<Sign> mainSigns() {
        SpellSign leading = leading();
        return this.signs.stream().filter(s -> s.type() == leading).toList();
    }

    private boolean isBalanced() {
        double[] drift = drift();
        return Math.hypot(drift[0], drift[1]) < 0.5;
    }

    /** Signs mostly drawn facing outwards have the opposite effect. */
    public boolean reversed() {
        SpellSign leading = leading();
        List<Sign> main = mainSigns();
        if (leading == null || !leading.isDirected() || leading == SpellSign.COLUMN && main.size() == 1) {
            return false; // a single column cannot be all around: it is a jet to where it points
        }
        double inwards = 0.0;
        double total = 0.0;
        for (Sign sign : main) {
            inwards += sign.length() * towardsCenter(sign);
            total += sign.length();
        }
        return inwards < -0.5 * total;
    }

    /** What columns turned outwards make of the element: it does not leave as a jet, but comes out all around the seal. */
    public enum Overflow {
        NONE,
        /** Bound together: only a gentle influence gets out, such as warmth. */
        HELD,
        /** Packed by convergence: it stands as a wall. */
        WALL,
        /** It runs over the surface. */
        POUR,
        /** What is solid bursts out of the ground. */
        SPIKES
    }

    public Overflow overflow() {
        if (this.element == null || leading() != SpellSign.COLUMN || !reversed()) {
            return Overflow.NONE;
        }
        if (count(SpellSign.BINDING) > 0) {
            return Overflow.HELD;
        }
        if (this.element.isGround() || this.element == SpellElement.ICE) {
            return Overflow.SPIKES;
        }
        return count(SpellSign.CONVERGENCE) > 0 ? Overflow.WALL : Overflow.POUR;
    }

    /** Whether it carries what is on it: columns push the element up, levitation holds the rest over it. */
    public boolean carries() {
        return this.element != null && this.element.pushes() && leading() == SpellSign.COLUMN && count(SpellSign.LEVITATION) > 0 && !reversed() && isBalanced();
    }

    /** Cosine between the sign's direction and the center of the seal. */
    private double towardsCenter(Sign sign) {
        double du = this.centerU - sign.u();
        double dv = this.centerV - sign.v();
        double distance = Math.max(1.0E-6, Math.hypot(du, dv));
        return (sign.dirU() * du + sign.dirV() * dv) / distance;
    }

    /** Signs drawn sideways make the effect whirl: -1..1, positive clockwise on the drawing. */
    public double spin() {
        SpellSign leading = leading();
        // Columns push nothing in Time, but still turn what is there
        boolean turnsOnly = leading == null && this.element == SpellElement.REPETITION;
        if (!turnsOnly && (leading == null || !leading.isDirected())) {
            return 0.0;
        }
        double spin = 0.0;
        double total = 0.0;
        for (Sign sign : turnsOnly ? this.signs.stream().filter(s -> s.type() == SpellSign.COLUMN).toList() : mainSigns()) {
            double ru = sign.u() - this.centerU;
            double rv = sign.v() - this.centerV;
            spin += sign.length() * (ru * sign.dirV() - rv * sign.dirU()) / Math.max(1.0E-6, Math.hypot(ru, rv));
            total += sign.length();
        }
        return total == 0.0 ? 0.0 : clean(spin / total, NEGLIGIBLE);
    }

    /** To which side the spell goes overall: where the longest signs point, wherever they stand. {0, 0} when the signs balance out, up to length 1 when they all agree. */
    public double[] drift() {
        SpellSign leading = leading();
        if (leading == null || !leading.isDirected()) {
            return new double[]{0.0, 0.0};
        }
        return drift(mainSigns());
    }

    /** Where the spell is aimed: as the sights point, if any are drawn, or else as its other signs do. */
    public double[] aim() {
        if (isAimable()) {
            double[] sights = drift(this.signs.stream().filter(s -> s.type() == SpellSign.SIGHTS).toList());
            if (Math.hypot(sights[0], sights[1]) > 0.0) {
                return sights;
            }
            double[] regions = drift(this.signs.stream().filter(s -> s.type() == SpellSign.REGIONS).toList());
            if (count(SpellSign.REGIONS) > 1 && Math.hypot(regions[0], regions[1]) > 0.9 && isBalanced()) {
                return regions;
            }
        }
        return drift();
    }

    /** Whether something leaves the seal in one direction, which signs can keep changing. */
    public boolean follows() {
        return count(SpellSign.CROSSHAIR) > 0 && switch (form()) {
            case COLUMN -> !reversed() && !carries() && feat() == null;
            case LAUNCH, PROJECTION, PIERCING -> true;
            default -> false;
        };
    }

    /** Unit vector to the top of the sigil, to the closest quarter turn if it was meant to stand straight. */
    public double[] top() {
        double quarter = Math.PI / 2.0;
        double straight = quarter * Math.round(this.sigilAngle / quarter);
        double angle = Math.abs(this.sigilAngle - straight) <= ASKEW ? straight : this.sigilAngle;
        return new double[]{Math.sin(angle), -Math.cos(angle)};
    }

    /** Where {@link SpellSign#REGIONS} signs let the spell act, seen from the middle of the seal. */
    public boolean covers(double u, double v) {
        List<Sign> regions = this.signs.stream().filter(s -> s.type() == SpellSign.REGIONS).toList();
        if (regions.isEmpty()) {
            return true;
        }
        double[] drift = drift(regions);
        if (Math.hypot(drift[0], drift[1]) > 0.5 && (regions.size() > 1 || towardsCenter(regions.getFirst()) == 0.0)) {
            return drift[0] * u + drift[1] * v > 0.0;
        }
        if (faceEachOther(regions)) {
            // Facing each other, they leave nothing but the ring itself
            return Math.abs(Math.hypot(u, v) - this.side / 64.0) <= Math.max(0.75, this.side / 256.0);
        }
        boolean outside = regions.stream().mapToDouble(this::towardsCenter).sum() < 0.0;
        return Math.hypot(u, v) > this.side / 64.0 == outside;
    }

    /** Whether the spell only acts over the ring itself. */
    public boolean keepsToRing() {
        List<Sign> regions = this.signs.stream().filter(s -> s.type() == SpellSign.REGIONS).toList();
        double[] drift = drift(regions);
        return Math.hypot(drift[0], drift[1]) <= 0.5 && faceEachOther(regions);
    }

    private boolean faceEachOther(List<Sign> regions) {
        long facing = regions.stream().filter(sign -> towardsCenter(sign) > 0.5 && regions.stream().anyMatch(other -> isFacedBy(sign, other))).count();
        return facing * 4 > regions.size();
    }

    /** Whether two signs look at each other, one behind the other as seen from the middle. */
    private boolean isFacedBy(Sign outer, Sign inner) {
        double ou = outer.u() - this.centerU;
        double ov = outer.v() - this.centerV;
        double iu = inner.u() - this.centerU;
        double iv = inner.v() - this.centerV;
        double far = Math.hypot(ou, ov);
        double near = Math.hypot(iu, iv);
        return towardsCenter(inner) < -0.5 && near < far && ou * iu + ov * iv > 0.9 * far * near;
    }

    private boolean isAimable() {
        return switch (form()) {
            case COLUMN, LEVITATION, LAUNCH, PROJECTION, PIERCING -> true;
            default -> false;
        };
    }

    private static double[] drift(List<Sign> signs) {
        double u = 0.0;
        double v = 0.0;
        double total = 0.0;
        for (Sign sign : signs) {
            u += sign.length() * sign.dirU();
            v += sign.length() * sign.dirV();
            total += sign.length();
        }
        // One sign that is a third longer than the others is enough, however many there are
        double least = Math.min(NEGLIGIBLE, 0.3 / Math.max(1, signs.size()));
        return total == 0.0 ? new double[]{0.0, 0.0} : new double[]{clean(u / total, least), clean(v / total, least)};
    }

    /** Hand drawn signs are never exactly equal: small differences do not count. */
    private static double clean(double value, double least) {
        return Math.abs(value) < least ? 0.0 : value;
    }

    public int count(SpellSign type) {
        return (int) this.signs.stream().filter(s -> s.type() == type).count();
    }

    /** Share of its strength that a seal has for how well it is drawn. */
    private double neatness() {
        double precision = Math.min(1.0, ((1.0 - RING_SHARE) * precision() + RING_SHARE * this.ringScore) / NEAT);
        return this.element == null ? 1.0 : SCRIBBLED + (1.0 - SCRIBBLED) * precision * precision;
    }

    /** What some signs make of an element, beyond leading it somewhere. */
    public enum Feat {
        /** What is solid in the sigil, or light, is drawn out into a long, supple ribbon. */
        RIBBON,
        /** The ground rises evenly, as wide as the ring. */
        PLATEAU,
        /** What the spell singles out gets larger. */
        GROWTH,
        /** The corners of the sign are turned the other way, and so is what it does. */
        REDUCTION
    }

    public @Nullable Feat feat() {
        SpellSign leading = leading();
        if (stretches() > 0 && (leading == null || leading == SpellSign.COLUMN && !reversed())) {
            return Feat.RIBBON;
        }
        if (this.element != null && this.element.isGround() && isRaisedLevel()) {
            return Feat.PLATEAU;
        }
        double times = resizing();
        return times > 1.0 ? Feat.GROWTH : times < 1.0 ? Feat.REDUCTION : null;
    }

    /** How many signs make things larger, less those that make them smaller. */
    private int growth() {
        return this.signs.stream().filter(s -> s.type() == SpellSign.EXPANSION).mapToInt(s -> s.shrinks() ? -1 : 1).sum();
    }

    /** How many times larger, or smaller, it makes what it singles out: without Selection or Diamond, only the spell itself changes. */
    public double resizing() {
        if (growth() == 0 || this.element != SpellElement.SELECTION && this.element != SpellElement.BEARER && count(SpellSign.SELECTION) + count(SpellSign.DIAMOND) == 0) {
            return 1.0;
        }
        double times = Math.min(4.0, 1.0 + 0.25 * Math.min(4, Math.abs(growth())) * Math.sqrt(power()));
        return growth() > 0 ? times : 1.0 / times;
    }

    /** Unit vector to the side that the signs of Stretch stand on, or zero when they are all around. */
    public double[] stretchWay() {
        double u = 0.0;
        double v = 0.0;
        for (Sign sign : this.signs) {
            if (sign.type() == SpellSign.STRETCH) {
                u += sign.u() - this.centerU;
                v += sign.v() - this.centerV;
            }
        }
        double length = Math.hypot(u, v);
        return length < 0.1 * this.side ? new double[]{0.0, 0.0} : new double[]{u / length, v / length};
    }

    /** Where signs of Refuse take things: to the side they point to (u, v), or else into the seal (1) or away from it (-1). */
    public double[] wasteWay() {
        List<Sign> refuse = this.signs.stream().filter(s -> s.type() == SpellSign.REFUSE).toList();
        double[] drift = drift(refuse);
        if (refuse.size() > 1 && Math.hypot(drift[0], drift[1]) > 0.5) {
            return new double[]{drift[0], drift[1], 0.0};
        }
        return new double[]{0.0, 0.0, refuse.stream().mapToDouble(this::towardsCenter).sum() < 0.0 ? -1.0 : 1.0};
    }

    /** Whether it brings back what was. */
    public boolean renews() {
        return resizing() == 1.0 && this.element == SpellElement.REPETITION || this.element != null && count(SpellSign.REPETITION) > 0;
    }

    /** Strength: the ring's size in blocks, more or less depending on how neat it is, on the sigil's share of it and on convergence. */
    public double power() {
        double sigil = Math.clamp(0.5 + 0.5 * this.sigilSide / (this.side * NOMINAL_SHARE), 0.6, 1.6);
        int convergence = form() == Form.CONVERGENCE ? 0 : count(SpellSign.CONVERGENCE);
        return this.side / 32.0 * neatness() * sigil * (1.0 + LINK_GAIN * Math.clamp(this.linked - 1, 0, MAX_LINKED - 1)) * (1.0 + 0.15 * Math.min(4, convergence));
    }

    /** Strength of the matter itself: strengthening changes its state, not how far the spell goes. */
    public double intensity() {
        return power() * (1.0 + 0.25 * Math.min(4, count(SpellSign.STRENGTHENING)));
    }

    /** How many times further it finds the matter it works with: four signs of Gathering bring it from twice as far. */
    public double gathering() {
        return 1.0 + 0.25 * count(SpellSign.GATHERING);
    }

    /**
     * Share of the space it fills that is matter, up to 1 for a solid block, for the sigils that move the ground. A cloud of
     * sand holds very little of it. What comes from twice as far is eight times as much, in the same space.
     */
    public double density() {
        if (this.element == null || !this.element.isGround()) {
            return 0.0;
        }
        double usual = switch (form()) {
            case COLUMN, LEVITATION, PARTITION -> 1.0;
            case CONVERGENCE -> 2.0 * CLOUD_DENSITY;
            default -> CLOUD_DENSITY;
        };
        return Math.min(1.0, usual * gathered());
    }

    // ------------------------------------------------------------------ matter that seals hand over

    /** Whether it takes matter out of the ground, which another seal may ask for. */
    public boolean givesMatter() {
        return this.element != null && this.element.isGround() && form() == Form.CRUSH && !reversed() && count(SpellSign.DIAMOND) == 0;
    }

    /** Whether it has no matter of its own and collects some: a cloud is made out of what it is given. */
    public boolean takesMatter() {
        return this.element == SpellElement.CLOUD && count(SpellSign.COLLECTION) > 0 && count(SpellSign.DIAMOND) == 0;
    }

    /** Whether it makes something out of the ground. */
    public boolean placesMatter() {
        return takesMatter() || this.element != null && this.element.isGround() && !reversed() && density() >= 1.0;
    }

    /** Whether some of them work on what others give. */
    public static boolean workTogether(List<Seal> seals) {
        return seals.stream().anyMatch(Seal::givesMatter) && seals.stream().anyMatch(Seal::placesMatter);
    }

    /** Share of a cloud packed enough to lie on that is matter: Convergence makes it more compact. */
    public double packedDensity() {
        return count(SpellSign.CONVERGENCE) > 0 ? 2.0 * CLOUD_DENSITY : CLOUD_DENSITY;
    }

    /** How many times more matter it brings into the same space, if there is some all around. */
    public double gathered() {
        return Math.pow(gathering(), 3.0);
    }

    /** How much wider the spell spreads. */
    public double expansion() {
        double wider = 1.0 + 0.35 * Math.min(4, Math.abs(growth()));
        return growth() < 0 ? 1.0 / wider : wider;
    }

    /** How many signs draw the spell out: there is nothing to stretch in liquids, gases and flames. */
    private int stretches() {
        return this.element != null && this.element.stretches() ? Math.min(4, count(SpellSign.STRETCH)) : 0;
    }

    /** How much farther the spell is drawn out, and how much is left of its strength. */
    public double stretch() {
        return 1.0 + 0.4 * stretches();
    }

    double thinning() {
        return Math.pow(0.88, stretches());
    }

    /** Size of what the signs of convergence pack together, relative to what it would be without them. */
    double packing() {
        return form() == Form.CONVERGENCE ? 1.0 : Math.pow(0.85, Math.min(4, count(SpellSign.CONVERGENCE)));
    }

    /** Length of its signs, relative to what is usual in such a ring. */
    private double length() {
        double length = mainSigns().stream().mapToDouble(Sign::length).average().orElse(this.side * NOMINAL_SHARE);
        return Math.clamp(length / (this.side * NOMINAL_SHARE), 0.5, 2.0);
    }

    /** Push multiplier: longer signs also push harder. */
    public double push() {
        return Math.sqrt(length());
    }

    /** Range multiplier: the longer the signs, the farther the spell goes. */
    public double reach() {
        return length() * expansion() * stretch() * (1.0 + 0.25 * sights()) * (form() == Form.LEVITATION ? 1.0 : 1.0 - WHIRLING_LOSS * Math.abs(spin()));
    }

    /** How many signs narrow the spell. */
    public int sights() {
        return Math.min(4, count(SpellSign.SIGHTS));
    }

    /** How well everything is drawn, 0..100. */
    public double precision() {
        double sum = this.sigilScore;
        for (Sign sign : this.signs) {
            sum += sign.score();
        }
        return sum / (1 + this.signs.size());
    }

    /** 1 when the signs are spread evenly around the sigil, down to 0 when they are all on one side. */
    public double balance() {
        double u = 0.0;
        double v = 0.0;
        double total = 0.0;
        for (Sign sign : this.signs) {
            if (!sign.type().isDirected()) {
                continue;
            }
            double du = sign.u() - this.centerU;
            double dv = sign.v() - this.centerV;
            u += du;
            v += dv;
            total += Math.hypot(du, dv);
        }
        return total == 0.0 ? 1.0 : 1.0 - Math.min(1.0, Math.hypot(u, v) / total);
    }

    /** Whether turning its signs around makes the opposite of it: other forms do something else then, see {@link #overflow()}. */
    private boolean isReversible() {
        return form() == Form.PULL || form() == Form.LEVITATION;
    }

    /** The shape that a decorative sigil gives to the matter of the spell, or null. */
    public @Nullable SpellElement figure() {
        return this.element != null && this.element.isFigure() ? this.element
                : this.signs.stream().map(sign -> sign.type().figure()).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** Whether something is drawn in the middle. */
    public boolean hasSigil() {
        return this.element != null && this.element != SpellElement.BEARER;
    }

    /** Whether it only acts on what it is drawn on, and whoever touches it. */
    public boolean keepsToBearer() {
        return this.element == SpellElement.BEARER || count(SpellSign.SELECTION) > 0;
    }

    /** The same spell the other way round, about as strong: next to each other, neither does anything. */
    public boolean opposes(Seal other) {
        if (resizing() != 1.0 && other.resizing() != 1.0) {
            return resizing() > 1.0 != other.resizing() > 1.0 && Math.max(power(), other.power()) <= MAX_IMBALANCE * Math.min(power(), other.power());
        }
        return this.element != null && this.element == other.element && form() == other.form() && isReversible() && reversed() != other.reversed()
                && Math.abs(spin()) < 0.5 && Math.abs(other.spin()) < 0.5
                && Math.max(power(), other.power()) <= MAX_IMBALANCE * Math.min(power(), other.power());
    }

    /** Whether both seals would do the same thing. */
    public boolean sameSpell(Seal other) {
        return this.element == other.element && this.empty == other.empty && this.signs.equals(other.signs) && this.linked == other.linked;
    }
}
