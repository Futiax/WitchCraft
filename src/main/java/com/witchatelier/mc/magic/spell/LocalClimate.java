package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** The climate of a place: its dimension, its biome, how high it is, and the weather if it is out in the open. */
final class LocalClimate {
    /** Where water vanishes at once: not much hotter than a desert, but far drier. */
    private static final double THIRSTY = -0.4;
    /** Of the void around the islands of the End. */
    private static final int VOID = -20;
    /** Same as the game: above this height over the sea, the air gets colder by that much for each block. */
    private static final int SNOW_LINE = 17;
    private static final float COLDER = 0.05F / 40.0F;

    private LocalClimate() {
    }

    static Climate at(ServerLevel level, BlockPos pos) {
        boolean soaked = level.getFluidState(pos).is(FluidTags.WATER);
        double drowned = soaked ? 1.0 : 0.0;
        if (level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos)) {
            return new Climate(Climate.degrees(level.getBiome(pos).value().getModifiedClimateSettings().temperature()), THIRSTY, drowned, 0.0);
        }
        if (level.dimension() == Level.END) {
            return new Climate(VOID, 0.1, drowned, 0.0);
        }
        Biome.ClimateSettings climate = level.getBiome(pos).value().getModifiedClimateSettings();
        float temperature = climate.temperature() - Math.max(0, pos.getY() - level.getSeaLevel() - SNOW_LINE) * COLDER;
        boolean storm = level.isThundering();
        double rain = switch (level.precipitationAt(pos)) {
            case RAIN -> storm ? 1.0 : 0.6;
            case SNOW -> 0.3;
            case NONE -> 0.0;
        };
        double gust = !level.isRaining() || soaked || !level.canSeeSky(pos) ? 0.0 : storm ? 0.4 : 0.15;
        return new Climate(Climate.degrees(temperature), climate.downfall(), Math.max(rain, drowned), gust);
    }
}
