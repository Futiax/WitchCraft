package com.witchatelier.mc.registry;

import com.mojang.serialization.Codec;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.SealPage;
import com.witchatelier.mc.magic.SoleInk;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, WitchAtelierMod.MOD_ID);

    /// Id of the symbol described by a Symbol Tome.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SYMBOL =
            DATA_COMPONENTS.registerComponentType("symbol", builder -> builder
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /// What is drawn under a pair of boots.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SoleInk>> SOLE_INK =
            DATA_COMPONENTS.registerComponentType("sole_ink", builder -> builder
                    .persistent(SoleInk.CODEC)
                    .networkSynchronized(SoleInk.STREAM_CODEC));

    /// The seal drawn on a scroll.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SealPage>> SEAL_PAGE =
            DATA_COMPONENTS.registerComponentType("seal_page", builder -> builder
                    .persistent(SealPage.CODEC)
                    .networkSynchronized(SealPage.STREAM_CODEC));

    private ModDataComponents() {
    }
}
