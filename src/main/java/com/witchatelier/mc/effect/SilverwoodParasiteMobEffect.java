package com.witchatelier.mc.effect;

import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** A seed asleep in its host. It ripens over seven days, and a host that dies on grass leaves a sapling there. */
public class SilverwoodParasiteMobEffect extends MobEffect {
    private static final int TICKS_PER_DAY = 24000;
    private static final int RIPENING_TICKS = 7 * TICKS_PER_DAY;
    /** The seed hatches one second before the effect runs out, while it can still act on its host. */
    private static final int HATCHING_TICK = 20;
    private static final int SILVER_BLUE = 0x9EB8D6;

    public SilverwoodParasiteMobEffect() {
        super(MobEffectCategory.HARMFUL, SILVER_BLUE);
    }

    /** Plants a seed in the host, or sets the one it carries back to its first day. */
    public static void infect(LivingEntity host, boolean visible) {
        host.addEffect(new MobEffectInstance(ModMobEffects.SILVERWOOD_PARASITE, RIPENING_TICKS, 1, true, visible));
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int remaining, int amplifier) {
        return remaining == HATCHING_TICK;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity host, int amplifier) {
        if (hasSoil(level, host.blockPosition())) {
            host.kill(level);
        }
        return true;
    }

    /** A wounded host feeds the seed less: ripening starts over. */
    @Override
    public void onMobHurt(ServerLevel level, LivingEntity host, int amplifier, DamageSource source, float amount) {
        infect(host, false);
    }

    @Override
    public void onMobRemoved(ServerLevel level, LivingEntity host, int amplifier, Entity.RemovalReason reason) {
        BlockPos grave = host.blockPosition();
        if (reason == Entity.RemovalReason.KILLED && hasSoil(level, grave) && level.getBlockState(grave).canBeReplaced()) {
            level.setBlock(grave, ModBlocks.SILVERWOOD_SAPLING.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static boolean hasSoil(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK);
    }
}
