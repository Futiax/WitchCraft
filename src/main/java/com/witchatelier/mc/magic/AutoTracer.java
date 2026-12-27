package com.witchatelier.mc.magic;

import net.minecraft.world.item.ItemStack;
import com.witchatelier.mc.magic.spell.JoinedFeet;
import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Symbols dropped from the codex, drawn by the player's trained hand: how fast, and how much of the symbol,
 * depends on how often they drew it themselves (see {@link MasteryProgress}).
 */
public final class AutoTracer {
    private static final int MAX_QUEUED = 8;
    private static final double MAX_DISTANCE_SQR = 100.0;
    /** Blocks around the anchor, as in Focus Mode. */
    private static final int MAX_CELLS = 4;
    static final int PIXELS_PER_INK = 4;

    private static final Map<UUID, Deque<Job>> JOBS = new HashMap<>();

    private static final class Job {
        final ServerLevel level;
        final BlockPos anchor;
        final Direction face;
        final int originU;
        final int originV;
        final List<SymbolTrace.Pixel> path;
        final double pixelsPerTick;
        final int precision;
        /** Whether it is a whole seal of the player's codex. */
        final boolean seal;
        double due;
        int next;
        int unpaid;

        Job(ServerLevel level, InkNetwork.TraceSymbolPayload request, List<SymbolTrace.Pixel> path, double pixelsPerTick, int precision, boolean seal) {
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

    private AutoTracer() {
    }

    public static void start(ServerPlayer player, InkNetwork.TraceSymbolPayload request) {
        PlayerMasteryData data = player.getData(ModAttachments.PLAYER_MASTERY);
        String symbolId = request.symbolId();
        int own = OwnSeal.index(symbolId);
        if (own >= 0) {
            if (own < data.seals().size() && canReach(player, request.anchor())) {
                OwnSeal seal = data.seals().get(own);
                // Such a drawing is only turned by quarters: anything else would blur it
                List<SymbolTrace.Pixel> path = seal.page().pattern().turned(Turn.wrap(request.angle()) / Turn.QUARTER).path();
                queue(player, new Job(player.level(), request, path.subList(0, seal.tracedPixels()), seal.traceSpeed() / 20.0, 100, true));
            }
            return;
        }
        boolean circle = SymbolTrace.CIRCLE.equals(symbolId);
        if (!circle && (!SymbolShapes.has(symbolId) || !data.isKnown(symbolId)) || !canReach(player, request.anchor())) {
            return;
        }
        MasteryProgress progress = data.progress();
        List<SymbolTrace.Pixel> path = SymbolTrace.chosen(symbolId, request.version(), request.angle());
        int drawn = circle ? path.size() : progress.tracedPixels(symbolId, path.size());
        double speed = circle ? MasteryProgress.MAX_TRACE_SPEED : progress.traceSpeed(symbolId);
        double completeness = circle ? 1.0 : progress.traceCompleteness(symbolId);
        queue(player, new Job(player.level(), request, List.copyOf(path.subList(0, drawn)), speed / 20.0, (int) Math.round(completeness * 100.0), false));
    }

    private static void queue(ServerPlayer player, Job job) {
        if (job.path.isEmpty()) {
            return;
        }
        Deque<Job> jobs = JOBS.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
        if (jobs.size() < MAX_QUEUED) {
            jobs.add(job);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Deque<Job> jobs = JOBS.get(player.getUUID());
        if (jobs == null) {
            return;
        }
        Job job = jobs.peek();
        if (job == null || !player.isAlive() || job.level != player.level() || !canReach(player, job.anchor)) {
            JOBS.remove(player.getUUID());
        } else if (!advance(player, job)) {
            // Out of ink: the symbols still waiting would not be drawn either
            JOBS.remove(player.getUUID());
            player.sendOverlayMessage(Component.translatable("hud.witch_atelier.no_ink").withStyle(ChatFormatting.RED));
        } else if (job.next >= job.path.size()) {
            jobs.remove();
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        JOBS.remove(event.getEntity().getUUID());
    }

    private static boolean canReach(ServerPlayer player, BlockPos anchor) {
        if (SoleInk.isSole(anchor)) {
            return SoleInk.drawnBy(player) != null;
        }
        return player.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) <= MAX_DISTANCE_SQR
                && (player.getMainHandItem().getItem() instanceof MagicPenItem || player.getOffhandItem().getItem() instanceof MagicPenItem);
    }

    /** Draws what is due this tick. Returns false once the ink has run out. */
    private static boolean advance(ServerPlayer player, Job job) {
        job.due += job.pixelsPerTick;
        Set<BlockPos> changed = new LinkedHashSet<>();
        boolean inked = true;
        while (job.due >= 1.0 && job.next < job.path.size()) {
            InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (!supply.hasInk()) {
                inked = false;
                break;
            }
            job.due--;
            SymbolTrace.Pixel pixel = job.path.get(job.next++);
            BlockPos pos = SoleInk.isSole(job.anchor) ? paintSole(player, job.originU + pixel.u(), job.originV + pixel.v(), supply.inkType())
                    : paint(job.level, job.anchor, job.face, job.originU + pixel.u(), job.originV + pixel.v(), supply.inkType());
            if (pos != null) {
                changed.add(pos);
                // Same price as by hand, paid as the first pixel of each group is drawn
                if (job.unpaid++ % PIXELS_PER_INK == 0) {
                    InkInventoryHelper.consumeInk(player, 1);
                }
            }
        }
        for (BlockPos pos : changed) {
            if (SoleInk.isSole(pos)) {
                continue; // the inventory sends it by itself
            }
            InkFaceGrid grid = job.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, job.face);
            grid.mergePrecision(job.precision);
            grid.setCopied(grid.isCopied() || job.seal);
            InkNetwork.broadcastFaceUpdate(job.level, pos, job.face, grid);
            SealManager.onInkChanged(job.level, pos, job.face, player);
        }
        return inked;
    }

    /** Draws everything in the same tick and for free, on blank blocks only. Returns false, drawing nothing, if there is no room. */
    public static boolean drawAtOnce(ServerPlayer player, BlockPos anchor, Direction face, int originU, int originV, List<SymbolTrace.Pixel> path) {
        return drawAtOnce(player, player.level(), anchor, face, originU, originV, path);
    }

    /** @param player who the spell belongs to, wherever they are */
    public static boolean drawAtOnce(ServerPlayer player, ServerLevel level, BlockPos anchor, Direction face, int originU, int originV, List<SymbolTrace.Pixel> path) {
        for (SymbolTrace.Pixel pixel : path) {
            BlockPos pos = blockAt(level, anchor, face, originU + pixel.u(), originV + pixel.v());
            InkFaceGrid grid = pos == null ? null : level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, face);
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
            InkFaceGrid grid = level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, face);
            grid.setCopied(true);
            InkNetwork.broadcastFaceUpdate(level, pos, face, grid);
            SealManager.onInkChanged(level, pos, face, player);
        }
        return true;
    }

    /** The block to draw on, or null. */
    private static BlockPos blockAt(ServerLevel level, BlockPos anchor, Direction face, int u, int v) {
        int cellU = Math.floorDiv(u, InkFaceGrid.RESOLUTION);
        int cellV = Math.floorDiv(v, InkFaceGrid.RESOLUTION);
        if (Math.abs(cellU) > MAX_CELLS || Math.abs(cellV) > MAX_CELLS) {
            return null;
        }
        BlockPos pos = FaceProjection.cell(anchor, face, cellU, cellV);
        return level.isLoaded(pos) && !level.getBlockState(pos).isAir() ? pos : null;
    }

    /** The part of the soles whose ink changed, or null. */
    private static BlockPos paintSole(ServerPlayer player, int u, int v, InkType ink) {
        BlockPos pos = SoleInk.ANCHOR.offset(Math.floorDiv(u, InkFaceGrid.RESOLUTION), 0, Math.floorDiv(v, InkFaceGrid.RESOLUTION));
        ItemStack boots = SoleInk.drawnBy(player);
        if (boots == null || !SoleInk.isSole(pos)) {
            return null;
        }
        JoinedFeet.part(player);
        boolean[] changed = {false};
        SoleInk.edit(boots, pos, grid -> {
            changed[0] = grid.setPixel(Math.floorMod(u, InkFaceGrid.RESOLUTION), Math.floorMod(v, InkFaceGrid.RESOLUTION), ink);
            grid.setTraced(true);
        });
        return changed[0] ? pos : null;
    }

    /** The block whose ink changed, or null. */
    private static BlockPos paint(ServerLevel level, BlockPos anchor, Direction face, int u, int v, InkType ink) {
        BlockPos pos = blockAt(level, anchor, face, u, v);
        if (pos == null) {
            return null;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        InkFaceGrid grid = chunk.getData(ModAttachments.CHUNK_INK).getOrCreateFace(pos, face);
        if (!grid.setPixel(Math.floorMod(u, InkFaceGrid.RESOLUTION), Math.floorMod(v, InkFaceGrid.RESOLUTION), ink)) {
            return null;
        }
        grid.setTraced(true);
        chunk.markUnsaved();
        return pos;
    }
}
