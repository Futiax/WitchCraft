package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Climate;
import com.witchatelier.core.magic.spell.TraceKind;
import com.witchatelier.mc.magic.GroundTraces;
import com.witchatelier.mc.magic.GroundTraces.Trace;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.registry.ModAttachments;
import com.witchatelier.mc.registry.ModGameRules;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.jspecify.annotations.Nullable;

/** Leaves marks where spells hit, tells the clients, and lets them fade. */
public final class Traces {
    /** A chunk is looked at once in that time, and what changed is sent at once. */
    private static final int FADE_INTERVAL = 100;
    private static final int SEND_INTERVAL = 10;
    private static final int MOST_PER_CHUNK = 1500;
    /** Narrower things, such as torches or fences, have no room for a mark. */
    private static final double WIDE_ENOUGH = 0.8;

    private static final Map<ServerLevel, Set<ChunkPos>> MARKED = new HashMap<>();
    private static final Map<ServerLevel, Map<ChunkPos, Map<BlockPos, Trace>>> CHANGED = new HashMap<>();

    private Traces() {
    }

    static boolean areOn(ServerLevel level) {
        return level.getGameRules().get(ModGameRules.SPELL_TRACES.get());
    }

    /**
     * Makes a mark a little stronger, up to what the spell can do there.
     *
     * @param faces which sides the spell came from, one bit each
     */
    static void mark(ServerLevel level, BlockPos pos, TraceKind kind, int most, int faces, Vec3 way) {
        if (kind.onlyOnTop()) {
            faces &= 1 << Direction.UP.ordinal();
        }
        for (Direction side : Direction.values()) {
            // Ink is fireproof, and nothing hides it
            if ((faces & 1 << side.ordinal()) != 0 && SealManager.isInked(level, pos, side)) {
                faces &= ~(1 << side.ordinal());
            }
        }
        BlockState state = level.getBlockState(pos);
        if (faces == 0 || !holds(level, pos, state, kind)) {
            return;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        GroundTraces traces = chunk.getData(ModAttachments.TRACES);
        Trace old = traces.at(pos);
        boolean same = old != null && old.on() == state.getBlock() && old.kind() == kind;
        if (old == null && traces.all().size() >= MOST_PER_CHUNK) {
            return;
        }
        Direction leans = Direction.getApproximateNearest(way.x, 0.0, way.z);
        int strength = same ? Math.max(old.strength(), Math.min(most, old.strength() + 1)) : 1;
        Trace trace = new Trace(pos.immutable(), kind, strength, same ? old.faces() | faces : faces, leans.getAxis().isHorizontal() ? leans : Direction.NORTH, state.getBlock());
        if (!trace.equals(old)) {
            put(level, chunk, trace);
        }
    }

    private static boolean holds(ServerLevel level, BlockPos pos, BlockState state, TraceKind kind) {
        // Ender chests fear nothing
        if (state.is(Blocks.ENDER_CHEST) || kind == TraceKind.FROSTED && state.is(BlockTags.SNOW) || kind == TraceKind.FLATTENED && !state.is(Blocks.GRASS_BLOCK)
                || state.getCollisionShape(level, pos).isEmpty() || ConjuredBlocks.isConjured(level, pos, state)) {
            return false;
        }
        return box(state.getShape(level, pos)) != null;
    }

    /** The box that marks are laid on, or null for shapes that are too complex or too thin. */
    public static @Nullable AABB box(VoxelShape shape) {
        List<AABB> boxes = shape.toAabbs();
        if (boxes.size() != 1) {
            return null;
        }
        AABB box = boxes.getFirst();
        return box.getXsize() >= WIDE_ENOUGH && box.getZsize() >= WIDE_ENOUGH ? box : null;
    }

    private static void put(ServerLevel level, LevelChunk chunk, Trace trace) {
        chunk.getData(ModAttachments.TRACES).put(trace);
        chunk.markUnsaved();
        MARKED.computeIfAbsent(level, k -> new HashSet<>()).add(chunk.getPos());
        CHANGED.computeIfAbsent(level, k -> new HashMap<>()).computeIfAbsent(chunk.getPos(), k -> new LinkedHashMap<>()).put(trace.pos(), trace);
    }

    static void tick(ServerLevel level) {
        long time = level.getGameTime();
        for (ChunkPos at : List.copyOf(MARKED.getOrDefault(level, Set.of()))) {
            if (Math.floorMod(time + at.hashCode(), FADE_INTERVAL) == 0) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(at.x(), at.z());
                if (chunk != null) {
                    fade(level, chunk);
                }
                if (chunk == null || chunk.getData(ModAttachments.TRACES).all().isEmpty()) {
                    MARKED.get(level).remove(at);
                }
            }
        }
        if (time % SEND_INTERVAL == 0) {
            Map<ChunkPos, Map<BlockPos, Trace>> changed = CHANGED.remove(level);
            if (changed != null) {
                changed.forEach((at, traces) -> InkNetwork.broadcastTraces(level, at, traces.values()));
            }
        }
    }

    public static void forget(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        Trace trace = chunk.hasData(ModAttachments.TRACES) ? chunk.getData(ModAttachments.TRACES).at(pos) : null;
        if (trace != null) {
            put(level, chunk, trace.withStrength(0));
        }
    }

    static void fade(ServerLevel level, LevelChunk chunk) {
        Collection<Trace> traces = new ArrayList<>(chunk.getData(ModAttachments.TRACES).all().values());
        if (traces.isEmpty()) {
            return;
        }
        boolean on = areOn(level);
        Climate climate = LocalClimate.at(level, traces.iterator().next().pos().above());
        for (Trace trace : traces) {
            BlockState state = level.getBlockState(trace.pos());
            if (!on || !state.is(trace.on())) {
                put(level, chunk, trace.withStrength(0));
            } else if (trace.kind() == TraceKind.PUDDLE && climate.temperature() < 0) {
                put(level, chunk, new Trace(trace.pos(), TraceKind.FROSTED, trace.strength(), trace.faces(), trace.way(), trace.on()));
            } else if (level.getRandom().nextDouble() < trace.kind().fading(climate)) {
                put(level, chunk, trace.withStrength(trace.strength() - 1));
            }
        }
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk().hasData(ModAttachments.TRACES)
                && !event.getChunk().getData(ModAttachments.TRACES).all().isEmpty()) {
            // May come from another thread
            level.getServer().execute(() -> MARKED.computeIfAbsent(level, k -> new HashSet<>()).add(event.getChunk().getPos()));
        }
    }

    static void clear() {
        MARKED.clear();
        CHANGED.clear();
    }
}
