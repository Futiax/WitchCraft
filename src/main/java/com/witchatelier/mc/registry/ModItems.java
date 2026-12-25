package com.witchatelier.mc.registry;

import com.witchatelier.mc.item.CodexItem;
import com.witchatelier.mc.item.CreativeInkItem;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.item.SilverwoodKnifeItem;
import com.witchatelier.mc.item.SilverwoodSeedItem;
import com.witchatelier.mc.item.SymbolTomeItem;
import com.witchatelier.mc.item.TranquileafBlockItem;
import com.witchatelier.mc.item.WoodBloodStickItem;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.food.FoodProperties.Builder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class ModItems {
    public static final Items ITEMS = DeferredRegister.createItems("witch_atelier");
    public static final DeferredItem<BlockItem> SILVERWOOD_LOG = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_LOG);
    public static final DeferredItem<BlockItem> SILVERWOOD_WOOD = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_WOOD);
    public static final DeferredItem<BlockItem> SILVERWOOD_PLANKS = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_PLANKS);
    public static final DeferredItem<BlockItem> SILVERWOOD_LEAVES = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_LEAVES);
    public static final DeferredItem<BlockItem> SILVERWOOD_SAPLING = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_SAPLING);
    public static final DeferredItem<BlockItem> SILVERWOOD_BRANCH_YOUNG = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_BRANCH_YOUNG);
    public static final DeferredItem<BlockItem> SILVERWOOD_BRANCH_MATURE = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_BRANCH_MATURE);
    public static final DeferredItem<BlockItem> EVAPORATION_FLASK = ITEMS.registerSimpleBlockItem(ModBlocks.EVAPORATION_FLASK);
    public static final DeferredItem<BlockItem> INKWELL = ITEMS.registerSimpleBlockItem(ModBlocks.INKWELL);
    public static final DeferredItem<BlockItem> AZUREMOON_FLOWER = ITEMS.registerSimpleBlockItem(ModBlocks.AZUREMOON_FLOWER);
    public static final DeferredItem<BlockItem> DIADEM_HERB = ITEMS.registerSimpleBlockItem(ModBlocks.DIADEM_HERB);
    public static final DeferredItem<BlockItem> GUARD_BRIAR = ITEMS.registerSimpleBlockItem(ModBlocks.GUARD_BRIAR);
    public static final DeferredItem<BlockItem> MILLFLOWER = ITEMS.registerSimpleBlockItem(ModBlocks.MILLFLOWER);
    public static final DeferredItem<BlockItem> SEABRIAR = ITEMS.registerSimpleBlockItem(ModBlocks.SEABRIAR);
    public static final DeferredItem<BlockItem> SLEEPING_WILLOW = ITEMS.registerSimpleBlockItem(ModBlocks.SLEEPING_WILLOW);
    public static final DeferredItem<BlockItem> THORNBARK = ITEMS.registerSimpleBlockItem(ModBlocks.THORNBARK);
    public static final DeferredItem<TranquileafBlockItem> TRANQUILEAF = ITEMS.registerItem(
        "tranquileaf",
        props -> new TranquileafBlockItem((Block)ModBlocks.TRANQUILEAF.get(), props),
        props -> props.useBlockDescriptionPrefix().food(new Builder().nutrition(1).saturationModifier(0.2F).alwaysEdible().build())
    );
    public static final DeferredItem<BlockItem> HORNCAPS = registerEdiblePlant(ModBlocks.HORNCAPS, 3, 0.4F);
    public static final DeferredItem<BlockItem> BLAZE_BEAN = registerEdiblePlant(ModBlocks.BLAZE_BEAN, 3, 0.5F);
    public static final DeferredItem<BlockItem> CARAPACE_YAM = registerEdiblePlant(ModBlocks.CARAPACE_YAM, 5, 0.6F);
    public static final DeferredItem<BlockItem> CLIMBING_DEWBERRY = registerEdiblePlant(ModBlocks.CLIMBING_DEWBERRY, 4, 0.5F);
    public static final DeferredItem<BlockItem> WILLOWGRAPE = registerEdiblePlant(ModBlocks.WILLOWGRAPE, 3, 0.4F);
    public static final DeferredItem<BlockItem> MOUNTAIN_APPLE = registerEdiblePlant(ModBlocks.MOUNTAIN_APPLE, 4, 0.4F);
    public static final DeferredItem<BlockItem> HONEYTREE_BULB = registerEdiblePlant(ModBlocks.HONEYTREE_BULB, 5, 0.6F);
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
    public static final DeferredItem<MagicInkItem> AZUREMOON_INK = registerInkVariant("azuremoon_ink", ChatFormatting.AQUA, -13057842);
    public static final DeferredItem<MagicInkItem> WATERPROOF_INK = registerInkVariant("waterproof_ink", ChatFormatting.DARK_AQUA, -14912876);
    public static final DeferredItem<MagicInkItem> LUMINOUS_INK = registerInkVariant("luminous_ink", ChatFormatting.YELLOW, -1265114);
    public static final DeferredItem<MagicInkItem> INVISIBLE_INK = registerInkVariant("invisible_ink", ChatFormatting.WHITE, 954527994);
    public static final DeferredItem<MagicInkItem> CRIMSON_INK = registerInkVariant("crimson_ink", ChatFormatting.RED, -4840908);
    public static final DeferredItem<MagicInkItem> VERDANT_INK = registerInkVariant("verdant_ink", ChatFormatting.GREEN, -13854136);
    public static final DeferredItem<MagicInkItem> SOMNUS_INK = registerInkVariant("somnus_ink", ChatFormatting.BLUE, -10067272);
    public static final DeferredItem<MagicInkItem> GILDED_INK = registerInkVariant("gilded_ink", ChatFormatting.GOLD, -3105238);
    public static final DeferredItem<MagicInkItem> AMETHYST_INK = registerInkVariant("amethyst_ink", ChatFormatting.LIGHT_PURPLE, -7453494);
    public static final DeferredItem<MagicInkItem> AMBER_HONEY_INK = registerInkVariant("amber_honey_ink", ChatFormatting.GOLD, -2852328);
    public static final DeferredItem<CreativeInkItem> CREATIVE_INK = ITEMS.registerItem(
        "creative_ink", CreativeInkItem::new, props -> props.stacksTo(1).rarity(Rarity.EPIC)
    );
    public static final DeferredItem<SymbolTomeItem> SYMBOL_TOME = ITEMS.registerItem(
        "symbol_tome", SymbolTomeItem::new, props -> props.stacksTo(1).rarity(Rarity.RARE)
    );
    public static final DeferredItem<CodexItem> CODEX = ITEMS.registerItem("codex", CodexItem::new, props -> props.stacksTo(1));
    public static final DeferredItem<MagicPenItem> MAGIC_PEN = ITEMS.registerItem("magic_pen", MagicPenItem::new, props -> props.stacksTo(1));
    public static final DeferredItem<SpawnEggItem> MAGE_SPAWN_EGG = ITEMS.registerItem(
        "mage_spawn_egg", SpawnEggItem::new, props -> props.spawns((EntityType<?>)ModEntities.MAGE.get())
    );

    private static DeferredItem<BlockItem> registerEdiblePlant(DeferredBlock<? extends Block> block, int nutrition, float saturation) {
        return ITEMS.registerSimpleBlockItem(block, props -> props.food(new Builder().nutrition(nutrition).saturationModifier(saturation).build()));
    }

    private static DeferredItem<MagicInkItem> registerInkVariant(String name, ChatFormatting color, int liquidColor) {
        String effectKey = "item.witch_atelier." + name + ".effect";
        return ITEMS.registerItem(name, props -> new MagicInkItem(props, color, liquidColor, effectKey), props -> props.durability(1000).stacksTo(1));
    }

    private ModItems() {
    }
}
