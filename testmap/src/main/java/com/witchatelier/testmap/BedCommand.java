package com.witchatelier.testmap;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.witchatelier.core.magic.spell.BedShape;
import com.witchatelier.mc.magic.spell.ActiveSeal;
import com.witchatelier.mc.magic.spell.SealManager;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /atelier bed} tells how the soft beds are made, {@code /atelier bed <variable> <value>} changes it and lays those of
 * the dimension again, until the server stops. What turns out best goes to {@link BedShape#DEFAULT}.
 */
final class BedCommand {
    private static final String TEXT = "testmap.witch_atelier.bed.";

    private record Variable(double least, double most, Function<BedShape, Double> get, BiFunction<BedShape, Double, BedShape> with) {
    }

    private static final Map<String, Variable> VARIABLES = new LinkedHashMap<>();

    static {
        VARIABLES.put("width", new Variable(0.25, 10.0, BedShape::width, (b, v) -> new BedShape(v, b.columns(), b.share(), b.grains(), b.packing(), b.spread(), b.sink())));
        VARIABLES.put("columns", new Variable(0.25, 16.0, BedShape::columns, (b, v) -> new BedShape(b.width(), v, b.share(), b.grains(), b.packing(), b.spread(), b.sink())));
        VARIABLES.put("share", new Variable(0.01, 1.0, BedShape::share, (b, v) -> new BedShape(b.width(), b.columns(), v, b.grains(), b.packing(), b.spread(), b.sink())));
        VARIABLES.put("grains", new Variable(1.0, 4096.0, BedShape::grains, (b, v) -> new BedShape(b.width(), b.columns(), b.share(), v, b.packing(), b.spread(), b.sink())));
        VARIABLES.put("packing", new Variable(1.0, 8.0, BedShape::packing, (b, v) -> new BedShape(b.width(), b.columns(), b.share(), b.grains(), v, b.spread(), b.sink())));
        VARIABLES.put("spread", new Variable(0.0, 30.0, BedShape::spread, (b, v) -> new BedShape(b.width(), b.columns(), b.share(), b.grains(), b.packing(), v, b.sink())));
        VARIABLES.put("sink", new Variable(0.0, 3.0, BedShape::sink, (b, v) -> new BedShape(b.width(), b.columns(), b.share(), b.grains(), b.packing(), b.spread(), v)));
    }

    private BedCommand() {
    }

    static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> bed = Commands.literal("bed")
                .requires(Commands.<CommandSourceStack>hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER))).executes(BedCommand::tell)
                .then(Commands.literal("reset").executes(ctx -> change(ctx, BedShape.DEFAULT)));
        VARIABLES.forEach((name, variable) -> bed.then(Commands.literal(name).then(Commands.argument("value", DoubleArgument.doubleArg(variable.least(), variable.most()))
                .executes(ctx -> change(ctx, variable.with().apply(BedShape.now(), DoubleArgument.getDouble(ctx, "value")))))));
        event.getDispatcher().register(Commands.literal("atelier").then(bed));
    }

    private static int change(CommandContext<CommandSourceStack> ctx, BedShape shape) {
        BedShape.set(shape);
        SealManager.layBedsAgain(ctx.getSource().getLevel());
        return tell(ctx);
    }

    private static int tell(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        VARIABLES.forEach((name, variable) -> source.sendSuccess(() -> TestMapMod.text(TEXT + name, number(variable.get().apply(BedShape.now())),
                number(variable.get().apply(BedShape.DEFAULT))), false));
        int beds = 0;
        ServerLevel level = source.getLevel();
        for (ActiveSeal seal : SealManager.seals(level)) {
            ActiveSeal.BedPlan plan = seal.bedPlan();
            if (plan != null) {
                beds++;
                String state = plan.blocks() == plan.dome().blocks() ? "enough" : plan.blocks() == BedShape.MOST_BLOCKS ? "most" : "lacking";
                source.sendSuccess(() -> TestMapMod.text(TEXT + state, plan.blocks(), plan.dome().blocks(),
                        number(2.0 * plan.dome().radius() * plan.dome().scale(plan.blocks())), number(plan.dome().height() * plan.dome().scale(plan.blocks()))), false);
            }
        }
        if (beds == 0) {
            source.sendSuccess(() -> TestMapMod.text(TEXT + "none"), false);
        }
        return beds;
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        return text.contains(".") ? text.replaceAll("0+$", "").replaceAll("\\.$", "") : text;
    }
}
