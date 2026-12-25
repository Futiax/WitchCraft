package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.world.entity.AtelierMage;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, WitchAtelierMod.MOD_ID);

    /** Not a monster, or the tower's ward would keep mages off their own island. */
    public static final DeferredHolder<EntityType<?>, EntityType<AtelierMage>> MAGE =
            ENTITY_TYPES.register("mage", id -> EntityType.Builder.of(AtelierMage::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .noLootTable()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    private ModEntities() {
    }

    public static void onCreateAttributes(EntityAttributeCreationEvent event) {
        event.put(MAGE.get(), AtelierMage.createAttributes().build());
    }
}
