package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * NeoForge player attachment: the symbols a player has discovered, and pure-Java {@link MasteryProgress} on them.
 * Persists across saves/deaths and syncs automatically to the client.
 */
public final class PlayerMasteryData {
    public static final MapCodec<PlayerMasteryData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                    .optionalFieldOf("symbols", Map.of())
                    .forGetter(d -> d.progress.asMap()),
            Codec.STRING.listOf()
                    .optionalFieldOf("discovered", List.of())
                    .forGetter(PlayerMasteryData::discovered),
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                    .optionalFieldOf("hand_drawings", Map.of())
                    .forGetter(d -> d.progress.handDrawingsMap()),
            OwnSeal.CODEC.listOf()
                    .optionalFieldOf("seals", List.of())
                    .forGetter(PlayerMasteryData::seals)
    ).apply(instance, PlayerMasteryData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerMasteryData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT),
            d -> new LinkedHashMap<>(d.progress.asMap()),
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
            PlayerMasteryData::discovered,
            ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT),
            d -> new LinkedHashMap<>(d.progress.handDrawingsMap()),
            OwnSeal.STREAM_CODEC.apply(ByteBufCodecs.list(OwnSeal.MAX)),
            PlayerMasteryData::seals,
            PlayerMasteryData::new
    );

    private final MasteryProgress progress;
    private final Set<String> discovered = new LinkedHashSet<>();
    private final List<OwnSeal> seals = new ArrayList<>();

    public PlayerMasteryData() {
        this.progress = new MasteryProgress();
    }

    public PlayerMasteryData(Map<String, Integer> progress, Collection<String> discovered, Map<String, Integer> handDrawings, List<OwnSeal> seals) {
        this.progress = new MasteryProgress(progress, handDrawings);
        this.discovered.addAll(discovered);
        this.seals.addAll(seals.subList(0, Math.min(OwnSeal.MAX, seals.size())));
    }

    public MasteryProgress progress() {
        return this.progress;
    }

    /** Symbols learned from tomes or commands, without the ones every player starts with. */
    public List<String> discovered() {
        return List.copyOf(this.discovered);
    }

    public boolean isKnown(String symbolId) {
        return SymbolCatalog.STARTER_IDS.contains(symbolId)
                || this.discovered.contains(symbolId)
                || this.progress.getPercent(symbolId) > 0;
    }

    /** Known symbols, in catalog order. */
    public List<SymbolCatalog.Entry> known() {
        return SymbolCatalog.all().stream().filter(entry -> isKnown(entry.id())).toList();
    }

    /** @return false if the symbol was already known */
    public boolean discover(String symbolId) {
        return !isKnown(symbolId) && this.discovered.add(symbolId);
    }

    /** Also drops the progress on that symbol. Starter symbols stay known. */
    public void forget(String symbolId) {
        this.discovered.remove(symbolId);
        this.progress.reset(symbolId);
    }

    /** Whole seals this player keeps, oldest first. */
    public List<OwnSeal> seals() {
        return List.copyOf(this.seals);
    }

    public void addSeal(OwnSeal seal) {
        this.seals.add(seal);
    }

    public void setSeal(int index, OwnSeal seal) {
        this.seals.set(index, seal);
    }

    public void removeSeal(int index) {
        this.seals.remove(index);
    }

    public PlayerMasteryData copy() {
        return new PlayerMasteryData(this.progress.asMap(), this.discovered, this.progress.handDrawingsMap(), this.seals);
    }
}
