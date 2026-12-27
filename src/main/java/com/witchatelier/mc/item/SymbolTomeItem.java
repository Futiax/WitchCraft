package com.witchatelier.mc.item;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.mc.client.codex.CodexScreen;
import com.witchatelier.mc.magic.Deeds;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.registry.ModAttachments;
import com.witchatelier.mc.registry.ModDataComponents;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/// Loose pages about one symbol. Reading them adds them to the reader's codex; they are kept,
/// so they can be put back on a shelf or lent to another player.
public class SymbolTomeItem extends Item {
    public SymbolTomeItem(Item.Properties properties) {
        super(properties);
    }

    public static ItemStack of(String symbolId) {
        ItemStack stack = new ItemStack(ModItems.SYMBOL_TOME.get());
        stack.set(ModDataComponents.SYMBOL.get(), symbolId);
        return stack;
    }

    /// A tome about a symbol that players do not know from the start.
    public static ItemStack random(RandomSource random) {
        List<String> ids = SymbolCatalog.discoverableIds();
        return of(ids.get(random.nextInt(ids.size())));
    }

    private static Optional<SymbolCatalog.Entry> symbol(ItemStack stack) {
        return SymbolCatalog.find(stack.get(ModDataComponents.SYMBOL.get()));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        Optional<SymbolCatalog.Entry> symbol = symbol(player.getItemInHand(hand));
        if (symbol.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            CodexScreen.openPages(symbol.get().id());
        }
        if (player instanceof ServerPlayer serverPlayer) {
            PlayerMasteryData data = serverPlayer.getData(ModAttachments.PLAYER_MASTERY).copy();
            String name = symbol.get().displayName();
            if (data.discover(symbol.get().id())) {
                serverPlayer.setData(ModAttachments.PLAYER_MASTERY, data);
                InkNetwork.syncMasteryToPlayer(serverPlayer);
                Deeds.done(serverPlayer, Deeds.DISCOVERY);
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
                serverPlayer.sendOverlayMessage(Component.translatable("message.witch_atelier.symbol.discovered", name)
                        .withStyle(ChatFormatting.GOLD));
            } else {
                serverPlayer.sendOverlayMessage(Component.translatable("message.witch_atelier.symbol.already_known", name)
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        symbol(stack).ifPresent(symbol -> {
            tooltipAdder.accept(Component.literal(symbol.displayName()).withStyle(ChatFormatting.GOLD));
            tooltipAdder.accept(Component.translatable("item.witch_atelier.symbol_tome.tooltip").withStyle(ChatFormatting.GRAY));
        });
    }
}
