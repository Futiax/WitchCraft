package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.MasteryProgress;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A seal kept in someone's codex. The hand learns it like a symbol: the more often it was drawn, the faster and the
 * more completely it is traced again.
 *
 * @param drawings how many times its owner drew it without copying it
 */
public record OwnSeal(SealPage page, int drawings) {
    public static final Codec<OwnSeal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SealPage.CODEC.fieldOf("page").forGetter(OwnSeal::page),
            Codec.INT.optionalFieldOf("drawings", 0).forGetter(OwnSeal::drawings)
    ).apply(instance, OwnSeal::new));

    public static final StreamCodec<ByteBuf, OwnSeal> STREAM_CODEC = StreamCodec.composite(
            SealPage.STREAM_CODEC, OwnSeal::page,
            ByteBufCodecs.VAR_INT, OwnSeal::drawings,
            OwnSeal::new);

    /** Most of them that fit in a codex. */
    public static final int MAX = 12;
    /** Before the number of the seal, where the id of a symbol is expected. */
    private static final String PREFIX = "own/";

    public static String id(int index) {
        return PREFIX + index;
    }

    /** @return -1 if it is not one of them */
    public static int index(String id) {
        try {
            return id.startsWith(PREFIX) ? Integer.parseUnsignedInt(id, PREFIX.length(), id.length(), 10) : -1;
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return -1;
        }
    }

    public double traceSpeed() {
        return MasteryProgress.speedAfter(this.drawings);
    }

    public double traceCompleteness() {
        return MasteryProgress.completenessAfter(this.drawings);
    }

    public int tracedPixels() {
        return (int) Math.round(this.page.pattern().path().size() * traceCompleteness());
    }
}
