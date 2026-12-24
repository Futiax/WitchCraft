package com.witchatelier.mc.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Tranquileaf medicinal herb: placeable as a plant, or chewed to soothe wounds and relieve poison/weakness.
 */
public class TranquileafBlockItem extends BlockItem {
    public TranquileafBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            entity.removeEffect(MobEffects.POISON);
            entity.removeEffect(MobEffects.WEAKNESS);
            entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
        }
        return result;
    }
}
