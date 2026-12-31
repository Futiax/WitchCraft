package com.witchatelier.mc.item;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.spell.Matter;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;

/** How blocks let heat and electricity through, and boots the heat of the ground, in the advanced tooltips (F3 + H). */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public final class MatterTooltip {
    private MatterTooltip() {
    }

    @SubscribeEvent
    static void onItemTooltip(ItemTooltipEvent event) {
        Double transfer = event.getFlags().isAdvanced() ? HeatTransfer.known(event.getItemStack()) : null;
        if (transfer != null) {
            event.getToolTip().add(Component.translatable("matter.witch_atelier.boots", Math.round(100.0 * transfer)).withStyle(ChatFormatting.DARK_AQUA));
        }
        BlockState state = event.getFlags().isAdvanced() ? stateOf(event.getItemStack().getItem()) : null;
        if (state != null) {
            for (Component line : Matter.of(state).describe()) {
                event.getToolTip().add(line.copy().withStyle(ChatFormatting.DARK_AQUA));
            }
        }
    }

    private static @Nullable BlockState stateOf(Item item) {
        if (item instanceof BlockItem block) {
            return block.getBlock().defaultBlockState();
        }
        BlockState fluid = item instanceof BucketItem bucket ? bucket.getContent().defaultFluidState().createLegacyBlock() : null;
        return fluid == null || fluid.isAir() ? null : fluid;
    }
}
