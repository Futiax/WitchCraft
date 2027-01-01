package com.witchatelier.testmap;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.witchatelier.core.magic.spell.ReferenceSpell;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.mc.WitchAtelierMod;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.blocks.BlockPredicateArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypeIds;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import org.jspecify.annotations.Nullable;

/**
 * {@code /atelier testmap <pos>} lays out all the block-based tests of the mod for good, from the multiple of 32 blocks before that place, each on its vanilla test instance block,
 * and {@code /atelier next} takes to the next one to judge.
 * The stands are for what only eyes can judge: a button runs the test, a line above the hotbar says what should be seen (see {@link TestTask}), and two other buttons
 * set off its accept block or its fail block (see {@link TestVerdicts}). What needs nobody is out of the way, on the floors of a tower to the west,
 * with one button for all of it.
 * Many stands also measure what a command can: a lamp turns green or red, and those with nothing left to look at give their own verdict.
 * {@code /atelier measure} runs the whole tower, and {@code /atelier count <from> <to> <block>} is one of the things they measure with.
 * The tests themselves are written by the {@code tests} job of {@code tools}.
 */
public final class TestMapCommand {
    /** Of the ground of a stand, and of what is in front of it. */
    private static final int SIZE = 17;
    static final int CONSOLE = 3;
    /** Each stand on the ground has 2 x 2 chunks for itself, on the grid of the world: who is in them is at that stand. */
    private static final int PLOT = 32;
    /** From the north-west corner of these chunks to the ground of the stand: room is left in front of its console. */
    private static final int PLOT_WEST = 7;
    private static final int PLOT_NORTH = 12;
    private static final int COLUMNS = 8;
    /** From anywhere on a plot to its test instance block, at most. */
    private static final int ACROSS_PLOT = 48;
    /** How far a player can be from the farthest stand. */
    private static final int REACH = 640;
    /** From the ground of a stand to the lamp of its measures, if it has any. */
    static final Vec3i LAMP = new Vec3i(15, 2, 1 - CONSOLE);
    /** From the corner of a test to what powers its commands once it runs. */
    private static final Vec3i BEGUN = new Vec3i(4, 2, 0);
    /** Blocks that /atelier count looks at, at most. */
    private static final int MOST_COUNTED = 32768;
    /** The tower: floors of 5 x 5 chunks, high enough over the ground for the manual stands to come first in {@link #places}. */
    private static final int TOWER = 80;
    private static final int TOWER_WEST = 112;
    private static final int FIRST_FLOOR = 8;
    /** No spell reaches from one floor to the next. */
    private static final int STOREY = 27;
    private static final int THICK = 4;
    private static final int STANDS_ACROSS = 3;
    private static final int STANDS_NORTH = 8;
    /** Three to a side do not fit in whole chunks: each has this much instead, from {@link #STAND_WEST} and {@link #STAND_NORTH} of its ground. */
    private static final int STAND_PITCH = 26;
    private static final int STAND_WEST = 4;
    private static final int STAND_NORTH = 9;
    private static final int TESTS_ACROSS = 5;
    private static final int TESTS_DEEP = 4;
    private static final int TEST_PITCH_X = 15;
    private static final int TEST_PITCH_Z = 19;
    /** Where the buttons of a floor are, on its east side. */
    private static final int LIFT_EAST = 73;
    private static final int LIFT_NORTH = 6;
    /** From the corner of the map to the buttons that lead to the tower: beside the console in front of which visitors arrive. */
    private static final Vec3i ENTRANCE = new Vec3i(89, 0, PLOT_NORTH - CONSOLE - 2);
    private static final String TEXT = "testmap.witch_atelier.";
    private static final String TAG = "witch_atelier_stand";
    static final String STAND = "stand/";

    /** Test {@code witch_atelier:stand/<id>}, with the translation keys of its title and of what to look for. */
    private record Stand(String id, String title, String look) {
        private Stand(String id) {
            this(id, TEXT + id, TEXT + id + ".look");
        }
    }

    private static final List<Stand> STANDS = stands();
    /** Stands that /atelier measure has yet to run, and those it runs now. */
    private static final Queue<BlockPos> TO_MEASURE = new ArrayDeque<>();
    private static final Map<BlockPos, Long> MEASURING = new HashMap<>();
    /** Those whose chunks stay loaded until all is over: nobody moves for a while in a chunk that a neighbor let go of. */
    private static final Set<BlockPos> KEPT = new HashSet<>();
    private static final int AT_ONCE = 10;
    /** For a stand to be laid out and to begin, in ticks. */
    private static final int LONGEST_START = 200;
    /** For one to answer, in ticks: more than any of them asks for. */
    private static final int LONGEST_RUN = 3000;
    private static @Nullable ServerLevel measuredIn;
    private static final List<BlockPos> MEASURED = new ArrayList<>();
    /** The last one that was run. */
    private static @Nullable BlockPos starting;
    private static long startedAt;

    private TestMapCommand() {
    }

    private static List<Stand> stands() {
        List<Stand> all = new ArrayList<>();
        for (String id : new String[]{"closed_box", "open_box", "detectors", "conditions", "wind", "smoke", "mud", "cloud", "undead", "lightning", "sand", "mixed_ground", "sand_clouds", "gathering", "binding", "envelopment", "rain_cloud", "heavy_water", "deep_snow", "steam", "blaze", "ice_wall", "pond",
                "traces_fire", "traces_frost", "traces_lightning", "traces_water", "traces_wind", "traces_wall"}) {
            all.add(new Stand(id));
        }
        for (SpellElement element : SpellElement.DRAWN) {
            all.add(new Stand("element_" + element.symbolId(), "spell.witch_atelier.element." + element.symbolId(), TEXT + "element_" + element.symbolId() + ".look"));
        }
        for (ReferenceSpell spell : ReferenceSpell.ALL) {
            all.add(new Stand("spell_" + spell.id(), "reference.witch_atelier.spell." + spell.id(), TEXT + "spell_" + spell.id() + ".look"));
        }
        // Last, so that the others keep their places
        all.add(new Stand("furniture"));
        all.add(new Stand("attire"));
        all.add(new Stand("conduction"));
        return List.copyOf(all);
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atelier")
                .then(Commands.literal("testmap").requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(TestMapCommand::build)))
                .then(Commands.literal("measure").requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .executes(TestMapCommand::measure))
                .then(Commands.literal("count").requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                .then(Commands.argument("block", BlockPredicateArgument.blockPredicate()).executes(TestMapCommand::count)))))
                // For everyone: visitors of a test server need it
                .then(Commands.literal("next").executes(TestMapCommand::next))
                .then(Commands.literal("testers").executes(TestLeaderboard::list))
                .then(verdict("right", TestVerdicts.Verdict.RIGHT).executes(ctx -> judge(ctx, TestVerdicts.Verdict.RIGHT, "")))
                .then(verdict("wrong", TestVerdicts.Verdict.WRONG).executes(ctx -> judge(ctx, TestVerdicts.Verdict.WRONG, "")))
                .then(verdict("improve", TestVerdicts.Verdict.IMPROVE)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> verdict(String name, TestVerdicts.Verdict verdict) {
        return Commands.literal(name).then(Commands.argument("comment", StringArgument.greedyString())
                .executes(ctx -> judge(ctx, verdict, StringArgument.getString(ctx, "comment"))));
    }

    /** Runs every stand that gives its own verdict. */
    private static int measure(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int run = 0;
        TO_MEASURE.clear();
        MEASURING.clear();
        MEASURED.clear();
        starting = null;
        measuredIn = level;
        for (BlockPos place : places(level, BlockPos.containing(ctx.getSource().getPosition()))) {
            if (level.getBlockEntity(place) instanceof TestInstanceBlockEntity stand && stand.test().filter(test -> runsAlone(level, test)).isPresent()) {
                TO_MEASURE.add(place);
                MEASURED.add(place);
                run++;
            }
        }
        int all = run;
        ctx.getSource().sendSuccess(() -> TestMapMod.text(TEXT + "measuring", all), true);
        return run;
    }

    /** One after the other: the game forgets a test that was still being laid out when another one starts. */
    private static void measureNext() {
        if (measuredIn == null) {
            return;
        }
        ServerLevel level = measuredIn;
        MEASURING.entrySet().removeIf(running -> {
            if (!(level.getBlockEntity(running.getKey()) instanceof TestInstanceBlockEntity stand) || TestVerdicts.isJudged(level, stand)) {
                return true;
            }
            if (level.getGameTime() < running.getValue() + LONGEST_RUN) {
                return false;
            }
            stand.setErrorMessage(Component.literal("No answer"));
            return true;
        });
        // A test that ends lets go of its chunks, even those of its neighbors
        KEPT.forEach(place -> keepLoaded(level, place, true));
        boolean started = starting == null || level.getGameTime() > startedAt + LONGEST_START || hasBegun(level, starting)
                || level.getBlockState(starting.offset(0, 1, CONSOLE + 1).offset(LAMP)).is(Blocks.CONCRETE.lightBlue());
        if (!started || MEASURING.size() >= AT_ONCE) {
            return;
        }
        starting = TO_MEASURE.poll();
        startedAt = level.getGameTime();
        if (starting == null) {
            if (MEASURING.isEmpty()) {
                KEPT.forEach(place -> keepLoaded(level, place, false));
                KEPT.clear();
                measuredIn = null;
                TestVerdicts.sumUp(level, MEASURED);
            }
        } else if (level.getBlockEntity(starting) instanceof TestInstanceBlockEntity stand) {
            if (!TestVerdicts.isStand(stand)) {
                // As its last run left it
                level.setBlockAndUpdate(stand.getStructurePos().offset(BEGUN), Blocks.AIR.defaultBlockState());
            }
            stand.runTest(message -> { });
            MEASURING.put(starting, startedAt);
            KEPT.add(starting);
        }
    }

    /** The game only watches the last test that was started: the others have their verdict from here. */
    static void answer(ServerLevel level, BlockPos testBlock, boolean right, String message) {
        if (level != measuredIn) {
            return;
        }
        for (BlockPos place : MEASURING.keySet()) {
            if (level.getBlockEntity(place) instanceof TestInstanceBlockEntity test && !TestVerdicts.isStand(test) && test.getStructureBoundingBox().isInside(testBlock) && !TestVerdicts.isJudged(level, test)) {
                if (right) {
                    test.setSuccess();
                } else {
                    test.setErrorMessage(Component.literal(message));
                }
            }
        }
    }

    /** Whether a test that is no stand set its commands off: its status says so too early. */
    private static boolean hasBegun(ServerLevel level, BlockPos place) {
        return level.getBlockEntity(place) instanceof TestInstanceBlockEntity test && !TestVerdicts.isStand(test)
                && level.getBlockState(test.getStructurePos().offset(BEGUN)).is(Blocks.REDSTONE_BLOCK);
    }

    /** Whether a test of the mod gives its verdict without anyone. */
    private static boolean runsAlone(ServerLevel level, ResourceKey<GameTestInstance> test) {
        return test.identifier().getNamespace().equals(WitchAtelierMod.MOD_ID)
                && level.registryAccess().lookupOrThrow(Registries.TEST_INSTANCE).get(test).filter(found -> !found.value().manualOnly()).isPresent();
    }

    private static void keepLoaded(ServerLevel level, BlockPos place, boolean loaded) {
        for (int x = place.getX() >> 4; x <= place.getX() + SIZE >> 4; x++) {
            for (int z = place.getZ() >> 4; z <= place.getZ() + CONSOLE + SIZE >> 4; z++) {
                level.setChunkForced(x, z, loaded);
            }
        }
    }

    /** How many such blocks there are, for /execute store. */
    private static int count(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerLevel level = ctx.getSource().getLevel();
        Predicate<BlockInWorld> wanted = BlockPredicateArgument.getBlockPredicate(ctx, "block");
        BlockPos from = BlockPosArgument.getLoadedBlockPos(ctx, "from");
        BlockPos to = BlockPosArgument.getLoadedBlockPos(ctx, "to");
        if (BlockPos.betweenClosedStream(from, to).limit(MOST_COUNTED + 1).count() > MOST_COUNTED) {
            ctx.getSource().sendFailure(TestMapMod.text(TEXT + "count.too_many", MOST_COUNTED));
            return 0;
        }
        int found = (int) BlockPos.betweenClosedStream(from, to).filter(pos -> wanted.test(new BlockInWorld(level, pos.immutable(), false))).count();
        ctx.getSource().sendSuccess(() -> TestMapMod.text(TEXT + "count", found), false);
        return found;
    }

    /** Verdict of a player on the stand on whose plot they are, in their own words. */
    private static int judge(CommandContext<CommandSourceStack> ctx, TestVerdicts.Verdict verdict, String comment) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        BlockPos place = standAt(level, player, places(level, player.blockPosition()));
        if (place == null || !(level.getBlockEntity(place) instanceof TestInstanceBlockEntity stand)) {
            ctx.getSource().sendFailure(TestMapMod.text(TEXT + "verdict.no_stand"));
            return 0;
        }
        return TestVerdicts.say(level, stand, verdict, player, comment) ? 1 : 0;
    }

    /** The stand on whose plot someone is, if any. */
    private static @Nullable BlockPos standAt(ServerLevel level, ServerPlayer player, List<BlockPos> places) {
        return places.stream().filter(place -> plot(place).contains(player.position()))
                .filter(place -> level.getBlockEntity(place) instanceof TestInstanceBlockEntity test && TestVerdicts.isStand(test)).findFirst().orElse(null);
    }

    /**
     * @param place of the stand
     * @param look  translation key of what to look for
     */
    record Task(BlockPos place, String look) {
    }

    /** What the player has to look at, on the plot where they are. */
    static @Nullable Task taskOf(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos place = standAt(level, player, places(level, player.blockPosition(), ACROSS_PLOT));
        return place == null || !(level.getBlockEntity(place) instanceof TestInstanceBlockEntity test) ? null
                : test.test().map(key -> key.identifier().getPath()).flatMap(path -> STANDS.stream().filter(stand -> path.equals(STAND + stand.id())).findFirst())
                .map(stand -> new Task(place, stand.look())).orElse(null);
    }

    /** What belongs to the stand of this test instance block. No two plots overlap. */
    private static AABB plot(BlockPos place) {
        BlockPos corner = place.offset(0, 0, CONSOLE + 1);
        boolean onGrid = Math.floorMod(corner.getX(), PLOT) == PLOT_WEST && Math.floorMod(corner.getZ(), PLOT) == PLOT_NORTH;
        BlockPos from = onGrid ? corner.offset(-PLOT_WEST, 0, -PLOT_NORTH) : corner.offset(-STAND_WEST, 0, -STAND_NORTH);
        int side = onGrid ? PLOT : STAND_PITCH;
        return new AABB(from.getX(), from.getY(), from.getZ(), from.getX() + side, from.getY() + STOREY, from.getZ() + side);
    }

    /** Test instance blocks around, in the order of the map: the ground, then each floor of the tower. */
    private static List<BlockPos> places(ServerLevel level, BlockPos around) {
        return places(level, around, REACH);
    }

    private static List<BlockPos> places(ServerLevel level, BlockPos around, int reach) {
        return level.getPoiManager().getInRange(type -> type.is(PoiTypeIds.TEST_INSTANCE), around, reach, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).sorted(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX)).toList();
    }

    /** Outside of a development environment, NeoForge lets /test start tests but never moves them forward. */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!GameTestHooks.isGametestEnabled() && event.getServer().tickRateManager().runsNormally()) {
            GameTestTicker.SINGLETON.tick();
        }
        measureNext();
        TestVerdicts.tick(event.getServer());
        TestTask.tick(event.getServer());
    }

    /** Tests that were still running must not go on in the next world. */
    public static void onServerStopping(ServerStoppingEvent event) {
        GameTestTicker.SINGLETON.clear();
        TO_MEASURE.clear();
        MEASURING.clear();
        if (measuredIn != null) {
            KEPT.forEach(place -> keepLoaded(measuredIn, place, false));
        }
        KEPT.clear();
        measuredIn = null;
        TestVerdicts.clear();
        TestTask.clear();
    }

    /** What a stand is called, from the path of its test. */
    static Component title(String path) {
        return STANDS.stream().filter(stand -> path.equals(STAND + stand.id())).findFirst().<Component>map(stand -> Component.translatable(stand.title()))
                .orElseGet(() -> Component.literal(path));
    }

    private static int build(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        BlockPos asked = BlockPosArgument.getBlockPos(ctx, "pos");
        BlockPos from = new BlockPos(Math.floorDiv(asked.getX(), PLOT) * PLOT, asked.getY(), Math.floorDiv(asked.getZ(), PLOT) * PLOT);
        List<Stand> alone = STANDS.stream().filter(stand -> runsAlone(level, id(STAND + stand.id()))).toList();
        List<Stand> manual = STANDS.stream().filter(stand -> !alone.contains(stand)).toList();
        int stands = 0;
        for (int i = 0; i < manual.size(); i++) {
            stands += layOut(source, from.offset(PLOT_WEST + i % COLUMNS * PLOT, 0, PLOT_NORTH + i / COLUMNS * PLOT), manual.get(i)) ? 1 : 0;
        }
        List<ResourceKey<GameTestInstance>> tests = level.registryAccess().lookupOrThrow(Registries.TEST_INSTANCE).listElements().map(test -> test.key())
                .filter(test -> runsAlone(level, test) && !test.identifier().getPath().startsWith(STAND)).sorted((a, b) -> a.identifier().compareTo(b.identifier())).toList();
        int perFloor = STANDS_ACROSS * STANDS_ACROSS;
        int standFloors = Math.ceilDiv(alone.size(), perFloor);
        int floors = standFloors + Math.ceilDiv(tests.size(), TESTS_ACROSS * TESTS_DEEP);
        for (int floor = 0; floor < floors; floor++) {
            boolean ofStands = floor < standFloors;
            floor(source, from, floor, floors, ofStands ? STAND_PITCH : TEST_PITCH_X, ofStands ? SIZE + 5 : TEST_PITCH_X - 2);
        }
        for (int i = 0; i < alone.size(); i++) {
            BlockPos corner = storey(from, i / perFloor).offset(2 + i % STANDS_ACROSS * STAND_PITCH, 0, STANDS_NORTH + i % perFloor / STANDS_ACROSS * STAND_PITCH);
            stands += layOut(source, corner, alone.get(i)) ? 1 : 0;
        }
        int laid = 0;
        for (int i = 0; i < tests.size(); i++) {
            int on = i % (TESTS_ACROSS * TESTS_DEEP);
            BlockPos at = storey(from, standFloors + i / (TESTS_ACROSS * TESTS_DEEP)).offset(1 + on % TESTS_ACROSS * TEST_PITCH_X, 1, 2 + on / TESTS_ACROSS * TEST_PITCH_Z);
            if (place(level, at, tests.get(i))) {
                removeTexts(source, at.offset(-1, 0, -1), 3, 1);
                run(source, at, text(0.5, 1.6, -0.5, "text:\"" + tests.get(i).identifier().getPath() + "\"", "white", 1.0));
                laid++;
            }
        }
        entrance(source, from);
        int all = stands;
        int checks = laid;
        source.sendSuccess(() -> TestMapMod.text(TEXT + "built", all, checks), true);
        return stands;
    }

    /** False if there is no such stand. */
    private static boolean layOut(CommandSourceStack source, BlockPos corner, Stand stand) {
        // The structure starts one block above and south of the test instance block: its ground is level with the one around
        if (!place(source.getLevel(), corner.offset(0, -1, -CONSOLE - 1), id(STAND + stand.id()))) {
            return false;
        }
        run(source, corner, "setblock ~ ~ ~" + (-CONSOLE - 1) + " minecraft:air");
        console(source, corner, stand);
        return true;
    }

    // ------------------------------------------------------------------ tower

    /** North-west corner of the ground of a floor. */
    private static BlockPos storey(BlockPos from, int floor) {
        return from.offset(-TOWER_WEST, FIRST_FLOOR + floor * STOREY, 0);
    }

    /**
     * The same ground as below, for the spells that take from it, with a glass rail and its own light.
     *
     * @param lit   from one row of lights to the next
     * @param first of these rows, from the west: none over a test
     */
    private static void floor(CommandSourceStack source, BlockPos from, int floor, int floors, int lit, int first) {
        ServerLevel level = source.getLevel();
        BlockPos corner = storey(from, floor);
        for (BlockPos pos : BlockPos.betweenClosed(corner.below(THICK - 1), corner.offset(TOWER - 1, 2, TOWER - 1))) {
            int x = pos.getX() - corner.getX();
            int z = pos.getZ() - corner.getZ();
            int y = pos.getY() - corner.getY();
            BlockState block = y <= 0 ? level.getBlockState(new BlockPos(corner.getX(), from.getY() + y, corner.getZ()))
                    : x == 0 || z == 0 || x == TOWER - 1 || z == TOWER - 1 ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState();
            level.setBlock(pos, block, Block.UPDATE_CLIENTS);
        }
        for (int x = first; x < TOWER; x += lit) {
            for (int z = 4; z < TOWER; z += 8) {
                level.setBlock(corner.offset(x, 4, z), Blocks.LIGHT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockPos lift = corner.offset(LIFT_EAST, 0, LIFT_NORTH);
        removeTexts(source, lift, TOWER - LIFT_EAST, 1);
        if (floor + 1 < floors) {
            button(source, lift, 4, "tower.up", "aqua", to(landing(from, floor + 1)));
        }
        if (floor > 0) {
            button(source, lift, 2, "tower.down", "aqua", to(landing(from, floor - 1)));
        }
        button(source, lift, 0, "tower.ground", "gray", to(from.offset(ENTRANCE).offset(3, 1, -4)));
        run(source, lift, text(2.5, 3.2, 0.4, translated(TEXT + "tower.floor") + ",with:[\"" + (floor + 1) + "\",\"" + floors + "\"]", "yellow", 1.5));
    }

    /** In front of the buttons of a floor. */
    private static BlockPos landing(BlockPos from, int floor) {
        return storey(from, floor).offset(LIFT_EAST + 2, 1, LIFT_NORTH - 4);
    }

    private static String to(BlockPos pos) {
        return "tp @p " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5) + " 0 0";
    }

    private static void entrance(CommandSourceStack source, BlockPos from) {
        BlockPos at = from.offset(ENTRANCE);
        source.getLevel().getChunkAt(at);
        removeTexts(source, at, 6, 1);
        run(source, at, "fill ~ ~ ~-3 ~6 ~ ~ minecraft:polished_andesite");
        button(source, at, 5, "tests.run", "gold", "atelier measure");
        button(source, at, 1, "tower.enter", "aqua", to(landing(from, 0)));
        run(source, at, text(3.5, 4.6, 0.4, translated(TEXT + "tests"), "yellow", 2.0));
        run(source, at, text(3.5, 2.7, 0.4, translated(TEXT + "tests.look"), "white", 1.0));
    }

    /** Takes the player to the stand after theirs that nobody judged yet, in the order of the map. */
    private static int next(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        List<BlockPos> places = places(level, player.blockPosition());
        BlockPos at = standAt(level, player, places);
        // Otherwise the closest console: it is in the middle of the front of its stand
        int here = at != null ? places.indexOf(at) : IntStream.range(0, places.size()).boxed()
                .min(Comparator.comparingDouble(i -> places.get(i).offset(SIZE / 2, 0, 0).distToCenterSqr(player.position()))).orElse(-1);
        for (int i = 1; i <= places.size(); i++) {
            BlockPos place = places.get((here + i) % places.size());
            // Only loads those on the way
            if (level.getBlockEntity(place) instanceof TestInstanceBlockEntity stand && TestVerdicts.isStand(stand) && !TestVerdicts.isJudged(level, stand)) {
                player.teleportTo(level, place.getX() + SIZE / 2 + 0.5, place.getY() + 2, place.getZ() - 4.5, Set.of(), 0.0F, 0.0F, true);
                ctx.getSource().sendSuccess(() -> TestMapMod.text(TEXT + "next.found", TestVerdicts.name(stand)), false);
                return 1;
            }
        }
        ctx.getSource().sendFailure(TestMapMod.text(TEXT + (places.isEmpty() ? "next.no_map" : "next.none")));
        return 0;
    }

    private static ResourceKey<GameTestInstance> id(String name) {
        return ResourceKey.create(Registries.TEST_INSTANCE, Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, name));
    }

    /** False if there is no such test. */
    private static boolean place(ServerLevel level, BlockPos pos, ResourceKey<GameTestInstance> test) {
        Optional<Vec3i> size = TestInstanceBlockEntity.getStructureSize(level, test);
        if (size.isEmpty()) {
            return false;
        }
        // Far corners are not loaded yet
        for (int x = (pos.getX() >> 4) - 1; x <= (pos.getX() + size.get().getX() >> 4) + 1; x++) {
            for (int z = (pos.getZ() >> 4) - 1; z <= (pos.getZ() + size.get().getZ() >> 4) + 1; z++) {
                level.getChunk(x, z);
            }
        }
        level.setBlockAndUpdate(pos, Blocks.TEST_INSTANCE_BLOCK.defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof TestInstanceBlockEntity instance)) {
            return false;
        }
        instance.set(new TestInstanceBlockEntity.Data(Optional.of(test), size.get(), Rotation.NONE, false, TestInstanceBlockEntity.Status.CLEARED, Optional.empty()));
        boolean placed = instance.placeStructure();
        // Placing keeps the chunks loaded, for a test that would start at once
        instance.getStructureBoundingBox().intersectingChunks().forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), false));
        return placed;
    }

    private static void console(CommandSourceStack source, BlockPos corner, Stand stand) {
        BlockPos front = corner.offset(0, 0, -CONSOLE - 2);
        front(source, front);
        button(source, front, 12, "run", "gold", "test runclosest");
        button(source, front, 10, "reset", "gray", "test resetclosest");
        button(source, front, 8, "next", "aqua", "execute as @p run atelier next");
        // Their buttons are part of the test, just behind
        run(source, front, text(6.5, 2.1, 0.4, translated(TEXT + "right"), "green", 1.0));
        run(source, front, text(4.5, 2.1, 0.4, translated(TEXT + "wrong"), "red", 1.0));
        run(source, front, text(8.5, 3.6, 0.4, translated(stand.title()), "yellow", 2.0));
        if (source.getLevel().getBlockState(corner.offset(LAMP)).is(Blocks.CONCRETE.yellow())) {
            run(source, front, text(LAMP.getX() + 0.5, 3.4, 0.4, translated(TEXT + "measured"), "yellow", 1.0));
        }
    }

    /** @param at the row of command blocks, that has its buttons on the north side */
    private static void front(CommandSourceStack source, BlockPos at) {
        removeTexts(source, at, SIZE, 1);
        run(source, at, "fill ~3 ~ ~-3 ~13 ~ ~ minecraft:polished_andesite");
    }

    private static void button(CommandSourceStack source, BlockPos at, int x, String name, String color, String command) {
        run(source, at, "setblock ~" + x + " ~1 ~ minecraft:command_block{Command:\"" + command + "\"}");
        run(source, at, "setblock ~" + x + " ~1 ~-1 minecraft:stone_button[face=wall,facing=north]");
        run(source, at, text(x + 0.5, 2.1, 0.4, translated(TEXT + name), color, 1.0));
    }

    private static void removeTexts(CommandSourceStack source, BlockPos at, int wide, int deep) {
        run(source, at, "kill @e[type=text_display,tag=" + TAG + ",x=" + at.getX() + ",y=" + at.getY() + ",z=" + at.getZ() + ",dx=" + wide + ",dy=8,dz=" + deep + "]");
    }

    private static void run(CommandSourceStack source, BlockPos corner, String command) {
        source.getServer().getCommands().performPrefixedCommand(source.withPosition(Vec3.atLowerCornerOf(corner)).withSuppressedOutput(), command);
    }

    private static String translated(String key) {
        return "translate:" + StringTag.quoteAndEscape(key) + ",fallback:" + StringTag.quoteAndEscape(TestMapMod.english(key));
    }

    private static String text(double x, double y, double z, String content, String color, double scale) {
        return "summon text_display ~" + x + " ~" + y + " ~" + z + " {Tags:[\"" + TAG + "\"],billboard:\"vertical\",line_width:220,text:{" + content + ",color:\"" + color
                + "\"},transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[" + scale + "f," + scale + "f," + scale + "f]}}";
    }
}
