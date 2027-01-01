package com.witchatelier.mc.registry;

import com.mojang.serialization.MapCodec;
import com.witchatelier.core.worldgen.ZozahPeninsula;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.world.gen.ZozahFieldFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModWorldgen {
    public static final ResourceKey<NoiseGeneratorSettings> ZOZAH_NOISE_SETTINGS = ResourceKey.create(
            Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "zozah")
    );

    public static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, WitchAtelierMod.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends DensityFunction>, MapCodec<ZozahFieldFunction>> ZOZAH_FIELD =
            DENSITY_FUNCTION_TYPES.register("zozah_field", () -> ZozahFieldFunction.CODEC);

    private static final double VANILLA_DEFAULT_BORDER_THRESHOLD = 59_000_000.0;

    public static boolean isZozahWorld(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noiseGen
                && noiseGen.generatorSettings().is(ZOZAH_NOISE_SETTINGS);
    }

    /**
     * Applies the automatic World Border centered on (0, 0) when a Witch Hat Overworld loads
     * with the untouched vanilla default border, while respecting manual {@code /worldborder} overrides.
     */
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (!isZozahWorld(level.getChunkSource().getGenerator())) {
            return;
        }
        WorldBorder border = level.getWorldBorder();
        if (border.getSize() >= VANILLA_DEFAULT_BORDER_THRESHOLD) {
            border.setCenter(0.0, 0.0);
            border.setSize(ZozahPeninsula.WORLD_BORDER_SIZE);
        }
    }

    private ModWorldgen() {
    }
}
