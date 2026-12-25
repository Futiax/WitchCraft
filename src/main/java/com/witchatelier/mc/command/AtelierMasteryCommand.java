package com.witchatelier.mc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.permissions.PermissionCheck.Require;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class AtelierMasteryCommand {
    private static final String WILDCARD = "*";
    private static final SuggestionProvider<CommandSourceStack> SYMBOL_SUGGESTIONS = SuggestionProviders.serverOnly(
        (server, ctx, builder) -> SuggestionContext.suggest(SymbolCatalog.allIds(), builder)
    );
    private static final SuggestionProvider<CommandSourceStack> CATEGORY_SUGGESTIONS = SuggestionProviders.serverOnly((server, ctx, builder) -> {
        List<String> cats = Arrays.stream(SymbolCatalog.Category.values()).map(c -> c.name().toLowerCase(Locale.ROOT)).toList();
        return SuggestionContext.suggest(cats, builder);
    });

    private AtelierMasteryCommand() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register((LiteralArgumentBuilder)Commands.literal("atelier").then(buildMasteryNode("mastery")));
        dispatcher.register(buildMasteryNode("mastery"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildMasteryNode(String rootName) {
        PermissionProviderCheck<CommandSourceStack> requiresOp = Commands.hasPermission(new Require(Permissions.COMMANDS_GAMEMASTER));
        return (LiteralArgumentBuilder<CommandSourceStack>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                                rootName
                                            )
                                            .then(
                                                ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("set").requires(requiresOp))
                                                        .then(
                                                            Commands.literal("*")
                                                                .then(
                                                                    ((RequiredArgumentBuilder)Commands.argument("percent", IntegerArgument.integer(0, 100))
                                                                            .executes(
                                                                                ctx -> executeSet(
                                                                                    ctx,
                                                                                    "*",
                                                                                    IntegerArgument.getInteger(ctx, "percent"),
                                                                                    List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                                                                                )
                                                                            ))
                                                                        .then(
                                                                            Commands.argument("targets", EntityArgument.players())
                                                                                .executes(
                                                                                    ctx -> executeSet(
                                                                                        ctx,
                                                                                        "*",
                                                                                        IntegerArgument.getInteger(ctx, "percent"),
                                                                                        EntityArgument.getPlayers(ctx, "targets")
                                                                                    )
                                                                                )
                                                                        )
                                                                )
                                                        ))
                                                    .then(
                                                        Commands.argument("symbol", StringArgument.word())
                                                            .suggests(SYMBOL_SUGGESTIONS)
                                                            .then(
                                                                ((RequiredArgumentBuilder)Commands.argument("percent", IntegerArgument.integer(0, 100))
                                                                        .executes(
                                                                            ctx -> executeSet(
                                                                                ctx,
                                                                                StringArgument.getString(ctx, "symbol"),
                                                                                IntegerArgument.getInteger(ctx, "percent"),
                                                                                List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                                                                            )
                                                                        ))
                                                                    .then(
                                                                        Commands.argument("targets", EntityArgument.players())
                                                                            .executes(
                                                                                ctx -> executeSet(
                                                                                    ctx,
                                                                                    StringArgument.getString(ctx, "symbol"),
                                                                                    IntegerArgument.getInteger(ctx, "percent"),
                                                                                    EntityArgument.getPlayers(ctx, "targets")
                                                                                )
                                                                            )
                                                                    )
                                                            )
                                                    )
                                            ))
                                        .then(
                                            ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("add").requires(requiresOp))
                                                    .then(
                                                        Commands.literal("*")
                                                            .then(
                                                                ((RequiredArgumentBuilder)Commands.argument("delta", IntegerArgument.integer(-100, 100))
                                                                        .executes(
                                                                            ctx -> executeAdd(
                                                                                ctx,
                                                                                "*",
                                                                                IntegerArgument.getInteger(ctx, "delta"),
                                                                                List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                                                                            )
                                                                        ))
                                                                    .then(
                                                                        Commands.argument("targets", EntityArgument.players())
                                                                            .executes(
                                                                                ctx -> executeAdd(
                                                                                    ctx,
                                                                                    "*",
                                                                                    IntegerArgument.getInteger(ctx, "delta"),
                                                                                    EntityArgument.getPlayers(ctx, "targets")
                                                                                )
                                                                            )
                                                                    )
                                                            )
                                                    ))
                                                .then(
                                                    Commands.argument("symbol", StringArgument.word())
                                                        .suggests(SYMBOL_SUGGESTIONS)
                                                        .then(
                                                            ((RequiredArgumentBuilder)Commands.argument("delta", IntegerArgument.integer(-100, 100))
                                                                    .executes(
                                                                        ctx -> executeAdd(
                                                                            ctx,
                                                                            StringArgument.getString(ctx, "symbol"),
                                                                            IntegerArgument.getInteger(ctx, "delta"),
                                                                            List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                                                                        )
                                                                    ))
                                                                .then(
                                                                    Commands.argument("targets", EntityArgument.players())
                                                                        .executes(
                                                                            ctx -> executeAdd(
                                                                                ctx,
                                                                                StringArgument.getString(ctx, "symbol"),
                                                                                IntegerArgument.getInteger(ctx, "delta"),
                                                                                EntityArgument.getPlayers(ctx, "targets")
                                                                            )
                                                                        )
                                                                )
                                                        )
                                                )
                                        ))
                                    .then(
                                        ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("level").requires(requiresOp))
                                                .then(
                                                    Commands.literal("*")
                                                        .then(
                                                            ((RequiredArgumentBuilder)Commands.argument(
                                                                        "stage", IntegerArgument.integer(0, MasteryProgress.MAX_STAGE)
                                                                    )
                                                                    .executes(
                                                                        ctx -> executeStage(
                                                                            ctx,
                                                                            "*",
                                                                            IntegerArgument.getInteger(ctx, "stage"),
                                                                            List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                                                                        )
                                                                    ))
                                                                .then(
                                                                    Commands.argument("targets", EntityArgument.players())
                                                                        .executes(
                                                                            ctx -> executeStage(
                                                                                ctx,
                                                                                "*",
                                                                                IntegerArgument.getInteger(ctx, "stage"),
                                                                                EntityArgument.getPlayers(ctx, "targets")
                                                                            )
                                                                        )
                                                                )
                                                        )
                                                ))
                                            .then(
                                                Commands.argument("symbol", StringArgument.word())
                                                    .suggests(SYMBOL_SUGGESTIONS)
                                                    .then(
                                                        ((RequiredArgumentBuilder)Commands.argument(
                                                                    "stage", IntegerArgument.integer(0, MasteryProgress.MAX_STAGE)
                                                                )
                                                                .executes(
                                                                    ctx -> executeStage(
                                                                        ctx,
                                                                        StringArgument.getString(ctx, "symbol"),
                                                                        IntegerArgument.getInteger(ctx, "stage"),
                                                                        List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                                                                    )
                                                                ))
                                                            .then(
                                                                Commands.argument("targets", EntityArgument.players())
                                                                    .executes(
                                                                        ctx -> executeStage(
                                                                            ctx,
                                                                            StringArgument.getString(ctx, "symbol"),
                                                                            IntegerArgument.getInteger(ctx, "stage"),
                                                                            EntityArgument.getPlayers(ctx, "targets")
                                                                        )
                                                                    )
                                                            )
                                                    )
                                            )
                                    ))
                                .then(
                                    ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("reset").requires(requiresOp))
                                            .then(
                                                ((LiteralArgumentBuilder)Commands.literal("*")
                                                        .executes(
                                                            ctx -> executeReset(ctx, "*", List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException()))
                                                        ))
                                                    .then(
                                                        Commands.argument("targets", EntityArgument.players())
                                                            .executes(ctx -> executeReset(ctx, "*", EntityArgument.getPlayers(ctx, "targets")))
                                                    )
                                            ))
                                        .then(
                                            ((RequiredArgumentBuilder)Commands.argument("symbol", StringArgument.word())
                                                    .suggests(SYMBOL_SUGGESTIONS)
                                                    .executes(
                                                        ctx -> executeReset(
                                                            ctx,
                                                            StringArgument.getString(ctx, "symbol"),
                                                            List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                                                        )
                                                    ))
                                                .then(
                                                    Commands.argument("targets", EntityArgument.players())
                                                        .executes(
                                                            ctx -> executeReset(
                                                                ctx, StringArgument.getString(ctx, "symbol"), EntityArgument.getPlayers(ctx, "targets")
                                                            )
                                                        )
                                                )
                                        )
                                ))
                            .then(perfectNode().requires(requiresOp)))
                        .then(knowledgeNode("discover", true).requires(requiresOp)))
                    .then(knowledgeNode("forget", false).requires(requiresOp)))
                .then(
                    ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("get")
                                .executes(ctx -> executeGet(ctx, "*", ((CommandSourceStack)ctx.getSource()).getPlayerOrException())))
                            .then(
                                ((LiteralArgumentBuilder)Commands.literal("*")
                                        .executes(ctx -> executeGet(ctx, "*", ((CommandSourceStack)ctx.getSource()).getPlayerOrException())))
                                    .then(
                                        Commands.argument("target", EntityArgument.player())
                                            .executes(ctx -> executeGet(ctx, "*", EntityArgument.getPlayer(ctx, "target")))
                                    )
                            ))
                        .then(
                            ((RequiredArgumentBuilder)Commands.argument("symbol", StringArgument.word())
                                    .suggests(SYMBOL_SUGGESTIONS)
                                    .executes(
                                        ctx -> executeGet(
                                            ctx, StringArgument.getString(ctx, "symbol"), ((CommandSourceStack)ctx.getSource()).getPlayerOrException()
                                        )
                                    ))
                                .then(
                                    Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> executeGet(ctx, StringArgument.getString(ctx, "symbol"), EntityArgument.getPlayer(ctx, "target")))
                                )
                        )
                ))
            .then(
                ((LiteralArgumentBuilder)Commands.literal("list").executes(ctx -> executeList(ctx, null)))
                    .then(
                        Commands.argument("category", StringArgument.word())
                            .suggests(CATEGORY_SUGGESTIONS)
                            .executes(ctx -> executeList(ctx, StringArgument.getString(ctx, "category")))
                    )
            );
    }

    private static LiteralArgumentBuilder<CommandSourceStack> perfectNode() {
        return (LiteralArgumentBuilder<CommandSourceStack>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("perfect")
                    .executes(ctx -> executePerfect(ctx, "*", List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException()))))
                .then(
                    ((LiteralArgumentBuilder)Commands.literal("*")
                            .executes(ctx -> executePerfect(ctx, "*", List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException()))))
                        .then(
                            Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> executePerfect(ctx, "*", EntityArgument.getPlayers(ctx, "targets")))
                        )
                ))
            .then(
                ((RequiredArgumentBuilder)Commands.argument("symbol", StringArgument.word())
                        .suggests(SYMBOL_SUGGESTIONS)
                        .executes(
                            ctx -> executePerfect(
                                ctx, StringArgument.getString(ctx, "symbol"), List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                            )
                        ))
                    .then(
                        Commands.argument("targets", EntityArgument.players())
                            .executes(ctx -> executePerfect(ctx, StringArgument.getString(ctx, "symbol"), EntityArgument.getPlayers(ctx, "targets")))
                    )
            );
    }

    private static int executePerfect(CommandContext<CommandSourceStack> ctx, String rawSymbol, Collection<ServerPlayer> targets) {
        String symbolId = rawSymbol.toLowerCase(Locale.ROOT);
        boolean all = "*".equals(rawSymbol);
        if (!all && !SymbolCatalog.contains(symbolId)) {
            ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_symbol", rawSymbol));
            return 0;
        }

        List<String> ids = all ? SymbolCatalog.allIds() : List.of(symbolId);

        for (ServerPlayer player : targets) {
            PlayerMasteryData data = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).copy();
            ids.forEach(data.progress()::perfect);
            player.setData(ModAttachments.PLAYER_MASTERY, data);
            InkNetwork.syncMasteryToPlayer(player);
        }

        ((CommandSourceStack)ctx.getSource())
            .sendSuccess(() -> Component.translatable("command.witch_atelier.mastery.perfect", ids.size(), targets.size()).withStyle(ChatFormatting.GOLD), true);
        return targets.size();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> knowledgeNode(String name, boolean learn) {
        return (LiteralArgumentBuilder<CommandSourceStack>)((LiteralArgumentBuilder)Commands.literal(name)
                .then(
                    ((LiteralArgumentBuilder)Commands.literal("*")
                            .executes(ctx -> executeKnowledge(ctx, "*", learn, List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException()))))
                        .then(
                            Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> executeKnowledge(ctx, "*", learn, EntityArgument.getPlayers(ctx, "targets")))
                        )
                ))
            .then(
                ((RequiredArgumentBuilder)Commands.argument("symbol", StringArgument.word())
                        .suggests(SYMBOL_SUGGESTIONS)
                        .executes(
                            ctx -> executeKnowledge(
                                ctx, StringArgument.getString(ctx, "symbol"), learn, List.of(((CommandSourceStack)ctx.getSource()).getPlayerOrException())
                            )
                        ))
                    .then(
                        Commands.argument("targets", EntityArgument.players())
                            .executes(ctx -> executeKnowledge(ctx, StringArgument.getString(ctx, "symbol"), learn, EntityArgument.getPlayers(ctx, "targets")))
                    )
            );
    }

    private static int executeKnowledge(CommandContext<CommandSourceStack> ctx, String rawSymbol, boolean learn, Collection<ServerPlayer> targets) {
        String symbolId = rawSymbol.toLowerCase(Locale.ROOT);
        boolean all = "*".equals(rawSymbol);
        if (!all && !SymbolCatalog.contains(symbolId)) {
            ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_symbol", rawSymbol));
            return 0;
        }

        List<String> ids = all ? SymbolCatalog.allIds() : List.of(symbolId);

        for (ServerPlayer player : targets) {
            PlayerMasteryData data = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).copy();

            for (String id : ids) {
                if (learn) {
                    data.discover(id);
                } else {
                    data.forget(id);
                }
            }

            player.setData(ModAttachments.PLAYER_MASTERY, data);
            InkNetwork.syncMasteryToPlayer(player);
        }

        ((CommandSourceStack)ctx.getSource())
            .sendSuccess(
                () -> Component.translatable(
                        learn ? "command.witch_atelier.mastery.discover" : "command.witch_atelier.mastery.forget", ids.size(), targets.size()
                    )
                    .withStyle(ChatFormatting.GOLD),
                true
            );
        return targets.size();
    }

    private static int executeSet(CommandContext<CommandSourceStack> ctx, String rawSymbol, int percent, Collection<ServerPlayer> targets) {
        boolean all = "*".equals(rawSymbol);
        String symbolId = rawSymbol.toLowerCase(Locale.ROOT);
        if (!all && !SymbolCatalog.contains(symbolId)) {
            ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_symbol", rawSymbol));
            return 0;
        }

        int clamped = Math.max(0, Math.min(100, percent));

        for (ServerPlayer player : targets) {
            PlayerMasteryData data = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).copy();
            if (all) {
                data.progress().setAllPercent(clamped);
            } else {
                data.progress().setPercent(symbolId, clamped);
            }

            player.setData(ModAttachments.PLAYER_MASTERY, data);
            InkNetwork.syncMasteryToPlayer(player);
        }

        if (all) {
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable("command.witch_atelier.mastery.set_all", SymbolCatalog.size(), clamped, targets.size())
                        .withStyle(ChatFormatting.GOLD),
                    true
                );
        } else {
            String display = SymbolCatalog.find(symbolId).map(SymbolCatalog.Entry::displayName).orElse(symbolId);
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable("command.witch_atelier.mastery.set_one", display, symbolId, clamped, targets.size())
                        .withStyle(ChatFormatting.AQUA),
                    true
                );
        }

        return targets.size();
    }

    private static int executeAdd(CommandContext<CommandSourceStack> ctx, String rawSymbol, int delta, Collection<ServerPlayer> targets) {
        boolean all = "*".equals(rawSymbol);
        String symbolId = rawSymbol.toLowerCase(Locale.ROOT);
        if (!all && !SymbolCatalog.contains(symbolId)) {
            ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_symbol", rawSymbol));
            return 0;
        }

        for (ServerPlayer player : targets) {
            PlayerMasteryData data = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).copy();
            if (all) {
                data.progress().addAllPercent(delta);
            } else {
                data.progress().addPercent(symbolId, delta);
            }

            player.setData(ModAttachments.PLAYER_MASTERY, data);
            InkNetwork.syncMasteryToPlayer(player);
        }

        String signed = delta >= 0 ? "+" + delta : Integer.toString(delta);
        if (all) {
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable("command.witch_atelier.mastery.add_all", signed, SymbolCatalog.size(), targets.size())
                        .withStyle(ChatFormatting.GOLD),
                    true
                );
        } else {
            String display = SymbolCatalog.find(symbolId).map(SymbolCatalog.Entry::displayName).orElse(symbolId);
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable("command.witch_atelier.mastery.add_one", signed, display, symbolId, targets.size())
                        .withStyle(ChatFormatting.AQUA),
                    true
                );
        }

        return targets.size();
    }

    private static int executeStage(CommandContext<CommandSourceStack> ctx, String rawSymbol, int stage, Collection<ServerPlayer> targets) {
        boolean all = "*".equals(rawSymbol);
        String symbolId = rawSymbol.toLowerCase(Locale.ROOT);
        if (!all && !SymbolCatalog.contains(symbolId)) {
            ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_symbol", rawSymbol));
            return 0;
        }

        int clampedStage = Math.max(0, Math.min(MasteryProgress.MAX_STAGE, stage));
        int pct = MasteryProgress.STAGE_CURVE[clampedStage];

        for (ServerPlayer player : targets) {
            PlayerMasteryData data = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).copy();
            if (all) {
                data.progress().setAllStage(clampedStage);
            } else {
                data.progress().setStage(symbolId, clampedStage);
            }

            player.setData(ModAttachments.PLAYER_MASTERY, data);
            InkNetwork.syncMasteryToPlayer(player);
        }

        if (all) {
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable(
                            "command.witch_atelier.mastery.stage_all", clampedStage, MasteryProgress.MAX_STAGE, pct, SymbolCatalog.size(), targets.size()
                        )
                        .withStyle(ChatFormatting.GOLD),
                    true
                );
        } else {
            String display = SymbolCatalog.find(symbolId).map(SymbolCatalog.Entry::displayName).orElse(symbolId);
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable(
                            "command.witch_atelier.mastery.stage_one", display, symbolId, clampedStage, MasteryProgress.MAX_STAGE, pct, targets.size()
                        )
                        .withStyle(ChatFormatting.AQUA),
                    true
                );
        }

        return targets.size();
    }

    private static int executeReset(CommandContext<CommandSourceStack> ctx, String rawSymbol, Collection<ServerPlayer> targets) {
        boolean all = "*".equals(rawSymbol);
        String symbolId = rawSymbol.toLowerCase(Locale.ROOT);
        if (!all && !SymbolCatalog.contains(symbolId)) {
            ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_symbol", rawSymbol));
            return 0;
        }

        for (ServerPlayer player : targets) {
            PlayerMasteryData data = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).copy();
            if (all) {
                data.progress().resetAll();
            } else {
                data.progress().reset(symbolId);
            }

            player.setData(ModAttachments.PLAYER_MASTERY, data);
            InkNetwork.syncMasteryToPlayer(player);
        }

        if (all) {
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(() -> Component.translatable("command.witch_atelier.mastery.reset_all", targets.size()).withStyle(ChatFormatting.YELLOW), true);
        } else {
            String display = SymbolCatalog.find(symbolId).map(SymbolCatalog.Entry::displayName).orElse(symbolId);
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable("command.witch_atelier.mastery.reset_one", display, symbolId, targets.size()).withStyle(ChatFormatting.YELLOW),
                    true
                );
        }

        return targets.size();
    }

    private static int executeGet(CommandContext<CommandSourceStack> ctx, String rawSymbol, ServerPlayer target) {
        MasteryProgress progress = ((PlayerMasteryData)target.getData(ModAttachments.PLAYER_MASTERY)).progress();
        if ("*".equals(rawSymbol)) {
            int mastered = progress.masteredCount();
            int learned = progress.learnedCount();
            int total = SymbolCatalog.size();
            int avg = (int)Math.round(progress.averagePercentAll());
            ((CommandSourceStack)ctx.getSource())
                .sendSuccess(
                    () -> Component.translatable("command.witch_atelier.mastery.get_all", target.getName().getString(), mastered, total, learned, avg)
                        .withStyle(ChatFormatting.GOLD),
                    false
                );
            return mastered;
        } else {
            String symbolId = rawSymbol.toLowerCase(Locale.ROOT);
            if (!SymbolCatalog.contains(symbolId)) {
                ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_symbol", rawSymbol));
                return 0;
            } else {
                int pct = progress.getPercent(symbolId);
                int stage = progress.getStage(symbolId);
                boolean unlocked = progress.isMastered(symbolId);
                String display = SymbolCatalog.find(symbolId).map(SymbolCatalog.Entry::displayName).orElse(symbolId);
                ((CommandSourceStack)ctx.getSource())
                    .sendSuccess(
                        () -> Component.translatable(
                                unlocked ? "command.witch_atelier.mastery.get_one_mastered" : "command.witch_atelier.mastery.get_one",
                                target.getName().getString(),
                                display,
                                symbolId,
                                pct,
                                stage,
                                MasteryProgress.MAX_STAGE
                            )
                            .withStyle(unlocked ? ChatFormatting.GOLD : ChatFormatting.AQUA),
                        false
                    );
                return pct;
            }
        }
    }

    private static int executeList(CommandContext<CommandSourceStack> ctx, String categoryFilter) throws CommandSyntaxException {
        SymbolCatalog.Category filter = null;
        if (categoryFilter != null && !categoryFilter.isEmpty()) {
            try {
                filter = SymbolCatalog.Category.valueOf(categoryFilter.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("command.witch_atelier.mastery.unknown_category", categoryFilter));
                return 0;
            }
        }

        SymbolCatalog.Category finalFilter = filter;
        List<SymbolCatalog.Entry> entries = finalFilter == null
            ? SymbolCatalog.all()
            : SymbolCatalog.all().stream().filter(e -> e.category() == finalFilter).toList();
        String joined = entries.stream().map(SymbolCatalog.Entry::id).collect(Collectors.joining(", "));
        String header = filter == null ? "all (" + entries.size() + ")" : filter.label() + " (" + entries.size() + ")";
        ((CommandSourceStack)ctx.getSource())
            .sendSuccess(
                () -> Component.literal("[" + header + "] ").withStyle(ChatFormatting.GOLD).append(Component.literal(joined).withStyle(ChatFormatting.GRAY)),
                false
            );
        return entries.size();
    }
}
