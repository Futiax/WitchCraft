package com.witchatelier.mc.client;

import com.witchatelier.mc.client.magic.FocusModeController;
import com.witchatelier.mc.client.codex.CodexScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.SoleInk;
import com.witchatelier.mc.magic.spell.SoleFlight;
import com.witchatelier.mc.magic.spell.SoleThrust;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The key that puts the feet together, and how the seal then under them moves the player. */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID, value = Dist.CLIENT)
public final class FeetClientEvents {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "magic"));
    /** Held down for as long as the feet are to stay together. */
    public static final KeyMapping JOIN_FEET = new KeyMapping("key.witch_atelier.join_feet", InputConstants.KEY_V, CATEGORY);

    private static boolean joined = false;
    private static SoleThrust thrust = SoleThrust.NONE;
    /** Room needed under the feet before lying down in the air, in blocks. */
    private static final double TAKE_OFF = 1.5;

    private FeetClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(JOIN_FEET);
    }

    public static void handleThrust(InkNetwork.SoleThrustPayload payload, IPayloadContext context) {
        thrust = payload.thrust();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        boolean wanted = JOIN_FEET.isDown() && mc.gui.screen() == null && mc.player.isAlive();
        if (wanted != joined) {
            joined = wanted;
            ClientPacketDistributor.sendToServer(new InkNetwork.JoinFeetPayload(joined));
            if (!joined) {
                // Without waiting for the answer: one falls as soon as the ring is cut
                thrust = SoleThrust.NONE;
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!joined || thrust.isNone() || !(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player
                || player.getAbilities().flying || player.isPassenger()) {
            return;
        }
        Vec2 wish = player.onGround() ? Vec2.ZERO : player.input.getMoveVector();
        double height = heightOf(player);
        boolean ahead = wish.y > 0.0F;
        if (player.isFallFlying() && !ahead && SoleFlight.isWingless(player)) {
            // Asked again, the server ends the flight
            player.stopFallFlying();
            player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        } else if (ahead && height >= TAKE_OFF && thrust.canGlide() && player.tryToStartFallFlying()) {
            player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        }
        player.setDeltaMovement(player.isFallFlying()
                ? thrust.fly(player.getDeltaMovement(), player.getYRot(), player.getXRot(), height)
                : thrust.apply(player.getDeltaMovement(), player.getYRot(), height, wish.x, wish.y));
        player.resetFallDistance();
    }

    /** Over the ground, as far as it matters. */
    private static double heightOf(LocalPlayer player) {
        Vec3 feet = player.position();
        Vec3 below = feet.add(0.0, -thrust.ceiling() - 2.0, 0.0);
        HitResult hit = player.level().clip(new ClipContext(feet, below, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return feet.y - hit.getLocation().y;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FocusModeController.forgetSelectedSymbol();
        CodexScreen.forgetReading();
        joined = false;
        thrust = SoleThrust.NONE;
    }

    @SubscribeEvent
    public static void onRespawn(ClientPlayerNetworkEvent.Clone event) {
        // The server has let go too: a key still down joins the feet again
        joined = false;
        thrust = SoleThrust.NONE;
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (SoleInk.isBoots(event.getItemStack()) && !SoleInk.under(event.getItemStack()).isBlank()) {
            List<Component> lines = event.getToolTip();
            lines.add(Math.min(1, lines.size()), Component.translatable("item.witch_atelier.soles.tooltip", JOIN_FEET.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.AQUA));
        }
    }
}
