package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.magic.InkInventoryHelper.InkSupply;
import com.witchatelier.mc.magic.InkNetwork.TraceSymbolPayload;
import com.witchatelier.mc.magic.spell.JoinedFeet;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

public final class AutoTracer {
    private static final int MAX_QUEUED = 8;
    private static final double MAX_DISTANCE_SQR = 100.0;
    private static final int MAX_CELLS = 4;
    static final int PIXELS_PER_INK = 4;
    private static final Map<UUID, Deque<AutoTracer.Job>> JOBS = new HashMap<>();

    private AutoTracer() {
    }

    public static void start(ServerPlayer player, TraceSymbolPayload request) {
        PlayerMasteryData data = (PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY);
        String symbolId = request.symbolId();
        int own = OwnSeal.index(symbolId);
        if (own >= 0) {
            if (own < data.seals().size() && canReach(player, request.anchor())) {
                OwnSeal seal = data.seals().get(own);
                List<SymbolTrace.Pixel> path = seal.page().pattern().turned(Turn.wrap(request.angle()) / 27720).path();
                queue(player, new AutoTracer.Job(player.level(), request, path.subList(0, seal.tracedPixels()), seal.traceSpeed() / 20.0, 100, true));
            }
        } else {
            boolean circle = "circle".equals(symbolId);
            if ((circle || SymbolShapes.has(symbolId) && data.isKnown(symbolId)) && canReach(player, request.anchor())) {
                MasteryProgress progress = data.progress();
                List<SymbolTrace.Pixel> path = SymbolTrace.at(symbolId, request.version(), request.angle());
                int drawn = circle ? path.size() : progress.tracedPixels(symbolId, path.size());
                double speed = circle ? 120.0 : progress.traceSpeed(symbolId);
                double completeness = circle ? 1.0 : progress.traceCompleteness(symbolId);
                queue(
                    player,
                    new AutoTracer.Job(player.level(), request, List.copyOf(path.subList(0, drawn)), speed / 20.0, (int)Math.round(completeness * 100.0), false)
                );
            }
        }
    }

    private static void queue(ServerPlayer player, AutoTracer.Job job) {
        if (!job.path.isEmpty()) {
            Deque<AutoTracer.Job> jobs = JOBS.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
            if (jobs.size() < 8) {
                jobs.add(job);
            }
        }
    }

    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Deque<AutoTracer.Job> jobs = JOBS.get(player.getUUID());
            if (jobs != null) {
                AutoTracer.Job job = jobs.peek();
                if (job == null || !player.isAlive() || job.level != player.level() || !canReach(player, job.anchor)) {
                    JOBS.remove(player.getUUID());
                } else if (!advance(player, job)) {
                    JOBS.remove(player.getUUID());
                    player.sendOverlayMessage(Component.translatable("hud.witch_atelier.no_ink").withStyle(ChatFormatting.RED));
                } else if (job.next >= job.path.size()) {
                    jobs.remove();
                }
            }
        }
    }

    public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        JOBS.remove(event.getEntity().getUUID());
    }

    private static boolean canReach(ServerPlayer player, BlockPos anchor) {
        return SoleInk.isSole(anchor)
            ? SoleInk.drawnBy(player) != null
            : player.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) <= 100.0
                && (player.getMainHandItem().getItem() instanceof MagicPenItem || player.getOffhandItem().getItem() instanceof MagicPenItem);
    }

    private static boolean advance(ServerPlayer player, AutoTracer.Job job) {
        job.due = job.due + job.pixelsPerTick;
        Set<BlockPos> changed = new LinkedHashSet<>();
        boolean inked = true;

        while (job.due >= 1.0 && job.next < job.path.size()) {
            InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (!supply.hasInk()) {
                inked = false;
                break;
            }

            job.due--;
            SymbolTrace.Pixel pixel = job.path.get(job.next++);
            BlockPos pos = SoleInk.isSole(job.anchor)
                ? paintSole(player, job.originU + pixel.u(), job.originV + pixel.v(), supply.inkType())
                : paint(job.level, job.anchor, job.face, job.originU + pixel.u(), job.originV + pixel.v(), supply.inkType());
            if (pos != null) {
                changed.add(pos);
                if (job.unpaid++ % 4 == 0) {
                    InkInventoryHelper.consumeInk(player, 1);
                }
            }
        }

        for (BlockPos pos : changed) {
            if (!SoleInk.isSole(pos)) {
                InkFaceGrid grid = ((ChunkInkData)job.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK)).getFace(pos, job.face);
                grid.mergePrecision(job.precision);
                grid.setCopied(grid.isCopied() || job.seal);
                InkNetwork.broadcastFaceUpdate(job.level, pos, job.face, grid);
                SealManager.onInkChanged(job.level, pos, job.face, player);
            }
        }

        return inked;
    }

    public static boolean drawAtOnce(ServerPlayer player, BlockPos anchor, Direction face, int originU, int originV, List<SymbolTrace.Pixel> path) {
        ServerLevel level = player.level();

        for (SymbolTrace.Pixel pixel : path) {
            BlockPos pos = blockAt(level, anchor, face, originU + pixel.u(), originV + pixel.v());
            InkFaceGrid grid = pos == null ? null : ((ChunkInkData)level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK)).getFace(pos, face);
            if (pos == null || grid != null && !grid.isEmpty()) {
                return false;
            }
        }

        Set<BlockPos> changed = new LinkedHashSet<>();

        for (SymbolTrace.Pixel pixel : path) {
            BlockPos pos = paint(level, anchor, face, originU + pixel.u(), originV + pixel.v(), InkType.SILVERWOOD);
            if (pos != null) {
                changed.add(pos);
            }
        }

        for (BlockPos pos : changed) {
            InkFaceGrid grid = ((ChunkInkData)level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK)).getFace(pos, face);
            grid.setCopied(true);
            InkNetwork.broadcastFaceUpdate(level, pos, face, grid);
            SealManager.onInkChanged(level, pos, face, player);
        }

        return true;
    }

    private static BlockPos blockAt(ServerLevel level, BlockPos anchor, Direction face, int u, int v) {
        int cellU = Math.floorDiv(u, 32);
        int cellV = Math.floorDiv(v, 32);
        if (Math.abs(cellU) <= 4 && Math.abs(cellV) <= 4) {
            BlockPos pos = FaceProjection.cell(anchor, face, cellU, cellV);
            return level.isLoaded(pos) && !level.getBlockState(pos).isAir() ? pos : null;
        } else {
            return null;
        }
    }

    private static BlockPos paintSole(ServerPlayer player, int u, int v, InkType ink) {
        BlockPos pos = SoleInk.ANCHOR.offset(Math.floorDiv(u, 32), 0, Math.floorDiv(v, 32));
        ItemStack boots = SoleInk.drawnBy(player);
        if (boots != null && SoleInk.isSole(pos)) {
            JoinedFeet.part(player);
            boolean[] changed = new boolean[]{false};
            SoleInk.edit(boots, pos, grid -> {
                changed[0] = grid.setPixel(Math.floorMod(u, 32), Math.floorMod(v, 32), ink);
                grid.setTraced(true);
            });
            return changed[0] ? pos : null;
        } else {
            return null;
        }
    }

    private static BlockPos paint(ServerLevel level, BlockPos anchor, Direction face, int u, int v, InkType ink) {
        BlockPos pos = blockAt(level, anchor, face, u, v);
        if (pos == null) {
            return null;
        }

        LevelChunk chunk = level.getChunkAt(pos);
        InkFaceGrid grid = ((ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK)).getOrCreateFace(pos, face);
        if (!grid.setPixel(Math.floorMod(u, 32), Math.floorMod(v, 32), ink)) {
            return null;
        }

        grid.setTraced(true);
        chunk.markUnsaved();
        return pos;
    }

    private static final class Job {
        final ServerLevel level;
        final BlockPos anchor;
        final Direction face;
        final int originU;
        final int originV;
        final List<SymbolTrace.Pixel> path;
        final double pixelsPerTick;
        final int precision;
        final boolean seal;
        double due;
        int next;
        int unpaid;

        Job(ServerLevel level, TraceSymbolPayload request, List<SymbolTrace.Pixel> path, double pixelsPerTick, int precision, boolean seal) {
            this.level = level;
            this.anchor = request.anchor();
            this.face = request.face();
            this.originU = request.originU();
            this.originV = request.originV();
            this.path = path;
            this.pixelsPerTick = pixelsPerTick;
            this.precision = precision;
            this.seal = seal;
        }
    }
}
