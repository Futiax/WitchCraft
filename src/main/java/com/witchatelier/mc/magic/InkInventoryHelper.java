package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.InkType;
import com.witchatelier.mc.item.CreativeInkItem;
import com.witchatelier.mc.item.MagicInkItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Locates and consumes magical ink from a player's inventory (offhand first, then hotbar, then main bag).
 */
public final class InkInventoryHelper {
    public record InkSupply(InkType inkType, int remainingInk, boolean infinite, @Nullable ItemStack sourceStack) {
        public static final InkSupply NONE = new InkSupply(InkType.EMPTY, 0, false, null);

        public boolean hasInk() {
            return this.inkType != InkType.EMPTY && (this.infinite || this.remainingInk > 0);
        }
    }

    private InkInventoryHelper() {
    }

    /**
     * Finds the active ink source carried by the player (offhand > hotbar > inventory).
     * Creative-mode players without a bottle default to infinite Silverwood Conjuring Ink.
     */
    public static InkSupply findActiveInk(Player player) {
        // 1. Offhand takes priority so players can hold a specific ink variant in offhand while drawing!
        InkSupply offhand = inspectStack(player.getOffhandItem(), player.isCreative());
        if (offhand.hasInk()) {
            return offhand;
        }

        // 2. Scan hotbar (0..8) then remaining inventory
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            InkSupply found = inspectStack(inv.getItem(i), player.isCreative());
            if (found.hasInk()) {
                return found;
            }
        }

        if (player.isCreative()) {
            return new InkSupply(InkType.SILVERWOOD, MagicInkItem.MAX_INK, true, null);
        }
        return InkSupply.NONE;
    }

    /**
     * Consumes {@code amount} units of ink from the player's active supply.
     */
    public static boolean consumeInk(Player player, int amount) {
        if (amount <= 0 || player.isCreative()) {
            return true;
        }
        InkSupply supply = findActiveInk(player);
        if (!supply.hasInk()) {
            return false;
        }
        if (supply.infinite()) {
            return true;
        }
        ItemStack stack = supply.sourceStack();
        if (stack == null) {
            return false;
        }
        return MagicInkItem.consumeInk(stack, amount);
    }

    private static InkSupply inspectStack(ItemStack stack, boolean creative) {
        if (stack.isEmpty()) {
            return InkSupply.NONE;
        }
        if (stack.getItem() instanceof CreativeInkItem) {
            return new InkSupply(InkType.SILVERWOOD, MagicInkItem.MAX_INK, true, stack);
        }
        if (stack.getItem() instanceof MagicInkItem) {
            int ink = MagicInkItem.getInk(stack);
            if (ink > 0 || creative) {
                String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
                return new InkSupply(InkType.byItemPath(path), ink, creative, stack);
            }
        }
        return InkSupply.NONE;
    }
}
