package com.witchatelier.mc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Canon Witch Hat Atelier botanical plant block (herbs, flowers, fungi, and protective briars).
 */
public class AtelierPlantBlock extends FlowerBlock {
    private final boolean thorny;

    public AtelierPlantBlock(
            Holder<MobEffect> suspiciousStewEffect,
            float effectDurationSeconds,
            boolean thorny,
            BlockBehaviour.Properties properties
    ) {
        super(suspiciousStewEffect, effectDurationSeconds, properties);
        this.thorny = thorny;
    }

    @Override
    protected void entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean intersects
    ) {
        if (this.thorny && entity instanceof LivingEntity) {
            entity.makeStuckInBlock(state, new Vec3(0.75, 0.85, 0.75));
            if (level instanceof ServerLevel serverLevel && !entity.isShiftKeyDown()) {
                Vec3 move = entity.isClientAuthoritative()
                        ? entity.getKnownMovement()
                        : entity.oldPosition().subtract(entity.position());
                if (move.horizontalDistanceSqr() > 0.0001) {
                    entity.hurtServer(serverLevel, level.damageSources().sweetBerryBush(), 1.0F);
                }
            }
        }
    }
}
