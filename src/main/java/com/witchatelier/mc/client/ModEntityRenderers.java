package com.witchatelier.mc.client;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.client.blockentity.ApothecaryVialRackRenderer;
import com.witchatelier.mc.client.entity.AtelierMageRenderer;
import com.witchatelier.mc.registry.ModBlockEntities;
import com.witchatelier.mc.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** Entity & block-entity renderers are client registries, registered on the client only. */
@Mod(value = WitchAtelierMod.MOD_ID, dist = Dist.CLIENT)
public final class ModEntityRenderers {
    private static final DependentDeferredRegister.EntityRenderers RENDERERS =
            DependentDeferredRegister.createEntityRenderers(WitchAtelierMod.MOD_ID);

    private static final DependentDeferredRegister.BlockEntityRenderers BLOCK_ENTITY_RENDERERS =
            DependentDeferredRegister.createBlockEntityRenderers(WitchAtelierMod.MOD_ID);

    static {
        RENDERERS.registerRenderer(ModEntities.MAGE, AtelierMageRenderer::new);
        BLOCK_ENTITY_RENDERERS.registerRenderer(ModBlockEntities.APOTHECARY_VIAL_RACK, ApothecaryVialRackRenderer::new);
    }

    public ModEntityRenderers(IEventBus modEventBus) {
        RENDERERS.register(modEventBus);
        BLOCK_ENTITY_RENDERERS.register(modEventBus);
    }
}
