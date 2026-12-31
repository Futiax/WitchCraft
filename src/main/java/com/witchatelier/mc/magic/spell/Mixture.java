package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Current;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SpellEffect;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What happens where the matters of two spells meet. */
final class Mixture {
    static final int INTERVAL = 10;
    /** Mist is not enough to put flames out. */
    private static final double POURS = 0.5;
    /** Most blocks that one bolt runs through. */
    private static final int MOST_CONDUCTORS = 400;
    /** Blocks of ice, and gusts of flames, each time. */
    private static final int ICE_AT_ONCE = 3;
    private static final int MOST_ICE = 60;
    private static final int GUSTS = 8;

    private record Reached(BlockPos pos, double spent) {
    }

    private Mixture() {
    }

    static void act(ServerLevel level) {
        if (level.getGameTime() % INTERVAL != 0) {
            return;
        }
        List<ActiveSeal> seals = SealManager.everySeal(level).filter(ActiveSeal::throwsMatter).toList();
        seals.forEach(seal -> seal.steam().clear());
        for (int i = 0; i < seals.size(); i++) {
            for (int j = i + 1; j < seals.size(); j++) {
                ActiveSeal one = seals.get(i);
                ActiveSeal other = seals.get(j);
                if (one.around(one.farthest()).intersects(other.around(other.farthest()))) {
                    mix(level, one, other);
                    mix(level, other, one);
                }
            }
        }
    }

    private static boolean isHot(ActiveSeal seal) {
        return seal.influence().isHot(Influence.LIGHTS_FIRES);
    }

    private static boolean isWet(ActiveSeal seal) {
        return seal.influence().isWet() && seal.influence().humidity() >= POURS;
    }

    private static void mix(ServerLevel level, ActiveSeal one, ActiveSeal other) {
        boolean steam = isHot(one) && isWet(other);
        boolean blaze = isHot(one) && BlockReactions.blows(other.influence());
        boolean ice = one.influence().isFreezing() && isWet(other);
        boolean conducts = one.influence().charge() > 0.0 && isWet(other);
        if (!steam && !blaze && !ice && !conducts) {
            return;
        }
        List<BlockPos> shared = one.cells().stream().filter(other::reaches).toList();
        if (shared.isEmpty()) {
            return;
        }
        if (ice) {
            shared.forEach(pos -> one.feltAt(level, pos, SpellEffect.SETS));
        }
        if (conducts) {
            shared.forEach(pos -> one.feltAt(level, pos, SpellEffect.CONDUCTS));
        }
        if (steam) {
            steam(level, one, other, shared);
        }
        if (blaze) {
            fan(level, one, other, shared);
        }
        if (ice) {
            freeze(level, one, shared);
        }
        if (conducts) {
            electrify(level, one, other.cells());
        }
    }

    // ------------------------------------------------------------------ fire and water

    /** Neither burns nor soaks: it hides whoever is in it, and lifts them. */
    private static void steam(ServerLevel level, ActiveSeal fire, ActiveSeal water, List<BlockPos> shared) {
        fire.steam().addAll(shared);
        water.steam().addAll(shared);
        shared.forEach(pos -> fire.feltAt(level, pos, SpellEffect.STEAMS));
        for (BlockPos pos : some(level, shared, 10)) {
            level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.02);
        }
        BlockPos middle = shared.get(level.getRandom().nextInt(shared.size()));
        level.playSound(null, middle, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.25F, 1.2F);
        for (Entity entity : in(level, shared)) {
            if (entity instanceof LivingEntity living) {
                Smoke.hide(level, living);
                living.extinguishFire();
                living.addEffect(new MobEffectInstance(MobEffects.LEVITATION, INTERVAL + 5, 1, true, false));
                living.resetFallDistance();
            }
        }
    }

    // ------------------------------------------------------------------ fire and wind

    /** Flames go where the wind takes them. */
    private static void fan(ServerLevel level, ActiveSeal fire, ActiveSeal wind, List<BlockPos> shared) {
        double reach = Math.min(8.0, 3.0 + 2.0 * wind.power());
        for (BlockPos from : some(level, shared, GUSTS)) {
            Vec3 start = Vec3.atCenterOf(from);
            Vec3 way = wind.flow(start);
            double far = SpellPath.length(level, start, way, reach);
            for (double d = 1.0; d <= far + 0.6; d += 1.0) {
                BlockPos carried = BlockPos.containing(start.add(way.scale(d)));
                fire.soak(level, carried);
                fire.feltAt(level, carried, SpellEffect.BLAZES);
            }
            Vec3 end = start.add(way.scale(far));
            level.sendParticles(ParticleTypes.FLAME, start.x, start.y, start.z, 0, way.x, way.y, way.z, 0.5);
            for (Entity entity : ActiveSeal.near(level, new AABB(start, end).inflate(0.4), e -> e != fire.caster() && e != wind.caster() && fire.mayFeel(e))) {
                if (entity.getBoundingBox().inflate(0.4).clip(start, end).isPresent() || entity.getBoundingBox().contains(start)) {
                    fire.touch(level, entity);
                }
            }
        }
    }

    /** Wind over a real fire: it catches farther on, if something burns there. @return false if there is nothing left to burn */
    static boolean fan(ServerLevel level, BlockPos pos, Vec3 way, ServerPlayer caster) {
        Vec3 from = Vec3.atCenterOf(pos);
        boolean burns = false;
        for (int d = 1; d <= 3; d++) {
            BlockPos next = BlockPos.containing(from.add(way.x * d, 0.0, way.z * d));
            if (next.equals(pos) || !level.isLoaded(next)) {
                continue;
            }
            if (!level.isEmptyBlock(next)) {
                if (!level.getBlockState(next).getCollisionShape(level, next).isEmpty()) {
                    break;
                }
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos fuel = next.relative(side);
                if (!burns && level.isLoaded(fuel) && level.getBlockState(fuel).isFlammable(level, fuel, side.getOpposite())
                        && level.canSpreadFireAround(next) && level.mayInteract(caster, next)) {
                    level.setBlockAndUpdate(next, BaseFireBlock.getState(level, next));
                    burns = true;
                }
            }
        }
        return burns;
    }

    // ------------------------------------------------------------------ frost and water

    /** The water sets as it falls, from the bottom up. The wall lasts as long as the frost. */
    private static void freeze(ServerLevel level, ActiveSeal frost, List<BlockPos> shared) {
        int made = 0;
        BlockState ice = Blocks.PACKED_ICE.defaultBlockState();
        if (frost.conjured(ice) >= MOST_ICE) {
            return;
        }
        for (BlockPos pos : shared.stream().sorted(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(frost.center()))).toList()) {
            BlockPos below = pos.below();
            if (made < ICE_AT_ONCE && level.isLoaded(pos) && level.isEmptyBlock(pos) && level.isLoaded(below) && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                    && !SealManager.isInked(level, below, Direction.UP) && ActiveSeal.near(level, new AABB(pos), e -> true).isEmpty()) {
                frost.conjure(level, pos, ice);
                made++;
            }
        }
        if (made > 0) {
            level.playSound(null, shared.getFirst(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 0.7F, 0.7F);
        }
    }

    // ------------------------------------------------------------------ lightning and water

    /** Lightning runs through all the water it touches, and strikes whoever stands in it. */
    static void electrify(ServerLevel level, ActiveSeal lightning, Collection<BlockPos> wet) {
        in(level, wet).forEach(entity -> lightning.touch(level, entity));
        for (BlockPos pos : some(level, List.copyOf(wet), 6)) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 3, 0.4, 0.2, 0.4, 0.05);
        }
    }

    /** All that electricity gets to from some blocks, the easiest way first. */
    static Set<BlockPos> current(ServerLevel level, Collection<BlockPos> struck) {
        Map<BlockPos, Double> spent = new HashMap<>();
        Set<BlockPos> current = new HashSet<>();
        Queue<Reached> next = new PriorityQueue<>(Comparator.comparingDouble(Reached::spent));
        for (BlockPos pos : struck) {
            if (level.isLoaded(pos) && Matter.of(level.getBlockState(pos)).conductsElectricity() && spent.put(pos, 0.0) == null) {
                next.add(new Reached(pos, 0.0));
            }
        }
        while (!next.isEmpty() && current.size() < MOST_CONDUCTORS) {
            Reached from = next.remove();
            if (!current.add(from.pos)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos beside = from.pos.relative(side);
                if (current.contains(beside) || !level.isLoaded(beside)) {
                    continue;
                }
                double total = from.spent + Matter.of(level.getBlockState(beside)).electricResistance();
                if (total <= Current.MOST && total < spent.getOrDefault(beside, Double.POSITIVE_INFINITY)) {
                    spent.put(beside, total);
                    next.add(new Reached(beside, total));
                }
            }
        }
        return current;
    }

    /** Strikes those in what conducts, or against it if it is solid. */
    static void electrocute(ServerLevel level, ActiveSeal lightning, Set<BlockPos> current) {
        electrify(level, lightning, current);
        AABB box = null;
        for (BlockPos pos : current) {
            box = box == null ? new AABB(pos) : box.minmax(new AABB(pos));
        }
        if (box != null) {
            ActiveSeal.near(level, box.inflate(0.1), e -> touchedBy(level, e).stream().anyMatch(current::contains)).forEach(entity -> lightning.touch(level, entity));
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Solid blocks that someone stands on or leans against. */
    static List<BlockPos> touchedBy(ServerLevel level, Entity entity) {
        AABB skin = entity.getBoundingBox().inflate(0.05);
        List<BlockPos> touched = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(skin.minX, skin.minY, skin.minZ), BlockPos.containing(skin.maxX, skin.maxY, skin.maxZ))) {
            if (level.isLoaded(pos) && level.getBlockState(pos).getCollisionShape(level, pos).toAabbs().stream().anyMatch(part -> part.move(pos).intersects(skin))) {
                touched.add(pos.immutable());
            }
        }
        return touched;
    }

    /** Everyone in one of those blocks. */
    private static List<Entity> in(ServerLevel level, Collection<BlockPos> cells) {
        if (cells.isEmpty()) {
            return List.of();
        }
        Set<BlockPos> set = cells instanceof Set<BlockPos> known ? known : new HashSet<>(cells);
        AABB box = null;
        for (BlockPos pos : cells) {
            box = box == null ? new AABB(pos) : box.minmax(new AABB(pos));
        }
        return ActiveSeal.near(level, box, e -> set.contains(e.blockPosition()) || set.contains(BlockPos.containing(ActiveSeal.middle(e))));
    }

    private static List<BlockPos> some(ServerLevel level, List<BlockPos> cells, int most) {
        List<BlockPos> some = new ArrayList<>();
        for (int i = 0; i < Math.min(most, cells.size()); i++) {
            some.add(cells.get(level.getRandom().nextInt(cells.size())));
        }
        return some;
    }
}
