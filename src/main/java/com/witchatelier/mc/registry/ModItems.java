package com.witchatelier.mc.registry;

import com.witchatelier.mc.item.CreativeInkItem;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.item.SilverwoodKnifeItem;
import com.witchatelier.mc.item.SilverwoodSeedItem;
import com.witchatelier.mc.item.WoodBloodStickItem;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.food.FoodProperties.Builder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class ModItems {
    public static final Items ITEMS = DeferredRegister.createItems("witch_atelier");
    public static final DeferredItem<BlockItem> SILVERWOOD_LOG = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_LOG);
    public static final DeferredItem<BlockItem> SILVERWOOD_PLANKS = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_PLANKS);
    public static final DeferredItem<BlockItem> SILVERWOOD_LEAVES = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_LEAVES);
    public static final DeferredItem<BlockItem> SILVERWOOD_SAPLING = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_SAPLING);
    public static final DeferredItem<BlockItem> SILVERWOOD_BRANCH_YOUNG = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_BRANCH_YOUNG);
    public static final DeferredItem<BlockItem> SILVERWOOD_BRANCH_MATURE = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_BRANCH_MATURE);
    public static final DeferredItem<BlockItem> EVAPORATION_FLASK = ITEMS.registerSimpleBlockItem(ModBlocks.EVAPORATION_FLASK);
    public static final DeferredItem<BlockItem> INKWELL = ITEMS.registerSimpleBlockItem(ModBlocks.INKWELL);
    public static final DeferredItem<SilverwoodSeedItem> SILVERWOOD_SEED = ITEMS.registerItem(
        "silverwood_seed", SilverwoodSeedItem::new, props -> props.food(new Builder().nutrition(2).saturationModifier(0.2F).alwaysEdible().build())
    );
    public static final DeferredItem<SilverwoodKnifeItem> SILVERWOOD_KNIFE = ITEMS.registerItem(
        "silverwood_knife",
        SilverwoodKnifeItem::new,
        props -> props.durability(100)
            .stacksTo(1)
            .attributes(
                ItemAttributeModifiers.builder()
                    .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Identifier.fromNamespaceAndPath("witch_atelier", "knife_attack_damage"), 3.0, Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                    )
                    .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(Identifier.fromNamespaceAndPath("witch_atelier", "knife_attack_speed"), -1.8, Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                    )
                    .build()
            )
    );
    public static final DeferredItem<Item> SILVERWOOD_FIBER = ITEMS.registerSimpleItem("silverwood_fiber");
    public static final DeferredItem<Item> SILVERWOOD_TWIG = ITEMS.registerSimpleItem("silverwood_twig");
    public static final DeferredItem<Item> SILVERWOOD_STICK = ITEMS.registerSimpleItem("silverwood_stick");
    public static final DeferredItem<WoodBloodStickItem> WOOD_BLOOD_STICK = ITEMS.registerItem(
        "wood_blood_stick", WoodBloodStickItem::new, props -> props.durability(64).stacksTo(1)
    );
    public static final DeferredItem<MagicInkItem> MAGIC_INK = ITEMS.registerItem("magic_ink", MagicInkItem::new, props -> props.durability(1000).stacksTo(1));
    public static final DeferredItem<CreativeInkItem> CREATIVE_INK = ITEMS.registerItem(
        "creative_ink", CreativeInkItem::new, props -> props.stacksTo(1).rarity(Rarity.EPIC)
    );
    public static final DeferredItem<MagicPenItem> MAGIC_PEN = ITEMS.registerItem("magic_pen", MagicPenItem::new, props -> props.stacksTo(1));

    private ModItems() {
    }
}
