package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.spell.SealPattern;
import com.witchatelier.core.magic.spell.SealReader;
import com.witchatelier.mc.item.SealScrollItem;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** What players do with whole seals: keep them in their codex, practise them, copy them on scrolls and tear them out. */
public final class SealBook {
    /** @param copied whether it was laid or traced from a page, rather than drawn */
    private record Closed(List<SealReader.Found> found, int width, int turns, boolean copied) {
    }

    /** The last seal closed by each player, which is the one they can keep. */
    private static final Map<UUID, Closed> LAST = new HashMap<>();

    private SealBook() {
    }

    /**
     * To be called when a player closes the ring of a new seal.
     *
     * @return what to add to the message, if this was practice
     */
    public static Component onClosed(ServerPlayer player, Direction side, List<SealReader.Found> found, int width, boolean copied) {
        LAST.put(player.getUUID(), new Closed(found, width, FaceProjection.uprightTurns(side, player.getYRot()), copied));
        List<OwnSeal> seals = player.getData(ModAttachments.PLAYER_MASTERY).seals();
        if (copied || seals.isEmpty()) {
            return Component.empty();
        }
        String spell = SealPage.spellOf(found);
        int size = sideOf(found, width);
        for (int i = 0; i < seals.size(); i++) {
            OwnSeal seal = seals.get(i);
            if (seal.page().isLike(spell, size)) {
                int index = i;
                change(player, data -> data.setSeal(index, new OwnSeal(seal.page(), seal.drawings() + 1)));
                return Component.translatable("message.witch_atelier.mastery.practiced", seal.drawings() + 1);
            }
        }
        return Component.empty();
    }

    /** As {@link SealPattern#side()}, without copying the drawing. */
    private static int sideOf(List<SealReader.Found> found, int width) {
        int[] bounds = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
        for (SealReader.Found one : found) {
            for (int[] pixels : List.of(one.seal().ring(), one.around())) {
                for (int pixel : pixels) {
                    bounds[0] = Math.min(bounds[0], pixel % width);
                    bounds[1] = Math.max(bounds[1], pixel % width);
                    bounds[2] = Math.min(bounds[2], pixel / width);
                    bounds[3] = Math.max(bounds[3], pixel / width);
                }
            }
        }
        return Math.max(bounds[1] - bounds[0], bounds[3] - bounds[2]) + 1;
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    /** Writes down the last seal the player closed. */
    public static void keepLast(ServerPlayer player) {
        Closed last = LAST.get(player.getUUID());
        if (last == null) {
            tell(player, Component.translatable("message.witch_atelier.pages.none"), ChatFormatting.GRAY);
            return;
        }
        SealPattern pattern = SealPattern.of(last.found(), last.width());
        if (pattern == null) {
            tell(player, Component.translatable("message.witch_atelier.pages.too_large"), ChatFormatting.RED);
            return;
        }
        // Kept as it was seen, so that it looks the same wherever it is traced
        if (add(player, new SealPage("", SealPage.spellOf(last.found()), pattern.turned(-last.turns())), last.copied() ? 0 : 1)) {
            // Or it could be torn out and kept again, as many times as one likes
            LAST.remove(player.getUUID());
        }
    }

    /** @return whether the page is in the player's codex now and was not before */
    public static boolean add(ServerPlayer player, SealPage page, int drawings) {
        List<OwnSeal> seals = player.getData(ModAttachments.PLAYER_MASTERY).seals();
        if (seals.stream().anyMatch(seal -> seal.page().pattern().equals(page.pattern()))) {
            tell(player, Component.translatable("message.witch_atelier.pages.known", page.title()), ChatFormatting.GRAY);
            return false;
        }
        if (seals.size() >= OwnSeal.MAX) {
            tell(player, Component.translatable("message.witch_atelier.pages.full", OwnSeal.MAX), ChatFormatting.RED);
            return false;
        }
        change(player, data -> data.addSeal(new OwnSeal(page, drawings)));
        play(player, SoundEvents.PLAYER_LEVELUP);
        tell(player, Component.translatable("message.witch_atelier.pages.added", page.title()), ChatFormatting.GOLD);
        return true;
    }

    public static void rename(ServerPlayer player, int index, String name) {
        List<OwnSeal> seals = player.getData(ModAttachments.PLAYER_MASTERY).seals();
        if (index >= 0 && index < seals.size()) {
            OwnSeal seal = seals.get(index);
            change(player, data -> data.setSeal(index, new OwnSeal(seal.page().named(name), seal.drawings())));
        }
    }

    /** The page leaves the codex, and what the hand had learned with it. */
    public static void tearOut(ServerPlayer player, int index) {
        List<OwnSeal> seals = player.getData(ModAttachments.PLAYER_MASTERY).seals();
        if (index >= 0 && index < seals.size()) {
            SealPage page = seals.get(index).page();
            change(player, data -> data.removeSeal(index));
            give(player, page);
            tell(player, Component.translatable("message.witch_atelier.pages.torn", page.title()), ChatFormatting.GRAY);
        }
    }

    /** Copies a page on a scroll, for a sheet of paper and the ink of the drawing. */
    public static void copyOut(ServerPlayer player, int index) {
        List<OwnSeal> seals = player.getData(ModAttachments.PLAYER_MASTERY).seals();
        if (index < 0 || index >= seals.size()) {
            return;
        }
        SealPage page = seals.get(index).page();
        Inventory inventory = player.getInventory();
        ItemStack paper = ItemStack.EMPTY;
        for (int i = 0; i < inventory.getContainerSize() && paper.isEmpty(); i++) {
            paper = inventory.getItem(i).is(Items.PAPER) ? inventory.getItem(i) : ItemStack.EMPTY;
        }
        if (paper.isEmpty() && !player.isCreative()) {
            tell(player, Component.translatable("message.witch_atelier.pages.no_paper"), ChatFormatting.RED);
            return;
        }
        if (!InkInventoryHelper.consumeInk(player, inkFor(page))) {
            tell(player, Component.translatable("message.witch_atelier.pages.no_ink", inkFor(page)), ChatFormatting.RED);
            return;
        }
        paper.consume(1, player);
        give(player, page);
        tell(player, Component.translatable("message.witch_atelier.pages.copied", page.title()), ChatFormatting.AQUA);
    }

    /** Same price as tracing it. */
    public static int inkFor(SealPage page) {
        return Math.ceilDiv(page.pattern().open().size(), AutoTracer.PIXELS_PER_INK);
    }

    private static void give(ServerPlayer player, SealPage page) {
        ItemStack scroll = SealScrollItem.of(page);
        if (!player.addItem(scroll)) {
            player.drop(scroll, false, Prediction.SERVER_ONLY);
        }
        play(player, SoundEvents.BOOK_PAGE_TURN.value());
    }

    private static void change(ServerPlayer player, Consumer<PlayerMasteryData> change) {
        PlayerMasteryData data = player.getData(ModAttachments.PLAYER_MASTERY).copy();
        change.accept(data);
        player.setData(ModAttachments.PLAYER_MASTERY, data);
        InkNetwork.syncMasteryToPlayer(player);
    }

    private static void play(ServerPlayer player, SoundEvent sound) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    static void tell(ServerPlayer player, MutableComponent message, ChatFormatting color) {
        player.sendOverlayMessage(message.withStyle(color));
    }
}
