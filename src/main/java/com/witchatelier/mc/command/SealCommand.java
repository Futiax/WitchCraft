package com.witchatelier.mc.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.spell.ReferenceSpell;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellSign;
import com.witchatelier.mc.magic.AutoTracer;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.spell.SealManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jspecify.annotations.Nullable;

/**
 * {@code /atelier seal <pos> <face> <drawing>} draws a seal anywhere, without a player: command blocks and tests use it.
 * The drawing is a sigil, the radius of the ring if needed, then signs, for instance {@code fire 40 columns:inwards}.
 * A sign stands four times around the sigil, or {@code columns:inwards*2} times, or only once at {@code columns:inwards@0/4}.
 * {@code spell:<id>} draws one of the reference spells. Any ink that was there is wiped off first.
 */
public final class SealCommand {
    private static final int SMALLEST = 15;

    private static final SuggestionProvider<CommandSourceStack> FACES = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> SuggestionContext.suggest(Arrays.stream(Direction.values()).map(Direction::getName).toList(), builder));
    private static final SuggestionProvider<CommandSourceStack> DRAWINGS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> SuggestionContext.suggest(Stream.concat(SpellElement.DRAWN.stream().map(SpellElement::symbolId),
                    ReferenceSpell.ALL.stream().map(spell -> "spell:" + spell.id())).toList(), builder));

    private SealCommand() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atelier").then(Commands.literal("seal")
                .requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("face", StringArgument.word()).suggests(FACES)
                                .then(Commands.argument("drawing", StringArgument.greedyString()).suggests(DRAWINGS).executes(SealCommand::draw))))));
    }

    private static int draw(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
        Direction face = Direction.byName(StringArgument.getString(ctx, "face"));
        String drawing = StringArgument.getString(ctx, "drawing");
        SealSketch sketch = parse(drawing);
        Seal seal = sketch == null ? null : sketch.read();
        if (face == null || sketch == null) {
            ctx.getSource().sendFailure(Component.translatable("command.witch_atelier.seal.unknown", drawing));
            return 0;
        }
        ServerLevel level = ctx.getSource().getLevel();
        ServerPlayer player = ctx.getSource().getPlayer() == null ? FakePlayerFactory.getMinecraft(level) : ctx.getSource().getPlayer();
        int middle = InkFaceGrid.RESOLUTION / 2;
        List<SymbolTrace.Pixel> trace = sketch.trace();
        Set<BlockPos> blocks = new HashSet<>();
        for (SymbolTrace.Pixel pixel : trace) {
            blocks.add(FaceProjection.cell(pos, face, Math.floorDiv(middle + pixel.u(), InkFaceGrid.RESOLUTION), Math.floorDiv(middle + pixel.v(), InkFaceGrid.RESOLUTION)));
        }
        blocks.stream().filter(level::isLoaded).forEach(block -> SealManager.eraseInk(level, block));
        if (!AutoTracer.drawAtOnce(player, level, pos, face, middle, middle, trace)) {
            ctx.getSource().sendFailure(Component.translatable("command.witch_atelier.seal.no_room", blocks.size()));
            return 0;
        }
        if (seal == null || seal.element() == null) {
            ctx.getSource().sendFailure(Component.translatable("command.witch_atelier.reference.unreadable"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("command.witch_atelier.seal.drawn", drawing), true);
        return 1;
    }

    /** Null if something in it means nothing. */
    static @Nullable SealSketch parse(String drawing) {
        String[] words = drawing.trim().split(" +");
        if (words[0].startsWith("spell:")) {
            ReferenceSpell spell = ReferenceSpell.find(words[0].substring("spell:".length()));
            return spell == null || words.length > 1 ? null : spell.sketch();
        }
        if (SpellElement.DRAWN.stream().noneMatch(e -> e.symbolId().equals(words[0]))) {
            return null;
        }
        int radius = SMALLEST;
        List<SealSketch.Placed> signs = new ArrayList<>();
        try {
            for (int i = 1; i < words.length; i++) {
                if (i == 1 && words[i].chars().allMatch(Character::isDigit)) {
                    radius = Integer.parseInt(words[i]);
                    continue;
                }
                String[] parts = words[i].split("[:*@/]");
                String id = parts[0];
                if (Arrays.stream(SpellSign.values()).noneMatch(sign -> sign.symbolId().equals(id))) {
                    return null;
                }
                int next = 1;
                SealSketch.Facing facing = SealSketch.Facing.INWARDS;
                if (words[i].contains(":")) {
                    facing = SealSketch.Facing.valueOf(parts[next++].toUpperCase(Locale.ROOT));
                }
                if (words[i].contains("@")) {
                    int place = Integer.parseInt(parts[next++]);
                    signs.add(new SealSketch.Placed(id, 0, place, Math.clamp(Integer.parseInt(parts[next]), 1, 12), facing));
                    continue;
                }
                int count = words[i].contains("*") ? Math.clamp(Integer.parseInt(parts[next]), 1, 12) : 4;
                for (int k = 0; k < count; k++) {
                    signs.add(new SealSketch.Placed(id, 0, k, count, facing));
                }
            }
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return null;
        }
        return radius > SymbolTrace.MAX_RADIUS ? null : new SealSketch(words[0], 0, radius, List.copyOf(signs), true, 0.0, 0).fitted();
    }
}
