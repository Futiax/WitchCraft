package com.witchatelier.mc.client;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.client.entity.AtelierMageRenderer;
import com.witchatelier.mc.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** Entity renderers are a client registry, so they are registered like blocks and items, on the client only. */
@Mod(value = WitchAtelierMod.MOD_ID, dist = Dist.CLIENT)
public final class ModEntityRenderers {
    private static final DependentDeferredRegister.EntityRenderers RENDERERS =
            DependentDeferredRegister.createEntityRenderers(WitchAtelierMod.MOD_ID);

    static {
        RENDERERS.registerRenderer(ModEntities.MAGE, AtelierMageRenderer::new);
    }

    public ModEntityRenderers(IEventBus modEventBus) {
        RENDERERS.register(modEventBus);
    }
}
