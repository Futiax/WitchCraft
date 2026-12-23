package com.witchatelier.mc.registry;

import com.google.common.collect.ImmutableSet;
import com.witchatelier.mc.WitchAtelierMod;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModVillagers {
    public static final DeferredRegister<PoiType> POI_TYPES =
            DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, WitchAtelierMod.MOD_ID);

    public static final DeferredRegister<VillagerProfession> VILLAGER_PROFESSIONS =
            DeferredRegister.create(Registries.VILLAGER_PROFESSION, WitchAtelierMod.MOD_ID);

    public static final ResourceKey<PoiType> ATELIER_MERCHANT_POI_KEY = ResourceKey.create(
            Registries.POINT_OF_INTEREST_TYPE,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "atelier_merchant")
    );

    public static final DeferredHolder<PoiType, PoiType> ATELIER_MERCHANT_POI = POI_TYPES.register(
            "atelier_merchant",
            () -> new PoiType(
                    ImmutableSet.copyOf(ModBlocks.INKWELL.get().getStateDefinition().getPossibleStates()),
                    1,
                    1
            )
    );

    public static final DeferredHolder<VillagerProfession, VillagerProfession> ATELIER_MERCHANT =
            VILLAGER_PROFESSIONS.register(
                    "atelier_merchant",
                    () -> new VillagerProfession(
                            Component.translatable("entity.minecraft.villager.witch_atelier.atelier_merchant"),
                            holder -> holder.is(ATELIER_MERCHANT_POI_KEY),
                            holder -> holder.is(ATELIER_MERCHANT_POI_KEY),
                            ImmutableSet.of(),
                            ImmutableSet.of(),
                            SoundEvents.BOTTLE_FILL,
                            buildTradeSets()
                    )
            );

    private static Int2ObjectMap<ResourceKey<TradeSet>> buildTradeSets() {
        Int2ObjectOpenHashMap<ResourceKey<TradeSet>> map = new Int2ObjectOpenHashMap<>();
        for (int level = 1; level <= 5; level++) {
            map.put(level, ResourceKey.create(
                    Registries.TRADE_SET,
                    Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "atelier_merchant/level_" + level)
            ));
        }
        return Int2ObjectMaps.unmodifiable(map);
    }

    private ModVillagers() {
    }
}
