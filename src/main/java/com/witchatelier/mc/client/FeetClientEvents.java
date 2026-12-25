package com.witchatelier.mc.client;

import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.SoleInk;
import com.witchatelier.mc.magic.spell.SoleThrust;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.Clone;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "witch_atelier", value = Dist.CLIENT)
public final class FeetClientEvents {
    private static final Category CATEGORY = new Category(Identifier.fromNamespaceAndPath("witch_atelier", "magic"));
    public static final KeyMapping JOIN_FEET = new KeyMapping("key.witch_atelier.join_feet", 25, CATEGORY);
    private static boolean joined = false;
    private static SoleThrust thrust = SoleThrust.NONE;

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
    public static void onClientTick(Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            boolean wanted = JOIN_FEET.isDown() && mc.gui.screen() == null && mc.player.isAlive();
            if (wanted != joined) {
                joined = wanted;
                ClientPacketDistributor.sendToServer(new InkNetwork.JoinFeetPayload(joined), new CustomPacketPayload[0]);
                if (!joined) {
                    thrust = SoleThrust.NONE;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(Pre event) {
        if (joined
            && !thrust.isNone()
            && event.getEntity() instanceof LocalPlayer player
            && player == Minecraft.getInstance().player
            && !player.getAbilities().flying
            && !player.isPassenger()) {
            Vec2 wish = player.onGround() ? Vec2.ZERO : player.input.getMoveVector();
            player.setDeltaMovement(thrust.apply(player.getDeltaMovement(), player.getYRot(), heightOf(player), wish.x, wish.y));
            player.resetFallDistance();
        }
    }

    private static double heightOf(LocalPlayer player) {
        if (thrust.ceiling() <= 0.0F) {
            return 0.0;
        }

        Vec3 feet = player.position();
        Vec3 below = feet.add(0.0, -thrust.ceiling() - 2.0, 0.0);
        HitResult hit = player.level().clip(new ClipContext(feet, below, Block.COLLIDER, Fluid.NONE, player));
        return feet.y - hit.getLocation().y;
    }

    @SubscribeEvent
    public static void onLoggingOut(LoggingOut event) {
        joined = false;
        thrust = SoleThrust.NONE;
    }

    @SubscribeEvent
    public static void onRespawn(Clone event) {
        joined = false;
        thrust = SoleThrust.NONE;
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (SoleInk.isBoots(event.getItemStack()) && !SoleInk.under(event.getItemStack()).isBlank()) {
            List<Component> lines = event.getToolTip();
            lines.add(
                Math.min(1, lines.size()),
                Component.translatable("item.witch_atelier.soles.tooltip", JOIN_FEET.getTranslatedKeyMessage()).withStyle(ChatFormatting.AQUA)
            );
        }
    }
}
