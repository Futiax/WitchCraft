package com.witchatelier.mc.magic.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import org.jspecify.annotations.Nullable;

/**
 * Blocks of a chunk that only exist through a spell, with what they replaced. Saved with the chunk: if the game stops
 * without warning, what no spell holds any more is taken back. Nothing can be made of them, and nothing moves them.
 */
public final class ConjuredBlocks {
    private record Change(BlockPos pos, BlockState made, BlockState before) {
        private static final Codec<Change> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Change::pos),
                BlockState.CODEC.fieldOf("made").forGetter(Change::made),
                BlockState.CODEC.fieldOf("before").forGetter(Change::before)
        ).apply(instance, Change::new));

        private boolean isThere(BlockState now) {
            return now.is(this.made.getBlock()) || this.made.isAir() && now.is(Blocks.WATER) || this.made.is(Blocks.ICE) && now.is(Blocks.WATER);
        }
    }

    public static final MapCodec<ConjuredBlocks> MAP_CODEC = Change.CODEC.listOf().optionalFieldOf("blocks", List.of())
            .xmap(ConjuredBlocks::new, data -> List.copyOf(data.changes.values()));

    /** Left behind by spells that never ended, to be taken back at the next tick. */
    private static final Map<ServerLevel, List<BlockPos>> ORPHANS = new HashMap<>();

    private final Map<BlockPos, Change> changes = new LinkedHashMap<>();

    public ConjuredBlocks() {
    }

    private ConjuredBlocks(List<Change> saved) {
        saved.forEach(change -> this.changes.put(change.pos().immutable(), change));
    }

    static void remember(ServerLevel level, BlockPos pos, BlockState made, BlockState before) {
        LevelChunk chunk = level.getChunkAt(pos);
        chunk.getData(ModAttachments.CONJURED).changes.put(pos.immutable(), new Change(pos.immutable(), made, before));
        chunk.markUnsaved();
    }

    static void forget(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (chunk.hasData(ModAttachments.CONJURED) && chunk.getData(ModAttachments.CONJURED).changes.remove(pos) != null) {
            chunk.markUnsaved();
        }
    }

    private static @Nullable Change at(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        return chunk.hasData(ModAttachments.CONJURED) ? chunk.getData(ModAttachments.CONJURED).changes.get(pos) : null;
    }

    /** Whether a block that is, or was just, there is the work of a spell. */
    static boolean isConjured(ServerLevel level, BlockPos pos, BlockState state) {
        Change change = at(level, pos);
        return change != null && !change.made().isAir() && state.is(change.made().getBlock());
    }

    /** Puts back what was there, unless something else took its place. */
    static void takeBack(ServerLevel level, BlockPos pos, BlockState made, BlockState before) {
        if (new Change(pos, made, before).isThere(level.getBlockState(pos))) {
            level.setBlockAndUpdate(pos, before);
        }
        forget(level, pos);
    }

    // ------------------------------------------------------------------ what happens to them

    public static void onBlockDrops(BlockDropsEvent event) {
        if (isConjured(event.getLevel(), event.getPos(), event.getState())) {
            event.getDrops().clear();
            event.setDroppedExperience(0);
        }
    }

    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            event.getAffectedBlocks().removeIf(pos -> {
                boolean conjured = isConjured(level, pos, level.getBlockState(pos));
                if (conjured) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                return conjured;
            });
        }
    }

    public static void onPistonPre(PistonEvent.Pre event) {
        PistonStructureResolver structure = event.getStructureHelper();
        if (event.getLevel() instanceof ServerLevel level && structure != null && structure.resolve()
                && Stream.concat(structure.getToPush().stream(), structure.getToDestroy().stream()).anyMatch(pos -> isConjured(level, pos, level.getBlockState(pos)))) {
            event.setCanceled(true);
        }
    }

    /** From now on that place belongs to whoever built there. */
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && at(level, event.getPos()) != null) {
            forget(level, event.getPos());
            SealManager.everySeal(level).forEach(seal -> seal.forget(event.getPos()));
        }
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk().hasData(ModAttachments.CONJURED)) {
            List<BlockPos> left = event.getChunk().getData(ModAttachments.CONJURED).changes.keySet().stream()
                    .filter(pos -> SealManager.everySeal(level).noneMatch(seal -> seal.holds(pos))).toList();
            if (!left.isEmpty()) {
                ORPHANS.computeIfAbsent(level, k -> new ArrayList<>()).addAll(left);
            }
        }
    }

    static void takeOrphansBack(ServerLevel level) {
        List<BlockPos> left = ORPHANS.remove(level);
        if (left == null) {
            return;
        }
        // The last ones made may stand on the first
        for (BlockPos pos : left.reversed()) {
            Change change = at(level, pos);
            if (change != null) {
                takeBack(level, pos, change.made(), change.before());
            }
        }
    }

    static void clear() {
        ORPHANS.clear();
    }
}
