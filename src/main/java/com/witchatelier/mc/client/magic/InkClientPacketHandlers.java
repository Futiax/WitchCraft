package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Client-side packet handlers for ink layer updates and symbol mastery sync.
 * Kept in the client package so {@link InkNetwork} stays clean of {@link Minecraft} imports.
 */
public final class InkClientPacketHandlers {
    private InkClientPacketHandlers() {
    }

    public static void handleFaceUpdate(InkNetwork.FaceInkUpdatePayload payload, IPayloadContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        LevelChunk chunk = mc.level.getChunkAt(payload.pos());
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        if (payload.pixels().length < InkFaceGrid.PIXEL_COUNT) {
            data.removeFace(payload.pos(), payload.face());
        } else {
            data.setFace(
                    payload.pos(),
                    payload.face(),
                    InkFaceGrid.fromRaw(payload.pixels(), payload.precision(), payload.engraved())
            );
        }
    }

    public static void handleChunkSync(InkNetwork.ChunkInkSyncPayload payload, IPayloadContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        LevelChunk chunk = mc.level.getChunk(payload.chunkX(), payload.chunkZ());
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        Map<ChunkInkData.FaceKey, InkFaceGrid> map = new LinkedHashMap<>();
        for (InkNetwork.FaceInkUpdatePayload f : payload.faces()) {
            if (f.pixels().length >= InkFaceGrid.PIXEL_COUNT) {
                InkFaceGrid grid = InkFaceGrid.fromRaw(f.pixels(), f.precision(), f.engraved());
                if (!grid.isEmpty()) {
                    map.put(new ChunkInkData.FaceKey(f.pos().immutable(), f.face()), grid);
                }
            }
        }
        data.replaceAll(map);
    }

    public static void handleMasterySync(InkNetwork.MasterySyncPayload payload, IPayloadContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        mc.player.setData(ModAttachments.PLAYER_MASTERY, payload.data().copy());
    }
}
