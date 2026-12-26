package com.witchatelier.mc.item;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.effect.SilverwoodParasiteMobEffect;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.function.Consumer;

@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public class SilverwoodSeedItem extends Item {
    public SilverwoodSeedItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.translatable("item.witch_atelier.silverwood_seed.tooltip")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            SilverwoodParasiteMobEffect.infect(entity, false);
        }
        return result;
    }

    @SubscribeEvent
    public static void onRightClickEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof Animal animal)) {
            return;
        }
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (!held.is(ModItems.SILVERWOOD_SEED.get()) || animal.isBaby()) {
            return;
        }
        // Or the player would eat the next one
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player.level().isClientSide()) {
            return;
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        animal.setInLove(player);
        SilverwoodParasiteMobEffect.infect(animal, true);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.HEART,
                    animal.getX(),
                    animal.getY() + 1.5D,
                    animal.getZ(),
                    10,
                    0.5D,
                    0.2D,
                    0.5D,
                    0.0D
            );
        }
    }
}
