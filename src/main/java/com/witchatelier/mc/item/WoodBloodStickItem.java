package com.witchatelier.mc.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class WoodBloodStickItem extends Item {
    public WoodBloodStickItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.isDamaged();
    }
}
