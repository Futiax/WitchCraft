package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModGameEvents {
    public static final DeferredRegister<GameEvent> GAME_EVENTS = DeferredRegister.create(Registries.GAME_EVENT, WitchAtelierMod.MOD_ID);

    /** A spell starts. Sculk hears it like a teleportation: its frequency, 14, is in the data map of the vibrations. */
    public static final DeferredHolder<GameEvent, GameEvent> SPELL = GAME_EVENTS.register("spell", () -> new GameEvent(GameEvent.DEFAULT_NOTIFICATION_RADIUS));

    private ModGameEvents() {
    }
}
