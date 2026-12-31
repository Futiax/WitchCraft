package com.witchatelier.mc.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.witchatelier.core.magic.spell.Current;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.spell.SpellDebug;
import java.util.List;
import java.util.function.ToDoubleFunction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /atelier debug <pos>} tells everything about a block, as the {@link com.witchatelier.mc.item.ObserverGoggles} do. Followed by {@code temperature}, {@code current}, {@code voltage} or {@code power}, its result is that number, in degrees,
 * amperes, volts or watts: command blocks and tests use it.
 */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public final class DebugCommand {
    private DebugCommand() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atelier").then(Commands.literal("debug")
                .requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(ctx -> tell(ctx, BlockPosArgument.getLoadedBlockPos(ctx, "pos")))
                        .then(Commands.literal("temperature").executes(ctx -> {
                            int temperature = SpellDebug.temperature(ctx.getSource().getLevel(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"));
                            return number(ctx, temperature, "temperature.only");
                        }))
                        .then(Commands.literal("current").executes(ctx -> electricity(ctx, "current", Current::amperes)))
                        .then(Commands.literal("voltage").executes(ctx -> electricity(ctx, "voltage", Current::volts)))
                        .then(Commands.literal("power").executes(ctx -> electricity(ctx, "power", Current::watts))))));
    }

    /** 0 where no lightning runs. */
    private static int electricity(CommandContext<CommandSourceStack> ctx, String what, ToDoubleFunction<Current> quantity) throws CommandSyntaxException {
        Current current = SpellDebug.current(ctx.getSource().getLevel(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"));
        return number(ctx, current == null ? 0 : (int) Math.min(Integer.MAX_VALUE, Math.round(quantity.applyAsDouble(current))), what + ".only");
    }

    private static int tell(CommandContext<CommandSourceStack> ctx, BlockPos pos) {
        List<Component> lines = SpellDebug.describe(ctx.getSource().getLevel(), pos);
        ServerPlayer player = ctx.getSource().getPlayer();
        for (Component line : lines) {
            if (player != null) {
                // Even where commands are told not to answer
                player.sendSystemMessage(line);
            } else {
                ctx.getSource().sendSuccess(() -> line, false);
            }
        }
        return lines.size();
    }

    private static int number(CommandContext<CommandSourceStack> ctx, int number, String text) {
        ctx.getSource().sendSuccess(() -> Component.translatable("command.witch_atelier.debug." + text, number), false);
        return number;
    }
}
