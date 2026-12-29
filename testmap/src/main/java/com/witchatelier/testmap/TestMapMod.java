package com.witchatelier.testmap;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

/** The test map of Witch Craft and its game tests. It adds nothing to the registries, so only the server needs it. */
@Mod(TestMapMod.MOD_ID)
public final class TestMapMod {
    public static final String MOD_ID = "witch_atelier_tests";

    public TestMapMod() {
        NeoForge.EVENT_BUS.addListener(TestMapCommand::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(TestMapCommand::onServerTick);
        NeoForge.EVENT_BUS.addListener(BedCommand::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(TestMapCommand::onServerStopping);
        NeoForge.EVENT_BUS.addListener(TestLeaderboard::onServerStarted);
        NeoForge.EVENT_BUS.addListener(TestLeaderboard::onRightClick);
    }

    /** In the language of the player if they have this mod, in English otherwise. */
    static MutableComponent text(String key, Object... args) {
        return Component.translatableWithFallback(key, english(key), args);
    }

    static String english(String key) {
        return Language.getInstance().getOrDefault(key);
    }
}
