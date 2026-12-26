package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.spell.SealSketch.Facing;
import com.witchatelier.core.magic.spell.SealSketch.Nested;
import com.witchatelier.core.magic.spell.SealSketch.Placed;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

public record ReferenceSpell(String id, SealSketch sketch, boolean exact, List<ReferenceSpell.Check> checks) {
    private static final int SMALL = 15;
    private static final int LARGE = 31;
    private static final SealSketch WALL_BREAKER = seal(
        "earth", 15, List.of(in("columns", 0, 1, 4), in("columns", 0, 3, 4), in("crushing", 0, 0, 4), in("crushing", 0, 2, 4))
    );
    private static final SealSketch BILLOW_CLUSTER = seal("billow", 15, ring("collection", 0, 0, 1, 4, Facing.INWARDS));
    public static final List<ReferenceSpell> ALL = List.of(
        exact(
            "pyreball",
            seal("fire", 15, ring("levitation", 0, 0, 1, 4, Facing.INWARDS)),
            ReferenceSpell.Check.FLOATS,
            ReferenceSpell.Check.BURNS,
            ReferenceSpell.Check.BALANCED
        ),
        exact(
            "snugstone",
            seal("fire", 31, all(ring("columns", 0, 1, 2, 8, Facing.OUTWARDS), ring("binding", 0, 0, 2, 8, Facing.INWARDS))),
            ReferenceSpell.Check.WARMS,
            ReferenceSpell.Check.BALANCED
        ),
        exact(
            "spiraling_flame",
            seal(
                "fire",
                31,
                List.of(in("columns", 0, 1, 3), in("columns", 0, 2, 3), out("sights_set", 0, 0, 4), in("wind_sign", 0, 1, 8), in("wind_sign", 0, 7, 8))
            ),
            ReferenceSpell.Check.JET,
            ReferenceSpell.Check.BURNS,
            ReferenceSpell.Check.WHIRLS
        ),
        exact(
            "flame_shot",
            seal(
                "fire",
                31,
                List.of(
                    out("columns", 1, 0, 4),
                    new Placed("regions", 0, 2, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 3, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 4, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 8, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 9, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 10, 12, Facing.UPWARDS)
                )
            ),
            ReferenceSpell.Check.JET,
            ReferenceSpell.Check.AIMED,
            ReferenceSpell.Check.BURNS
        ),
        exact(
            "ring_of_fire",
            seal("fire", 31, ring("dispersion", 1, 0, 1, 3, Facing.INWARDS)),
            ReferenceSpell.Check.SPREADS,
            ReferenceSpell.Check.BURNS,
            ReferenceSpell.Check.BALANCED
        ),
        exact(
            "light_beacon",
            seal("light", 15, ring("columns", 0, 0, 1, 4, Facing.INWARDS)),
            ReferenceSpell.Check.JET,
            ReferenceSpell.Check.COLD_LIGHT,
            ReferenceSpell.Check.BALANCED
        ),
        exact(
            "floatglow_lamp",
            seal("light", 31, all(ring("convergence", 0, 0, 2, 8, Facing.INWARDS), ring("levitation", 0, 1, 2, 8, Facing.INWARDS))),
            ReferenceSpell.Check.FLOATS,
            ReferenceSpell.Check.COLD_LIGHT,
            ReferenceSpell.Check.BALANCED
        ),
        exact(
            "level_lamp",
            seal("light", 31, all(ring("stability_level_planes", 0, 0, 2, 8, Facing.INWARDS), ring("columns", 0, 1, 2, 8, Facing.INWARDS))),
            ReferenceSpell.Check.FLOATS,
            ReferenceSpell.Check.STEADY,
            ReferenceSpell.Check.COLD_LIGHT
        ),
        partial(
            "light_tracer", seal("light", 31, List.of(around("stretch"), in("link", 0, 0, 4))), ReferenceSpell.Check.RIBBONS, ReferenceSpell.Check.COLD_LIGHT
        ),
        partial(
            "glowstone_path",
            seal(
                "light",
                31,
                List.of(
                    in("dispersion", 1, 1, 4),
                    in("dispersion", 1, 3, 4),
                    in("levitation", 0, 0, 4),
                    in("stability_level_planes", 0, 1, 8),
                    in("stability_level_planes", 0, 7, 8)
                )
            ),
            ReferenceSpell.Check.COLD_LIGHT,
            ReferenceSpell.Check.STEADY
        ),
        exact(
            "watershot",
            seal("water", 15, ring("columns", 0, 0, 1, 4, Facing.INWARDS)),
            ReferenceSpell.Check.JET,
            ReferenceSpell.Check.WETS,
            ReferenceSpell.Check.BALANCED
        ),
        exact(
            "watershot_lopsided",
            seal("water", 31, List.of(in("columns", 1, 0, 4), in("columns", 0, 1, 4), in("columns", 0, 2, 4), in("columns", 0, 3, 4))),
            ReferenceSpell.Check.JET,
            ReferenceSpell.Check.WETS,
            ReferenceSpell.Check.AIMED
        ),
        exact("rainbringer", worn("water", "rain", List.of()), ReferenceSpell.Check.RAINS, ReferenceSpell.Check.WETS),
        exact(
            "rising_platform",
            seal("water", 31, all(ring("levitation", 0, 0, 2, 8, Facing.SLANTED), ring("columns", 0, 1, 2, 8, Facing.INWARDS))),
            ReferenceSpell.Check.CARRIES,
            ReferenceSpell.Check.WETS,
            ReferenceSpell.Check.BALANCED
        ),
        exact(
            "water_bolt",
            seal(
                "water",
                31,
                List.of(
                    new Placed("piercing", 0, 0, 12, Facing.UPWARDS),
                    new Placed("piercing", 0, 2, 12, Facing.UPWARDS),
                    new Placed("piercing", 0, 10, 12, Facing.UPWARDS),
                    new Placed("piercing", 0, 4, 12, Facing.UPWARDS),
                    new Placed("piercing", 0, 8, 12, Facing.UPWARDS),
                    new Placed("regions", 0, 1, 12, Facing.DOWNWARDS),
                    new Placed("regions", 0, 11, 12, Facing.DOWNWARDS),
                    new Placed("regions", 0, 3, 12, Facing.DOWNWARDS),
                    new Placed("regions", 0, 9, 12, Facing.DOWNWARDS)
                )
            ),
            ReferenceSpell.Check.BOLTS,
            ReferenceSpell.Check.SHOOTS,
            ReferenceSpell.Check.WETS
        ),
        exact(
            "water_orb",
            seal("water", 31, all(List.of(in("columns", 0, 1, 4), in("columns", 0, 3, 4)), ring("orb", 0, 1, 2, 8, Facing.INWARDS))),
            ReferenceSpell.Check.SPHERE,
            ReferenceSpell.Check.WETS
        ),
        exact(
            "purify",
            seal(
                "water",
                31,
                all(
                    List.of(in("refuse", 0, 1, 4), in("refuse", 0, 3, 4)),
                    IntStream.range(0, 12).filter(i -> i % 6 != 3).mapToObj(i -> in("purification_sign", 0, i, 12)).toList()
                )
            ),
            ReferenceSpell.Check.CLEANS,
            ReferenceSpell.Check.SORTS,
            ReferenceSpell.Check.WETS
        ),
        exact("wall_breaker", WALL_BREAKER, ReferenceSpell.Check.GRINDS),
        exact("integration", seal("earth", 31, ring("crushing", 0, 0, 1, 6, Facing.OUTWARDS)), ReferenceSpell.Check.REBUILDS),
        exact("boulder_stretch_rope", new SealSketch("earth", 0, 31, List.of(around("stretch")), true, 0.0, 0).fitted(), ReferenceSpell.Check.RIBBONS),
        exact(
            "earth_lift",
            seal("earth", 31, all(ring("columns", 0, 0, 2, 6, Facing.INWARDS), ring("stability_level_planes", 0, 1, 2, 6, Facing.INWARDS))),
            ReferenceSpell.Check.STEADY,
            ReferenceSpell.Check.RAISES_GROUND
        ),
        exact(
            "grasping_wind",
            seal("wind", 15, ring("pulling", 0, 0, 1, 4, Facing.INWARDS)),
            ReferenceSpell.Check.PULLS,
            ReferenceSpell.Check.BLOWS,
            ReferenceSpell.Check.CALM
        ),
        exact(
            "grasping_wind_slanted",
            seal("wind", 15, ring("pulling", 1, 0, 1, 4, Facing.SLANTED)),
            ReferenceSpell.Check.PULLS,
            ReferenceSpell.Check.BLOWS,
            ReferenceSpell.Check.WHIRLS
        ),
        exact("skysoaring", seal("wind", 15, List.of(in("levitation", 1, 0, 4))), ReferenceSpell.Check.BLOWS, ReferenceSpell.Check.AIMED),
        exact(
            "sylph_shoes",
            seal("wind_underfoot", 31, all(ring("convergence", 0, 0, 2, 8, Facing.INWARDS), ring("levitation", 0, 1, 2, 8, Facing.INWARDS))),
            ReferenceSpell.Check.FLOATS,
            ReferenceSpell.Check.LIFTS,
            ReferenceSpell.Check.BALANCED
        ),
        exact("flying_puppet", worn("wind", "dancing_puppets", List.of()), ReferenceSpell.Check.DANCES, ReferenceSpell.Check.BLOWS),
        partial(
            "wind_wall",
            seal(
                "wind",
                31,
                all(
                    IntStream.rangeClosed(-3, 3).mapToObj(i -> out("columns", 0, Math.floorMod(i, 16), 16)).toList(),
                    IntStream.rangeClosed(5, 11).mapToObj(i -> in("convergence", 0, i, 16)).toList()
                )
            ),
            ReferenceSpell.Check.WALL,
            ReferenceSpell.Check.BLOWS
        ),
        partial(
            "bubble_carriage",
            seal("aeriforms", 47, all(ring("columns", 0, 1, 12, Facing.INWARDS, 0.84), ring("regions", 0, 1, 12, Facing.OUTWARDS, 0.62))),
            ReferenceSpell.Check.BREATHES
        ),
        exact("crystal_shard", seal("freezing", 15, ring("columns", 0, 0, 1, 4, Facing.OUTWARDS)), ReferenceSpell.Check.FREEZES, ReferenceSpell.Check.ERUPTS),
        exact("smoke_cloud", seal("smoke", 31, ring("columns", 0, 0, 1, 8, Facing.OUTWARDS)), ReferenceSpell.Check.AROUND, ReferenceSpell.Check.BLINDS),
        exact(
            "rainflinger",
            seal("wind", 31, List.of(in("fire", 0, 1, 4), in("fire", 0, 3, 4), in("crosshair", 0, 0, 4), in("crosshair", 0, 2, 4))),
            ReferenceSpell.Check.BLOWS,
            ReferenceSpell.Check.WARMS
        ),
        exact(
            "floating_drops",
            seal(
                "wind",
                47,
                all(
                    List.of(
                        in("water", 0, 1, 4),
                        in("water", 0, 3, 4),
                        new Placed("columns", 0, 1, 4, Facing.INWARDS, 0.88),
                        new Placed("columns", 0, 3, 4, Facing.INWARDS, 0.88)
                    ),
                    regionPairs()
                )
            ),
            ReferenceSpell.Check.ON_RING,
            ReferenceSpell.Check.WETS,
            ReferenceSpell.Check.BLOWS
        ),
        exact("billow_cluster", BILLOW_CLUSTER, ReferenceSpell.Check.COLLECTS),
        partial("bed_of_sand", bedOfSand(), ReferenceSpell.Check.COMBINES, ReferenceSpell.Check.GRINDS, ReferenceSpell.Check.COLLECTS),
        exact("borrowshade", seal("concealment", 15, ring("envelopment", 0, 0, 1, 4, Facing.INWARDS)), ReferenceSpell.Check.HIDES),
        partial(
            "repetition",
            seal("repetition", 31, all(ring("columns", 0, 1, 2, 16, Facing.INWARDS), ring("convergence", 0, 2, 4, 16, Facing.INWARDS))),
            ReferenceSpell.Check.RENEWS
        ),
        exact(
            "expansion",
            worn("selection", "expansion", all(ring("stability_level_planes", 0, 0, 4, 16, Facing.INWARDS), ring("columns", 0, 1, 2, 16, Facing.INWARDS))),
            ReferenceSpell.Check.GROWS,
            ReferenceSpell.Check.FLOATS,
            ReferenceSpell.Check.STEADY
        ),
        exact("reduction", worn("repetition", "expansion_mirrored", ring("diamond", 0, 1, 4, Facing.INWARDS, 0.84)), ReferenceSpell.Check.SHRINKS)
    );

    public ReferenceSpell.Result measure() {
        List<Seal> seals = this.sketch.seals().stream().filter(seal -> seal.element() != null).toList();
        List<ReferenceSpell.Verdict> verdicts = new ArrayList<>();

        for (ReferenceSpell.Check check : this.checks) {
            verdicts.add(
                check.holds == null
                    ? ReferenceSpell.Verdict.MISSING
                    : (
                        seals.stream().anyMatch(seal -> check.holds.test(new ReferenceSpell.Sample(seal, Influence.of(seal), seals.size())))
                            ? ReferenceSpell.Verdict.SAME
                            : ReferenceSpell.Verdict.DIFFERENT
                    )
            );
        }

        return new ReferenceSpell.Result(this, seals, verdicts);
    }

    private static Placed in(String sign, int size, int place, int of) {
        return new Placed(sign, size, place, of, Facing.INWARDS);
    }

    private static Placed out(String sign, int size, int place, int of) {
        return new Placed(sign, size, place, of, Facing.OUTWARDS);
    }

    private static Placed around(String sign) {
        return new Placed(sign, 2, 0, 4, Facing.UPWARDS, 0.0);
    }

    private static List<Placed> ring(String sign, int first, int step, int of, Facing facing, double far) {
        return IntStream.range(0, of / step).mapToObj(i -> new Placed(sign, 0, first + i * step, of, facing, far)).toList();
    }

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
        return new SealSketch(sigil, radius >= 31 ? 1 : 0, radius, signs, true, 0.0, 0).fitted();
    }

    private static SealSketch worn(String sigil, String around, List<Placed> signs) {
        return new SealSketch(sigil, 0, 31, all(List.of(new Placed(around, 1, 0, 4, Facing.UPWARDS, 0.0)), signs), true, 0.0, 0).fitted();
    }

    private static ReferenceSpell exact(String id, SealSketch sketch, ReferenceSpell.Check... checks) {
        return new ReferenceSpell(id, sketch, true, List.of(checks));
    }

    private static ReferenceSpell partial(String id, SealSketch sketch, ReferenceSpell.Check... checks) {
        return new ReferenceSpell(id, sketch, false, List.of(checks));
    }

    private static SealSketch bedOfSand() {
        List<Nested> inside = new ArrayList<>(List.of(new Nested(BILLOW_CLUSTER, 0, 0)));

        for (int[] at : new int[][]{{0, -42}, {42, 0}, {0, 42}, {-42, 0}}) {
            inside.add(new Nested(WALL_BREAKER, at[0], at[1]));
        }

        List<Placed> renewing = all(
            ring("repetition_sign", 0, 4, 16, Facing.INWARDS, 0.84),
            ring("columns", 1, 2, 16, Facing.INWARDS, 0.84),
            ring("convergence", 2, 4, 16, Facing.INWARDS, 0.84)
        );
        return new SealSketch(null, 0, 92, renewing, true, 0.0, 0, List.copyOf(inside), false);
    }

    private static List<Placed> regionPairs() {
        return IntStream.range(0, 12)
            .filter(i -> i % 3 != 0)
            .boxed()
            .flatMap(i -> Stream.of(new Placed("regions", 0, i, 12, Facing.OUTWARDS, 0.62), new Placed("regions", 0, i, 12, Facing.INWARDS, 0.86)))
            .toList();
    }

    public static @Nullable ReferenceSpell find(String id) {
        return ALL.stream().filter(spell -> spell.id.equals(id)).findFirst().orElse(null);
    }

    public enum Check {
        FLOATS(s -> s.form() == Seal.Form.LEVITATION && !s.seal().reversed()),
        JET(s -> s.form() == Seal.Form.COLUMN && !s.seal().reversed()),
        SPREADS(s -> s.form() == Seal.Form.DISPERSION && !s.seal().reversed()),
        RAINS(s -> s.form() == Seal.Form.RAIN),
        SPHERE(s -> s.form() == Seal.Form.ORB),
        PULLS(s -> s.form() == Seal.Form.PULL && !s.seal().reversed()),
        GRINDS(s -> s.form() == Seal.Form.CRUSH && !s.seal().reversed()),
        REBUILDS(s -> s.form() == Seal.Form.CRUSH && s.seal().reversed()),
        WALL(s -> s.form() == Seal.Form.PARTITION || s.seal().overflow() == Seal.Overflow.WALL),
        CARRIES(s -> s.seal().carries()),
        ERUPTS(s -> s.seal().overflow() == Seal.Overflow.SPIKES),
        SHOOTS(
            s -> s.form() == Seal.Form.PROJECTION
                || s.form() == Seal.Form.PIERCING
                || s.form() == Seal.Form.LAUNCH
                || s.form() == Seal.Form.COLUMN && s.aimed() > 0.0
        ),
        BALANCED(s -> s.aimed() == 0.0),
        AIMED(s -> s.aimed() > 0.0),
        BURNS(s -> s.influence().isHot(250)),
        WARMS(s -> s.influence().temperature() >= 25 && s.influence().temperature() <= 90),
        FREEZES(s -> s.influence().isFreezing()),
        LIGHTS(s -> s.influence().light() >= 0.5),
        COLD_LIGHT(s -> s.influence().light() >= 0.5 && s.influence().temperature() == 20),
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
        COMBINES(s -> s.seals() > 1),
        AROUND(s -> s.seal().overflow() == Seal.Overflow.POUR),
        BOLTS(s -> s.form() == Seal.Form.PIERCING),
        SORTS(s -> s.seal().count(SpellSign.REFUSE) > 0),
        ON_RING(s -> !s.seal().covers(0.0, 0.0) && s.seal().covers(s.seal().side() / 64.0, 0.0) && !s.seal().covers(s.seal().side() / 16.0, 0.0)),
        RIBBONS(s -> s.seal().feat() == Seal.Feat.RIBBON),
        RAISES_GROUND(s -> s.seal().feat() == Seal.Feat.PLATEAU),
        GROWS(s -> s.seal().resizing() > 1.0),
        SHRINKS(s -> s.seal().resizing() < 1.0),
        RENEWS(s -> s.seal().renews());

        private final @Nullable Predicate<ReferenceSpell.Sample> holds;

        Check(@Nullable Predicate<ReferenceSpell.Sample> holds) {
            this.holds = holds;
        }
    }

    public record Result(ReferenceSpell spell, List<Seal> seals, List<ReferenceSpell.Verdict> verdicts) {
        public int count(ReferenceSpell.Verdict verdict) {
            return (int)this.verdicts.stream().filter(v -> v == verdict).count();
        }
    }

    private record Sample(Seal seal, Influence influence, int seals) {
        private Seal.Form form() {
            return this.seal.form();
        }

        private double aimed() {
            double[] aim = this.seal.aim();
            return Math.hypot(aim[0], aim[1]);
        }
    }

    public enum Verdict {
        SAME,
        DIFFERENT,
        MISSING;
    }
}
