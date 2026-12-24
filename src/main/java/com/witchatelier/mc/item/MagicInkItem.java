package com.witchatelier.mc.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

public class MagicInkItem extends Item {
    public static final int MAX_INK = 1000;
    private final ChatFormatting accentColor;
    private final @Nullable String effectTooltipKey;

    public MagicInkItem(Properties properties) {
        this(properties, ChatFormatting.AQUA, null);
    }

    public MagicInkItem(Properties properties, ChatFormatting accentColor, @Nullable String effectTooltipKey) {
        super(properties);
        this.accentColor = accentColor;
        this.effectTooltipKey = effectTooltipKey;
    }

    public ChatFormatting getAccentColor() {
        return this.accentColor;
    }

    public static int getInk(ItemStack stack) {
        return !stack.isDamageableItem() ? 0 : Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
    }

    public static void setInk(ItemStack stack, int ink) {
        if (stack.isDamageableItem()) {
            int clamped = Math.max(0, Math.min(stack.getMaxDamage(), ink));
            stack.setDamageValue(stack.getMaxDamage() - clamped);
        }
    }

    public static boolean consumeInk(ItemStack stack, int amount) {
        int current = getInk(stack);
        if (current < amount) {
            return false;
        }

        setInk(stack, current - amount);
        return true;
    }

    public static int addInk(ItemStack stack, int amount) {
        int current = getInk(stack);
        int space = stack.getMaxDamage() - current;
        int added = Math.min(space, Math.max(0, amount));
        setInk(stack, current + added);
        return added;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable("item.witch_atelier.magic_ink.tooltip", getInk(stack), stack.getMaxDamage()).withStyle(this.accentColor));
        if (this.effectTooltipKey != null) {
            tooltipAdder.accept(Component.translatable(this.effectTooltipKey).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }
}
