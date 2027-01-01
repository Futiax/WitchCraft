package com.witchatelier.mc.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.worldgen.ZozahPeninsula;
import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * 2D seeded {@link DensityFunction} shaping vanilla Overworld climate &amp; terrain channels
 * into a procedural Zozah Peninsula for the {@code witch_atelier:witch_hat} world preset.
 */
public record ZozahFieldFunction(String channelName, DensityFunction base) implements DensityFunction {
    public static final MapCodec<ZozahFieldFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("channel").forGetter(ZozahFieldFunction::channelName),
            DensityFunction.CODEC.fieldOf("base").forGetter(ZozahFieldFunction::base)
    ).apply(instance, ZozahFieldFunction::new));

    private static final Identifier WARP_X_SEED = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "zozah_warp_x");
    private static final Identifier WARP_Z_SEED = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "zozah_warp_z");
    private static final Identifier DETAIL_SEED = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "zozah_detail");

    @Override
    public DensitySampler compileSampler(DensityFunction.CompileContext context) {
        ZozahPeninsula.Channel channel = ZozahPeninsula.Channel.byId(this.channelName);
        DensitySampler baseSampler = this.base.compileSampler(context);
        SimplexNoise warpX = new SimplexNoise(context.createRandom(WARP_X_SEED), true);
        SimplexNoise warpZ = new SimplexNoise(context.createRandom(WARP_Z_SEED), true);
        SimplexNoise detail = new SimplexNoise(context.createRandom(DETAIL_SEED), true);
        return new Sampler(channel, baseSampler, warpX, warpZ, detail);
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return new ZozahFieldFunction(this.channelName, rule.rewrite(this.base));
    }

    @Override
    public Interval range() {
        return Interval.of(-1.0F, 1.0F);
    }

    @Override
    public @DensityFunction.Axes int domainAxes() {
        return AXIS_X | AXIS_Z;
    }

    @Override
    public MapCodec<ZozahFieldFunction> codec() {
        return CODEC;
    }

    private record Sampler(
            ZozahPeninsula.Channel channel,
            DensitySampler baseSampler,
            SimplexNoise warpX,
            SimplexNoise warpZ,
            SimplexNoise detail
    ) implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            this.baseSampler.sampleVolume(context, outputBuffer, volume);
            int sizeY = volume.sizeY();
            for (int x = 0; x < volume.sizeX(); x++) {
                int blockX = volume.blockX(x);
                for (int z = 0; z < volume.sizeZ(); z++) {
                    int blockZ = volume.blockZ(z);
                    int index = volume.indexUnchecked(x, 0, z);
                    float value = this.shape(blockX, blockZ, outputBuffer.get(index));
                    outputBuffer.setRange(index, sizeY, value);
                }
            }
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            return this.shape(blockX, blockZ, this.baseSampler.sampleValue(context, blockX, blockY, blockZ));
        }

        private float shape(int blockX, int blockZ, float vanilla) {
            float wx = (float) this.warpX.get(blockX * 0.00125, blockZ * 0.00125);
            float wz = (float) this.warpZ.get(blockX * 0.00125, blockZ * 0.00125);
            float det = (float) (0.65 * this.detail.get(blockX * 0.0045, blockZ * 0.0045)
                    + 0.35 * this.detail.get(blockX * 0.014, blockZ * 0.014));
            return ZozahPeninsula.sample(this.channel, blockX, blockZ, vanilla, wx, wz, det);
        }
    }
}
