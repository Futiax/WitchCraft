package com.witchatelier.mc.client;

import com.witchatelier.mc.client.magic.TraceRenderer;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.client.entity.MageAttireModel;
import com.witchatelier.mc.client.magic.InkClientPacketHandlers;
import com.witchatelier.mc.client.magic.SpellGlow;
import com.witchatelier.mc.client.magic.SpellRenderer;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModItems;
import java.util.List;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID, value = Dist.CLIENT)
public final class WitchAtelierClient {
    private static final MageAttireModel.Extension MAGE_ATTIRE = new MageAttireModel.Extension();

    private WitchAtelierClient() {
    }

    @SubscribeEvent
    public static void onRegisterBlockTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(InkwellTintSource.BODY, InkwellTintSource.EDGE), ModBlocks.INKWELL.get());
        event.register(List.of(new DetectorTintSource()), ModBlocks.SPELL_DETECTOR.get());
        event.register(List.of(new GlowstonePathTintSource()), ModBlocks.GLOWSTONE_PATH.get());
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(MAGE_ATTIRE, ModItems.MAGE_HAT.get(), ModItems.MAGE_ROBE.get(), ModItems.MAGE_LEGGINGS.get(), ModItems.MAGE_BOOTS.get());
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        MAGE_ATTIRE.forget();
    }

    @SubscribeEvent
    public static void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T entity, AvatarRenderState state) {
                if (state.chestEquipment.is(ModItems.MAGE_ROBE.get())) {
                    state.showCape = false;
                }
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        SpellGlow.onRegisterPipelines(event);
    }

    @SubscribeEvent
    public static void onRegisterClientPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(InkNetwork.FaceInkUpdatePayload.TYPE, InkClientPacketHandlers::handleFaceUpdate);
        event.register(InkNetwork.ChunkInkSyncPayload.TYPE, InkClientPacketHandlers::handleChunkSync);
        event.register(InkNetwork.TracesPayload.TYPE, TraceRenderer::handleTraces);
        event.register(InkNetwork.MasterySyncPayload.TYPE, InkClientPacketHandlers::handleMasterySync);
        event.register(InkNetwork.SpellVisualPayload.TYPE, SpellRenderer::handleVisual);
        event.register(InkNetwork.SpellEndPayload.TYPE, SpellRenderer::handleEnd);
        event.register(InkNetwork.SoleThrustPayload.TYPE, FeetClientEvents::handleThrust);
    }
}
