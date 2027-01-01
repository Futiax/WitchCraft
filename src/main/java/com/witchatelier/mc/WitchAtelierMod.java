package com.witchatelier.mc;

import com.mojang.logging.LogUtils;
import com.witchatelier.core.magic.reading.SymbolReader;
import com.witchatelier.mc.command.AtelierMasteryCommand;
import com.witchatelier.mc.command.ReferenceSpellCommand;
import com.witchatelier.mc.command.SealCommand;
import com.witchatelier.mc.magic.AutoTracer;
import com.witchatelier.mc.magic.SealBook;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.InkMover;
import com.witchatelier.mc.magic.InkServerEvents;
import com.witchatelier.mc.registry.ModAttachments;
import com.witchatelier.mc.registry.ModBlockEntities;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModDataComponents;
import com.witchatelier.mc.registry.ModEntities;
import com.witchatelier.mc.magic.spell.ConjuredBlocks;
import com.witchatelier.mc.magic.spell.CrushedBlocks;
import com.witchatelier.mc.magic.spell.JoinedFeet;
import com.witchatelier.mc.magic.spell.Renewal;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.magic.spell.Smoke;
import com.witchatelier.mc.magic.spell.Traces;
import com.witchatelier.mc.registry.ModGameRules;
import com.witchatelier.mc.world.entity.IslandResidents;
import com.witchatelier.mc.world.entity.TheftEvents;
import com.witchatelier.mc.registry.ModCreativeTabs;
import com.witchatelier.mc.registry.ModGameEvents;
import com.witchatelier.mc.registry.ModItems;
import com.witchatelier.mc.registry.ModMobEffects;
import com.witchatelier.mc.registry.ModStructures;
import com.witchatelier.mc.registry.ModWorldgen;
import java.util.concurrent.CompletableFuture;
import com.witchatelier.mc.registry.ModTriggers;
import net.minecraft.util.Util;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import com.witchatelier.mc.registry.ModTreePlacers;
import com.witchatelier.mc.registry.ModVillagers;
import com.witchatelier.mc.world.structure.MageIslandWardEvents;
import com.witchatelier.mc.world.structure.ModCompatPalette;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(WitchAtelierMod.MOD_ID)
public final class WitchAtelierMod {
    public static final String MOD_ID = "witch_atelier";
    public static final Logger LOGGER = LogUtils.getLogger();

    public WitchAtelierMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.LOCAL, AtelierConfig.SPEC);
        modEventBus.addListener((ModConfigEvent.Loading event) -> ModCompatPalette.invalidate());
        modEventBus.addListener((ModConfigEvent.Reloading event) -> ModCompatPalette.invalidate());

        ModBlocks.BLOCKS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);
        ModGameRules.GAME_RULES.register(modEventBus);
        ModGameEvents.GAME_EVENTS.register(modEventBus);
        ModTriggers.TRIGGERS.register(modEventBus);
        ModMobEffects.MOB_EFFECTS.register(modEventBus);
        ModTreePlacers.TRUNK_PLACERS.register(modEventBus);
        ModTreePlacers.FOLIAGE_PLACERS.register(modEventBus);
        ModStructures.STRUCTURE_TYPES.register(modEventBus);
        ModStructures.STRUCTURE_PIECES.register(modEventBus);
        ModWorldgen.DENSITY_FUNCTION_TYPES.register(modEventBus);
        ModVillagers.POI_TYPES.register(modEventBus);
        ModVillagers.VILLAGER_PROFESSIONS.register(modEventBus);
        ModCreativeTabs.CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(InkNetwork::onRegisterPayloads);
        modEventBus.addListener(ModEntities::onCreateAttributes);

        NeoForge.EVENT_BUS.addListener(ModWorldgen::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(MageIslandWardEvents::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(MageIslandWardEvents::onSpawnPlacementCheck);
        NeoForge.EVENT_BUS.addListener(MageIslandWardEvents::onPositionCheck);
        NeoForge.EVENT_BUS.addListener(InkServerEvents::onChunkWatchSent);
        NeoForge.EVENT_BUS.addListener(InkServerEvents::onBlockBreak);
        // Last, so that a move canceled by another mod leaves the ink alone
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, InkMover::onPistonPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, InkMover::onNeighborNotify);
        NeoForge.EVENT_BUS.addListener(InkServerEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(InkServerEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(TheftEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(TheftEvents::onContainerOpen);
        NeoForge.EVENT_BUS.addListener(TheftEvents::onContainerClose);
        NeoForge.EVENT_BUS.addListener(TheftEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(TheftEvents::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(TheftEvents::onLoggedOut);
        NeoForge.EVENT_BUS.addListener(IslandResidents::onEntityTick);
        NeoForge.EVENT_BUS.addListener(AutoTracer::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(AutoTracer::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(SealBook::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(JoinedFeet::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(JoinedFeet::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(JoinedFeet::onServerStopping);
        NeoForge.EVENT_BUS.addListener(SealManager::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SealManager::onServerStopping);
        NeoForge.EVENT_BUS.addListener(SealManager::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(Traces::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(Smoke::onVisibility);
        NeoForge.EVENT_BUS.addListener(ConjuredBlocks::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(ConjuredBlocks::onPistonPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ConjuredBlocks::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(ConjuredBlocks::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CrushedBlocks::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Renewal::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Renewal::onExplosion);
        // What Repetition does not bring back
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ConjuredBlocks::onExplosion);
        NeoForge.EVENT_BUS.addListener(AtelierMasteryCommand::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(ReferenceSpellCommand::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(SealCommand::onRegisterCommands);
        // Otherwise the first seal would make the game wait
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, event -> CompletableFuture.runAsync(SymbolReader::prepare, Util.backgroundExecutor()));

        LOGGER.info("Initialized Witch Atelier (NeoForge 26.4.1)");
    }
}
