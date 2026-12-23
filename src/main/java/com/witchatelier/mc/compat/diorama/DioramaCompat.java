package com.witchatelier.mc.compat.diorama;

import com.witchatelier.mc.WitchAtelierMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID, value = Dist.CLIENT)
public final class DioramaCompat {
    private DioramaCompat() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (!ModList.get().isLoaded("diorama")) {
            return;
        }
        event.enqueueWork(WitchAtelierDioramaScenes::registerAll);
    }
}
