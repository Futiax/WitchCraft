package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * Dyeable Atelier mage attire material (wide-brimmed hat, traveling mantle/robe, leggings & boots).
 * Woven from wool and Silverwood fiber: light, highly enchantable, and dyeable like leather armor.
 */
public final class ModArmorMaterials {
    /** Default warm ivory/cream cloth color (#F2ECE1) when undyed or washed in a cauldron. */
    public static final int MAGE_ATTIRE_DEFAULT_RGB = 0xF2ECE1;
    /** Signed 32-bit ARGB equivalent (-856863) matching assets/witch_atelier/equipment/mage_attire.json. */
    public static final int MAGE_ATTIRE_DEFAULT_ARGB = 0xFF000000 | MAGE_ATTIRE_DEFAULT_RGB;

    public static final TagKey<Item> REPAIRS_MAGE_ATTIRE = TagKey.create(
            Registries.ITEM,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "repairs_mage_attire")
    );

    public static final ResourceKey<EquipmentAsset> MAGE_ATTIRE_ASSET = ResourceKey.create(
            EquipmentAssets.ROOT_ID,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "mage_attire")
    );

    public static final ArmorMaterial MAGE_ATTIRE = new ArmorMaterial(
            11,
            createDefenseMap(2, 3, 4, 2, 4),
            22,
            SoundEvents.ARMOR_EQUIP_LEATHER,
            0.0F,
            0.0F,
            REPAIRS_MAGE_ATTIRE,
            MAGE_ATTIRE_ASSET
    );

    private static Map<ArmorType, Integer> createDefenseMap(int boots, int leggings, int chestplate, int helmet, int body) {
        EnumMap<ArmorType, Integer> map = new EnumMap<>(ArmorType.class);
        map.put(ArmorType.BOOTS, boots);
        map.put(ArmorType.LEGGINGS, leggings);
        map.put(ArmorType.CHESTPLATE, chestplate);
        map.put(ArmorType.HELMET, helmet);
        map.put(ArmorType.BODY, body);
        return Map.copyOf(map);
    }

    private ModArmorMaterials() {
    }
}
