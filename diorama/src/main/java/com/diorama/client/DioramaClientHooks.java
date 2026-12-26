package com.diorama.client;

import com.diorama.DioramaMod;
import com.diorama.api.DioramaRegistry;
import com.diorama.api.DioramaScene;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class DioramaClientHooks {
    private static final int HOLD_TICKS_TO_OPEN = 10;

    public static final KeyMapping.Category KEY_CATEGORY = new KeyMapping.Category(
            Identifier.fromNamespaceAndPath(DioramaMod.MOD_ID, "general")
    );

    public static final KeyMapping OPEN_KEY = new KeyMapping(
            "key.diorama.open",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_W,
            KEY_CATEGORY
    );

    private static @Nullable Item holdingItem;
    private static int holdTicks = 0;

    private DioramaClientHooks() {
    }

    @EventBusSubscriber(modid = DioramaMod.MOD_ID, value = Dist.CLIENT)
    public static final class ModBusEvents {
        private ModBusEvents() {
        }

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.registerCategory(KEY_CATEGORY);
            event.register(OPEN_KEY);
        }

        @SubscribeEvent
        public static void onRegisterPipRenderers(RegisterPictureInPictureRenderersEvent event) {
            event.register(DioramaPipRenderState.class, DioramaPipRenderer::new);
        }
    }

    @EventBusSubscriber(modid = DioramaMod.MOD_ID, value = Dist.CLIENT)
    public static final class GameBusEvents {
        private GameBusEvents() {
        }

        @SubscribeEvent
        public static void onItemTooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            if (!DioramaRegistry.hasScenes(stack)) {
                return;
            }
            Component keyName = OPEN_KEY.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.AQUA);
            event.getToolTip().add(Component.translatable("diorama.tooltip.hold", keyName).withStyle(ChatFormatting.GRAY));

            if (holdingItem == stack.getItem() && holdTicks > 0) {
                int filled = Math.min(10, (holdTicks * 10) / HOLD_TICKS_TO_OPEN);
                String bar = "|".repeat(filled) + ".".repeat(10 - filled);
                event.getToolTip().add(
                        Component.literal("[" + bar + "] ").withStyle(ChatFormatting.AQUA)
                                .append(Component.translatable("diorama.tooltip.holding").withStyle(ChatFormatting.WHITE))
                );
            }
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            Screen screen = mc.gui.screen();
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
                resetHold();
                return;
            }

            Slot hovered = containerScreen.getRawHoveredSlot();
            if (hovered == null || !hovered.hasItem()) {
                resetHold();
                return;
            }

            ItemStack hoveredStack = hovered.getItem();
            if (!DioramaRegistry.hasScenes(hoveredStack)) {
                resetHold();
                return;
            }

            InputConstants.Key boundKey = OPEN_KEY.getKey();
            boolean isHeld = boundKey.getType() == InputConstants.Type.KEYBOARD
                    && InputConstants.isKeyDown(boundKey.getValue());

            if (!isHeld) {
                resetHold();
                return;
            }

            if (holdingItem != hoveredStack.getItem()) {
                holdingItem = hoveredStack.getItem();
                holdTicks = 1;
            } else {
                holdTicks++;
            }

            if (holdTicks >= HOLD_TICKS_TO_OPEN) {
                List<DioramaScene> scenes = DioramaRegistry.getScenes(hoveredStack);
                resetHold();
                if (!scenes.isEmpty()) {
                    mc.gui.setScreen(new DioramaScreen(scenes, screen));
                }
            }
        }
    }

    private static void resetHold() {
        holdingItem = null;
        holdTicks = 0;
    }
}
