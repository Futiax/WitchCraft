package com.witchatelier.mc.world.entity;

import com.witchatelier.mc.registry.ModEntities;
import com.witchatelier.mc.registry.ModVillagers;
import com.witchatelier.mc.world.structure.MageIslandWardData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Everyone living on a mage island is a mage, except the staff: shop merchants and infirmary nurses.
 * Any other villager found there, however it came, becomes a mage.
 */
public final class IslandResidents {
    private static final String STAFF_TAG = "witch_atelier.island_staff";
    private static final int CHECK_INTERVAL = 20;

    private IslandResidents() {
    }

    /** Hires a villager for good: with some experience, villagers never lose their profession nor take another one. */
    public static void employ(Villager villager, ServerLevel level, ResourceKey<VillagerProfession> profession) {
        villager.addTag(STAFF_TAG);
        villager.setPersistenceRequired();
        villager.setVillagerData(villager.getVillagerData().withProfession(level.registryAccess(), profession));
        villager.setVillagerXp(Math.max(1, villager.getVillagerXp()));
    }

    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Villager villager) || !(villager.level() instanceof ServerLevel level)
                || (villager.tickCount > 1 && (villager.tickCount + villager.getId()) % CHECK_INTERVAL != 0)
                || !villager.isAlive() || villager.entityTags().contains(STAFF_TAG)
                || !MageIslandWardData.isOnIsland(level, villager.blockPosition())) {
            return;
        }
        if (isMerchant(villager)) {
            employ(villager, level, ModVillagers.ATELIER_MERCHANT.unwrapKey().orElseThrow());
            return;
        }
        villager.convertTo(ModEntities.MAGE.get(), ConversionParams.single(villager, false, false),
                mage -> mage.settleOutdoors(mage.blockPosition()));
    }

    /** Merchants of islands generated before the staff was marked may still be waiting for their first job. */
    private static boolean isMerchant(Villager villager) {
        return villager.getVillagerData().profession().is(ModVillagers.ATELIER_MERCHANT.unwrapKey().orElseThrow())
                || (villager.getVillagerData().profession().is(VillagerProfession.NONE)
                        && villager.isPersistenceRequired() && !villager.hasCustomName());
    }
}
