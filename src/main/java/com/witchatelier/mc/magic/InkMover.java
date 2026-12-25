package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.mc.magic.ChunkInkData.FaceKey;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import org.jspecify.annotations.Nullable;

/** Keeps ink on its block when the block is moved, and removes it when the block is gone. */
public final class InkMover {
    private InkMover() {
    }

    /** A piston is about to move blocks; nothing has changed yet. */
    public static void onPistonMove(ServerLevel level, PistonStructureResolver structure, BlockPos piston, Direction facing, boolean extending) {
        Map<FaceKey, FaceKey> moves = new LinkedHashMap<>();
        for (BlockPos pos : structure.getToPush()) {
            for (Direction side : Direction.values()) {
                moves.put(new FaceKey(pos.immutable(), side), new FaceKey(pos.relative(structure.getPushDirection()), side));
            }
        }
        if (extending) {
            // The front of the piston is carried by its head
            moves.put(new FaceKey(piston.immutable(), facing), new FaceKey(piston.relative(facing), facing));
        }
        relocate(level, moves, structure.getToDestroy());
    }

    public static void onPistonPre(PistonEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && !event.getPistonMoveType().isExtend) {
            Direction facing = event.getDirection();
            relocate(level, Map.of(new FaceKey(event.getFaceOffsetPos().immutable(), facing), new FaceKey(event.getPos().immutable(), facing)), List.of());
        }
    }

    /** Explosions, falling sand, endermen, commands... */
    public static void onNeighborNotify(NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getState().isAir() && level.isLoaded(event.getPos())
                && !level.getChunkAt(event.getPos()).getData(ModAttachments.CHUNK_INK).isEmpty() && level.getBlockState(event.getPos()).isAir()) {
            relocate(level, Map.of(), List.of(event.getPos()));
        }
    }

    /** Ink left in the air by older versions. */
    static void removeFloating(LevelChunk chunk) {
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        for (FaceKey key : List.copyOf(data.faces().keySet())) {
            if (chunk.getBlockState(key.pos()).isAir()) {
                data.removeFace(key.pos(), key.face());
                chunk.markUnsaved();
            }
        }
    }

    private static void relocate(ServerLevel level, Map<FaceKey, FaceKey> moves, List<BlockPos> destroyed) {
        Map<FaceKey, InkFaceGrid> lifted = new LinkedHashMap<>();
        for (FaceKey from : moves.keySet()) {
            InkFaceGrid grid = inkOn(level, from);
            if (grid != null) {
                lifted.put(from, grid);
            }
        }
        List<FaceKey> lost = new ArrayList<>();
        for (BlockPos pos : destroyed) {
            for (Direction side : Direction.values()) {
                FaceKey key = new FaceKey(pos.immutable(), side);
                if (inkOn(level, key) != null) {
                    lost.add(key);
                }
            }
        }
        if (lifted.isEmpty() && lost.isEmpty()) {
            return;
        }
        Set<FaceKey> changed = new LinkedHashSet<>(lifted.keySet());
        changed.addAll(lost);
        SealManager.Disturbance disturbance = SealManager.disturb(level, changed);
        changed.forEach(key -> set(level, key, null));
        lifted.forEach((from, grid) -> {
            FaceKey to = moves.get(from);
            set(level, to, grid);
            changed.add(to);
        });
        for (FaceKey key : changed) {
            InkNetwork.broadcastFaceUpdate(level, key.pos(), key.face(), inkOn(level, key));
        }
        lifted.keySet().forEach(from -> disturbance.readAgain(moves.get(from)));
    }

    private static @Nullable InkFaceGrid inkOn(ServerLevel level, FaceKey key) {
        return level.isLoaded(key.pos()) ? level.getChunkAt(key.pos()).getData(ModAttachments.CHUNK_INK).getFace(key.pos(), key.face()) : null;
    }

    private static void set(ServerLevel level, FaceKey key, @Nullable InkFaceGrid grid) {
        LevelChunk chunk = level.getChunkAt(key.pos());
        chunk.getData(ModAttachments.CHUNK_INK).setFace(key.pos(), key.face(), grid);
        chunk.markUnsaved();
    }
}
