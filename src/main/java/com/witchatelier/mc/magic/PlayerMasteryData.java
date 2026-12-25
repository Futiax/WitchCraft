package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class PlayerMasteryData {
    public static final MapCodec<PlayerMasteryData> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("symbols", Map.of()).forGetter(d -> d.progress.asMap()),
                Codec.STRING.listOf().optionalFieldOf("discovered", List.of()).forGetter(PlayerMasteryData::discovered),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("hand_drawings", Map.of()).forGetter(d -> d.progress.handDrawingsMap())
            )
            .apply(instance, PlayerMasteryData::new)
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerMasteryData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT),
        d -> new LinkedHashMap<>(d.progress.asMap()),
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
        PlayerMasteryData::discovered,
        ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT),
        d -> new LinkedHashMap<>(d.progress.handDrawingsMap()),
        PlayerMasteryData::new
    );
    private final MasteryProgress progress;
    private final Set<String> discovered = new LinkedHashSet<>();

    public PlayerMasteryData() {
        this.progress = new MasteryProgress();
    }

    public PlayerMasteryData(Map<String, Integer> progress, Collection<String> discovered, Map<String, Integer> handDrawings) {
        this.progress = new MasteryProgress(progress, handDrawings);
        this.discovered.addAll(discovered);
    }

    public MasteryProgress progress() {
        return this.progress;
    }

    public List<String> discovered() {
        return List.copyOf(this.discovered);
    }

    public boolean isKnown(String symbolId) {
        return SymbolCatalog.STARTER_IDS.contains(symbolId) || this.discovered.contains(symbolId) || this.progress.getPercent(symbolId) > 0;
    }

    public List<SymbolCatalog.Entry> known() {
        return SymbolCatalog.all().stream().filter(entry -> this.isKnown(entry.id())).toList();
    }

    public boolean discover(String symbolId) {
        return !this.isKnown(symbolId) && this.discovered.add(symbolId);
    }

    public void forget(String symbolId) {
        this.discovered.remove(symbolId);
        this.progress.reset(symbolId);
    }

    public PlayerMasteryData copy() {
        return new PlayerMasteryData(this.progress.asMap(), this.discovered, this.progress.handDrawingsMap());
    }
}
