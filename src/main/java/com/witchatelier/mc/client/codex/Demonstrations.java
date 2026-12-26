package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SealSketch.Facing;
import com.witchatelier.core.magic.spell.SealSketch.Placed;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellSign;
import com.witchatelier.mc.client.codex.Demonstration.Motion;
import com.witchatelier.mc.client.codex.Demonstration.Mover;
import com.witchatelier.mc.client.codex.Demonstration.Prop;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The examples of the codex: the same spell drawn smaller, larger, better, worse, or with its signs elsewhere. */
public final class Demonstrations {
    private static final int SMALL = 0;
    private static final int LARGE = 1;
    /** Smallest comfortable ring around a sigil alone, in ink pixels: one block wide. */
    private static final int BARE_RADIUS = 15;
    private static final int[] AROUND = {0, 1, 2, 3};
    private static final int[] FACING_PAIR = {0, 2};
    private static final int[] OTHER_PAIR = {1, 3};

    private Demonstrations() {
    }

    // ------------------------------------------------------------------ pages of the symbols

    /** Examples for a symbol, or none if it does nothing in a seal yet. */
    public static List<Demonstration> of(String symbolId) {
        for (SpellElement element : SpellElement.DRAWN) {
            if (element.symbolId().equals(symbolId)) {
                // Selection is both, with a single page
                return Arrays.stream(SpellSign.values()).filter(sign -> sign.symbolId().equals(symbolId)).findFirst()
                        .map(sign -> Stream.concat(sign(sign).stream(), element(element).stream()).toList()).orElseGet(() -> element(element));
            }
        }
        for (SpellSign sign : SpellSign.values()) {
            if (sign.symbolId().equals(symbolId)) {
                return sign(sign);
            }
        }
        return List.of();
    }

    private static List<Demonstration> element(SpellElement element) {
        String id = element.symbolId();
        Stage stage = stage(element);
        List<Demonstration> all = new ArrayList<>();
        if (element == SpellElement.BRIDGE) {
            return List.of(stage.show("small", bare(id, SMALL)), stage.show("large", bare(id, LARGE)),
                    stage.show("glass_platform", signs(id, SMALL, "levitation", SMALL, Facing.INWARDS, AROUND)),
                    stage.shaky("shaky", bare(id, SMALL)));
        }
        if (element == SpellElement.REPETITION) {
            return List.of(stage.show("renews", bare(id, SMALL)), stage.show("large", bare(id, LARGE)));
        }
        if (element == SpellElement.SELECTION) {
            return List.of(stage.show("chosen", bare(id, SMALL)), grows());
        }
        if (element == SpellElement.CONCEALMENT) {
            return List.of(stage.show("hides", bare(id, SMALL)), stage.show("wraps", signs(id, SMALL, "envelopment", SMALL, Facing.INWARDS, AROUND)));
        }
        all.add(stage.show("small", bare(id, SMALL)));
        all.add(stage.show("large", bare(id, LARGE)));
        if (element == SpellElement.GUIDANCE) {
            all.add(head(Motion.OUT).show("together", signs(id, SMALL, "columns", SMALL, Facing.TOGETHER, AROUND)));
        } else if (element.isFigure()) {
            all.add(stage.show("floating", signs(id, SMALL, "levitation", SMALL, Facing.INWARDS, AROUND)));
        } else if (element != SpellElement.CALLING && element != SpellElement.DOORWAY) {
            all.add(stage.show("columns", signs(id, SMALL, "columns", SMALL, Facing.INWARDS, AROUND)));
            all.add(stage.show("levitation", signs(id, SMALL, "levitation", SMALL, Facing.INWARDS, AROUND)));
        }
        // Two shapes so close to others that a shaking hand draws something else
        if (element != SpellElement.CLOUD && element != SpellElement.FLICKER) {
            all.add(stage.shaky("shaky", bare(id, SMALL)));
        }
        return List.copyOf(all);
    }

    private static List<Demonstration> sign(SpellSign sign) {
        String id = sign.symbolId();
        return switch (sign) {
            case COLUMN -> List.of(
                    all(Stage.EMPTY, "inwards", "fire", id, SMALL, Facing.INWARDS),
                    all(Stage.EMPTY, "together", "fire", id, SMALL, Facing.TOGETHER),
                    all(Stage.EMPTY, "pours", "fire", id, SMALL, Facing.OUTWARDS),
                    all(Stage.EMPTY, "longer", "fire", id, LARGE, Facing.INWARDS),
                    shaky(Stage.EMPTY, "fire", id));
            case DISPERSION -> List.of(
                    all(stage(SpellElement.WATER), "inwards", "water", id, SMALL, Facing.INWARDS),
                    one(stage(SpellElement.WATER), "water", id),
                    all(stage(SpellElement.WATER), "longer", "water", id, LARGE, Facing.INWARDS),
                    shaky(stage(SpellElement.WATER), "water", id));
            case LEVITATION -> List.of(
                    all(head(Motion.LIFT), "inwards", "wind", id, SMALL, Facing.INWARDS),
                    all(head(Motion.OUT), "together", "wind", id, SMALL, Facing.TOGETHER),
                    all(Stage.EMPTY, "platform", "earth", id, SMALL, Facing.INWARDS),
                    all(head(Motion.LIFT), "longer", "wind", id, LARGE, Facing.INWARDS),
                    shaky(head(Motion.LIFT), "wind", id));
            case PULL -> List.of(
                    all(items(Motion.IN), "inwards", "wind", id, SMALL, Facing.INWARDS),
                    all(items(Motion.OUT), "outwards", "wind", id, SMALL, Facing.OUTWARDS),
                    all(items(Motion.WHIRL), "sideways", "wind", id, SMALL, Facing.SIDEWAYS),
                    all(items(Motion.IN), "longer", "wind", id, LARGE, Facing.INWARDS));
            case CONVERGENCE -> List.of(
                    all(Stage.EMPTY, "inwards", "fire", id, SMALL, Facing.INWARDS),
                    all(Stage.EMPTY, "longer", "fire", id, LARGE, Facing.INWARDS),
                    Stage.EMPTY.show("with_columns", mixed("fire", "columns", id)),
                    shaky(Stage.EMPTY, "fire", id));
            case CRUSH -> List.of(
                    all(Stage.EMPTY, "crush", "earth", id, SMALL, Facing.INWARDS),
                    all(Stage.EMPTY.on(Blocks.SAND.defaultBlockState()), "rebuild", "earth", id, SMALL, Facing.OUTWARDS),
                    all(moving(new Mover(Items.IRON_SWORD, Items.IRON_INGOT, Motion.SPARED)), "unmake", "earth", id, SMALL, Facing.OUTWARDS),
                    all(Stage.EMPTY, "longer", "earth", id, LARGE, Facing.INWARDS));
            case REFUSE -> List.of(
                    waste(Motion.STILL).show("without", bare("light", SMALL)),
                    all(waste(Motion.IN), "waste_in", "light", id, SMALL, Facing.INWARDS),
                    all(waste(Motion.OUT), "waste_out", "light", id, SMALL, Facing.TOGETHER));
            case LAUNCH -> List.of(
                    all(head(Motion.THROWN), "inwards", "wind", id, SMALL, Facing.INWARDS),
                    all(head(Motion.THROWN), "together", "wind", id, SMALL, Facing.TOGETHER),
                    all(head(Motion.THROWN), "longer", "wind", id, LARGE, Facing.INWARDS));
            case PROJECTION -> List.of(
                    all(Stage.EMPTY, "inwards", "fire", id, SMALL, Facing.INWARDS),
                    all(Stage.EMPTY, "together", "fire", id, SMALL, Facing.TOGETHER),
                    shaky(Stage.EMPTY, "fire", id));
            case RAIN -> Stream.concat(poured(id).stream(), Stream.of(stage(SpellElement.WATER).show("shelters", bare(SymbolShapes.FLIPPED_RAIN, LARGE)))).toList();
            case ORB -> poured(id);
            case REPETITION -> List.of(
                    Stage.EMPTY.show("without", bare("light", SMALL)),
                    stage(SpellElement.REPETITION).show("renews", signs("light", SMALL, id, SMALL, Facing.INWARDS, FACING_PAIR)));
            case FLOWER, WATER_DRAGON_FLOWER, LIGHT_FLOWER, WATER_ROSE -> List.of(
                    stage(SpellElement.WATER).show("shapes_water", shaped("water", id)), Stage.EMPTY.show("shapes_light", shaped("light", id)));
            case STRENGTHENING -> modifier(stage(SpellElement.FIRE), "fire", id);
            case EXPANSION -> Stream.concat(modifier(stage(SpellElement.WATER), "water", id).stream(), Stream.of(grows(),
                    head(Motion.SHRINK).show("shrinks", shrinking()))).toList();
            case COOLING -> modifier(stage(SpellElement.WATER), "water", id);
            case IMMOBILITY -> modifier(head(Motion.OUT), head(Motion.PINNED), "wind", id);
            case GATHERING -> modifier(Stage.EMPTY, cooked(), "fire", id);
            case COLLECTION -> modifier(Stage.EMPTY, items(Motion.IN), "light", id);
            case GLAIVES -> modifier(grass(), grass(), "wind", id);
            case PIERCING -> List.of(
                    Stage.EMPTY.show("without", signs("water", SMALL, "columns", SMALL, Facing.INWARDS, FACING_PAIR)),
                    Stage.EMPTY.show("one_bolt", signs("water", SMALL, id, SMALL, Facing.INWARDS, new int[]{1})),
                    Stage.EMPTY.show("four_bolts", signs("water", SMALL, id, SMALL, Facing.INWARDS, AROUND)));
            case STILLNESS -> modifier(items(Motion.OUT), items(Motion.HANG), "wind", id);
            case HOLDING -> modifier(head(Motion.OUT), head(Motion.HELD), "wind", id);
            case SOLIDIFICATION -> modifier(loose(), loose(), "wind", id);
            case WIND -> modifier(Stage.EMPTY, head(Motion.OUT), "fire", id);
            case PURIFICATION -> modifier(stage(SpellElement.PURIFICATION), "water", id);
            case SIGHTS -> List.of(
                    Stage.EMPTY.show("without", signs("fire", SMALL, "columns", SMALL, Facing.INWARDS, FACING_PAIR)),
                    Stage.EMPTY.show("with", mixed("fire", "columns", id)),
                    Stage.EMPTY.show("aimed", new SealSketch("fire", SMALL, radius("columns", id), List.of(
                            new Placed("columns", SMALL, 0, Facing.INWARDS), new Placed("columns", SMALL, 2, Facing.INWARDS),
                            new Placed(id, SMALL, 1, Facing.TOGETHER), new Placed(id, SMALL, 3, Facing.TOGETHER)), true, 0.0, 0)));
            case PARTITION -> List.of(
                    all(arrow(Motion.TURNED_AWAY), "around", "fire", id, SMALL, Facing.INWARDS),
                    all(Stage.EMPTY, "one_side", "fire", id, SMALL, Facing.TOGETHER),
                    all(Stage.EMPTY, "solid_wall", "earth", id, SMALL, Facing.TOGETHER),
                    all(Stage.EMPTY, "longer", "water", id, LARGE, Facing.INWARDS));
            case REGIONS -> List.of(
                    head(Motion.OUT).show("without", bare("wind", SMALL)),
                    all(head(Motion.STILL), "only_inside", "wind", id, SMALL, Facing.INWARDS),
                    all(head(Motion.OUT), "only_outside", "wind", id, SMALL, Facing.OUTWARDS),
                    all(head(Motion.OUT), "only_side", "wind", id, SMALL, Facing.TOGETHER),
                    head(Motion.STILL).show("only_ring", new SealSketch("wind", SMALL, 40, Stream.of(0, 1, 2, 3).flatMap(i -> Stream.of(
                            new Placed(id, SMALL, i, 4, Facing.OUTWARDS, 0.5), new Placed(id, SMALL, i, 4, Facing.INWARDS, 0.82))).toList(), true, 0.0, 0)));
            case CROSSHAIR -> List.of(
                    head(Motion.STILL).show("without", signs("fire", SMALL, "columns", SMALL, Facing.INWARDS, FACING_PAIR)),
                    head(Motion.STILL).show("with", mixed("fire", "columns", id)),
                    head(Motion.STILL).show("with_projection", mixed("fire", "projection", id)));
            case POINTING -> List.of(
                    Stage.EMPTY.show("without", signs("water", SMALL, "columns", SMALL, Facing.INWARDS, FACING_PAIR)),
                    Stage.EMPTY.show("with", mixed("water", "columns", id)));
            case SELECTION -> modifier(moving(new Mover(Items.ZOMBIE_HEAD, Motion.OUT), new Mover(Items.APPLE, Motion.OUT)),
                    moving(new Mover(Items.PLAYER_HEAD, Motion.VANISH), new Mover(Items.ZOMBIE_HEAD, Motion.STILL), new Mover(Items.APPLE, Motion.STILL)), "wind", id);
            case DIAMOND -> modifier(Stage.EMPTY, moving(new Mover(Items.BEEF, Items.COOKED_BEEF, Motion.SPARED)).on(Blocks.BARREL.defaultBlockState()), "fire", id);
            case PUPPETS -> modifier(items(Motion.STILL), items(Motion.DANCE), "light", id);
            case AIR -> modifier(water(), water(), "light", id);
            case ENTWINING -> modifier(crowd(Motion.STILL, Motion.STILL), crowd(Motion.BUNDLE, Motion.BUNDLE), "light", id);
            case LINK -> modifier(crowd(Motion.OUT, Motion.STILL), crowd(Motion.OUT, Motion.OUT), "wind", id);
            case STABILITY -> List.of(
                    Stage.EMPTY.show("lopsided", signs("water", SMALL, "columns", SMALL, Facing.INWARDS, new int[]{3})),
                    Stage.EMPTY.show("steady", new SealSketch("water", SMALL, radius("columns", id), List.of(
                            new Placed("columns", SMALL, 3, Facing.INWARDS), new Placed(id, SMALL, 1, Facing.INWARDS)), true, 0.0, 0)),
                    Stage.EMPTY.show("plateau", mixed("earth", "columns", id)));
            case STRETCH -> List.of(
                    Stage.EMPTY.show("without", bare("earth", SMALL)),
                    Stage.EMPTY.show("ribbon_floats", signs("light", SMALL, id, SMALL, Facing.INWARDS, new int[]{1})),
                    Stage.EMPTY.show("ribbon", signs("earth", SMALL, id, SMALL, Facing.INWARDS, new int[]{1})));
            case CONCEALMENT -> modifier(head(Motion.STILL), head(Motion.VANISH), "light", id);
            case REFLECTION -> modifier(arrow(Motion.IN), arrow(Motion.TURNED_AWAY), "light", id);
            case WINDOWS -> modifier(items(Motion.STILL), items(Motion.TELEPORTED), "light", id);
            case DETECTION -> modifier(Stage.EMPTY, head(Motion.IN), "light", id);
            case BINDING -> modifier(moving(new Mover(Items.IRON_INGOT, Motion.STILL), new Mover(Items.WHEAT, Motion.STILL)),
                    moving(new Mover(Items.IRON_INGOT, Items.IRON_BLOCK, Motion.BOB), new Mover(Items.WHEAT, Items.HAY_BLOCK, Motion.BOB)), "light", id);
            case ENVELOPMENT -> modifier(head(Motion.THROWN), head(Motion.SPARED), "fire", id);
            case MIMICRY -> modifier(crowd(Motion.SPARED, Motion.STILL), crowd(Motion.MIMIC, Motion.MIMIC), "light", id);
            case COIL -> modifier(moving(new Mover(Items.APPLE, Motion.STILL)), moving(new Mover(Items.APPLE, Motion.BOB)), "earth", id);
            case FIRE, WATER -> List.of(); // sigils have their own page
        };
    }

    // ------------------------------------------------------------------ lessons

    /** Examples of a lesson, or none if it only has text. */
    public static List<Demonstration> ofLesson(String lesson) {
        Stage fire = stage(SpellElement.FIRE);
        return switch (lesson) {
            case "ring" -> List.of(
                    fire.show("open", new SealSketch("fire", SMALL, BARE_RADIUS, List.of(), false, 0.0, 0)),
                    fire.show("closed", bare("fire", SMALL)),
                    Stage.EMPTY.show("empty", new SealSketch(null, SMALL, BARE_RADIUS, List.of(), true, 0.0, 0)));
            case "sigil" -> List.of(
                    named(fire, "fire"), named(stage(SpellElement.WATER), "water"), named(stage(SpellElement.WIND), "wind"),
                    named(stage(SpellElement.EARTH), "earth"), named(stage(SpellElement.LIGHT), "light"),
                    stage(SpellElement.BEARER).show("no_sigil", new SealSketch(null, SMALL, radius("wind", "levitation"), Arrays.stream(AROUND)
                            .mapToObj(place -> new Placed("levitation", SMALL, place, Facing.INWARDS)).toList(), true, 0.0, 0)));
            case "signs" -> List.of(
                    Stage.EMPTY.show("balanced", signs("water", SMALL, "columns", SMALL, Facing.INWARDS, AROUND)),
                    Stage.EMPTY.show("pair", signs("water", SMALL, "columns", SMALL, Facing.INWARDS, FACING_PAIR)),
                    Stage.EMPTY.show("lopsided", signs("water", SMALL, "columns", SMALL, Facing.INWARDS, new int[]{3})));
            case "facing" -> List.of(
                    all(items(Motion.IN), "inwards", "wind", "pulling", SMALL, Facing.INWARDS),
                    all(items(Motion.OUT), "outwards", "wind", "pulling", SMALL, Facing.OUTWARDS),
                    all(items(Motion.WHIRL), "sideways", "wind", "pulling", SMALL, Facing.SIDEWAYS),
                    all(Stage.EMPTY, "together", "water", "columns", SMALL, Facing.TOGETHER));
            case "size" -> List.of(
                    fire.show("one_block", bare("fire", SMALL)),
                    fire.show("two_blocks", bare("fire", LARGE)),
                    fire.show("four_blocks", new SealSketch("fire", 2, 4 * BARE_RADIUS, List.of(), true, 0.0, 0)));
            case "precision" -> List.of(
                    Stage.EMPTY.show("neat", signs("light", SMALL, "columns", SMALL, Facing.INWARDS, AROUND)),
                    Stage.EMPTY.shaky("shaky", signs("light", SMALL, "columns", SMALL, Facing.INWARDS, AROUND)));
            case "lasting" -> List.of(
                    Stage.EMPTY.show("lasts", bare("light", SMALL)),
                    all(Stage.EMPTY, "at_once", "earth", "crushing", SMALL, Facing.INWARDS));
            case "quantities" -> List.of(
                    fire.show("plain", bare("fire", SMALL)),
                    fire.show("hotter", signs("fire", SMALL, "strengthening", SMALL, Facing.INWARDS, AROUND)),
                    fire.show("colder", signs("fire", SMALL, "cooling", SMALL, Facing.INWARDS, FACING_PAIR)));
            default -> List.of();
        };
    }

    private static Demonstration named(Stage stage, String symbolId) {
        return stage.show(Component.translatable("spell.witch_atelier.element." + symbolId),
                Component.translatable("codex.witch_atelier.demo.sigil." + symbolId), bare(symbolId, SMALL), false);
    }

    // ------------------------------------------------------------------ recipes

    public static List<Demonstration> ofRecipe(Recipe recipe) {
        Stage stage = switch (recipe.id()) {
            case "lift" -> head(Motion.LIFT);
            case "oven" -> moving(new Mover(Items.RAW_IRON, Items.IRON_INGOT, Motion.SPARED)).on(Blocks.BARREL.defaultBlockState());
            case "night_light" -> moving(new Mover(Items.PLAYER_HEAD, Motion.IN));
            case "garden" -> stage(SpellElement.FLOWER);
            case "harvester" -> new Stage(prop(((CropBlock) Blocks.WHEAT).getStateForAge(7), Blocks.AIR.defaultBlockState(), i -> i.cut() > 0.0).props(),
                    moving(new Mover(Items.WHEAT, Motion.IN), new Mover(Items.WHEAT_SEEDS, Motion.IN)).movers(), null, 0);
            case "packer" -> moving(new Mover(Items.IRON_INGOT, Items.IRON_BLOCK, Motion.IN), new Mover(Items.IRON_INGOT, Motion.IN));
            case "doors" -> moving(new Mover(Items.PLAYER_HEAD, Motion.TELEPORTED));
            case "bubble" -> water();
            case "trap" -> moving(new Mover(Items.ZOMBIE_HEAD, Motion.IN), new Mover(Items.PLAYER_HEAD, Motion.STILL));
            case "shelter" -> moving(new Mover(Items.PLAYER_HEAD, Motion.SPARED), new Mover(Items.ARROW, Motion.TURNED_AWAY));
            case "cannon" -> head(Motion.STILL);
            default -> Stage.EMPTY;
        };
        return List.of(stage.show(Component.translatable("codex.witch_atelier.demo.recipe"), recipe.scene(), recipe.sketch(), false),
                stage.show("large", recipe.doubled()));
    }

    // ------------------------------------------------------------------ advanced magic

    public static List<Demonstration> ofAdvanced(String subject) {
        SealSketch fire = bare("fire", SMALL);
        SealSketch wind = signs("wind", SMALL, "columns", SMALL, Facing.INWARDS, AROUND);
        SealSketch in = signs("wind", SMALL, "pulling", SMALL, Facing.INWARDS, AROUND);
        SealSketch out = signs("wind", SMALL, "pulling", SMALL, Facing.OUTWARDS, AROUND);
        SealSketch rise = signs("wind_underfoot", SMALL, "levitation", SMALL, Facing.INWARDS, AROUND);
        return switch (subject) {
            case "nested" -> List.of(
                    stage(SpellElement.FIRE).show("outer_open", SealSketch.around(2 * BARE_RADIUS, false, new SealSketch.Nested(fire, 0, 0))),
                    stage(SpellElement.FIRE).show("outer_closed", SealSketch.around(2 * BARE_RADIUS, true, new SealSketch.Nested(fire, 0, 0))),
                    stage(SpellElement.FIRE).show("outer_signs", new SealSketch(null, SMALL, 34, Arrays.stream(AROUND)
                            .mapToObj(quarter -> new Placed("strengthening", SMALL, quarter, Facing.INWARDS)).toList(), true, 0.0, 0,
                            List.of(new SealSketch.Nested(new SealSketch("fire", SMALL, 11, List.of(), true, 0.0, 0), 0, 0)), false)));
            case "linked" -> List.of(
                    Stage.EMPTY.show("alone", SealSketch.row(fire, 3, false)),
                    Stage.EMPTY.show("tied", SealSketch.row(fire, 3, true)));
            case "split" -> List.of(
                    Stage.EMPTY.show("apart", new SealSketch(wind.sigil(), wind.size(), wind.radius(), wind.signs(), false, 0.0, 0)),
                    head(Motion.THROWN).show("joined", wind));
            case "soles" -> List.of(
                    moving(new Mover(Items.LEATHER_BOOTS, Motion.WORN)).show("feet_apart", new SealSketch(rise.sigil(), rise.size(), rise.radius(), rise.signs(), false, 0.0, 0)),
                    moving(new Mover(Items.LEATHER_BOOTS, Motion.WORN)).show("feet_joined", rise));
            case "opposites" -> List.of(
                    items(Motion.IN).show("one_way", in),
                    items(Motion.OUT).show("other_way", out),
                    items(Motion.STILL).show("both_ways", SealSketch.around(2 * in.radius() + 4, true,
                            new SealSketch.Nested(in, -in.radius() - 1, 0), new SealSketch.Nested(out, out.radius() + 1, 0))));
            default -> List.of();
        };
    }

    // ------------------------------------------------------------------ seals

    /** A decorative sigil with another one. */
    private static SealSketch shaped(String sigil, String figure) {
        // The plain flower leaves no room in the middle: it stands beside the sigil
        Placed flower = figure.equals("flower") ? new Placed(figure, SMALL, 0, 4, Facing.UPWARDS) : new Placed(figure, 2, 0, 4, Facing.UPWARDS, 0.0);
        return new SealSketch(sigil, SMALL, 24, List.of(flower), true, 0.0, 0).fitted();
    }

    private static SealSketch bare(String sigil, int size) {
        return new SealSketch(sigil, size, Math.max(BARE_RADIUS, extent(sigil) * 3 / 4 + 2) << size, List.of(), true, 0.0, 0);
    }

    private static SealSketch signs(String sigil, int size, String sign, int signSize, Facing facing, int[] quarters) {
        int radius = radius(sigil, sign);
        if (size > SMALL || signSize > SMALL) {
            // Everything larger takes a larger ring; a few longer signs fit with little more
            radius = size == SMALL && extent(sign) <= 8 ? 26 : radius * 7 / 4;
        }
        return new SealSketch(sigil, size, radius, Arrays.stream(quarters).mapToObj(q -> new Placed(sign, signSize, q, facing)).toList(), true, 0.0, 0);
    }

    private static List<Demonstration> poured(String id) {
        return List.of(
                one(stage(SpellElement.WATER), "water", id),
                all(stage(SpellElement.WATER), "four", "water", id, SMALL, Facing.INWARDS),
                stage(SpellElement.WATER).show("large", signs("water", LARGE, id, LARGE, Facing.INWARDS, AROUND)),
                shaky(stage(SpellElement.WATER), "water", id));
    }

    /** The corners of Expansion turned to the middle, around a sigil that chooses who stands there. */
    private static SealSketch shrinking() {
        return new SealSketch("selection", SMALL, 34, List.of(new Placed(SymbolShapes.MIRRORED_EXPANSION, 1, 0, 4, Facing.UPWARDS, 0.0)), true, 0.0, 0).fitted();
    }

    /** Two of one sign, two of another. */
    private static SealSketch mixed(String sigil, String sign, String other) {
        List<Placed> placed = new ArrayList<>();
        for (int quarter : FACING_PAIR) {
            placed.add(new Placed(sign, SMALL, quarter, Facing.INWARDS));
        }
        for (int quarter : OTHER_PAIR) {
            placed.add(new Placed(other, SMALL, quarter, Facing.INWARDS));
        }
        return new SealSketch(sigil, SMALL, Math.max(radius(sigil, sign), radius(sigil, other)), List.copyOf(placed), true, 0.0, 0);
    }

    /** Of a ring with room for signs around the sigil. */
    static int radius(String sigil, String sign) {
        return Math.max(20, 2 * Math.max(extent(sigil), extent(sign)) + 4);
    }

    private static int extent(String symbolId) {
        SymbolShapes.Pixels art = SymbolShapes.versions(symbolId).getFirst();
        return Math.max(art.width(), art.height());
    }

    private static Demonstration all(Stage stage, String key, String sigil, String sign, int signSize, Facing facing) {
        return stage.show(key, signs(sigil, SMALL, sign, signSize, facing, AROUND));
    }

    private static Demonstration one(Stage stage, String sigil, String sign) {
        return stage.show("one", signs(sigil, SMALL, sign, SMALL, Facing.INWARDS, new int[]{0}));
    }

    private static Demonstration shaky(Stage stage, String sigil, String sign) {
        return stage.shaky("shaky", signs(sigil, SMALL, sign, SMALL, Facing.INWARDS, AROUND));
    }

    /** A sign that changes a spell: without it, with one, with four. */
    private static List<Demonstration> modifier(Stage stage, String sigil, String sign) {
        return modifier(stage, stage, sigil, sign);
    }

    private static List<Demonstration> modifier(Stage without, Stage with, String sigil, String sign) {
        return List.of(
                without.show("without", bare(sigil, SMALL)),
                with.show("one", signs(sigil, SMALL, sign, SMALL, Facing.INWARDS, new int[]{0})),
                with.show("four", signs(sigil, SMALL, sign, SMALL, Facing.INWARDS, AROUND)));
    }

    // ------------------------------------------------------------------ surroundings

    /** What stands around a seal. */
    private record Stage(List<Prop> props, List<Mover> movers, @Nullable BlockState ground, int roof) {
        private static final Stage EMPTY = new Stage(List.of(), List.of(), null, 0);

        private Stage on(BlockState ground) {
            return new Stage(this.props, this.movers, ground, this.roof);
        }

        private Stage under(int roof) {
            return new Stage(this.props, this.movers, this.ground, roof);
        }

        private Demonstration show(String key, SealSketch sketch) {
            return show(key, sketch, false);
        }

        private Demonstration shaky(String key, SealSketch sketch) {
            return show(key, sketch, true);
        }

        private Demonstration show(String key, SealSketch sketch, boolean shaky) {
            return show(Component.translatable("codex.witch_atelier.demo." + key), Component.translatable("codex.witch_atelier.demo." + key + ".text"), sketch, shaky);
        }

        private Demonstration show(Component label, Component text, SealSketch sketch, boolean shaky) {
            return new Demonstration(label, text, sketch, shaky, this.props, this.movers, this.ground, this.roof);
        }
    }

    private static Stage stage(SpellElement element) {
        BlockState campfire = Blocks.CAMPFIRE.defaultBlockState();
        BlockState candle = Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 3);
        return switch (element) {
            case FIRE -> prop(campfire.setValue(BlockStateProperties.LIT, false), campfire.setValue(BlockStateProperties.LIT, true), i -> i.isHot(Influence.LIGHTS_FIRES));
            case WATER, ICE, CLOUD -> prop(campfire.setValue(BlockStateProperties.LIT, true), campfire.setValue(BlockStateProperties.LIT, false), Influence::smothersFire);
            case WIND -> new Stage(prop(candle.setValue(BlockStateProperties.LIT, true), candle.setValue(BlockStateProperties.LIT, false), Influence::isGale).props(),
                    head(Motion.OUT).movers(), null, 0);
            case LIGHTNING -> prop(Blocks.COPPER_BLOCK.weathering().oxidized().defaultBlockState(), Blocks.COPPER_BLOCK.weathering().unaffected().defaultBlockState(), i -> i.charge() > 0.0);
            case AIR -> head(Motion.OUT);
            case UPDRAFT -> head(Motion.LIFT);
            case WHIRLWIND -> head(Motion.WHIRL);
            case SWORD -> grass();
            case WAVES -> head(Motion.BOB);
            case CALLING -> head(Motion.IN);
            case DOORWAY -> head(Motion.TELEPORTED);
            case FLOWER, LIGHT_FLOWER, WATER_DRAGON_FLOWER -> prop(((CropBlock) Blocks.WHEAT).getStateForAge(1), ((CropBlock) Blocks.WHEAT).getStateForAge(7), i -> i.growth() > 0.0);
            case WATER_ROSE -> stage(SpellElement.WATER);
            case PURIFICATION -> prop(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), i -> i.purity() > 0.0);
            case SELECTION -> head(Motion.SPARED);
            case CONCEALMENT -> head(Motion.VANISH);
            case BEARER -> head(Motion.LIFT);
            case SHELTER -> head(Motion.STILL);
            case REPETITION -> prop(Blocks.BRICKS.defaultBlockState(), Blocks.BRICKS.defaultBlockState(), i -> false);
            case EARTH, LIGHT, SAND, SMOKE, FLICKER, GUIDANCE, BRIDGE -> Stage.EMPTY;
        };
    }

    private static Demonstration grows() {
        return head(Motion.GROW).show("grows", signs("selection", SMALL, "expansion", SMALL, Facing.INWARDS, AROUND));
    }

    private static Stage prop(BlockState before, BlockState after, Predicate<Influence> changes) {
        return new Stage(List.of(new Prop(-1, 0, before, i -> changes.test(i) ? after : before)), List.of(), null, 0);
    }

    private static Stage grass() {
        return prop(Blocks.COBWEB.defaultBlockState(), Blocks.AIR.defaultBlockState(), i -> i.cut() > 0.0);
    }

    private static Stage water() {
        return prop(Blocks.WATER.defaultBlockState(), Blocks.AIR.defaultBlockState(), i -> i.air() > 0.0);
    }

    /** Someone, and someone else. */
    private static Stage crowd(Motion first, Motion second) {
        return moving(new Mover(Items.ZOMBIE_HEAD, first), new Mover(Items.SKELETON_SKULL, second));
    }

    private static Stage loose() {
        return prop(Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(), i -> i.hardness() > 0.0);
    }

    private static Stage moving(Mover... movers) {
        return new Stage(List.of(), List.of(movers), null, 0);
    }

    private static Stage head(Motion motion) {
        return moving(new Mover(Items.ZOMBIE_HEAD, motion));
    }

    private static Stage arrow(Motion motion) {
        return moving(new Mover(Items.ARROW, motion));
    }

    private static Stage waste(Motion motion) {
        return moving(new Mover(Items.ROTTEN_FLESH, motion), new Mover(Items.POISONOUS_POTATO, motion), new Mover(Items.APPLE, Motion.STILL));
    }

    private static Stage items(Motion motion) {
        return moving(new Mover(Items.DIAMOND, motion), new Mover(Items.APPLE, motion), new Mover(Items.BONE, motion));
    }

    private static Stage cooked() {
        return moving(new Mover(Items.BEEF, Items.COOKED_BEEF, Motion.IN), new Mover(Items.RAW_IRON, Motion.IN));
    }

    /** Every example of the book, for checks. */
    public static List<List<Demonstration>> everything() {
        List<List<Demonstration>> pages = new ArrayList<>();
        CodexSpread.LESSONS.forEach(lesson -> pages.add(ofLesson(lesson)));
        SymbolCatalog.allIds().forEach(id -> pages.add(of(id)));
        Recipe.ALL.forEach(recipe -> pages.add(ofRecipe(recipe)));
        CodexSpread.ADVANCED.forEach(subject -> pages.add(ofAdvanced(subject)));
        pages.removeIf(List::isEmpty);
        return pages;
    }
}
