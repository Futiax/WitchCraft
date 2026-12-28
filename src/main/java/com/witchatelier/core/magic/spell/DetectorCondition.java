package com.witchatelier.core.magic.spell;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * What a spell detector waits for, in conjunctive normal form: every line must hold, and a line holds if any of its choices does.
 * Written {@code fire | water & !crushes}: fire or water, and no crushing. Signals are {@link #ANY}, elements and {@link SpellEffect}s.
 *
 * @param lines none for any spell at all
 */
public record DetectorCondition(List<List<Choice>> lines) {
    public static final int MOST_LINES = 5;
    public static final int MOST_CHOICES = 4;
    /** A spell, whatever it is. */
    public static final String ANY = "any";
    public static final DetectorCondition NONE = new DetectorCondition(List.of());

    /** Everything that can be asked for, elements first. */
    public static final List<String> ELEMENTS = Stream.concat(Stream.of(ANY), Arrays.stream(SpellElement.values()).map(SpellElement::symbolId)).toList();
    public static final List<String> EFFECTS = Arrays.stream(SpellEffect.values()).map(SpellEffect::id).toList();

    /** @param not whether the signal must be missing */
    public record Choice(String signal, boolean not) {
        public boolean holds(Predicate<String> felt) {
            return felt.test(this.signal) != this.not;
        }

        @Override
        public String toString() {
            return (this.not ? "!" : "") + this.signal;
        }
    }

    public DetectorCondition {
        lines = lines.stream().filter(line -> !line.isEmpty()).map(List::copyOf).toList();
    }

    public boolean holds(Predicate<String> felt) {
        return this.lines.isEmpty() ? felt.test(ANY) : this.lines.stream().allMatch(line -> line.stream().anyMatch(choice -> choice.holds(felt)));
    }

    /** Null if something in it means nothing, or if it is too long. */
    public static @Nullable DetectorCondition parse(String text) {
        if (text.isBlank()) {
            return NONE;
        }
        List<List<Choice>> lines = new ArrayList<>();
        for (String line : text.split("&", -1)) {
            List<Choice> choices = new ArrayList<>();
            for (String word : line.split("\\|", -1)) {
                boolean not = word.trim().startsWith("!");
                String signal = not ? word.trim().substring(1).trim() : word.trim();
                if (!ELEMENTS.contains(signal) && !EFFECTS.contains(signal)) {
                    return null;
                }
                choices.add(new Choice(signal, not));
            }
            if (choices.size() > MOST_CHOICES) {
                return null;
            }
            lines.add(choices);
        }
        return lines.size() > MOST_LINES ? null : new DetectorCondition(lines);
    }

    @Override
    public String toString() {
        return this.lines.stream().map(line -> line.stream().map(Choice::toString).collect(Collectors.joining(" | "))).collect(Collectors.joining(" & "));
    }
}
