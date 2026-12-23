package com.witchatelier.mc.effect;

import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModMobEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;

public class SilverwoodParasiteMobEffect extends MobEffect {
    private static final int EFFECT_DURATION = 168000;
    private static final int EFFECT_AMPLIFIER = 1;
    private static final int TERMINAL_DURATION = 20;

    public SilverwoodParasiteMobEffect() {
        super(MobEffectCategory.HARMFUL, 0x9EB8D6);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration == TERMINAL_DURATION;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (isStandingOnGrass(entity)) {
            entity.kill(level);
        }
        return true;
    }

    @Override
    public void onMobHurt(ServerLevel level, LivingEntity entity, int amplifier, DamageSource damageSource, float amount) {
        entity.addEffect(createInstance(false));
    }

    @Override
    public void onMobRemoved(ServerLevel level, LivingEntity entity, int amplifier, Entity.RemovalReason reason) {
        if (reason != Entity.RemovalReason.KILLED || !isStandingOnGrass(entity)) {
            return;
        }
        level.setBlock(entity.blockPosition(), ModBlocks.SILVERWOOD_SAPLING.get().defaultBlockState(), 3);
    }

    public static MobEffectInstance createInstance(boolean showParticles) {
        return new MobEffectInstance(
                ModMobEffects.SILVERWOOD_PARASITE,
                EFFECT_DURATION,
                EFFECT_AMPLIFIER,
                true,
                showParticles
        );
    }

    private static boolean isStandingOnGrass(LivingEntity entity) {
        return entity.level().getBlockState(entity.blockPosition().below()).is(Blocks.GRASS_BLOCK);
    }
}
