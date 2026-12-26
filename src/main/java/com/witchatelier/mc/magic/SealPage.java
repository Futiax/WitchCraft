package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealPattern;
import com.witchatelier.core.magic.spell.SealReader;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * A page about one whole seal, in a codex or on a loose sheet.
 *
 * @param name  given by its author, or empty
 * @param spell what the seal does, to recognize it when it is drawn again
 */
public record SealPage(String name, String spell, SealPattern pattern) {
    public static final int MAX_NAME = 32;
    private static final int MAX_SPELL = 1024;
    /** How much larger or smaller a drawing may be and still be the same seal. */
    private static final double SAME_SIZE = 1.3;

    private static final Codec<SealPattern> PATTERN_CODEC = Codec.BYTE_BUFFER.comapFlatMap(SealPage::readPattern, pattern -> ByteBuffer.wrap(pattern.encode()));

    public static final Codec<SealPage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.string(0, MAX_NAME).optionalFieldOf("name", "").forGetter(SealPage::name),
            Codec.string(0, MAX_SPELL).fieldOf("spell").forGetter(SealPage::spell),
            PATTERN_CODEC.fieldOf("pattern").forGetter(SealPage::pattern)
    ).apply(instance, SealPage::new));

    public static final StreamCodec<ByteBuf, SealPage> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_NAME), SealPage::name,
            ByteBufCodecs.stringUtf8(MAX_SPELL), SealPage::spell,
            ByteBufCodecs.byteArray(2 + 5 * SealPattern.MAX_PIXELS).map(SealPattern::decode, SealPattern::encode), SealPage::pattern,
            SealPage::new);

    private static DataResult<SealPattern> readPattern(ByteBuffer buffer) {
        byte[] bytes = new byte[buffer.remaining()];
        buffer.duplicate().get(bytes);
        try {
            return DataResult.success(SealPattern.decode(bytes));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    /** What the seals of a drawing do, largest first: {@code element shape signs}, separated by semicolons. */
    public static String spellOf(List<SealReader.Found> found) {
        String spell = found.stream().map(SealReader.Found::seal).sorted((a, b) -> Double.compare(b.side(), a.side()))
                .map(SealPage::spellOf).collect(Collectors.joining(";"));
        return spell.substring(0, Math.min(MAX_SPELL, spell.length()));
    }

    private static String spellOf(Seal seal) {
        String shape = seal.element() == null ? "none" : seal.feat() != null ? "feat." + seal.feat().name() : "form." + seal.form().name();
        return (seal.element() == null ? "none" : seal.element().symbolId()) + " " + shape.toLowerCase(Locale.ROOT) + " "
                + seal.signs().stream().map(sign -> sign.type().symbolId()).sorted().collect(Collectors.joining(","));
    }

    /** Whether a drawing is another attempt at this seal. */
    public boolean isLike(String spell, int side) {
        double ratio = side / (double) this.pattern.side();
        return this.spell.equals(spell) && ratio <= SAME_SIZE && ratio >= 1.0 / SAME_SIZE;
    }

    public Component title() {
        if (!this.name.isBlank()) {
            return Component.literal(this.name);
        }
        String[] words = this.spell.split("[ ;]");
        if (words.length < 2 || words[0].equals("none")) {
            return Component.translatable("spell.witch_atelier.unknown");
        }
        return Component.translatable("spell.witch_atelier.element." + words[0]).append(" + ").append(Component.translatable("spell.witch_atelier." + words[1]));
    }

    public SealPage named(String name) {
        return new SealPage(name.strip().substring(0, Math.min(MAX_NAME, name.strip().length())), this.spell, this.pattern);
    }
}
