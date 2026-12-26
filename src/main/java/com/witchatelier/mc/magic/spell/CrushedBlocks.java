package com.witchatelier.mc.magic.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jspecify.annotations.Nullable;

/** What the powder of a chunk was before a spell ground it: put back together, it takes that shape again. Saved with the chunk. */
public final class CrushedBlocks {
    private record Powder(BlockPos pos, BlockState now, BlockState before) {
        private static final Codec<Powder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Powder::pos),
                BlockState.CODEC.fieldOf("now").forGetter(Powder::now),
                BlockState.CODEC.fieldOf("before").forGetter(Powder::before)
        ).apply(instance, Powder::new));
    }

    public static final MapCodec<CrushedBlocks> MAP_CODEC = Powder.CODEC.listOf().optionalFieldOf("blocks", List.of())
            .xmap(CrushedBlocks::new, data -> List.copyOf(data.powders.values()));

    private final Map<BlockPos, Powder> powders = new LinkedHashMap<>();

    public CrushedBlocks() {
    }

    private CrushedBlocks(List<Powder> saved) {
        saved.forEach(powder -> this.powders.put(powder.pos().immutable(), powder));
    }

    /** Ground twice, it still remembers what it was at first. */
    static void remember(ServerLevel level, BlockPos pos, BlockState before, BlockState now) {
        BlockState first = before(level, pos, before);
        LevelChunk chunk = level.getChunkAt(pos);
        chunk.getData(ModAttachments.CRUSHED).powders.put(pos.immutable(), new Powder(pos.immutable(), now, first == null ? before : first));
        chunk.markUnsaved();
    }

    /** What the powder there used to be, or null if no spell made it. */
    static @Nullable BlockState before(ServerLevel level, BlockPos pos, BlockState now) {
        LevelChunk chunk = level.getChunkAt(pos);
        Powder powder = chunk.hasData(ModAttachments.CRUSHED) ? chunk.getData(ModAttachments.CRUSHED).powders.get(pos) : null;
        if (powder != null && !now.is(powder.now().getBlock())) {
            if (!ConjuredBlocks.isConjured(level, pos, now)) {
                // Fallen away, or melted
                forget(chunk, pos);
            }
            return null;
        }
        return powder == null ? null : powder.before();
    }

    private static void forget(LevelChunk chunk, BlockPos pos) {
        if (chunk.hasData(ModAttachments.CRUSHED) && chunk.getData(ModAttachments.CRUSHED).powders.remove(pos) != null) {
            chunk.markUnsaved();
        }
    }

    /** The same powder, but from elsewhere. */
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            forget(level.getChunkAt(event.getPos()), event.getPos());
        }
    }
}
