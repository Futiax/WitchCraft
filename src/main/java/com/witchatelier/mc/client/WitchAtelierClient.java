package com.witchatelier.mc.client;

import com.witchatelier.mc.client.magic.InkClientPacketHandlers;
import com.witchatelier.mc.client.magic.SpellGlow;
import com.witchatelier.mc.client.magic.SpellRenderer;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.registry.ModBlocks;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = "witch_atelier", value = Dist.CLIENT)
public final class WitchAtelierClient {
    private WitchAtelierClient() {
    }

    @SubscribeEvent
    public static void onRegisterBlockTints(BlockTintSources event) {
        event.register(List.of(InkwellTintSource.BODY, InkwellTintSource.EDGE), new Block[]{(Block)ModBlocks.INKWELL.get()});
    }

    @SubscribeEvent
    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        SpellGlow.onRegisterPipelines(event);
    }

    @SubscribeEvent
    public static void onRegisterClientPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(InkNetwork.FaceInkUpdatePayload.TYPE, InkClientPacketHandlers::handleFaceUpdate);
        event.register(InkNetwork.ChunkInkSyncPayload.TYPE, InkClientPacketHandlers::handleChunkSync);
        event.register(InkNetwork.MasterySyncPayload.TYPE, InkClientPacketHandlers::handleMasterySync);
        event.register(InkNetwork.SpellVisualPayload.TYPE, SpellRenderer::handleVisual);
        event.register(InkNetwork.SpellEndPayload.TYPE, SpellRenderer::handleEnd);
    }
}
