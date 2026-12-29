package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellSign;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import com.witchatelier.mc.magic.Deeds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What some symbols do to creatures and things, that is neither a movement of the element nor a quantity. */
final class SpellTricks {
    /** How close to someone wrapped the matter around them is felt, in blocks. */
    private static final double CLOAK = 1.0;
    private static final double LINK_REACH = 4.0;
    private static final double CALL_REACH = 24.0;
    /** Steps between the player and the end of the trail they are shown. */
    private static final int TRAIL = 10;

    private final ActiveSeal spell;
    private final Seal seal;
    /** Creatures caught in the same tangle lately. */
    private List<Entity> tangled = new ArrayList<>();
    private List<Entity> tangling = new ArrayList<>();
    /** What came out here, and must first step aside before it can go back. */
    private final Set<UUID> arrived = new HashSet<>();
    private final Set<UUID> sentBack = new HashSet<>();

    SpellTricks(ActiveSeal spell) {
        this.spell = spell;
        this.seal = spell.seal();
    }

    private boolean has(SpellSign sign) {
        return this.seal.count(sign) > 0;
    }

    /** What flies has to be caught at every tick. */
    void everyTick(ServerLevel level) {
        if (has(SpellSign.REFLECTION)) {
            reflect(level);
        }
        if (this.seal.element() == SpellElement.DOORWAY) {
            pass(level, s -> s.seal().element() == SpellElement.DOORWAY, e -> true);
        } else if (has(SpellSign.WINDOWS)) {
            pass(level, s -> s.seal().count(SpellSign.WINDOWS) > 0, SpellTricks::isThing);
        }
    }

    void tick(ServerLevel level, boolean touching) {
        if (touching) {
            this.tangled = this.tangling;
            this.tangling = new ArrayList<>();
            if (this.seal.element() == SpellElement.CALLING) {
                call(level);
            } else if (this.seal.element() == SpellElement.GUIDANCE) {
                guide(level);
            }
            if (has(SpellSign.ENVELOPMENT)) {
                for (Entity entity : ActiveSeal.near(level, this.spell.over(2.5), this.spell::isWrapped)) {
                    ((LivingEntity) entity).addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 0, true, false));
                    if (this.spell.influence().hides()) {
                        hide(level, (LivingEntity) entity);
                    }
                    if (this.spell.throwsMatter()) {
                        cloak(level, (LivingEntity) entity);
                    }
                }
            }
        }
        if (this.tangled.size() > 1) {
            tangle();
        }
        if (has(SpellSign.PUPPETS)) {
            dance(level);
        }
        if (has(SpellSign.MIMICRY)) {
            mimic(level);
        }
    }

    /** What wraps someone keeps the fire off if it can, and is felt by all who come too close. */
    private void cloak(ServerLevel level, LivingEntity wrapped) {
        if (this.spell.influence().smothersFire()) {
            wrapped.extinguishFire();
        }
        if (this.spell.influence().air() > 0.0) {
            wrapped.setAirSupply(wrapped.getMaxAirSupply());
        }
        for (Entity other : ActiveSeal.near(level, wrapped.getBoundingBox().inflate(CLOAK), e -> e != wrapped && e instanceof LivingEntity && this.spell.mayFeel(e))) {
            this.spell.touch(level, other);
        }
    }

    private static boolean isThing(Entity entity) {
        return entity instanceof ItemEntity || entity instanceof Projectile || entity instanceof ExperienceOrb;
    }

    /** Someone feels the spell. */
    void touch(ServerLevel level, LivingEntity living) {
        if (has(SpellSign.ENTWINING)) {
            this.tangling.add(living);
        }
        if (this.spell.influence().hides()) {
            hide(level, living);
        }
    }

    private static void hide(ServerLevel level, LivingEntity living) {
        living.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, true, false));
        Deeds.done(living, Deeds.HIDDEN);
        for (Entity hunter : ActiveSeal.near(level, living.getBoundingBox().inflate(CALL_REACH), e -> e instanceof Mob mob && mob.getTarget() == living)) {
            ((Mob) hunter).setTarget(null);
        }
    }

    /** What happens to {@code first} jumps from one creature to the next, two for each sign. */
    void chain(ServerLevel level, LivingEntity first, Set<UUID> touched, Consumer<LivingEntity> effect) {
        int left = 2 * this.seal.count(SpellSign.LINK);
        Queue<LivingEntity> from = new ArrayDeque<>(List.of(first));
        while (left > 0 && !from.isEmpty()) {
            LivingEntity last = from.remove();
            List<Entity> next = ActiveSeal.near(level, last.getBoundingBox().inflate(LINK_REACH), e -> e instanceof LivingEntity && e != this.spell.caster()
                    && !touched.contains(e.getUUID()) && this.spell.mayFeel(e));
            next.sort(Comparator.comparingDouble(last::distanceToSqr));
            for (Entity entity : next.subList(0, Math.min(left, next.size()))) {
                touched.add(entity.getUUID());
                Vec3 start = ActiveSeal.middle(last);
                Vec3 way = ActiveSeal.middle(entity).subtract(start);
                for (int i = 0; i <= 6; i++) {
                    Vec3 at = start.add(way.scale(i / 6.0));
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
                effect.accept((LivingEntity) entity);
                from.add((LivingEntity) entity);
                left--;
            }
        }
    }

    private void tangle() {
        Vec3 sum = Vec3.ZERO;
        for (Entity entity : this.tangled) {
            sum = sum.add(entity.position());
        }
        Vec3 knot = sum.scale(1.0 / this.tangled.size());
        for (Entity entity : this.tangled) {
            Vec3 to = knot.subtract(entity.position());
            if (entity.isAlive() && to.length() > 0.8) {
                ActiveSeal.push(entity, to.normalize().scale(Math.min(0.4, 0.25 * to.length())).add(0.0, entity.onGround() ? 0.1 : 0.0, 0.0), 0.6);
            }
        }
    }

    private void dance(ServerLevel level) {
        double reach = this.spell.reach();
        for (Entity entity : this.spell.entities(level, this.spell.around(reach), ItemEntity.class::isInstance)) {
            int own = Math.floorMod(entity.getUUID().hashCode(), 360);
            double angle = Math.toRadians(own) + 0.08 * this.spell.age() * (own % 2 == 0 ? 1.0 : -1.0);
            Vec3 goal = this.spell.onSurface(angle).scale(Math.min(0.6 * reach, 0.7 + own % 3 * 0.5))
                    .add(this.spell.normal().scale(1.2 + 0.5 * Math.sin(0.15 * this.spell.age() + own)));
            Vec3 to = this.spell.center().add(goal).subtract(ActiveSeal.middle(entity));
            entity.setDeltaMovement(to.scale(0.25).add(0.0, entity.getGravity(), 0.0));
            entity.needsSync = true;
        }
    }

    private void mimic(ServerLevel level) {
        ServerPlayer caster = this.spell.caster();
        if (caster.hasDisconnected() || caster.level() != level || !caster.isAlive()) {
            return;
        }
        Vec3 step = caster.getKnownMovement();
        for (Entity entity : this.spell.entities(level, this.spell.around(this.spell.reach()), e -> e instanceof Mob)) {
            Mob mob = (Mob) entity;
            mob.getNavigation().stop();
            mob.setYRot(caster.getYRot());
            mob.setYHeadRot(caster.getYHeadRot());
            mob.setYBodyRot(caster.getYRot());
            mob.setXRot(caster.getXRot());
            boolean jumps = step.y > 0.2 && mob.onGround();
            mob.setDeltaMovement(step.x, jumps ? 0.42 : mob.getDeltaMovement().y, step.z);
            mob.needsSync = true;
            if (caster.isSwinging() && !mob.isSwinging()) {
                mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            }
        }
    }

    // ------------------------------------------------------------------ guidance and calling

    private void call(ServerLevel level) {
        double reach = Math.min(CALL_REACH, (8.0 + 6.0 * this.spell.power()) * this.seal.reach());
        for (Entity entity : this.spell.entities(level, this.spell.around(reach), Mob.class::isInstance)) {
            Mob mob = (Mob) entity;
            if (mob.position().distanceTo(this.spell.center()) < 1.5 + this.spell.radius()) {
                mob.getNavigation().stop();
            } else {
                walk(mob, this.spell.center());
            }
        }
    }

    private static void walk(Mob mob, Vec3 to) {
        mob.setTarget(null);
        mob.getNavigation().moveTo(to.x, to.y, to.z, 1.0);
    }

    /** Creatures go where the signs point. Players see the way home. */
    private void guide(ServerLevel level) {
        Vec3 aim = this.spell.aim();
        Vec3 way = new Vec3(aim.x, 0.0, aim.z);
        for (Entity entity : this.spell.entities(level, this.spell.around(Math.max(4.0, this.spell.reach())), LivingEntity.class::isInstance)) {
            if (entity instanceof ServerPlayer player) {
                GlobalPos home = home(level, player);
                if (home.dimension().equals(level.dimension())) {
                    trail(level, player, Vec3.atCenterOf(home.pos()));
                }
            } else if (entity instanceof Mob mob && way.length() > 0.1) {
                walk(mob, mob.position().add(way.normalize().scale(8.0)));
            }
        }
    }

    private static GlobalPos home(ServerLevel level, ServerPlayer player) {
        ServerPlayer.RespawnConfig config = player.getRespawnConfig();
        return config != null ? config.respawnData().globalPos() : level.getServer().overworld().getRespawnData().globalPos();
    }

    private static void trail(ServerLevel level, ServerPlayer player, Vec3 home) {
        Vec3 way = home.subtract(player.position());
        Vec3 flat = new Vec3(way.x, 0.0, way.z);
        for (int i = 1; i <= TRAIL && i < flat.length(); i++) {
            Vec3 at = player.position().add(flat.normalize().scale(i));
            level.sendParticles(player, ParticleTypes.END_ROD, false, false, at.x, at.y + 0.6, at.z, 1, 0.05, 0.05, 0.05, 0.005);
        }
    }

    // ------------------------------------------------------------------ mirrors, doors and windows

    /** Whatever is about to fly into the spell goes back where it came from. */
    private void reflect(ServerLevel level) {
        double reach = Math.max(1.5, this.spell.reach());
        for (Entity entity : this.spell.entities(level, this.spell.around(reach + 4.0), Projectile.class::isInstance)) {
            Projectile projectile = (Projectile) entity;
            Vec3 speed = projectile.getDeltaMovement();
            Vec3 from = projectile.position().subtract(this.spell.center());
            if (speed.lengthSqr() < 0.01 || from.length() < reach || this.sentBack.contains(projectile.getUUID())) {
                continue; // it was shot from inside, or lies on the ground
            }
            double soonest = Math.clamp(-from.dot(speed) / speed.lengthSqr(), 0.0, 1.0);
            if (from.add(speed.scale(soonest)).length() <= reach) {
                projectile.deflect(ProjectileDeflection.REVERSE, null, EntityReference.of((Entity) this.spell.caster()), true, 1.0);
                projectile.setDeltaMovement(speed.scale(-0.9));
                this.sentBack.add(projectile.getUUID());
                level.playSound(null, projectile.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.4F);
                level.sendParticles(ParticleTypes.CRIT, projectile.getX(), projectile.getY(), projectile.getZ(), 6, 0.1, 0.1, 0.1, 0.2);
            }
        }
    }

    /** What enters the ring comes out of the nearest other seal of the same kind and by the same hand. */
    private void pass(ServerLevel level, Predicate<ActiveSeal> isTwin, Predicate<Entity> may) {
        AABB ring = this.spell.over(0.6);
        // Arrows would be through between two ticks
        List<Entity> entering = this.spell.entities(level, ring.inflate(4.0), e -> may.test(e) && !e.isPassenger()
                && (e.getBoundingBox().intersects(ring) || e instanceof Projectile && ring.clip(e.position(), e.position().add(e.getDeltaMovement())).isPresent()));
        Set<UUID> present = new HashSet<>();
        entering.forEach(e -> present.add(e.getUUID()));
        this.arrived.retainAll(present);
        entering.removeIf(e -> this.arrived.contains(e.getUUID()));
        if (entering.isEmpty()) {
            return;
        }
        ActiveSeal twin = SealManager.nearest(level, this.spell, isTwin);
        if (twin == null) {
            return;
        }
        for (Entity entity : entering) {
            Vec3 exit = exit(level, twin, entity);
            if (exit == null) {
                continue;
            }
            burst(level, ActiveSeal.middle(entity));
            double speed = entity.getDeltaMovement().length();
            entity.teleportTo(exit.x, exit.y, exit.z);
            Deeds.done(entity, Deeds.DOORWAY);
            entity.resetFallDistance();
            if (isThing(entity)) {
                entity.setDeltaMovement(twin.normal().scale(Math.max(0.2, speed)));
                entity.needsSync = true;
            }
            twin.tricks().arrived.add(entity.getUUID());
            burst(level, ActiveSeal.middle(entity));
        }
    }

    private static void burst(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 24, 0.3, 0.5, 0.3, 0.05);
        level.playSound(null, BlockPos.containing(at), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.BLOCKS, 0.5F, 1.3F);
    }

    /** Where there is room for it in front of the other seal, or null. */
    private static @Nullable Vec3 exit(ServerLevel level, ActiveSeal twin, Entity entity) {
        Vec3 out = twin.normal();
        // The chunk may be asleep, far away
        level.getChunkAt(BlockPos.containing(twin.center()));
        AABB box = entity.getBoundingBox().move(entity.position().scale(-1.0));
        for (double far = 0.05; far < 1.6; far += 0.25) {
            Vec3 touching = twin.center().add(out.scale(far));
            double[] heights = out.y > 0.5 ? new double[]{0.0} : out.y < -0.5 ? new double[]{-entity.getBbHeight()}
                    : new double[]{-twin.radius(), -0.5, 0.0, -entity.getBbHeight() / 2.0, -1.0};
            for (double height : heights) {
                Vec3 feet = touching.add(out.x * entity.getBbWidth() / 2.0, height, out.z * entity.getBbWidth() / 2.0);
                if (level.noCollision(entity, box.move(feet))) {
                    return feet;
                }
            }
        }
        return null;
    }
}
