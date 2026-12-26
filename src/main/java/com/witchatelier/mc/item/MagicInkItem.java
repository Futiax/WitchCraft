package com.witchatelier.mc.item;

import com.witchatelier.mc.block.InkwellBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.LevelReader;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public class MagicInkItem extends Item {
    public static final int MAX_INK = 1000;
    /// Liquid color of the base Magic Ink (ARGB), the bright tone of its bottle texture.
    public static final int DEFAULT_LIQUID_COLOR = 0xFF282F46;

    private final ChatFormatting accentColor;
    private final int liquidColor;
    private final @Nullable String effectTooltipKey;

    public MagicInkItem(Item.Properties properties) {
        this(properties, ChatFormatting.AQUA, DEFAULT_LIQUID_COLOR, null);
    }

    public MagicInkItem(
            Item.Properties properties,
            ChatFormatting accentColor,
            int liquidColor,
            @Nullable String effectTooltipKey
    ) {
        super(properties);
        this.accentColor = accentColor;
        this.liquidColor = liquidColor;
        this.effectTooltipKey = effectTooltipKey;
    }

    public ChatFormatting getAccentColor() {
        return this.accentColor;
    }

    /// ARGB color of the liquid, used to tint the ink inside an inkwell.
    /// The alpha channel makes the liquid see-through (Invisible Ink).
    public int getLiquidColor() {
        return this.liquidColor;
    }

    public static int getInk(ItemStack stack) {
        if (!stack.isDamageableItem()) {
            return 0;
        }
        return Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
    }

    public static void setInk(ItemStack stack, int ink) {
        if (!stack.isDamageableItem()) {
            return;
        }
        int clamped = Math.max(0, Math.min(stack.getMaxDamage(), ink));
        stack.setDamageValue(stack.getMaxDamage() - clamped);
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

    /** Crouching over an inkwell refills the bottle. */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockState(pos).getBlock() instanceof InkwellBlock;
    }

    /** Two bottles hold no more ink together than apart. */
    @Override
    public boolean isCombineRepairable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.translatable(
                "item.witch_atelier.magic_ink.tooltip",
                getInk(stack),
                stack.getMaxDamage()
        ).withStyle(this.accentColor));
        if (this.effectTooltipKey != null) {
            tooltipAdder.accept(Component.translatable(this.effectTooltipKey)
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }
}
