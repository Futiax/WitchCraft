package com.witchatelier.mc.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CreativeInkItem extends Item {
    public CreativeInkItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
