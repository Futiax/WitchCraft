package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.effect.SilverwoodParasiteMobEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMobEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, WitchAtelierMod.MOD_ID);

    public static final DeferredHolder<MobEffect, SilverwoodParasiteMobEffect> SILVERWOOD_PARASITE =
            MOB_EFFECTS.register("silverwood_parasite", SilverwoodParasiteMobEffect::new);

    private ModMobEffects() {
    }
}
