package com.witchatelier.mc.world.entity;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.effect.SilverwoodParasiteMobEffect;
import com.witchatelier.mc.registry.ModItems;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jspecify.annotations.Nullable;

/** Animals smell silverwood seeds lying on the ground, walk up to them and swallow one. */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public class SeedCravingGoal extends Goal {
    private static final int PRIORITY = 5;
    private static final double SMELL_RANGE = 5.0;
    private static final double LOSE_INTEREST_RANGE = 8.0;
    private static final double BITE_RANGE = 2.0;
    private static final double WALK_SPEED = 1.0;

    private final Animal animal;
    private @Nullable ItemEntity seed;
    private int ticksToNextSniff;
    private int ticksToNextPath;

    public SeedCravingGoal(Animal animal) {
        this.animal = animal;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @SubscribeEvent
    public static void giveCraving(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Animal animal && !event.getLevel().isClientSide()) {
            // An animal can join a level more than once: keep a single craving.
            animal.goalSelector.removeAllGoals(goal -> goal instanceof SeedCravingGoal);
            animal.goalSelector.addGoal(PRIORITY, new SeedCravingGoal(animal));
        }
    }

    @Override
    public boolean canUse() {
        if (this.ticksToNextSniff-- > 0) {
            return false;
        }
        this.ticksToNextSniff = reducedTickDelay(20 + this.animal.getRandom().nextInt(20));
        this.seed = this.sniff();
        return this.seed != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.seed != null && isSeed(this.seed) && this.animal.closerThan(this.seed, LOSE_INTEREST_RANGE);
    }

    @Override
    public void start() {
        this.ticksToNextPath = 0;
    }

    @Override
    public void tick() {
        ItemEntity target = this.seed;
        if (target == null || !isSeed(target)) {
            return;
        }
        this.animal.getLookControl().setLookAt(target);
        if (this.animal.closerThan(target, BITE_RANGE)) {
            this.swallowOne(target);
        } else if (this.ticksToNextPath-- <= 0) {
            this.ticksToNextPath = reducedTickDelay(10);
            this.animal.getNavigation().moveTo(target, WALK_SPEED);
        }
    }

    @Override
    public void stop() {
        this.seed = null;
        this.animal.getNavigation().stop();
    }

    private @Nullable ItemEntity sniff() {
        ItemEntity closest = null;
        var area = this.animal.getBoundingBox().inflate(SMELL_RANGE);
        for (ItemEntity item : this.animal.level().getEntitiesOfClass(ItemEntity.class, area, SeedCravingGoal::isSeed)) {
            if (closest == null || this.animal.distanceToSqr(item) < this.animal.distanceToSqr(closest)) {
                closest = item;
            }
        }
        return closest;
    }

    private void swallowOne(ItemEntity target) {
        ItemStack left = target.getItem().copy();
        left.shrink(1);
        if (left.isEmpty()) {
            target.discard();
        } else {
            target.setItem(left);
        }
        SilverwoodParasiteMobEffect.infect(this.animal, true);
        this.seed = null;
    }

    private static boolean isSeed(ItemEntity item) {
        return item.isAlive() && item.getItem().is(ModItems.SILVERWOOD_SEED.get());
    }
}
