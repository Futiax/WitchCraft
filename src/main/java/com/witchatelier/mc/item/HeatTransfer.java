package com.witchatelier.mc.item;

import com.mojang.serialization.Codec;
import com.witchatelier.mc.WitchAtelierMod;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jspecify.annotations.Nullable;

/**
 * Share of the heat of the ground, or of its cold, that boots let through: from 0 to 1, as if barefoot. Data packs give it, in
 * {@code data/witch_atelier/data_maps/item/heat_transfer.json}.
 */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public final class HeatTransfer {
    /** For boots that nothing tells about, such as those of another mod. */
    private static final double BOOTS = 0.6;

    /** What a level of Fire Protection leaves of it. */
    private static final double PER_LEVEL = 0.8;
    /** Points of protection against fire that the game counts for each of these levels. */
    private static final double PROTECTION = 2.0;

    // Players see it in the tooltips
    private static final Codec<Double> CODEC = Codec.doubleRange(0.0, 1.0);
    private static final DataMapType<Item, Double> ITEMS = DataMapType.builder(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "heat_transfer"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    private HeatTransfer() {
    }

    @SubscribeEvent
    static void onRegister(RegisterDataMapTypesEvent event) {
        event.register(ITEMS);
    }

    /** @param worn on the feet, or nothing */
    public static double of(ItemStack worn) {
        Double known = known(worn);
        return known == null ? 1.0 : known;
    }

    /** Levels of Fire Protection, which insulates. */
    private static int insulation(ItemStack stack) {
        return stack.getEnchantments().entrySet().stream().filter(entry -> entry.getKey().is(Enchantments.FIRE_PROTECTION)).mapToInt(Map.Entry::getValue).sum();
    }

    /**
     * What to multiply the damage of a hot floor by, for the game to leave out the Fire Protection of the boots: they already
     * kept the heat out. That of the rest of the armor goes on as usual.
     */
    public static double uncounted(ServerLevel level, LivingEntity wearer, DamageSource source) {
        double all = EnchantmentHelper.getDamageProtection(level, wearer, source);
        double others = all - PROTECTION * insulation(wearer.getItemBySlot(EquipmentSlot.FEET));
        return CombatRules.getDamageAfterMagicAbsorb(1.0F, (float) Math.max(0.0, others)) / CombatRules.getDamageAfterMagicAbsorb(1.0F, (float) all);
    }

    /** Null if these are no boots. */
    static @Nullable Double known(ItemStack stack) {
        Double given = stack.isEmpty() ? null : stack.typeHolder().getData(ITEMS);
        if (given == null && !stack.is(ItemTags.FOOT_ARMOR)) {
            return null;
        }
        return (given == null ? BOOTS : given) * Math.pow(PER_LEVEL, insulation(stack));
    }
}
