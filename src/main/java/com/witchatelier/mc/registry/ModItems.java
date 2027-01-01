package com.witchatelier.mc.registry;

import java.util.List;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.network.chat.Component;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.item.CodexItem;
import com.witchatelier.mc.item.MagicInkItem;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.item.SilverwoodKnifeItem;
import com.witchatelier.mc.item.SilverwoodSeedItem;
import com.witchatelier.mc.item.ObserverGoggles;
import com.witchatelier.mc.item.SealScrollItem;
import com.witchatelier.mc.item.SymbolTomeItem;
import com.witchatelier.mc.item.TranquileafBlockItem;
import com.witchatelier.mc.item.WoodBloodStickItem;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(WitchAtelierMod.MOD_ID);

    // Block items
    public static final DeferredItem<BlockItem> SILVERWOOD_LOG = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_LOG);
    public static final DeferredItem<BlockItem> SILVERWOOD_WOOD = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_WOOD);
    public static final DeferredItem<BlockItem> SILVERWOOD_PLANKS = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_PLANKS);
    public static final DeferredItem<BlockItem> SILVERWOOD_LEAVES = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_LEAVES);
    public static final DeferredItem<BlockItem> SILVERWOOD_SAPLING = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_SAPLING);
    public static final DeferredItem<BlockItem> SILVERWOOD_BRANCH_YOUNG = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_BRANCH_YOUNG);
    public static final DeferredItem<BlockItem> SILVERWOOD_BRANCH_MATURE = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_BRANCH_MATURE);
    public static final DeferredItem<BlockItem> EVAPORATION_FLASK = ITEMS.registerSimpleBlockItem(ModBlocks.EVAPORATION_FLASK);
    public static final DeferredItem<BlockItem> INKWELL = ITEMS.registerSimpleBlockItem(ModBlocks.INKWELL);
    public static final DeferredItem<BlockItem> APOTHECARY_VIAL_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.APOTHECARY_VIAL_RACK);
    public static final DeferredItem<BlockItem> ATELIER_LATTICE_GLASS = ITEMS.registerSimpleBlockItem(ModBlocks.ATELIER_LATTICE_GLASS);
    public static final DeferredItem<BlockItem> PEN_DISPLAY_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.PEN_DISPLAY_RACK);
    public static final DeferredItem<BlockItem> ATELIER_PENDANT_LAMP = ITEMS.registerSimpleBlockItem(ModBlocks.ATELIER_PENDANT_LAMP);
    public static final DeferredItem<BlockItem> GLOWSTONE_PATH = ITEMS.registerSimpleBlockItem(ModBlocks.GLOWSTONE_PATH);
    public static final DeferredItem<BlockItem> FLOATGLOW_LAMP = ITEMS.registerSimpleBlockItem(ModBlocks.FLOATGLOW_LAMP);
    public static final DeferredItem<BlockItem> BEASTWARD_TABLET = ITEMS.registerSimpleBlockItem(ModBlocks.BEASTWARD_TABLET);
    public static final DeferredItem<BlockItem> MARKET_SPICE_CRATE = ITEMS.registerSimpleBlockItem(ModBlocks.MARKET_SPICE_CRATE);
    public static final DeferredItem<BlockItem> DRIED_HERB_BUNDLE = ITEMS.registerSimpleBlockItem(ModBlocks.DRIED_HERB_BUNDLE);
    public static final DeferredItem<BlockItem> SILVERWOOD_SPIRAL_STAIR = ITEMS.registerSimpleBlockItem(ModBlocks.SILVERWOOD_SPIRAL_STAIR);
    /** Goes on a side of these steps. */
    public static final DeferredItem<Item> SILVERWOOD_RAILING = ITEMS.registerItem("silverwood_railing", Item::new,
            props -> props.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.witch_atelier.silverwood_railing.lore")
                    .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false))))));
    public static final DeferredItem<BlockItem> SPELL_DETECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.SPELL_DETECTOR);

    // Rare Witch Hat Atelier Plants (placeable; culinary & medicinal varieties are also edible!)
    public static final DeferredItem<BlockItem> AZUREMOON_FLOWER = ITEMS.registerSimpleBlockItem(ModBlocks.AZUREMOON_FLOWER);
    public static final DeferredItem<BlockItem> DIADEM_HERB = ITEMS.registerSimpleBlockItem(ModBlocks.DIADEM_HERB);
    public static final DeferredItem<BlockItem> GUARD_BRIAR = ITEMS.registerSimpleBlockItem(ModBlocks.GUARD_BRIAR);
    public static final DeferredItem<BlockItem> MILLFLOWER = ITEMS.registerSimpleBlockItem(ModBlocks.MILLFLOWER);
    public static final DeferredItem<BlockItem> SEABRIAR = ITEMS.registerSimpleBlockItem(ModBlocks.SEABRIAR);
    public static final DeferredItem<BlockItem> SLEEPING_WILLOW = ITEMS.registerSimpleBlockItem(ModBlocks.SLEEPING_WILLOW);
    public static final DeferredItem<BlockItem> THORNBARK = ITEMS.registerSimpleBlockItem(ModBlocks.THORNBARK);
    public static final DeferredItem<TranquileafBlockItem> TRANQUILEAF = ITEMS.registerItem(
            "tranquileaf",
            props -> new TranquileafBlockItem(ModBlocks.TRANQUILEAF.get(), props),
            props -> props.useBlockDescriptionPrefix().food(new FoodProperties.Builder()
                    .nutrition(1).saturationModifier(0.2F).alwaysEdible().build())
    );
    public static final DeferredItem<BlockItem> HORNCAPS = registerEdiblePlant(ModBlocks.HORNCAPS, 3, 0.4F);
    public static final DeferredItem<BlockItem> BLAZE_BEAN = registerEdiblePlant(ModBlocks.BLAZE_BEAN, 3, 0.5F);
    public static final DeferredItem<BlockItem> CARAPACE_YAM = registerEdiblePlant(ModBlocks.CARAPACE_YAM, 5, 0.6F);
    public static final DeferredItem<BlockItem> CLIMBING_DEWBERRY = registerEdiblePlant(ModBlocks.CLIMBING_DEWBERRY, 4, 0.5F);
    public static final DeferredItem<BlockItem> WILLOWGRAPE = registerEdiblePlant(ModBlocks.WILLOWGRAPE, 3, 0.4F);
    public static final DeferredItem<BlockItem> MOUNTAIN_APPLE = registerEdiblePlant(ModBlocks.MOUNTAIN_APPLE, 4, 0.4F);
    public static final DeferredItem<BlockItem> HONEYTREE_BULB = registerEdiblePlant(ModBlocks.HONEYTREE_BULB, 5, 0.6F);

    // Core Silverwood & Atelier Items
    public static final DeferredItem<SilverwoodSeedItem> SILVERWOOD_SEED = ITEMS.registerItem(
            "silverwood_seed",
            SilverwoodSeedItem::new,
            props -> props.food(new FoodProperties.Builder()
                    .nutrition(2)
                    .saturationModifier(0.2F)
                    .alwaysEdible()
                    .build())
    );

    public static final DeferredItem<SilverwoodKnifeItem> SILVERWOOD_KNIFE = ITEMS.registerItem(
            "silverwood_knife",
            SilverwoodKnifeItem::new,
            props -> props
                    .durability(100)
                    .stacksTo(1)
                    .attributes(ItemAttributeModifiers.builder()
                            .add(
                                    Attributes.ATTACK_DAMAGE,
                                    new AttributeModifier(
                                            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "knife_attack_damage"),
                                            3.0,
                                            AttributeModifier.Operation.ADD_VALUE
                                    ),
                                    EquipmentSlotGroup.MAINHAND
                            )
                            .add(
                                    Attributes.ATTACK_SPEED,
                                    new AttributeModifier(
                                            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "knife_attack_speed"),
                                            -1.8,
                                            AttributeModifier.Operation.ADD_VALUE
                                    ),
                                    EquipmentSlotGroup.MAINHAND
                            )
                            .build())
    );

    public static final DeferredItem<Item> SILVERWOOD_FIBER = ITEMS.registerSimpleItem("silverwood_fiber");
    public static final DeferredItem<Item> SILVERWOOD_TWIG = ITEMS.registerSimpleItem("silverwood_twig");
    public static final DeferredItem<Item> SILVERWOOD_STICK = ITEMS.registerSimpleItem("silverwood_stick");

    public static final DeferredItem<WoodBloodStickItem> WOOD_BLOOD_STICK = ITEMS.registerItem(
            "wood_blood_stick",
            WoodBloodStickItem::new,
            props -> props.durability(64).stacksTo(1)
    );

    // Base Conjuring Ink + All Canon Magical Dye Ink Variants
    public static final DeferredItem<MagicInkItem> MAGIC_INK = ITEMS.registerItem(
            "magic_ink",
            MagicInkItem::new,
            props -> props.durability(MagicInkItem.MAX_INK).stacksTo(1)
    );
    // Liquid colors (ARGB) are the bright tone of each bottle texture; Invisible Ink is mostly see-through.
    public static final DeferredItem<MagicInkItem> AZUREMOON_INK = registerInkVariant("azuremoon_ink", ChatFormatting.AQUA, 0xFF38C0CE);
    public static final DeferredItem<MagicInkItem> WATERPROOF_INK = registerInkVariant("waterproof_ink", ChatFormatting.DARK_AQUA, 0xFF1C7294);
    public static final DeferredItem<MagicInkItem> LUMINOUS_INK = registerInkVariant("luminous_ink", ChatFormatting.YELLOW, 0xFFECB226);
    public static final DeferredItem<MagicInkItem> INVISIBLE_INK = registerInkVariant("invisible_ink", ChatFormatting.WHITE, 0x38E4F0FA);
    public static final DeferredItem<MagicInkItem> CRIMSON_INK = registerInkVariant("crimson_ink", ChatFormatting.RED, 0xFFB62234);
    public static final DeferredItem<MagicInkItem> VERDANT_INK = registerInkVariant("verdant_ink", ChatFormatting.GREEN, 0xFF2C9A48);
    public static final DeferredItem<MagicInkItem> SOMNUS_INK = registerInkVariant("somnus_ink", ChatFormatting.BLUE, 0xFF6662B8);
    public static final DeferredItem<MagicInkItem> GILDED_INK = registerInkVariant("gilded_ink", ChatFormatting.GOLD, 0xFFD09E2A);
    public static final DeferredItem<MagicInkItem> AMETHYST_INK = registerInkVariant("amethyst_ink", ChatFormatting.LIGHT_PURPLE, 0xFF8E44CA);
    public static final DeferredItem<MagicInkItem> AMBER_HONEY_INK = registerInkVariant("amber_honey_ink", ChatFormatting.GOLD, 0xFFD47A18);

    public static final DeferredItem<Item> CREATIVE_INK = ITEMS.registerItem(
            "creative_ink",
            Item::new,
            props -> props.stacksTo(1).rarity(Rarity.EPIC).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
    );

    public static final DeferredItem<SymbolTomeItem> SYMBOL_TOME = ITEMS.registerItem(
            "symbol_tome",
            SymbolTomeItem::new,
            props -> props.stacksTo(1).rarity(Rarity.RARE)
    );

    public static final DeferredItem<SealScrollItem> SEAL_SCROLL = ITEMS.registerItem(
            "seal_scroll",
            SealScrollItem::new,
            props -> props.stacksTo(16)
    );

    public static final DeferredItem<CodexItem> CODEX = ITEMS.registerItem(
            "codex",
            CodexItem::new,
            props -> props.stacksTo(1)
    );

    public static final DeferredItem<MagicPenItem> MAGIC_PEN = ITEMS.registerItem(
            "magic_pen",
            MagicPenItem::new,
            props -> props.stacksTo(1)
    );

    /** Not in the creative tab and without a recipe: only {@code /give} hands them out. See {@link ObserverGoggles}. */
    public static final DeferredItem<Item> OBSERVER_GOGGLES = ITEMS.registerItem("observer_goggles", Item::new, ObserverGoggles::properties);

    // Dyeable Atelier Mage Attire (hat, mantle/robe, leggings & boots)
    public static final DeferredItem<Item> MAGE_HAT = ITEMS.registerItem(
            "mage_hat",
            Item::new,
            props -> props.humanoidArmor(ModArmorMaterials.MAGE_ATTIRE, ArmorType.HELMET)
    );
    public static final DeferredItem<Item> MAGE_ROBE = ITEMS.registerItem(
            "mage_robe",
            Item::new,
            props -> props.humanoidArmor(ModArmorMaterials.MAGE_ATTIRE, ArmorType.CHESTPLATE)
    );
    public static final DeferredItem<Item> MAGE_LEGGINGS = ITEMS.registerItem(
            "mage_leggings",
            Item::new,
            props -> props.humanoidArmor(ModArmorMaterials.MAGE_ATTIRE, ArmorType.LEGGINGS)
    );
    public static final DeferredItem<Item> MAGE_BOOTS = ITEMS.registerItem(
            "mage_boots",
            Item::new,
            props -> props.humanoidArmor(ModArmorMaterials.MAGE_ATTIRE, ArmorType.BOOTS)
    );

    public static final DeferredItem<SpawnEggItem> MAGE_SPAWN_EGG = ITEMS.registerItem(
            "mage_spawn_egg",
            SpawnEggItem::new,
            props -> props.spawns(ModEntities.MAGE.get())
    );

    private static DeferredItem<BlockItem> registerEdiblePlant(
            DeferredBlock<? extends Block> block,
            int nutrition,
            float saturation
    ) {
        return ITEMS.registerSimpleBlockItem(
                block,
                props -> props.food(new FoodProperties.Builder()
                        .nutrition(nutrition)
                        .saturationModifier(saturation)
                        .build())
        );
    }

    private static DeferredItem<MagicInkItem> registerInkVariant(String name, ChatFormatting color, int liquidColor) {
        String effectKey = "item.witch_atelier." + name + ".effect";
        return ITEMS.registerItem(
                name,
                props -> new MagicInkItem(props, color, liquidColor, effectKey),
                props -> props.durability(MagicInkItem.MAX_INK).stacksTo(1)
        );
    }

    private ModItems() {
    }
}
