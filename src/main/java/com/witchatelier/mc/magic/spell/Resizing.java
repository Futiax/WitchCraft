package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellSign;
import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Creatures that a seal makes larger or smaller, little by little, for as long as they stay in it. */
final class Resizing {
    private static final double HEIGHT = 2.5;
    /** Share of its size that a creature gains or loses in a tick, at most. */
    private static final double STEP = 0.04;
    private static final int GLOW_TICKS = 15;

    private final ActiveSeal seal;
    private final double target;
    private final Identifier modifier;
    private final Map<LivingEntity, Double> sizes = new HashMap<>();

    Resizing(ActiveSeal seal) {
        this.seal = seal;
        this.target = seal.seal().resizing();
        this.modifier = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "resizing_" + seal.id());
    }

    void tick(ServerLevel level) {
        boolean chooses = this.target == 1.0 && this.seal.seal().element() == SpellElement.SELECTION;
        if (this.target == 1.0 && !chooses) {
            return;
        }
        Set<LivingEntity> inside = inside(level);
        if (chooses) {
            inside.forEach(entity -> entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, true, false)));
            return;
        }
        inside.forEach(entity -> this.sizes.putIfAbsent(entity, 1.0));
        for (Map.Entry<LivingEntity, Double> entry : Map.copyOf(this.sizes).entrySet()) {
            LivingEntity entity = entry.getKey();
            double size = entry.getValue();
            if (entity.isRemoved()) {
                this.sizes.remove(entity);
                continue;
            }
            double wanted = inside.contains(entity) ? this.target : 1.0;
            double next = wanted > size ? Math.min(wanted, size * (1.0 + STEP)) : Math.max(wanted, size / (1.0 + STEP));
            if (next == size || next > size && !hasRoom(level, entity, next / size)) {
                if (wanted == 1.0 && size == 1.0) {
                    this.sizes.remove(entity);
                }
                continue;
            }
            resize(entity, next);
            if (next == 1.0 && wanted == 1.0) {
                this.sizes.remove(entity);
            } else {
                this.sizes.put(entity, next);
            }
        }
    }

    /** With signs of Diamond it is not what stands on the seal that changes, but all that is near. */
    private Set<LivingEntity> inside(ServerLevel level) {
        if (this.seal.wearer() != null) {
            return Set.of(this.seal.wearer());
        }
        boolean nearby = this.seal.seal().count(SpellSign.DIAMOND) > 0;
        double reach = 1.0 + this.seal.radius() + this.seal.power();
        AABB zone = nearby ? this.seal.around(reach) : this.seal.over(HEIGHT);
        Set<LivingEntity> inside = new HashSet<>();
        for (Entity entity : ActiveSeal.near(level, zone, e -> e instanceof LivingEntity && !this.seal.isSpared(e))) {
            if (!nearby || ActiveSeal.middle(entity).distanceTo(this.seal.center()) <= reach) {
                inside.add((LivingEntity) entity);
            }
        }
        return inside;
    }

    /** Nobody is crushed against a ceiling. */
    private static boolean hasRoom(ServerLevel level, LivingEntity entity, double times) {
        // Beside a wall, the game itself moves it aside
        AABB box = entity.getBoundingBox();
        return level.noCollision(entity, new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.minY + box.getYsize() * times, box.maxZ).deflate(0.01, 0.0, 0.01));
    }

    private void resize(LivingEntity entity, double size) {
        AttributeInstance scale = entity.getAttribute(Attributes.SCALE);
        if (scale == null) {
            return;
        }
        scale.removeModifier(this.modifier);
        if (size != 1.0) {
            // Not saved with the creature: the seal gives it again after a restart
            scale.addTransientModifier(new AttributeModifier(this.modifier, size - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    void release() {
        this.sizes.keySet().forEach(entity -> resize(entity, 1.0));
        this.sizes.clear();
    }
}
