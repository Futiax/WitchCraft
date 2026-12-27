package com.witchatelier.mc.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.witchatelier.core.magic.spell.ReferenceSpell;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.magic.spell.Traces;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /atelier testmap <pos>} lays out one stand for everything that only eyes can judge: a button casts the spell on a
 * clean ground, another one cleans up, and a text says what should be seen. What a machine can check is in the game tests
 * instead ({@code /test run witch_atelier:*}).
 */
public final class TestMapCommand {
    private static final int SIZE = 17;
    private static final int HEIGHT = 16;
    private static final int PITCH = 26;
    private static final int COLUMNS = 8;
    /** The tests take that much room between their button and the stands. */
    private static final int TESTS_WEST = 180;
    private static final BlockPos MIDDLE = new BlockPos(8, 0, 8);
    private static final String TEXT = "testmap.witch_atelier.";
    private static final String TAG = "witch_atelier_stand";

    private record Drawn(BlockPos at, Direction face, String drawing) {
    }

    /** @param setup commands, where ~ ~ ~ is the north-west corner of the ground */
    private record Stand(String id, String title, String look, Block ground, List<String> setup, List<Drawn> seals) {
    }

    private static final List<Stand> STANDS = stands();

    private TestMapCommand() {
    }

    private static Stand stand(String id, Block ground, List<String> setup, Drawn... seals) {
        return new Stand(id, TEXT + id, TEXT + id + ".look", ground, setup, List.of(seals));
    }

    private static Drawn middle(String drawing) {
        return new Drawn(MIDDLE, Direction.UP, drawing);
    }

    private static List<Drawn> pair(String west, String east) {
        return List.of(new Drawn(MIDDLE.west(2), Direction.UP, west), new Drawn(MIDDLE.east(2), Direction.UP, east));
    }

    private static String summon(String entity, double x, double y, double z, String nbt) {
        return "summon " + entity + " ~" + x + " ~" + y + " ~" + z + " {" + nbt + "}";
    }

    private static String block(int x, int y, int z, String block) {
        return "setblock ~" + x + " ~" + y + " ~" + z + " " + block;
    }

    private static String fill(int x, int y, int z, int x2, int y2, int z2, String block) {
        return "fill ~" + x + " ~" + y + " ~" + z + " ~" + x2 + " ~" + y2 + " ~" + z2 + " " + block;
    }

    private static List<Stand> stands() {
        List<Stand> all = new ArrayList<>();
        String detector = "witch_atelier:spell_detector";
        String glass = fill(5, 1, 5, 11, 5, 11, "minecraft:glass hollow");
        List<String> around = List.of(glass, fill(6, 1, 6, 10, 1, 10, "minecraft:air"), block(4, 1, 8, detector), block(12, 1, 8, detector), block(8, 1, 4, detector), block(8, 6, 8, detector));
        all.add(stand("closed_box", Blocks.SMOOTH_STONE, around, middle("whorling_wind 40")));
        List<String> open = new ArrayList<>(around);
        open.add(fill(5, 1, 7, 5, 3, 9, "minecraft:air"));
        all.add(stand("open_box", Blocks.SMOOTH_STONE, open, middle("whorling_wind 40")));
        all.add(stand("detectors", Blocks.SMOOTH_STONE, List.of(block(6, 1, 8, detector), block(10, 1, 8, detector), block(8, 3, 8, detector + "[open=true]"), block(8, 5, 8, detector)),
                middle("fire 24 columns:inwards")));
        all.add(stand("wind", Blocks.GRASS_BLOCK, List.of(
                block(10, 1, 8, "minecraft:oak_door[facing=east,half=lower]"), block(10, 2, 8, "minecraft:oak_door[facing=east,half=upper]"),
                block(6, 1, 8, "minecraft:oak_fence_gate[facing=west]"), block(8, 1, 6, "minecraft:bell[attachment=floor]"), block(9, 1, 9, "minecraft:snow"),
                block(7, 1, 9, "minecraft:leaf_litter[segment_amount=4]"), block(8, 1, 10, "minecraft:iron_trapdoor")), middle("wind 40")));
        all.add(stand("smoke", Blocks.GRASS_BLOCK, List.of(block(9, 1, 8, "minecraft:beehive[honey_level=5]"), summon("bee", 7, 2, 9, ""), summon("bee", 9, 3, 7, ""),
                summon("item", 7.5, 1.3, 8.5, "Item:{id:\"minecraft:salmon\",count:3},NoGravity:1b")), middle("smoke 40")));
        all.add(stand("mud", Blocks.DIRT, List.of(block(10, 1, 8, "minecraft:sponge"), block(6, 1, 8, "minecraft:dried_ghast")), middle("water rain:inwards")));
        all.add(stand("cloud", Blocks.GRASS_BLOCK, List.of(), middle("billow levitation:inwards")));
        all.add(stand("undead", Blocks.SMOOTH_STONE, List.of(fill(3, 7, 3, 13, 7, 13, "minecraft:smooth_stone"), summon("zombie", 10.5, 1, 8.5, "NoAI:1b"), summon("skeleton", 6.5, 1, 8.5, "NoAI:1b"),
                summon("zombie", 8.5, 1, 10.5, "NoAI:1b,equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}")), middle("light 40")));
        all.add(stand("lightning", Blocks.SMOOTH_STONE, List.of(summon("pig", 10.5, 1, 8.5, "NoAI:1b"), summon("villager", 6.5, 1, 8.5, "NoAI:1b"), summon("creeper", 8.5, 1, 10.5, "NoAI:1b"),
                summon("item", 11.5, 1.2, 10.5, "Item:{id:\"minecraft:iron_ingot\",count:5}"), summon("item", 5.5, 1.2, 10.5, "Item:{id:\"minecraft:gold_ingot\",count:5}")), middle("lightning 60")));
        all.add(stand("sand", Blocks.SAND, List.of(block(9, 1, 8, "minecraft:stone"), block(7, 1, 8, "minecraft:stone_bricks"), block(8, 1, 9, "minecraft:mossy_cobblestone")), middle("sand 40")));
        all.add(new Stand("steam", TEXT + "steam", TEXT + "steam.look", Blocks.SMOOTH_STONE, List.of(), pair("fire 40", "water 40")));
        all.add(new Stand("blaze", TEXT + "blaze", TEXT + "blaze.look", Blocks.GRASS_BLOCK, List.of(fill(4, 1, 7, 4, 3, 9, "minecraft:stone"), fill(13, 1, 6, 13, 3, 10, "minecraft:hay_block")),
                List.of(new Drawn(new BlockPos(4, 2, 8), Direction.EAST, "wind 24 columns:inwards"), new Drawn(new BlockPos(7, 0, 8), Direction.UP, "fire 40"))));
        all.add(new Stand("ice_wall", TEXT + "ice_wall", TEXT + "ice_wall.look", Blocks.SMOOTH_STONE, List.of(), pair("freezing 40", "water 40")));
        all.add(stand("pond", Blocks.SMOOTH_STONE, List.of(fill(2, 0, 6, 14, 0, 10, "minecraft:water"), block(8, 0, 8, "minecraft:smooth_stone"), summon("cow", 3.5, 0.2, 8.5, "NoAI:1b"),
                summon("cow", 3.5, 1, 13.5, "NoAI:1b")), middle("lightning 15")));
        String grounds = "minecraft:";
        List<String> patches = List.of(fill(0, 0, 0, 8, 0, 8, grounds + "stone"), fill(9, 0, 0, 16, 0, 8, grounds + "sand"), fill(0, 0, 9, 8, 0, 16, grounds + "dirt"),
                block(10, 1, 8, "minecraft:chest"), block(6, 1, 8, "minecraft:ender_chest"), block(8, 1, 10, "minecraft:barrel"));
        for (String[] trace : new String[][]{{"traces_fire", "fire 24 dispersion:outwards"}, {"traces_frost", "freezing 60 "}, {"traces_lightning", "lightning 60"}, {"traces_water", "water 60"}, {"traces_wind", "wind 60"}}) {
            all.add(stand(trace[0], Blocks.GRASS_BLOCK, trace[0].equals("traces_wind") ? List.of() : patches, middle(trace[1].trim())));
        }
        all.add(stand("traces_wall", Blocks.GRASS_BLOCK, List.of(fill(11, 1, 2, 11, 5, 14, "minecraft:stone_bricks")), middle("fire 24 dispersion:outwards")));
        for (SpellElement element : SpellElement.DRAWN) {
            all.add(new Stand("element_" + element.symbolId(), "spell.witch_atelier.element." + element.symbolId(), TEXT + "element.look", Blocks.GRASS_BLOCK, List.of(), List.of(middle(element.symbolId() + " 40"))));
        }
        for (ReferenceSpell spell : ReferenceSpell.ALL) {
            all.add(new Stand("spell_" + spell.id(), "reference.witch_atelier.spell." + spell.id(), TEXT + "spell.look", Blocks.GRASS_BLOCK, List.of(), List.of(middle("spell:" + spell.id()))));
        }
        return List.copyOf(all);
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atelier")
                .then(Commands.literal("testmap").requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(TestMapCommand::build)))
                .then(Commands.literal("teststand").requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos()).then(Commands.argument("stand", StringArgument.word())
                                .then(Commands.literal("cast").executes(ctx -> reset(ctx, true)))
                                .then(Commands.literal("clean").executes(ctx -> reset(ctx, false)))))));
    }

    private static int build(CommandContext<CommandSourceStack> ctx) {
        // Far corners are not loaded yet
        BlockPos from = BlockPosArgument.getBlockPos(ctx, "pos");
        ServerLevel level = ctx.getSource().getLevel();
        for (int i = 0; i < STANDS.size(); i++) {
            Stand stand = STANDS.get(i);
            BlockPos corner = from.offset(i % COLUMNS * PITCH, 0, i / COLUMNS * PITCH);
            for (int x = -1; x <= 1 + SIZE / 16; x++) {
                for (int z = -1; z <= 1 + SIZE / 16; z++) {
                    level.getChunk((corner.getX() >> 4) + x, (corner.getZ() >> 4) + z);
                }
            }
            clean(level, corner, stand);
            furnish(ctx.getSource(), corner, stand);
            console(ctx.getSource(), corner, stand);
        }
        tests(ctx.getSource(), from.west(TESTS_WEST));
        ctx.getSource().sendSuccess(() -> Component.translatable(TEXT + "built", STANDS.size()), true);
        return STANDS.size();
    }

    /** The automatic tests, that the game lays out by itself. */
    private static void tests(CommandSourceStack source, BlockPos corner) {
        source.getLevel().getChunkAt(corner);
        removeTexts(source, corner);
        run(source, corner, fill(5, 0, -4, 11, 0, -1, "minecraft:polished_andesite"));
        run(source, corner, block(8, 1, -2, "minecraft:command_block{Command:\"test run " + WitchAtelierMod.MOD_ID + ":*\"}"));
        run(source, corner, block(8, 1, -3, "minecraft:stone_button[face=wall,facing=north]"));
        run(source, corner, text(8.5, 2.1, TEXT + "cast", "gold", 1.0));
        run(source, corner, text(8.5, 4.6, TEXT + "tests", "yellow", 2.0));
        run(source, corner, text(8.5, 2.7, TEXT + "tests.look", "white", 1.0));
    }

    private static void removeTexts(CommandSourceStack source, BlockPos corner) {
        run(source, corner, "kill @e[type=text_display,tag=" + TAG + ",x=" + (corner.getX() - 2) + ",y=" + corner.getY() + ",z=" + (corner.getZ() - 5) + ",dx=" + (SIZE + 4) + ",dy=8,dz=5]");
    }

    private static int reset(CommandContext<CommandSourceStack> ctx, boolean cast) throws CommandSyntaxException {
        BlockPos corner = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
        String id = StringArgument.getString(ctx, "stand");
        Stand stand = STANDS.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null);
        if (stand == null) {
            return 0;
        }
        ServerLevel level = ctx.getSource().getLevel();
        clean(level, corner, stand);
        furnish(ctx.getSource(), corner, stand);
        if (!cast) {
            return 1;
        }
        // Commands run from a command wait for it to end: the seals must take their turn after the setup
        for (Drawn seal : stand.seals()) {
            ctx.getSource().getServer().getCommands().performPrefixedCommand(source(ctx.getSource(), corner),
                    "atelier seal ~" + seal.at().getX() + " ~" + seal.at().getY() + " ~" + seal.at().getZ() + " " + seal.face().getName() + " " + seal.drawing());
        }
        return 1;
    }

    private static CommandSourceStack source(CommandSourceStack source, BlockPos corner) {
        return source.withPosition(Vec3.atLowerCornerOf(corner));
    }

    private static void clean(ServerLevel level, BlockPos corner, Stand stand) {
        AABB box = new AABB(Vec3.atLowerCornerOf(corner.offset(-3, -1, -1)), Vec3.atLowerCornerOf(corner.offset(SIZE + 3, HEIGHT + 4, SIZE + 3)));
        for (Entity entity : level.getEntities((Entity) null, box, e -> !(e instanceof Player) && !e.entityTags().contains(TAG))) {
            entity.discard();
        }
        // Spells first, which take back what they made, then the blocks from the top down
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-2, -1, 0), corner.offset(SIZE + 1, HEIGHT, SIZE + 1))) {
            SealManager.eraseInk(level, pos.immutable());
        }
        for (int y = HEIGHT; y >= -1; y--) {
            BlockState state = (y > 0 ? Blocks.AIR : y == 0 ? stand.ground() : Blocks.SMOOTH_STONE).defaultBlockState();
            for (BlockPos pos : BlockPos.betweenClosed(corner.offset(0, y, 0), corner.offset(SIZE - 1, y, SIZE - 1))) {
                Traces.forget(level, pos);
                if (level.getBlockState(pos) != state) {
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
    }

    private static void furnish(CommandSourceStack source, BlockPos corner, Stand stand) {
        for (String command : stand.setup()) {
            run(source, corner, command);
        }
    }

    private static void run(CommandSourceStack source, BlockPos corner, String command) {
        source.getServer().getCommands().performPrefixedCommand(source(source, corner).withSuppressedOutput(), command);
    }

    private static void console(CommandSourceStack source, BlockPos corner, Stand stand) {
        String at = corner.getX() + " " + corner.getY() + " " + corner.getZ();
        removeTexts(source, corner);
        run(source, corner, fill(5, 0, -4, 11, 0, -1, "minecraft:polished_andesite"));
        for (boolean cast : new boolean[]{true, false}) {
            int x = cast ? 7 : 9;
            String action = cast ? "cast" : "clean";
            run(source, corner, block(x, 1, -2, "minecraft:command_block{Command:\"atelier teststand " + at + " " + stand.id() + " " + action + "\"}"));
            run(source, corner, block(x, 1, -3, "minecraft:stone_button[face=wall,facing=north]"));
            run(source, corner, text(x + 0.5, 2.1, TEXT + action, cast ? "gold" : "gray", 1.0));
        }
        run(source, corner, text(8.5, 4.6, stand.title(), "yellow", 2.0));
        run(source, corner, text(8.5, 2.7, stand.look(), "white", 1.0));
    }

    private static String text(double x, double y, String key, String color, double scale) {
        return summon("text_display", x, y, -1.5, "Tags:[\"" + TAG + "\"],billboard:\"vertical\",line_width:220,text:{translate:\"" + key + "\",color:\"" + color
                + "\"},transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[" + scale + "f," + scale + "f," + scale + "f]}");
    }
}
