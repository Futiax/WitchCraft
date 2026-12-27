package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.spell.TraceKind;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/** The marks that spells left on the blocks of a chunk. The blocks themselves are unchanged. */
public final class GroundTraces {
    /**
     * @param faces which faces show it, one bit each
     * @param way   where flattened grass leans
     * @param on    a trace goes away with the block it is on
     */
    public record Trace(BlockPos pos, TraceKind kind, int strength, int faces, Direction way, Block on) {
        static final Codec<Trace> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Trace::pos),
                Codec.intRange(0, TraceKind.values().length - 1).xmap(k -> TraceKind.values()[k], TraceKind::ordinal).fieldOf("kind").forGetter(Trace::kind),
                Codec.intRange(0, TraceKind.STRONGEST).fieldOf("strength").forGetter(Trace::strength),
                Codec.INT.fieldOf("faces").forGetter(Trace::faces),
                Direction.CODEC.fieldOf("way").forGetter(Trace::way),
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("on").forGetter(Trace::on)).apply(i, Trace::new));

        public Trace withStrength(int now) {
            return new Trace(this.pos, this.kind, now, this.faces, this.way, this.on);
        }

        public boolean shows(Direction face) {
            return (this.faces & 1 << face.ordinal()) != 0;
        }
    }

    public static final MapCodec<GroundTraces> MAP_CODEC = Trace.CODEC.listOf().optionalFieldOf("traces", List.of())
            .xmap(GroundTraces::new, data -> List.copyOf(data.traces.values()));

    private final Map<BlockPos, Trace> traces = new LinkedHashMap<>();

    public GroundTraces() {
    }

    private GroundTraces(List<Trace> saved) {
        saved.forEach(this::put);
    }

    public @Nullable Trace at(BlockPos pos) {
        return this.traces.get(pos);
    }

    /** With a strength of 0, it is gone. */
    public void put(Trace trace) {
        if (trace.strength() <= 0) {
            this.traces.remove(trace.pos());
        } else {
            this.traces.put(trace.pos(), trace);
        }
    }

    public Map<BlockPos, Trace> all() {
        return Collections.unmodifiableMap(this.traces);
    }

    public void clear() {
        this.traces.clear();
    }
}
