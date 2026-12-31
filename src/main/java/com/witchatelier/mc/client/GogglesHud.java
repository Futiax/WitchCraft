package com.witchatelier.mc.client;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.item.ObserverGoggles;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** What the {@link ObserverGoggles} show, in a corner of the screen. */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID, value = Dist.CLIENT)
public final class GogglesHud {
    private static final int MARGIN = 4;
    private static final int LINE = 10;
    private static final int BACKGROUND = 0x90101018;

    private static List<Component> lines = List.of();

    private GogglesHud() {
    }

    @SubscribeEvent
    static void onRegisterLayers(RegisterHudLayersEvent event) {
        event.registerBelow(VanillaHudLayers.CHAT, Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "observer_goggles"), GogglesHud::render);
    }

    @SubscribeEvent
    static void onRegisterPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(ObserverGoggles.SeenPayload.TYPE, (payload, context) -> lines = payload.lines());
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        lines = List.of();
    }

    private static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (lines.isEmpty() || minecraft.player == null || !ObserverGoggles.areWornBy(minecraft.player)) {
            return;
        }
        Font font = minecraft.font;
        List<FormattedCharSequence> rows = lines.stream().flatMap(line -> font.split(line, graphics.guiWidth() - 4 * MARGIN).stream()).toList();
        int width = rows.stream().mapToInt(font::width).max().orElse(0);
        graphics.fill(MARGIN, MARGIN, 3 * MARGIN + width, 3 * MARGIN + LINE * rows.size() - 1, BACKGROUND);
        for (int i = 0; i < rows.size(); i++) {
            graphics.text(font, rows.get(i), 2 * MARGIN, 2 * MARGIN + LINE * i, 0xFFFFFFFF);
        }
    }
}
