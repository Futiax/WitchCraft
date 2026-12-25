package com.witchatelier.mc.registry;

import com.mojang.serialization.Codec;
import com.witchatelier.mc.magic.SoleInk;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.DataComponents;

public final class ModDataComponents {
    public static final DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "witch_atelier");
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SYMBOL = DATA_COMPONENTS.registerComponentType(
        "symbol", builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8)
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SoleInk>> SOLE_INK = DATA_COMPONENTS.registerComponentType(
        "sole_ink", builder -> builder.persistent(SoleInk.CODEC).networkSynchronized(SoleInk.STREAM_CODEC)
    );

    private ModDataComponents() {
    }
}
