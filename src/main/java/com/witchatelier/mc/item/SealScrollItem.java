package com.witchatelier.mc.item;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.spell.SealPattern;
import com.witchatelier.mc.magic.AutoTracer;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.SealBook;
import com.witchatelier.mc.magic.SealPage;
import com.witchatelier.mc.registry.ModDataComponents;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.Locale;
import java.util.function.Consumer;

/// A whole seal drawn ahead of time, its ring left open. Laid on a surface, its ink moves there and one stroke closes it.
/// Read instead, it joins the reader's codex and is kept, so that it can be passed on.
public class SealScrollItem extends Item {
    public SealScrollItem(Item.Properties properties) {
        super(properties);
    }

    public static ItemStack of(SealPage page) {
        ItemStack stack = new ItemStack(ModItems.SEAL_SCROLL.get());
        stack.set(ModDataComponents.SEAL_PAGE.get(), page);
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        SealPage page = stack.get(ModDataComponents.SEAL_PAGE.get());
        if (page == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        if (!player.mayUseItemAt(context.getClickedPos(), context.getClickedFace(), stack)) {
            return InteractionResult.FAIL;
        }
        SealPattern pattern = page.pattern().turned(FaceProjection.uprightTurns(context.getClickedFace(), player.getYRot()));
        int middle = InkFaceGrid.RESOLUTION / 2;
        if (!AutoTracer.drawAtOnce(player, context.getClickedPos(), context.getClickedFace(), middle, middle, pattern.open())) {
            player.sendOverlayMessage(Component.translatable("message.witch_atelier.scroll.no_room", blocks(pattern)).withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        stack.consume(1, player);
        player.level().playSound(null, context.getClickedPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
        player.sendOverlayMessage(Component.translatable("message.witch_atelier.scroll.laid").withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SealPage page = stack.get(ModDataComponents.SEAL_PAGE.get());
        if (page == null) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer reader) {
            Component name = stack.get(DataComponents.CUSTOM_NAME);
            SealBook.add(reader, name == null ? page : page.named(name.getString()), 0);
        }
        return InteractionResult.SUCCESS;
    }

    private static String blocks(SealPattern pattern) {
        return String.format(Locale.ROOT, "%.1f", pattern.side() / (double) InkFaceGrid.RESOLUTION);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        SealPage page = stack.get(ModDataComponents.SEAL_PAGE.get());
        if (page != null) {
            tooltipAdder.accept(page.title().copy().withStyle(ChatFormatting.GOLD));
            tooltipAdder.accept(Component.translatable("item.witch_atelier.seal_scroll.size", blocks(page.pattern())).withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.translatable("item.witch_atelier.seal_scroll.lay").withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.translatable("item.witch_atelier.seal_scroll.read").withStyle(ChatFormatting.GRAY));
        }
    }
}
