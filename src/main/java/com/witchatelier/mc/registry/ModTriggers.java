package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.DeedTrigger;
import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModTriggers {
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, WitchAtelierMod.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, DeedTrigger> DEED = TRIGGERS.register("deed", DeedTrigger::new);

    private ModTriggers() {
    }
}
