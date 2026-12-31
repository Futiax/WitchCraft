package com.witchatelier.mc.item;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.spell.SpellDebug;
import com.witchatelier.mc.registry.ModItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Whoever wears them sees all that the mod knows about the block they look at. Only the server knows its heat and its current. */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public final class ObserverGoggles {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "observer_goggles");
    private static final double RANGE = 20.0;
    /** In ticks. */
    private static final int INTERVAL = 5;

    /** What each wearer sees, to only send what changed. */
    private static final Map<UUID, List<Component>> SEEN = new HashMap<>();

    private ObserverGoggles() {
    }

    public static Item.Properties properties(Item.Properties props) {
        return props.stacksTo(1).rarity(Rarity.EPIC)
                .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, ID)).build())
                .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.witch_atelier.observer_goggles.lore")
                        .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    public static boolean areWornBy(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.OBSERVER_GOGGLES.get());
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0) {
            return;
        }
        List<Component> lines = areWornBy(player) ? look(player) : List.of();
        List<Component> before = lines.isEmpty() ? SEEN.remove(player.getUUID()) : SEEN.put(player.getUUID(), lines);
        if (!lines.equals(before == null ? List.of() : before)) {
            PacketDistributor.sendToPlayer(player, new SeenPayload(lines));
        }
    }

    /** Nothing if they look at no block. */
    public static List<Component> look(ServerPlayer player) {
        HitResult hit = player.pick(RANGE, 1.0F, !player.isUnderWater());
        return hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult block ? SpellDebug.describe(player.level(), block.getBlockPos()) : List.of();
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SEEN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        // The client says what to do with it, in GogglesHud
        event.registrar("1").playToClient(SeenPayload.TYPE, SeenPayload.STREAM_CODEC);
    }

    public record SeenPayload(List<Component> lines) implements CustomPacketPayload {
        public static final Type<SeenPayload> TYPE = new Type<>(ID);

        public static final StreamCodec<RegistryFriendlyByteBuf, SeenPayload> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), SeenPayload::lines, SeenPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
