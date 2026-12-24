package com.witchatelier.mc;

import com.mojang.logging.LogUtils;
import com.witchatelier.mc.registry.ModBlockEntities;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModCreativeTabs;
import com.witchatelier.mc.registry.ModItems;
import com.witchatelier.mc.registry.ModMobEffects;
import com.witchatelier.mc.registry.ModStructures;
import com.witchatelier.mc.registry.ModTreePlacers;
import com.witchatelier.mc.registry.ModVillagers;
import com.witchatelier.mc.world.structure.MageIslandWardEvents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod("witch_atelier")
public final class WitchAtelierMod {
    public static final String MOD_ID = "witch_atelier";
    public static final Logger LOGGER = LogUtils.getLogger();

    public WitchAtelierMod(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMobEffects.MOB_EFFECTS.register(modEventBus);
        ModTreePlacers.TRUNK_PLACERS.register(modEventBus);
        ModTreePlacers.FOLIAGE_PLACERS.register(modEventBus);
        ModStructures.STRUCTURE_TYPES.register(modEventBus);
        ModStructures.STRUCTURE_PIECES.register(modEventBus);
        ModVillagers.POI_TYPES.register(modEventBus);
        ModVillagers.VILLAGER_PROFESSIONS.register(modEventBus);
        ModCreativeTabs.CREATIVE_TABS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(MageIslandWardEvents::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(MageIslandWardEvents::onSpawnPlacementCheck);
        NeoForge.EVENT_BUS.addListener(MageIslandWardEvents::onPositionCheck);
        LOGGER.info("Initialized Witch Atelier (NeoForge 26.4.1)");
    }
}
