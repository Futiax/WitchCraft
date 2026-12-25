package com.witchatelier.mc.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.ReferenceSpell;
import com.witchatelier.core.magic.spell.ReferenceSpell.Verdict;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.mc.magic.AutoTracer;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.SoleInk;
import com.witchatelier.mc.magic.spell.JoinedFeet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Well-known spells of the wiki: {@code /atelier spell <id> [boots]} draws one on the face looked at or under a pair of boots, and {@code /atelier bench [id]}
 * tells how far our magic is from what they do there.
 */
public final class ReferenceSpellCommand {
    private static final double REACH = 20.0;
    private static final String PREFIX = "command.witch_atelier.reference.";

    private static final SuggestionProvider<CommandSourceStack> SPELLS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> SuggestionContext.suggest(ReferenceSpell.ALL.stream().map(ReferenceSpell::id).toList(), builder));

    private ReferenceSpellCommand() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        var requiresOp = Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER));
        event.getDispatcher().register(Commands.literal("atelier")
                .then(Commands.literal("spell").requires(requiresOp)
                        .then(Commands.argument("spell", StringArgument.word()).suggests(SPELLS).executes(ReferenceSpellCommand::draw)
                                .then(Commands.literal("boots").executes(ReferenceSpellCommand::drawUnderBoots))))
                .then(Commands.literal("bench").requires(requiresOp)
                        .executes(ReferenceSpellCommand::benchAll)
                        .then(Commands.argument("spell", StringArgument.word()).suggests(SPELLS).executes(ReferenceSpellCommand::benchOne))));
    }

    private static int draw(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ReferenceSpell spell = find(ctx);
        if (spell == null) {
            return 0;
        }
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        HitResult hit = player.pick(REACH, 1.0F, false);
        if (hit.getType() != HitResult.Type.BLOCK || !(hit instanceof BlockHitResult block)) {
            ctx.getSource().sendFailure(Component.translatable(PREFIX + "no_target"));
            return 0;
        }
        FaceProjection.PlaneHit at = FaceProjection.projectHit(block.getBlockPos(), block.getDirection(), block.getLocation());
        if (!AutoTracer.drawAtOnce(player, block.getBlockPos(), block.getDirection(), at.pixelU(), at.pixelV(), spell.sketch().trace())) {
            int blocks = (int) Math.ceil((2.0 * spell.sketch().radius() + 1.0) / InkFaceGrid.RESOLUTION) + 1;
            ctx.getSource().sendFailure(Component.translatable(PREFIX + "no_room", blocks, blocks));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(PREFIX + "drawn", name(spell)), true);
        return 1;
    }

    private static int drawUnderBoots(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ReferenceSpell spell = find(ctx);
        if (spell == null) {
            return 0;
        }
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack boots = Stream.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.FEET).map(player::getItemBySlot)
                .filter(SoleInk::isBoots).findFirst().orElse(null);
        SoleInk ink = boots == null ? null : SoleInk.of(spell.sketch().trace(), InkType.SILVERWOOD);
        if (ink == null) {
            ctx.getSource().sendFailure(Component.translatable(PREFIX + (boots == null ? "no_boots" : "no_room_boots")));
            return 0;
        }
        JoinedFeet.part(player);
        SoleInk.put(boots, ink);
        ctx.getSource().sendSuccess(() -> Component.translatable(PREFIX + "drawn", name(spell)), true);
        return 1;
    }

    private static int benchOne(CommandContext<CommandSourceStack> ctx) {
        ReferenceSpell spell = find(ctx);
        if (spell == null) {
            return 0;
        }
        measure(ctx.getSource(), List.of(spell), results -> {
            ReferenceSpell.Result result = results.getFirst();
            say(ctx.getSource(), summary(result));
            if (!spell.exact()) {
                say(ctx.getSource(), Component.translatable(PREFIX + "partial").withStyle(ChatFormatting.GRAY));
            }
            if (result.seals().isEmpty()) {
                say(ctx.getSource(), Component.translatable(PREFIX + "unreadable").withStyle(ChatFormatting.RED));
            }
            result.seals().forEach(seal -> say(ctx.getSource(), describe(seal)));
        });
        return 1;
    }

    private static int benchAll(CommandContext<CommandSourceStack> ctx) {
        measure(ctx.getSource(), ReferenceSpell.ALL, results -> {
            results.forEach(result -> say(ctx.getSource(), summary(result)));
            int same = results.stream().mapToInt(r -> r.count(Verdict.SAME)).sum();
            int total = results.stream().mapToInt(r -> r.verdicts().size()).sum();
            long faithful = results.stream().filter(r -> r.count(Verdict.SAME) == r.verdicts().size()).count();
            say(ctx.getSource(), Component.translatable(PREFIX + "total", (int) faithful, results.size(), same, total).withStyle(ChatFormatting.GOLD));
        });
        return ReferenceSpell.ALL.size();
    }

    /** Reading that many drawings takes a second or so: not while the game waits. */
    private static void measure(CommandSourceStack source, List<ReferenceSpell> spells, Consumer<List<ReferenceSpell.Result>> then) {
        CompletableFuture.supplyAsync(() -> spells.stream().map(ReferenceSpell::measure).toList(), Util.backgroundExecutor())
                .thenAcceptAsync(then, source.getServer());
    }

    private static void say(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
    }

    private static MutableComponent name(ReferenceSpell spell) {
        return Component.translatable("reference.witch_atelier.spell." + spell.id());
    }

    private static Component summary(ReferenceSpell.Result result) {
        int same = result.count(Verdict.SAME);
        int total = result.verdicts().size();
        MutableComponent line = name(result.spell()).withStyle(same == total ? ChatFormatting.GREEN : same > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED)
                .append(Component.literal(" " + same + "/" + total + " ").withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < total; i++) {
            Verdict verdict = result.verdicts().get(i);
            Component check = Component.translatable("reference.witch_atelier.check." + result.spell().checks().get(i).name().toLowerCase(Locale.ROOT));
            line.append(Component.translatable(PREFIX + "verdict." + verdict.name().toLowerCase(Locale.ROOT), check)
                    .withStyle(verdict == Verdict.SAME ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
        }
        return line;
    }

    private static Component describe(Seal seal) {
        Influence influence = Influence.of(seal);
        MutableComponent form = Component.translatable("spell.witch_atelier.form." + seal.form().name().toLowerCase(Locale.ROOT));
        if (seal.reversed()) {
            form.append(" ").append(Component.translatable("spell.witch_atelier.reversed"));
        }
        double[] aim = seal.aim();
        return Component.translatable(PREFIX + "measured", Component.translatable("spell.witch_atelier.element." + seal.element().symbolId()), form,
                seal.signs().size(), number(seal.power()), number(seal.precision()), influence.temperature(), number(influence.light()),
                number(influence.force()), number(Math.hypot(aim[0], aim[1]))).withStyle(ChatFormatting.GRAY);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static ReferenceSpell find(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgument.getString(ctx, "spell");
        ReferenceSpell spell = ReferenceSpell.find(id);
        if (spell == null) {
            ctx.getSource().sendFailure(Component.translatable(PREFIX + "unknown", id));
        }
        return spell;
    }
}
