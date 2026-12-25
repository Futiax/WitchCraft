package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolShapes.Pixels;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellSign;
import com.witchatelier.core.magic.spell.SealSketch.Facing;
import com.witchatelier.core.magic.spell.SealSketch.Nested;
import com.witchatelier.core.magic.spell.SealSketch.Placed;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

public final class Demonstrations {
    private static final int SMALL = 0;
    private static final int LARGE = 1;
    private static final int BARE_RADIUS = 15;
    private static final int[] AROUND = new int[]{0, 1, 2, 3};
    private static final int[] FACING_PAIR = new int[]{0, 2};
    private static final int[] OTHER_PAIR = new int[]{1, 3};

    private Demonstrations() {
    }

    public static List<Demonstration> of(String symbolId) {
        for (SpellElement element : SpellElement.values()) {
            if (element.symbolId().equals(symbolId)) {
                return element(element);
            }
        }

        for (SpellSign sign : SpellSign.values()) {
            if (sign.symbolId().equals(symbolId) || sign == SpellSign.REPETITION && symbolId.equals("repetition")) {
                return sign(sign);
            }
        }

        return List.of();
    }

    private static List<Demonstration> element(SpellElement element) {
        String id = element.symbolId();
        Demonstrations.Stage stage = stage(element);
        List<Demonstration> all = new ArrayList<>();
        if (element == SpellElement.BRIDGE) {
            return List.of(
                stage.show("small", bare(id, 0)),
                stage.show("large", bare(id, 1)),
                stage.show("glass_platform", signs(id, 0, "levitation", 0, Facing.INWARDS, AROUND)),
                stage.shaky("shaky", bare(id, 0))
            );
        }

        all.add(stage.show("small", bare(id, 0)));
        all.add(stage.show("large", bare(id, 1)));
        if (element == SpellElement.GUIDANCE) {
            all.add(head(Demonstration.Motion.OUT).show("together", signs(id, 0, "columns", 0, Facing.TOGETHER, AROUND)));
        } else if (element.isFigure()) {
            all.add(stage.show("floating", signs(id, 0, "levitation", 0, Facing.INWARDS, AROUND)));
        } else if (element != SpellElement.CALLING && element != SpellElement.DOORWAY) {
            all.add(stage.show("columns", signs(id, 0, "columns", 0, Facing.INWARDS, AROUND)));
            all.add(stage.show("levitation", signs(id, 0, "levitation", 0, Facing.INWARDS, AROUND)));
        }

        if (element != SpellElement.CLOUD && element != SpellElement.FLICKER) {
            all.add(stage.shaky("shaky", bare(id, 0)));
        }

        return List.copyOf(all);
    }

    private static List<Demonstration> sign(SpellSign sign) {
        String id = sign.symbolId();

        return switch (sign) {
            case COLUMN -> List.of(
                all(Demonstrations.Stage.EMPTY, "inwards", "fire", id, 0, Facing.INWARDS),
                all(Demonstrations.Stage.EMPTY, "together", "fire", id, 0, Facing.TOGETHER),
                all(Demonstrations.Stage.EMPTY, "outwards", "fire", id, 0, Facing.OUTWARDS),
                all(Demonstrations.Stage.EMPTY, "longer", "fire", id, 1, Facing.INWARDS),
                shaky(Demonstrations.Stage.EMPTY, "fire", id)
            );
            case DISPERSION -> List.of(
                all(stage(SpellElement.WATER), "inwards", "water", id, 0, Facing.INWARDS),
                one(stage(SpellElement.WATER), "water", id),
                all(stage(SpellElement.WATER), "longer", "water", id, 1, Facing.INWARDS),
                shaky(stage(SpellElement.WATER), "water", id)
            );
            case LEVITATION -> List.of(
                all(head(Demonstration.Motion.LIFT), "inwards", "wind", id, 0, Facing.INWARDS),
                all(head(Demonstration.Motion.OUT), "together", "wind", id, 0, Facing.TOGETHER),
                all(Demonstrations.Stage.EMPTY, "platform", "earth", id, 0, Facing.INWARDS),
                all(head(Demonstration.Motion.LIFT), "longer", "wind", id, 1, Facing.INWARDS),
                shaky(head(Demonstration.Motion.LIFT), "wind", id)
            );
            case PULL -> List.of(
                all(items(Demonstration.Motion.IN), "inwards", "wind", id, 0, Facing.INWARDS),
                all(items(Demonstration.Motion.OUT), "outwards", "wind", id, 0, Facing.OUTWARDS),
                all(items(Demonstration.Motion.WHIRL), "sideways", "wind", id, 0, Facing.SIDEWAYS),
                all(items(Demonstration.Motion.IN), "longer", "wind", id, 1, Facing.INWARDS)
            );
            case CONVERGENCE -> List.of(
                all(Demonstrations.Stage.EMPTY, "inwards", "fire", id, 0, Facing.INWARDS),
                all(Demonstrations.Stage.EMPTY, "longer", "fire", id, 1, Facing.INWARDS),
                Demonstrations.Stage.EMPTY.show("with_columns", mixed("fire", "columns", id)),
                shaky(Demonstrations.Stage.EMPTY, "fire", id)
            );
            case CRUSH -> List.of(
                all(Demonstrations.Stage.EMPTY, "crush", "earth", id, 0, Facing.INWARDS),
                all(Demonstrations.Stage.EMPTY.on(Blocks.SAND.defaultBlockState()), "rebuild", "earth", id, 0, Facing.OUTWARDS),
                all(Demonstrations.Stage.EMPTY, "longer", "earth", id, 1, Facing.INWARDS)
            );
            case REFUSE -> List.of(
                all(arrow(Demonstration.Motion.TURNED_AWAY), "inwards", "wind", id, 0, Facing.INWARDS),
                all(items(Demonstration.Motion.OUT), "together", "wind", id, 0, Facing.TOGETHER),
                all(arrow(Demonstration.Motion.TURNED_AWAY), "longer", "wind", id, 1, Facing.INWARDS)
            );
            case LAUNCH -> List.of(
                all(head(Demonstration.Motion.THROWN), "inwards", "wind", id, 0, Facing.INWARDS),
                all(head(Demonstration.Motion.THROWN), "together", "wind", id, 0, Facing.TOGETHER),
                all(head(Demonstration.Motion.THROWN), "longer", "wind", id, 1, Facing.INWARDS)
            );
            case PROJECTION -> List.of(
                all(Demonstrations.Stage.EMPTY, "inwards", "fire", id, 0, Facing.INWARDS),
                all(Demonstrations.Stage.EMPTY, "together", "fire", id, 0, Facing.TOGETHER),
                shaky(Demonstrations.Stage.EMPTY, "fire", id)
            );
            case RAIN, ORB -> List.of(
                one(stage(SpellElement.WATER), "water", id),
                all(stage(SpellElement.WATER), "four", "water", id, 0, Facing.INWARDS),
                stage(SpellElement.WATER).show("large", signs("water", 1, id, 1, Facing.INWARDS, AROUND)),
                shaky(stage(SpellElement.WATER), "water", id)
            );
            case REPETITION -> List.of(
                Demonstrations.Stage.EMPTY.show("without", bare("light", 0)),
                Demonstrations.Stage.EMPTY.show("lasting_small", signs("light", 0, id, 0, Facing.INWARDS, FACING_PAIR)),
                Demonstrations.Stage.EMPTY.show("lasting_large", signs("light", 1, id, 1, Facing.INWARDS, FACING_PAIR))
            );
            case STRENGTHENING -> modifier(stage(SpellElement.FIRE), "fire", id);
            case EXPANSION -> modifier(stage(SpellElement.WATER), "water", id);
            case COOLING -> modifier(stage(SpellElement.WATER), "water", id);
            case IMMOBILITY -> modifier(head(Demonstration.Motion.OUT), head(Demonstration.Motion.PINNED), "wind", id);
            case GATHERING -> modifier(Demonstrations.Stage.EMPTY, cooked(), "fire", id);
            case COLLECTION -> modifier(Demonstrations.Stage.EMPTY, items(Demonstration.Motion.IN), "light", id);
            case GLAIVES -> modifier(grass(), grass(), "wind", id);
            case PIERCING -> List.of(
                Demonstrations.Stage.EMPTY.under(4).show("without", signs("fire", 0, "columns", 0, Facing.INWARDS, FACING_PAIR)),
                Demonstrations.Stage.EMPTY.under(4).show("with", mixed("fire", "columns", id))
            );
            case STILLNESS -> modifier(items(Demonstration.Motion.OUT), items(Demonstration.Motion.HANG), "wind", id);
            case HOLDING -> modifier(head(Demonstration.Motion.OUT), head(Demonstration.Motion.HELD), "wind", id);
            case SOLIDIFICATION -> modifier(loose(), loose(), "wind", id);
            case WIND -> modifier(Demonstrations.Stage.EMPTY, head(Demonstration.Motion.OUT), "fire", id);
            case PURIFICATION -> modifier(stage(SpellElement.PURIFICATION), "water", id);
            case SIGHTS -> List.of(
                Demonstrations.Stage.EMPTY.show("without", signs("fire", 0, "columns", 0, Facing.INWARDS, FACING_PAIR)),
                Demonstrations.Stage.EMPTY.show("with", mixed("fire", "columns", id)),
                Demonstrations.Stage.EMPTY
                    .show(
                        "aimed",
                        new SealSketch(
                            "fire",
                            0,
                            radius("columns", id),
                            List.of(
                                new Placed("columns", 0, 0, Facing.INWARDS),
                                new Placed("columns", 0, 2, Facing.INWARDS),
                                new Placed(id, 0, 1, Facing.TOGETHER),
                                new Placed(id, 0, 3, Facing.TOGETHER)
                            ),
                            true,
                            0.0,
                            0
                        )
                    )
            );
            case PARTITION -> List.of(
                all(arrow(Demonstration.Motion.TURNED_AWAY), "around", "fire", id, 0, Facing.INWARDS),
                all(Demonstrations.Stage.EMPTY, "one_side", "fire", id, 0, Facing.TOGETHER),
                all(Demonstrations.Stage.EMPTY, "solid_wall", "earth", id, 0, Facing.TOGETHER),
                all(Demonstrations.Stage.EMPTY, "longer", "water", id, 1, Facing.INWARDS)
            );
            case REGIONS -> List.of(
                head(Demonstration.Motion.OUT).show("without", bare("wind", 0)),
                all(head(Demonstration.Motion.STILL), "only_inside", "wind", id, 0, Facing.INWARDS),
                all(head(Demonstration.Motion.OUT), "only_outside", "wind", id, 0, Facing.OUTWARDS),
                all(head(Demonstration.Motion.OUT), "only_side", "wind", id, 0, Facing.TOGETHER)
            );
            case CROSSHAIR -> List.of(
                head(Demonstration.Motion.STILL).show("without", signs("fire", 0, "columns", 0, Facing.INWARDS, FACING_PAIR)),
                head(Demonstration.Motion.STILL).show("with", mixed("fire", "columns", id)),
                head(Demonstration.Motion.STILL).show("with_projection", mixed("fire", "projection", id))
            );
            case POINTING -> List.of(
                Demonstrations.Stage.EMPTY.show("without", signs("water", 0, "columns", 0, Facing.INWARDS, FACING_PAIR)),
                head(Demonstration.Motion.STILL).show("with", mixed("water", "columns", id))
            );
            case SELECTION -> modifier(
                moving(
                    new Demonstration.Mover(Items.ZOMBIE_HEAD, Demonstration.Motion.OUT),
                    new Demonstration.Mover(Items.PLAYER_HEAD, Demonstration.Motion.OUT),
                    new Demonstration.Mover(Items.APPLE, Demonstration.Motion.OUT)
                ),
                moving(
                    new Demonstration.Mover(Items.ZOMBIE_HEAD, Demonstration.Motion.OUT),
                    new Demonstration.Mover(Items.PLAYER_HEAD, Demonstration.Motion.STILL),
                    new Demonstration.Mover(Items.APPLE, Demonstration.Motion.STILL)
                ),
                "wind",
                id
            );
            case DIAMOND -> modifier(
                Demonstrations.Stage.EMPTY,
                moving(new Demonstration.Mover(Items.BEEF, Items.COOKED_BEEF, Demonstration.Motion.SPARED)).on(Blocks.BARREL.defaultBlockState()),
                "fire",
                id
            );
            case PUPPETS -> modifier(items(Demonstration.Motion.STILL), items(Demonstration.Motion.DANCE), "light", id);
            case AIR -> modifier(water(), water(), "light", id);
            case ENTWINING -> modifier(
                crowd(Demonstration.Motion.STILL, Demonstration.Motion.STILL), crowd(Demonstration.Motion.BUNDLE, Demonstration.Motion.BUNDLE), "light", id
            );
            case LINK -> modifier(
                crowd(Demonstration.Motion.OUT, Demonstration.Motion.STILL), crowd(Demonstration.Motion.OUT, Demonstration.Motion.OUT), "wind", id
            );
            case STABILITY -> List.of(
                Demonstrations.Stage.EMPTY.show("lopsided", signs("water", 0, "columns", 0, Facing.INWARDS, new int[]{3})),
                Demonstrations.Stage.EMPTY
                    .show(
                        "steady",
                        new SealSketch(
                            "water",
                            0,
                            radius("columns", id),
                            List.of(new Placed("columns", 0, 3, Facing.INWARDS), new Placed(id, 0, 1, Facing.INWARDS)),
                            true,
                            0.0,
                            0
                        )
                    )
            );
            case STRETCH -> List.of(
                Demonstrations.Stage.EMPTY.show("without", signs("fire", 0, "columns", 0, Facing.INWARDS, FACING_PAIR)),
                Demonstrations.Stage.EMPTY.show("with", mixed("fire", "columns", id))
            );
            case CONCEALMENT -> modifier(head(Demonstration.Motion.STILL), head(Demonstration.Motion.VANISH), "light", id);
            case REFLECTION -> modifier(arrow(Demonstration.Motion.IN), arrow(Demonstration.Motion.TURNED_AWAY), "light", id);
            case WINDOWS -> modifier(items(Demonstration.Motion.STILL), items(Demonstration.Motion.TELEPORTED), "light", id);
            case DETECTION -> modifier(Demonstrations.Stage.EMPTY, head(Demonstration.Motion.IN), "light", id);
            case BINDING -> modifier(
                moving(new Demonstration.Mover(Items.IRON_INGOT, Demonstration.Motion.STILL), new Demonstration.Mover(Items.WHEAT, Demonstration.Motion.STILL)),
                moving(
                    new Demonstration.Mover(Items.IRON_INGOT, Items.IRON_BLOCK, Demonstration.Motion.BOB),
                    new Demonstration.Mover(Items.WHEAT, Items.HAY_BLOCK, Demonstration.Motion.BOB)
                ),
                "light",
                id
            );
            case ENVELOPMENT -> modifier(head(Demonstration.Motion.THROWN), head(Demonstration.Motion.SPARED), "fire", id);
            case MIMICRY -> modifier(
                crowd(Demonstration.Motion.SPARED, Demonstration.Motion.STILL), crowd(Demonstration.Motion.MIMIC, Demonstration.Motion.MIMIC), "light", id
            );
            case COIL -> modifier(Demonstrations.Stage.EMPTY, head(Demonstration.Motion.WHIRL), "light", id);
        };
    }

    public static List<Demonstration> ofLesson(String lesson) {
        Demonstrations.Stage fire = stage(SpellElement.FIRE);

        return switch (lesson) {
            case "ring" -> List.of(
                fire.show("open", new SealSketch("fire", 0, 15, List.of(), false, 0.0, 0)),
                fire.show("closed", bare("fire", 0)),
                Demonstrations.Stage.EMPTY.show("empty", new SealSketch(null, 0, 15, List.of(), true, 0.0, 0))
            );
            case "sigil" -> List.of(
                named(fire, "fire"),
                named(stage(SpellElement.WATER), "water"),
                named(stage(SpellElement.WIND), "wind"),
                named(stage(SpellElement.EARTH), "earth"),
                named(stage(SpellElement.LIGHT), "light")
            );
            case "signs" -> List.of(
                Demonstrations.Stage.EMPTY.show("balanced", signs("water", 0, "columns", 0, Facing.INWARDS, AROUND)),
                Demonstrations.Stage.EMPTY.show("pair", signs("water", 0, "columns", 0, Facing.INWARDS, FACING_PAIR)),
                Demonstrations.Stage.EMPTY.show("lopsided", signs("water", 0, "columns", 0, Facing.INWARDS, new int[]{3}))
            );
            case "facing" -> List.of(
                all(items(Demonstration.Motion.IN), "inwards", "wind", "pulling", 0, Facing.INWARDS),
                all(items(Demonstration.Motion.OUT), "outwards", "wind", "pulling", 0, Facing.OUTWARDS),
                all(items(Demonstration.Motion.WHIRL), "sideways", "wind", "pulling", 0, Facing.SIDEWAYS),
                all(Demonstrations.Stage.EMPTY, "together", "water", "columns", 0, Facing.TOGETHER)
            );
            case "size" -> List.of(
                fire.show("one_block", bare("fire", 0)),
                fire.show("two_blocks", bare("fire", 1)),
                fire.show("four_blocks", new SealSketch("fire", 2, 60, List.of(), true, 0.0, 0))
            );
            case "precision" -> List.of(
                Demonstrations.Stage.EMPTY.show("neat", signs("light", 0, "columns", 0, Facing.INWARDS, AROUND)),
                Demonstrations.Stage.EMPTY.shaky("shaky", signs("light", 0, "columns", 0, Facing.INWARDS, AROUND))
            );
            case "wear" -> List.of(
                Demonstrations.Stage.EMPTY.show("plain", bare("light", 0)),
                Demonstrations.Stage.EMPTY.show("lasting_small", signs("light", 0, "repetition_sign", 0, Facing.INWARDS, FACING_PAIR)),
                Demonstrations.Stage.EMPTY.show("lasting_large", signs("light", 1, "repetition_sign", 1, Facing.INWARDS, FACING_PAIR))
            );
            case "quantities" -> List.of(
                fire.show("plain", bare("fire", 0)),
                fire.show("hotter", signs("fire", 0, "strengthening", 0, Facing.INWARDS, AROUND)),
                fire.show("colder", signs("fire", 0, "cooling", 0, Facing.INWARDS, FACING_PAIR))
            );
            default -> List.of();
        };
    }

    private static Demonstration named(Demonstrations.Stage stage, String symbolId) {
        return stage.show(
            Component.translatable("spell.witch_atelier.element." + symbolId),
            Component.translatable("codex.witch_atelier.demo.sigil." + symbolId),
            bare(symbolId, 0),
            false
        );
    }

    public static List<Demonstration> ofRecipe(Recipe recipe) {
        Demonstrations.Stage stage = switch (recipe.id()) {
            case "lift" -> head(Demonstration.Motion.LIFT);
            case "oven" -> moving(new Demonstration.Mover(Items.RAW_IRON, Items.IRON_INGOT, Demonstration.Motion.SPARED)).on(Blocks.BARREL.defaultBlockState());
            case "night_light" -> moving(new Demonstration.Mover(Items.PLAYER_HEAD, Demonstration.Motion.IN));
            case "garden" -> stage(SpellElement.FLOWER);
            case "harvester" -> new Demonstrations.Stage(
                prop(((CropBlock)Blocks.WHEAT).getStateForAge(7), Blocks.AIR.defaultBlockState(), i -> i.cut() > 0.0).props(),
                moving(new Demonstration.Mover(Items.WHEAT, Demonstration.Motion.IN), new Demonstration.Mover(Items.WHEAT_SEEDS, Demonstration.Motion.IN))
                    .movers(),
                null,
                0
            );
            case "packer" -> moving(
                new Demonstration.Mover(Items.IRON_INGOT, Items.IRON_BLOCK, Demonstration.Motion.IN),
                new Demonstration.Mover(Items.IRON_INGOT, Demonstration.Motion.IN)
            );
            case "doors" -> moving(new Demonstration.Mover(Items.PLAYER_HEAD, Demonstration.Motion.TELEPORTED));
            case "bubble" -> water();
            case "trap" -> moving(
                new Demonstration.Mover(Items.ZOMBIE_HEAD, Demonstration.Motion.IN), new Demonstration.Mover(Items.PLAYER_HEAD, Demonstration.Motion.STILL)
            );
            case "shelter" -> moving(
                new Demonstration.Mover(Items.PLAYER_HEAD, Demonstration.Motion.SPARED), new Demonstration.Mover(Items.ARROW, Demonstration.Motion.TURNED_AWAY)
            );
            case "cannon" -> head(Demonstration.Motion.STILL);
            default -> Demonstrations.Stage.EMPTY;
        };
        return List.of(
            stage.show(Component.translatable("codex.witch_atelier.demo.recipe"), recipe.scene(), recipe.sketch(), false),
            stage.show("large", recipe.doubled())
        );
    }

    public static List<Demonstration> ofAdvanced(String subject) {
        SealSketch fire = bare("fire", 0);
        SealSketch wind = signs("wind", 0, "columns", 0, Facing.INWARDS, AROUND);
        SealSketch in = signs("wind", 0, "pulling", 0, Facing.INWARDS, AROUND);
        SealSketch out = signs("wind", 0, "pulling", 0, Facing.OUTWARDS, AROUND);
        SealSketch rise = signs("wind_underfoot", 0, "levitation", 0, Facing.INWARDS, AROUND);

        return switch (subject) {
            case "nested" -> List.of(
                stage(SpellElement.FIRE).show("outer_open", SealSketch.around(30, false, new Nested(fire, 0, 0))),
                stage(SpellElement.FIRE).show("outer_closed", SealSketch.around(30, true, new Nested(fire, 0, 0))),
                stage(SpellElement.FIRE)
                    .show(
                        "outer_signs",
                        new SealSketch(
                            null,
                            0,
                            34,
                            Arrays.stream(AROUND).mapToObj(quarter -> new Placed("strengthening", 0, quarter, Facing.INWARDS)).toList(),
                            true,
                            0.0,
                            0,
                            List.of(new Nested(new SealSketch("fire", 0, 11, List.of(), true, 0.0, 0), 0, 0)),
                            false
                        )
                    )
            );
            case "linked" -> List.of(
                Demonstrations.Stage.EMPTY.show("alone", SealSketch.row(fire, 3, false)),
                Demonstrations.Stage.EMPTY.show("tied", SealSketch.row(fire, 3, true))
            );
            case "split" -> List.of(
                Demonstrations.Stage.EMPTY.show("apart", new SealSketch(wind.sigil(), wind.size(), wind.radius(), wind.signs(), false, 0.0, 0)),
                head(Demonstration.Motion.THROWN).show("joined", wind)
            );
            case "soles" -> List.of(
                moving(new Demonstration.Mover(Items.LEATHER_BOOTS, Demonstration.Motion.WORN))
                    .show("feet_apart", new SealSketch(rise.sigil(), rise.size(), rise.radius(), rise.signs(), false, 0.0, 0)),
                moving(new Demonstration.Mover(Items.LEATHER_BOOTS, Demonstration.Motion.WORN)).show("feet_joined", rise)
            );
            case "opposites" -> List.of(
                items(Demonstration.Motion.IN).show("one_way", in),
                items(Demonstration.Motion.OUT).show("other_way", out),
                items(Demonstration.Motion.STILL)
                    .show("both_ways", SealSketch.around(2 * in.radius() + 4, true, new Nested(in, -in.radius() - 1, 0), new Nested(out, out.radius() + 1, 0)))
            );
            default -> List.of();
        };
    }

    private static SealSketch bare(String sigil, int size) {
        return new SealSketch(sigil, size, Math.max(15, extent(sigil) * 3 / 4 + 2) << size, List.of(), true, 0.0, 0);
    }

    private static SealSketch signs(String sigil, int size, String sign, int signSize, Facing facing, int[] quarters) {
        int radius = radius(sigil, sign);
        if (size > 0 || signSize > 0) {
            radius = size == 0 && extent(sign) <= 8 ? 26 : radius * 7 / 4;
        }

        return new SealSketch(sigil, size, radius, Arrays.stream(quarters).mapToObj(q -> new Placed(sign, signSize, q, facing)).toList(), true, 0.0, 0);
    }

    private static SealSketch mixed(String sigil, String sign, String other) {
        List<Placed> placed = new ArrayList<>();

        for (int quarter : FACING_PAIR) {
            placed.add(new Placed(sign, 0, quarter, Facing.INWARDS));
        }

        for (int quarter : OTHER_PAIR) {
            placed.add(new Placed(other, 0, quarter, Facing.INWARDS));
        }

        return new SealSketch(sigil, 0, Math.max(radius(sigil, sign), radius(sigil, other)), List.copyOf(placed), true, 0.0, 0);
    }

    static int radius(String sigil, String sign) {
        return Math.max(20, 2 * Math.max(extent(sigil), extent(sign)) + 4);
    }

    private static int extent(String symbolId) {
        Pixels art = SymbolShapes.versions(symbolId).getFirst();
        return Math.max(art.width(), art.height());
    }

    private static Demonstration all(Demonstrations.Stage stage, String key, String sigil, String sign, int signSize, Facing facing) {
        return stage.show(key, signs(sigil, 0, sign, signSize, facing, AROUND));
    }

    private static Demonstration one(Demonstrations.Stage stage, String sigil, String sign) {
        return stage.show("one", signs(sigil, 0, sign, 0, Facing.INWARDS, new int[]{0}));
    }

    private static Demonstration shaky(Demonstrations.Stage stage, String sigil, String sign) {
        return stage.shaky("shaky", signs(sigil, 0, sign, 0, Facing.INWARDS, AROUND));
    }

    private static List<Demonstration> modifier(Demonstrations.Stage stage, String sigil, String sign) {
        return modifier(stage, stage, sigil, sign);
    }

    private static List<Demonstration> modifier(Demonstrations.Stage without, Demonstrations.Stage with, String sigil, String sign) {
        return List.of(
            without.show("without", bare(sigil, 0)),
            with.show("one", signs(sigil, 0, sign, 0, Facing.INWARDS, new int[]{0})),
            with.show("four", signs(sigil, 0, sign, 0, Facing.INWARDS, AROUND))
        );
    }

    private static Demonstrations.Stage stage(SpellElement element) {
        BlockState campfire = Blocks.CAMPFIRE.defaultBlockState();
        BlockState candle = Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 3);

        return switch (element) {
            case FIRE -> prop(campfire.setValue(BlockStateProperties.LIT, false), campfire.setValue(BlockStateProperties.LIT, true), i -> i.isHot(250));
            case WATER, ICE, CLOUD -> prop(
                campfire.setValue(BlockStateProperties.LIT, true), campfire.setValue(BlockStateProperties.LIT, false), Influence::smothersFire
            );
            case WIND -> new Demonstrations.Stage(
                prop(candle.setValue(BlockStateProperties.LIT, true), candle.setValue(BlockStateProperties.LIT, false), Influence::isGale).props(),
                head(Demonstration.Motion.OUT).movers(),
                null,
                0
            );
            case LIGHTNING -> prop(
                Blocks.COPPER_BLOCK.weathering().oxidized().defaultBlockState(),
                Blocks.COPPER_BLOCK.weathering().unaffected().defaultBlockState(),
                i -> i.charge() > 0.0
            );
            case AIR -> head(Demonstration.Motion.OUT);
            case UPDRAFT -> head(Demonstration.Motion.LIFT);
            case WHIRLWIND -> head(Demonstration.Motion.WHIRL);
            case SWORD -> grass();
            case WAVES -> head(Demonstration.Motion.BOB);
            case CALLING -> head(Demonstration.Motion.IN);
            case DOORWAY -> head(Demonstration.Motion.TELEPORTED);
            case FLOWER, LIGHT_FLOWER, WATER_DRAGON_FLOWER -> prop(
                ((CropBlock)Blocks.WHEAT).getStateForAge(1), ((CropBlock)Blocks.WHEAT).getStateForAge(7), i -> i.growth() > 0.0
            );
            case WATER_ROSE -> stage(SpellElement.WATER);
            case PURIFICATION -> prop(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), i -> i.purity() > 0.0);
            case EARTH, LIGHT, SAND, SMOKE, FLICKER, GUIDANCE, BRIDGE -> Demonstrations.Stage.EMPTY;
        };
    }

    private static Demonstrations.Stage prop(BlockState before, BlockState after, Predicate<Influence> changes) {
        return new Demonstrations.Stage(List.of(new Demonstration.Prop(-1, 0, before, i -> changes.test(i) ? after : before)), List.of(), null, 0);
    }

    private static Demonstrations.Stage grass() {
        return prop(Blocks.COBWEB.defaultBlockState(), Blocks.AIR.defaultBlockState(), i -> i.cut() > 0.0);
    }

    private static Demonstrations.Stage water() {
        return prop(Blocks.WATER.defaultBlockState(), Blocks.AIR.defaultBlockState(), i -> i.air() > 0.0);
    }

    private static Demonstrations.Stage crowd(Demonstration.Motion first, Demonstration.Motion second) {
        return moving(new Demonstration.Mover(Items.ZOMBIE_HEAD, first), new Demonstration.Mover(Items.SKELETON_SKULL, second));
    }

    private static Demonstrations.Stage loose() {
        return prop(Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(), i -> i.hardness() > 0.0);
    }

    private static Demonstrations.Stage moving(Demonstration.Mover... movers) {
        return new Demonstrations.Stage(List.of(), List.of(movers), null, 0);
    }

    private static Demonstrations.Stage head(Demonstration.Motion motion) {
        return moving(new Demonstration.Mover(Items.ZOMBIE_HEAD, motion));
    }

    private static Demonstrations.Stage arrow(Demonstration.Motion motion) {
        return moving(new Demonstration.Mover(Items.ARROW, motion));
    }

    private static Demonstrations.Stage items(Demonstration.Motion motion) {
        return moving(new Demonstration.Mover(Items.DIAMOND, motion), new Demonstration.Mover(Items.APPLE, motion), new Demonstration.Mover(Items.BONE, motion));
    }

    private static Demonstrations.Stage cooked() {
        return moving(
            new Demonstration.Mover(Items.BEEF, Items.COOKED_BEEF, Demonstration.Motion.IN), new Demonstration.Mover(Items.RAW_IRON, Demonstration.Motion.IN)
        );
    }

    public static List<List<Demonstration>> everything() {
        List<List<Demonstration>> pages = new ArrayList<>();
        CodexSpread.LESSONS.forEach(lesson -> pages.add(ofLesson(lesson)));
        SymbolCatalog.allIds().forEach(id -> pages.add(of(id)));
        Recipe.ALL.forEach(recipe -> pages.add(ofRecipe(recipe)));
        CodexSpread.ADVANCED.forEach(subject -> pages.add(ofAdvanced(subject)));
        pages.removeIf(List::isEmpty);
        return pages;
    }

    private record Stage(List<Demonstration.Prop> props, List<Demonstration.Mover> movers, @Nullable BlockState ground, int roof) {
        private static final Demonstrations.Stage EMPTY = new Demonstrations.Stage(List.of(), List.of(), null, 0);

        private Demonstrations.Stage on(BlockState ground) {
            return new Demonstrations.Stage(this.props, this.movers, ground, this.roof);
        }

        private Demonstrations.Stage under(int roof) {
            return new Demonstrations.Stage(this.props, this.movers, this.ground, roof);
        }

        private Demonstration show(String key, SealSketch sketch) {
            return this.show(key, sketch, false);
        }

        private Demonstration shaky(String key, SealSketch sketch) {
            return this.show(key, sketch, true);
        }

        private Demonstration show(String key, SealSketch sketch, boolean shaky) {
            return this.show(
                Component.translatable("codex.witch_atelier.demo." + key), Component.translatable("codex.witch_atelier.demo." + key + ".text"), sketch, shaky
            );
        }

        private Demonstration show(Component label, Component text, SealSketch sketch, boolean shaky) {
            return new Demonstration(label, text, sketch, shaky, this.props, this.movers, this.ground, this.roof);
        }
    }
}
