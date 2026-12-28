package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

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

    /** Share of a sphere that is water, but not that of a spell. */
    static double pool(ServerLevel level, Vec3 center, double reach) {
        BlockPos middle = BlockPos.containing(center);
        int r = (int) Math.ceil(reach);
        int all = 0;
        int water = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            // One block in four is enough, spread so that even a narrow canal is seen
            if (Math.floorMod(pos.getX() + 2 * pos.getY() + pos.getZ() * 3, 4) != 0 || Vec3.atCenterOf(pos).distanceToSqr(center) > reach * reach) {
                continue;
            }
            all++;
            if (level.isLoaded(pos)) {
                BlockState state = level.getBlockState(pos);
                if (state.getFluidState().is(FluidTags.WATER) && !ConjuredBlocks.isConjured(level, pos, state)) {
                    water++;
                }
            }
        }
        return all == 0 ? 0.0 : (double) water / all;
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
