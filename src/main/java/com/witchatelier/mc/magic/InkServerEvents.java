package com.witchatelier.mc.magic;

import com.witchatelier.mc.block.BeastwardTabletBlock;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;

/**
 * Server-side lifecycle hooks for chunk ink synchronization, block-break ink cleanup, and player mastery sync.
 */
public final class InkServerEvents {
    private InkServerEvents() {
    }

    public static void onChunkWatchSent(ChunkWatchEvent.Sent event) {
        InkMover.removeFloating(event.getChunk());
        InkNetwork.sendChunkInkToPlayer(event.getPlayer(), event.getChunk());
        InkNetwork.sendTracesToPlayer(event.getPlayer(), event.getChunk());
    }

    public static void onBlockBreak(BreakBlockEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos pos = event.getPos();
        if (event.getState().getBlock() instanceof BeastwardTabletBlock) {
            BeastwardTabletBlock.onBroken(serverLevel, pos);
        }
        LevelChunk chunk = serverLevel.getChunkAt(pos);
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        SealManager.disturbBlock(serverLevel, pos);
        if (data.removeAllOnBlock(pos)) {
            chunk.markUnsaved();
            for (Direction dir : Direction.values()) {
                InkNetwork.broadcastFaceUpdate(serverLevel, pos, dir, null);
            }
        }
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            InkNetwork.syncMasteryToPlayer(player);
        }
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            InkNetwork.syncMasteryToPlayer(player);
        }
    }
}
