package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.spell.SealSketch.Facing;
import com.witchatelier.core.magic.spell.SealSketch.Nested;
import com.witchatelier.core.magic.spell.SealSketch.Placed;
import com.witchatelier.core.magic.spell.SealSketch.Stroke;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Well-known spells, composed as the Witch Hat Atelier wikis describe them, and what they do there: something to
 * measure our own magic against. A difference is no failure in itself, it shows where the model departs from its source.
 *
 * @param exact whether every symbol described there is in the drawing; the others leave out what nobody could identify
 */
public record ReferenceSpell(String id, SealSketch sketch, boolean exact, List<Check> checks) {
    /** Something a spell is known to do. */
    public enum Check {
        FLOATS(s -> s.form() == Seal.Form.LEVITATION && !s.seal().reversed()),
        JET(s -> s.form() == Seal.Form.COLUMN && !s.seal().reversed()),
        SPREADS(s -> s.form() == Seal.Form.DISPERSION && !s.seal().reversed()),
        RAINS(s -> s.form() == Seal.Form.RAIN),
        SHELTERS(s -> s.seal().element() == SpellElement.SHELTER),
        SPHERE(s -> s.form() == Seal.Form.ORB),
        PULLS(s -> s.form() == Seal.Form.PULL && !s.seal().reversed()),
        GRINDS(s -> s.form() == Seal.Form.CRUSH && !s.seal().reversed()),
        REBUILDS(s -> s.form() == Seal.Form.CRUSH && s.seal().reversed()),
        WALL(s -> s.form() == Seal.Form.PARTITION || s.seal().overflow() == Seal.Overflow.WALL),
        /** Water stands under something and holds it up. */
        CARRIES(s -> s.seal().carries()),
        ERUPTS(s -> s.seal().overflow() == Seal.Overflow.SPIKES),
        SHOOTS(s -> s.form() == Seal.Form.PROJECTION || s.form() == Seal.Form.PIERCING || s.form() == Seal.Form.LAUNCH || s.form() == Seal.Form.COLUMN && s.aimed() > 0.0),
        BALANCED(s -> s.aimed() == 0.0),
        AIMED(s -> s.aimed() > 0.0),
        BURNS(s -> s.influence().isHot(Influence.LIGHTS_FIRES)),
        WARMS(s -> s.influence().temperature() >= 25 && s.influence().temperature() <= 90),
        FREEZES(s -> s.influence().isFreezing()),
        LIGHTS(s -> s.influence().light() >= 0.5),
        COLD_LIGHT(s -> s.influence().light() >= 0.5 && s.influence().temperature() == Influence.AMBIENT),
        WETS(s -> s.influence().isWet()),
        BLOWS(s -> s.influence().force() >= 0.5),
        WHIRLS(s -> s.influence().swirl() > 0.0 || Math.abs(s.seal().spin()) > 0.3),
        CALM(s -> s.influence().swirl() == 0.0 && s.seal().spin() == 0.0),
        LIFTS(s -> s.influence().lifts()),
        BREATHES(s -> s.influence().air() > 0.0),
        BLINDS(s -> s.influence().blinds()),
        CLEANS(s -> s.influence().purity() > 0.0),
        HIDES(s -> s.influence().hides()),
        STEADY(s -> s.influence().levels()),
        DANCES(s -> s.seal().count(SpellSign.PUPPETS) > 0),
        COLLECTS(s -> s.seal().count(SpellSign.COLLECTION) > 0),
        /** Several seals at work in the same ring. */
        COMBINES(s -> s.seals() > 1),
        /** On its own, or to whatever is around. */
        AROUND(s -> s.seal().overflow() == Seal.Overflow.POUR),
        BOLTS(s -> s.form() == Seal.Form.PIERCING),
        SORTS(s -> s.seal().count(SpellSign.REFUSE) > 0),
        /** Nothing happens in the middle, nor far away. */
        ON_RING(s -> !s.seal().covers(0.0, 0.0) && s.seal().covers(s.seal().side() / 64.0, 0.0) && !s.seal().covers(s.seal().side() / 16.0, 0.0)),
        RIBBONS(s -> s.seal().feat() == Seal.Feat.RIBBON),
        RAISES_GROUND(s -> s.seal().feat() == Seal.Feat.PLATEAU),
        GROWS(s -> s.seal().resizing() > 1.0),
        SHRINKS(s -> s.seal().resizing() < 1.0),
        RENEWS(s -> s.seal().renews()),
        SHAPED(s -> s.seal().figure() != null);

        private final @Nullable Predicate<Sample> holds;

        Check(@Nullable Predicate<Sample> holds) {
            this.holds = holds;
        }
    }

    public enum Verdict {
        SAME, DIFFERENT,
        /** Our magic has nothing of the kind. */
        MISSING
    }

    /** One seal of the drawing, out of as many. */
    private record Sample(Seal seal, Influence influence, int seals) {
        private Seal.Form form() {
            return this.seal.form();
        }

        private double aimed() {
            double[] aim = this.seal.aim();
            return Math.hypot(aim[0], aim[1]);
        }
    }

    public record Result(ReferenceSpell spell, List<Seal> seals, List<Verdict> verdicts) {
        public int count(Verdict verdict) {
            return (int) this.verdicts.stream().filter(v -> v == verdict).count();
        }
    }

    /** Draws the spell, reads it as if it were in the world, and compares. An effect counts if one of its seals has it. */
    public Result measure() {
        List<Seal> seals = this.sketch.seals().stream().filter(seal -> seal.element() != null).toList();
        List<Verdict> verdicts = new ArrayList<>();
        for (Check check : this.checks) {
            verdicts.add(check.holds == null ? Verdict.MISSING
                    : seals.stream().anyMatch(seal -> check.holds.test(new Sample(seal, Influence.of(seal), seals.size()))) ? Verdict.SAME : Verdict.DIFFERENT);
        }
        return new Result(this, seals, verdicts);
    }

    // ------------------------------------------------------------------ the spells

    private static final int SMALL = 15;
    private static final int LARGE = 31;

    private static Placed in(String sign, int size, int place, int of) {
        return new Placed(sign, size, place, of, Facing.INWARDS);
    }

    private static Placed out(String sign, int size, int place, int of) {
        return new Placed(sign, size, place, of, Facing.OUTWARDS);
    }

    /** Around the sigil itself. */
    private static Placed around(String sign) {
        return new Placed(sign, 2, 0, 4, Facing.UPWARDS, 0.0);
    }

    private static List<Placed> ring(String sign, int first, int step, int of, Facing facing, double far) {
        return IntStream.range(0, of / step).mapToObj(i -> new Placed(sign, 0, first + i * step, of, facing, far)).toList();
    }

    /** Evenly spread, one every {@code step} places. */
    private static List<Placed> ring(String sign, int size, int first, int step, int of, Facing facing) {
        return IntStream.range(0, of / step).mapToObj(i -> new Placed(sign, size, first + i * step, of, facing)).toList();
    }

    @SafeVarargs
    private static List<Placed> all(List<Placed>... signs) {
        List<Placed> all = new ArrayList<>();
        for (List<Placed> some : signs) {
            all.addAll(some);
        }
        return List.copyOf(all);
    }

    private static SealSketch seal(@Nullable String sigil, int radius, List<Placed> signs) {
        return new SealSketch(sigil, radius >= LARGE ? 1 : 0, radius, signs, true, 0.0, 0).fitted();
    }

    /** With a small sigil, for what goes around it. */
    private static SealSketch worn(String sigil, String around, List<Placed> signs) {
        return new SealSketch(sigil, 0, LARGE, all(List.of(new Placed(around, 1, 0, 4, Facing.UPWARDS, 0.0)), signs), true, 0.0, 0).fitted();
    }

    /** A sigil in the heart of a flower, which must be large to leave it room. */
    private static SealSketch flowered(String sigil, String flower) {
        return new SealSketch(sigil, 0, LARGE, List.of(new Placed(flower, 2, 0, 4, Facing.UPWARDS, 0.0)), true, 0.0, 0).fitted();
    }

    private static ReferenceSpell exact(String id, SealSketch sketch, Check... checks) {
        return new ReferenceSpell(id, sketch, true, List.of(checks));
    }

    private static ReferenceSpell partial(String id, SealSketch sketch, Check... checks) {
        return new ReferenceSpell(id, sketch, false, List.of(checks));
    }

    private static final SealSketch WALL_BREAKER = seal("earth", SMALL, List.of(in("columns", 0, 1, 4), in("columns", 0, 3, 4), in("crushing", 0, 0, 4), in("crushing", 0, 2, 4)));
    private static final SealSketch BILLOW_CLUSTER = seal("billow", SMALL, ring("collection", 0, 0, 1, 4, Facing.INWARDS));

    /** As the wiki redraws it: strokes go from the middle to each Wall Breaker, and on to the ring around them. */
    private static SealSketch bedOfSand() {
        int away = 31;
        int ring = 69;
        List<Nested> inside = new ArrayList<>(List.of(new Nested(BILLOW_CLUSTER, 0, 0)));
        List<Stroke> strokes = new ArrayList<>();
        for (int[] way : new int[][]{{1, -1}, {1, 1}, {-1, 1}, {-1, -1}}) {
            inside.add(new Nested(WALL_BREAKER, way[0] * away, way[1] * away));
            double middle = Math.hypot(away, away);
            strokes.add(diagonal(way, BILLOW_CLUSTER.radius(), middle - WALL_BREAKER.radius()));
            strokes.add(diagonal(way, middle + WALL_BREAKER.radius(), ring));
        }
        Nested middle = new Nested(new SealSketch(null, 0, ring, List.of(), true, 0.0, 0, List.copyOf(inside), false, List.copyOf(strokes)), 0, 0);
        // The band of the Repetition Seal goes around all of it
        List<Placed> renewing = all(ring("repetition_sign", 0, 4, 16, Facing.INWARDS, 0.86), ring("columns", 1, 2, 16, Facing.INWARDS, 0.86),
                ring("convergence", 2, 4, 16, Facing.INWARDS, 0.86));
        return new SealSketch(null, 0, 99, renewing, true, 0.0, 0, List.of(middle), false);
    }

    private static Stroke diagonal(int[] way, double from, double to) {
        double part = Math.sqrt(0.5);
        return new Stroke((int) (way[0] * from * part), (int) (way[1] * from * part), (int) (way[0] * to * part), (int) (way[1] * to * part));
    }

    /** Eight times two regions that face each other, a little farther and a little closer than the rest. */
    private static List<Placed> regionPairs() {
        return IntStream.range(0, 12).filter(i -> i % 3 != 0).boxed().flatMap(i -> Stream.of(
                new Placed("regions", 0, i, 12, Facing.OUTWARDS, 0.62), new Placed("regions", 0, i, 12, Facing.INWARDS, 0.86))).toList();
    }

    public static final List<ReferenceSpell> ALL = List.of(
            // Fire
            exact("pyreball", seal("fire", SMALL, ring("levitation", 0, 0, 1, 4, Facing.INWARDS)), Check.FLOATS, Check.BURNS, Check.BALANCED),
            exact("snugstone", seal("fire", LARGE, all(ring("columns", 0, 1, 2, 8, Facing.OUTWARDS), ring("binding", 0, 0, 2, 8, Facing.INWARDS))), Check.WARMS, Check.BALANCED),
            exact("spiraling_flame", seal("fire", LARGE, List.of(in("columns", 0, 1, 3), in("columns", 0, 2, 3), out("sights_set", 0, 0, 4),
                    in("wind_sign", 0, 1, 8), in("wind_sign", 0, 7, 8))), Check.JET, Check.BURNS, Check.WHIRLS),
            exact("flame_shot", seal("fire", LARGE, List.of(out("columns", 1, 0, 4), new Placed("regions", 0, 2, 12, Facing.UPWARDS), new Placed("regions", 0, 3, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 4, 12, Facing.UPWARDS), new Placed("regions", 0, 8, 12, Facing.UPWARDS), new Placed("regions", 0, 9, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 10, 12, Facing.UPWARDS))), Check.JET, Check.AIMED, Check.BURNS),
            exact("ring_of_fire", seal("fire", LARGE, ring("dispersion", 1, 0, 1, 3, Facing.INWARDS)), Check.SPREADS, Check.BURNS, Check.BALANCED),
            // Light
            exact("light_beacon", seal("light", SMALL, ring("columns", 0, 0, 1, 4, Facing.INWARDS)), Check.JET, Check.COLD_LIGHT, Check.BALANCED),
            exact("wall_floatglow_lamp", seal("light", LARGE, all(ring("convergence", 0, 0, 2, 8, Facing.INWARDS), ring("levitation", 0, 1, 2, 8, Facing.INWARDS))),
                    Check.FLOATS, Check.COLD_LIGHT, Check.BALANCED),
            exact("floatglow_lamp", seal("light", LARGE, all(ring("stability_level_planes", 0, 0, 2, 8, Facing.INWARDS), ring("columns", 0, 1, 2, 8, Facing.INWARDS))),
                    Check.FLOATS, Check.STEADY, Check.COLD_LIGHT),
            partial("light_tracer", seal("light", LARGE, List.of(around("stretch"), in("link", 0, 0, 4))), Check.RIBBONS, Check.COLD_LIGHT),
            partial("glowstone_path", seal("light", LARGE, List.of(in("dispersion", 1, 1, 4), in("dispersion", 1, 3, 4), in("levitation", 0, 0, 4),
                    in("stability_level_planes", 0, 1, 8), in("stability_level_planes", 0, 7, 8))), Check.COLD_LIGHT, Check.STEADY),
            // Water
            exact("watershot", seal("water", LARGE, ring("columns", 0, 0, 1, 8, Facing.INWARDS)), Check.JET, Check.WETS, Check.BALANCED),
            exact("watershot_lopsided", seal("water", LARGE, all(List.of(in("columns", 1, 0, 8)), IntStream.range(1, 8).mapToObj(i -> in("columns", 0, i, 8)).toList())),
                    Check.JET, Check.WETS, Check.AIMED),
            exact("rainbringer", worn("water", "rain", List.of()), Check.RAINS, Check.WETS),
            partial("rainwarding", seal(SymbolShapes.FLIPPED_RAIN, LARGE, ring("regions", 0, 0, 1, 4, Facing.INWARDS)), Check.SHELTERS),
            exact("rising_platform", seal("water", LARGE, all(ring("levitation", 0, 0, 2, 8, Facing.SLANTED), ring("columns", 0, 1, 2, 8, Facing.INWARDS))),
                    Check.CARRIES, Check.WETS, Check.BALANCED),
            exact("water_bolt", seal("water", LARGE, List.of(new Placed("piercing", 0, 0, 12, Facing.UPWARDS), new Placed("piercing", 0, 2, 12, Facing.UPWARDS),
                    new Placed("piercing", 0, 10, 12, Facing.UPWARDS), new Placed("piercing", 0, 4, 12, Facing.UPWARDS), new Placed("piercing", 0, 8, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 1, 12, Facing.DOWNWARDS), new Placed("regions", 0, 11, 12, Facing.DOWNWARDS),
                    new Placed("regions", 0, 3, 12, Facing.DOWNWARDS), new Placed("regions", 0, 9, 12, Facing.DOWNWARDS))), Check.BOLTS, Check.SHOOTS, Check.WETS),
            exact("water_orb", seal("water", LARGE, all(List.of(in("columns", 0, 1, 4), in("columns", 0, 3, 4)), ring("orb", 0, 1, 2, 8, Facing.INWARDS))), Check.SPHERE, Check.WETS),
            exact("purify", seal("water", LARGE, all(List.of(in("refuse", 0, 1, 4), in("refuse", 0, 3, 4)), IntStream.range(0, 12).filter(i -> i % 6 != 3)
                    .mapToObj(i -> in("purification_sign", 0, i, 12)).toList())), Check.CLEANS, Check.SORTS, Check.WETS),
            // Earth
            exact("wall_breaker", WALL_BREAKER, Check.GRINDS),
            exact("integration", seal("earth", LARGE, ring("crushing", 0, 0, 1, 6, Facing.OUTWARDS)), Check.REBUILDS),
            exact("boulder_stretch_rope", new SealSketch("earth", 0, LARGE, List.of(around("stretch")), true, 0.0, 0).fitted(), Check.RIBBONS),
            exact("earth_lift", seal("earth", LARGE, all(ring("columns", 0, 0, 2, 6, Facing.INWARDS), ring("stability_level_planes", 0, 1, 2, 6, Facing.INWARDS))),
                    Check.STEADY, Check.RAISES_GROUND),
            // Wind
            exact("grasping_wind", seal("wind", SMALL, ring("pulling", 0, 0, 1, 4, Facing.INWARDS)), Check.PULLS, Check.BLOWS, Check.CALM),
            exact("grasping_wind_slanted", seal("wind", SMALL, ring("pulling", 1, 0, 1, 4, Facing.SLANTED)), Check.PULLS, Check.BLOWS, Check.WHIRLS),
            // At the heel: it pushes to the toes
            exact("skysoaring", seal("wind", SMALL, List.of(in("levitation", 1, 2, 4))), Check.BLOWS, Check.AIMED),
            exact("sylph_shoes", seal("wind_underfoot", LARGE, all(ring("convergence", 0, 0, 2, 8, Facing.INWARDS), ring("levitation", 0, 1, 2, 8, Facing.INWARDS))),
                    Check.FLOATS, Check.LIFTS, Check.BALANCED),
            exact("flying_puppet", worn("wind", "dancing_puppets", List.of()), Check.DANCES, Check.BLOWS),
            partial("wind_wall", seal("wind", LARGE, all(IntStream.rangeClosed(-3, 3).mapToObj(i -> out("columns", 0, Math.floorMod(i, 16), 16)).toList(),
                    IntStream.rangeClosed(5, 11).mapToObj(i -> in("convergence", 0, i, 16)).toList())), Check.WALL, Check.BLOWS),
            partial("bubble_carriage", seal("aeriforms", 47, all(ring("columns", 0, 1, 12, Facing.INWARDS, 0.84), ring("regions", 0, 1, 12, Facing.OUTWARDS, 0.62))), Check.BREATHES),
            // Others
            exact("crystal_shard", seal("freezing", SMALL, ring("columns", 0, 0, 1, 4, Facing.OUTWARDS)), Check.FREEZES, Check.ERUPTS),
            exact("smoke_cloud", seal("smoke", LARGE, ring("columns", 0, 0, 1, 8, Facing.OUTWARDS)), Check.AROUND, Check.BLINDS),
            exact("rainflinger", seal("wind", LARGE, List.of(in("fire", 0, 1, 4), in("fire", 0, 3, 4), in("crosshair", 0, 0, 4), in("crosshair", 0, 2, 4))), Check.BLOWS, Check.WARMS),
            exact("floating_drops", seal("wind", 47, all(List.of(in("water", 0, 1, 4), in("water", 0, 3, 4), new Placed("columns", 0, 1, 4, Facing.INWARDS, 0.88),
                    new Placed("columns", 0, 3, 4, Facing.INWARDS, 0.88)), regionPairs())), Check.ON_RING, Check.WETS, Check.BLOWS),
            exact("billow_cluster", BILLOW_CLUSTER, Check.COLLECTS),
            partial("bed_of_sand", bedOfSand(), Check.COMBINES, Check.GRINDS, Check.COLLECTS),
            exact("borrowshade", seal("concealment", SMALL, ring("envelopment", 0, 0, 1, 4, Facing.INWARDS)), Check.HIDES),
            exact("water_rose", flowered("water", "flower_water_rose"), Check.SHAPED, Check.WETS),
            exact("flowers_of_light", flowered("light", "flower_light"), Check.SHAPED, Check.COLD_LIGHT),
            partial("magic_cookpot", seal(null, LARGE, all(ring("diamond", 0, 0, 2, 8, Facing.INWARDS), ring("repetition_sign", 0, 1, 2, 8, Facing.INWARDS))), Check.RENEWS),
            partial("repetition", seal("repetition", LARGE, all(ring("columns", 0, 1, 2, 16, Facing.INWARDS), ring("convergence", 0, 2, 4, 16, Facing.INWARDS))), Check.RENEWS),
            exact("expansion", worn("selection", "expansion", all(ring("stability_level_planes", 0, 0, 4, 16, Facing.INWARDS),
                    ring("columns", 0, 1, 2, 16, Facing.INWARDS))), Check.GROWS, Check.FLOATS, Check.STEADY),
            exact("reduction", worn("repetition", SymbolShapes.MIRRORED_EXPANSION, ring("diamond", 0, 1, 4, Facing.INWARDS, 0.84)), Check.SHRINKS));

    public static @Nullable ReferenceSpell find(String id) {
        return ALL.stream().filter(spell -> spell.id.equals(id)).findFirst().orElse(null);
    }
}
