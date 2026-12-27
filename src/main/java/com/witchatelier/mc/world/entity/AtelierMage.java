package com.witchatelier.mc.world.entity;

import com.witchatelier.mc.registry.ModItems;
import com.witchatelier.mc.magic.Deeds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Mage living in an ordinary house of a mage island. Peaceful, until someone steals from the house.
 * Their magic is still to be decided: for now they chase thieves and hit them (first goal of {@link #registerGoals}).
 */
public class AtelierMage extends PathfinderMob implements NeutralMob {
    /** A thief is chased for a minute, or until out of reach. */
    private static final int CHASE_TICKS = 60 * 20;
    private static final double CHASE_RANGE = 40.0;
    /** A mage who cannot walk back home gets there by magic, once calm for this long. */
    private static final int LOST_TICKS = 60 * 20;
    /** An island has close to two hundred mages: those with nobody around stand still instead of thinking. */
    private static final double WATCH_RANGE = 32.0;

    /** What the mage guards: the house, and any annex merged with it. */
    private List<BoundingBox> rooms = List.of();
    private long angerEndTime = -1L;
    private @Nullable EntityReference<LivingEntity> angerTarget;
    private int ticksAwayFromHome;
    private boolean watched = true;

    public AtelierMage(EntityType<? extends AtelierMage> type, Level level) {
        super(type, level);
        this.getNavigation().setCanOpenDoors(true);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, CHASE_RANGE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1.0));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Walls do not hide a thief: the chase often starts from another floor
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, this::isAngryAt));
    }

    /** Settles the mage in a house: the boxes are what they guard, walls included. */
    public void settle(List<BoundingBox> rooms, BlockPos door) {
        this.rooms = List.copyOf(rooms);
        int radius = 0;
        for (BoundingBox room : rooms) {
            radius = Math.max(radius, Math.max(
                    Math.max(door.getX() - room.minX(), room.maxX() - door.getX()),
                    Math.max(door.getZ() - room.minZ(), room.maxZ() - door.getZ())));
        }
        this.setHomeTo(door, radius + 2);
        this.setPersistenceRequired();
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.MAGIC_PEN.get()));
    }

    /** For a mage without a house, who strolls around and guards nothing. */
    public void settleOutdoors(BlockPos pos) {
        this.settle(List.of(), pos);
        this.setHomeTo(pos, 16);
    }

    public boolean owns(BlockPos pos) {
        for (BoundingBox room : this.rooms) {
            if (room.isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    /** Home has no limits during a chase, or mages would let go of the thief at the end of the street. */
    @Override
    public boolean isWithinHome(BlockPos pos) {
        return this.isAngry() || super.isWithinHome(pos);
    }

    @Override
    public boolean isWithinHome(Vec3 pos) {
        return this.isAngry() || super.isWithinHome(pos);
    }

    /** Something was taken from the house. */
    public void catchThief(ServerPlayer thief) {
        if (!this.isAlive() || thief.isCreative() || thief.isSpectator() || this.level().getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        boolean alreadyChasing = this.isAngry() && this.angerTarget != null && this.angerTarget.matches(thief);
        this.setPersistentAngerTarget(EntityReference.of(thief));
        this.startPersistentAngerTimer();
        this.setTarget(thief);
        if (!alreadyChasing) {
            this.playSound(SoundEvents.VILLAGER_NO, 1.2F, this.getVoicePitch());
            Deeds.done(thief, Deeds.CAUGHT);
            thief.sendOverlayMessage(Component.translatable("message.witch_atelier.mage.thief").withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide() && (this.tickCount + this.getId()) % 20 == 0) {
            this.watched = this.isAngry() || !this.isWithinHome() || !this.onGround() || this.isInWater()
                    || this.level().hasNearbyAlivePlayer(this.getX(), this.getY(), this.getZ(), WATCH_RANGE);
        }
        super.tick();
    }

    @Override
    public boolean isEffectiveAi() {
        return super.isEffectiveAi() && (this.watched || this.isAngry());
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        this.updatePersistentAnger(level, false);
        LivingEntity target = this.getTarget();
        if (target != null && this.distanceToSqr(target) > CHASE_RANGE * CHASE_RANGE) {
            this.stopBeingAngry();
        }
        if (this.hasHome() && !this.isAngry() && !this.isWithinHome()) {
            if (++this.ticksAwayFromHome > LOST_TICKS) {
                this.ticksAwayFromHome = 0;
                BlockPos home = this.getHomePosition();
                if (level.isLoaded(home) && level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(Vec3.atBottomCenterOf(home)))) {
                    this.getNavigation().stop();
                    this.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                }
            }
        } else {
            this.ticksAwayFromHome = 0;
        }
        super.customServerAiStep(level);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        if (this.rooms.isEmpty()) {
            // Spawn egg or command: the mage claims what is around
            BlockPos pos = this.blockPosition();
            this.settle(List.of(new BoundingBox(pos.getX() - 5, pos.getY() - 1, pos.getZ() - 5, pos.getX() + 5, pos.getY() + 4, pos.getZ() + 5)), pos);
        }
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("rooms", BoundingBox.CODEC.listOf(), this.rooms);
        this.addPersistentAngerSaveData(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.rooms = input.read("rooms", BoundingBox.CODEC.listOf())
                // Mages saved before houses could be merged
                .or(() -> input.read("house", BoundingBox.CODEC).map(List::of))
                .orElse(List.of());
        this.readPersistentAngerSaveData(this.level(), input);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return false;
    }

    @Override
    public long getPersistentAngerEndTime() {
        return this.angerEndTime;
    }

    @Override
    public void setPersistentAngerEndTime(long endTime) {
        this.angerEndTime = endTime;
    }

    @Override
    public @Nullable EntityReference<LivingEntity> getPersistentAngerTarget() {
        return this.angerTarget;
    }

    @Override
    public void setPersistentAngerTarget(@Nullable EntityReference<LivingEntity> target) {
        this.angerTarget = target;
    }

    @Override
    public void startPersistentAngerTimer() {
        this.setTimeToRemainAngry(CHASE_TICKS);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }
}
