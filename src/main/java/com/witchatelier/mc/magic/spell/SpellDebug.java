package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Current;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SpellElement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** All that the mod knows about a block, for {@code /atelier debug}. */
public final class SpellDebug {
    private static final String TEXT = "command.witch_atelier.debug.";

    private SpellDebug() {
    }

    /** In degrees. */
    public static int temperature(ServerLevel level, BlockPos pos) {
        OptionalInt surface = surface(level, pos);
        return surface.isPresent() ? surface.getAsInt() : (int) Math.round(HeatField.of(level).read(pos, level.getGameTime()).temperature());
    }

    /** Of what does not conduct, in the flames or the frost of a spell: heat goes no further than its surface. {@link HeatField} leaves out what cannot be stood on, and what is only lukewarm. */
    private static OptionalInt surface(ServerLevel level, BlockPos pos) {
        if (Matter.of(level.getBlockState(pos)).conductsHeat() || HeatField.of(level).read(pos, level.getGameTime()).sources() > 0) {
            return OptionalInt.empty();
        }
        return running(level).filter(seal -> seal.reaches(pos)).mapToInt(seal -> seal.influence().temperature()).filter(temperature -> temperature != Influence.AMBIENT)
                .boxed().max(Comparator.comparingInt(temperature -> Math.abs(temperature - Influence.AMBIENT))).map(OptionalInt::of).orElse(OptionalInt.empty());
    }

    /** The strongest lightning that runs through a block, or null if there is none. */
    public static @Nullable Current current(ServerLevel level, BlockPos pos) {
        Matter matter = Matter.of(level.getBlockState(pos));
        return !matter.conductsElectricity() ? null : running(level).filter(seal -> seal.electrifies(pos))
                .map(seal -> Current.of(seal.influence().charge(), matter.electricResistance())).max(Comparator.comparingDouble(Current::amperes)).orElse(null);
    }

    private static Stream<ActiveSeal> running(ServerLevel level) {
        return SealManager.everySeal(level).filter(seal -> !seal.isInert() && !seal.isAsleep() && !seal.isDisturbed());
    }

    public static List<Component> describe(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(TEXT + "title", state.getBlock().getName(), pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA));
        lines.addAll(Matter.of(state).describe());
        HeatField.Reading heat = HeatField.of(level).read(pos, level.getGameTime());
        OptionalInt surface = surface(level, pos);
        lines.add(surface.isPresent() ? Component.translatable(TEXT + "temperature.surface", surface.getAsInt())
                : heat.sources() == 0 ? Component.translatable(TEXT + "temperature.ambient", Math.round(heat.temperature()))
                : Component.translatable(TEXT + "temperature", Matter.number(heat.temperature()), Matter.number(heat.settled()), heat.sources()));
        Current current = current(level, pos);
        lines.add(current == null ? Component.translatable(TEXT + "current.none")
                : Component.translatable(TEXT + "current", Matter.prefixed(current.amperes()), Matter.prefixed(current.volts()), Matter.prefixed(current.watts())));
        running(level).filter(seal -> seal.reaches(pos)).forEach(seal -> {
            SpellElement element = seal.seal().element();
            lines.add(Component.translatable(TEXT + "spell", Component.translatable("spell.witch_atelier.element." + element.symbolId()),
                    seal.influence().temperature(), Matter.number(seal.influence().charge()), Matter.number(seal.power())));
        });
        return lines;
    }
}
