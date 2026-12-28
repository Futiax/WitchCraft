package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SpellElement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * What a seal is made of, drawn out into a ribbon. Fire, wind or light float along it. Solid matter makes it one block wide. It goes straight over holes, bends over what stands
 * in its way and comes down again behind it, and gives way under whoever falls on it.
 */
final class Ribbon {
    private static final int LAY_INTERVAL = 2;
    private static final double CUSHION = 4.0;
    private static final double WIDTH = 0.4;

    private final ActiveSeal seal;
    private final Set<BlockPos> laid = new HashSet<>();
    private @Nullable Vec3 way;
    private @Nullable Vec3 at;
    private int firstLevel;
    private boolean ended;

    Ribbon(ActiveSeal seal) {
        this.seal = seal;
    }

    void tick(ServerLevel level) {
        if (!isDrawn() || !isSolid()) {
            return;
        }
        if (!this.ended && this.seal.age() % LAY_INTERVAL == 0) {
            lay(level);
        }
        cushion(level);
    }

    /** Under someone's feet, the spell pushes them instead. */
    boolean isDrawn() {
        return this.seal.seal().feat() == Seal.Feat.RIBBON && this.seal.wearer() == null;
    }

    private boolean isSolid() {
        return this.seal.seal().element().isSolid() || this.seal.seal().element() == SpellElement.ICE;
    }

    void start() {
        if (isDrawn()) {
            this.seal.lead(way());
        }
    }

    /** Whoever it brushes feels it, and is carried along. */
    void act(ServerLevel level, boolean touching) {
        if (isSolid()) {
            return;
        }
        Vec3 from = this.seal.center().add(this.seal.normal().scale(0.4));
        Vec3 aim = this.seal.aim();
        double length = SpellPath.length(level, from, aim, this.seal.geometry().ribbonLength());
        for (Entity entity : this.seal.entities(level, new AABB(from, from.add(aim.scale(length))).inflate(WIDTH), e -> true)) {
            Vec3 to = ActiveSeal.middle(entity).subtract(from);
            double along = Math.clamp(to.dot(aim), 0.0, length);
            if (to.distanceTo(aim.scale(along)) > WIDTH + (entity.getBbWidth() + entity.getBbHeight()) / 2.0) {
                continue;
            }
            ActiveSeal.push(entity, aim.scale((0.2 + 0.2 * this.seal.power()) * this.seal.influence().force()), 0.3);
            if (touching) {
                this.seal.touch(level, entity);
            }
        }
        for (double d = 0.5; touching && d < length + 0.6; d++) {
            this.seal.soak(level, BlockPos.containing(from.add(aim.scale(Math.min(d, length + 0.1)))));
        }
    }

    private void lay(ServerLevel level) {
        if (this.laid.size() >= this.seal.geometry().ribbonLength()) {
            this.ended = true;
            return;
        }
        Vec3 next;
        if (this.at == null) {
            this.way = way();
            boolean flat = Math.abs(this.way.dot(this.seal.normal())) < 0.5;
            // Along a floor, it starts beyond the ring
            next = Vec3.atCenterOf(BlockPos.containing(this.seal.center().add(this.seal.normal().scale(0.4)).add(this.way.scale(flat ? this.seal.radius() + 0.5 : 0.0))));
            this.firstLevel = BlockPos.containing(next).getY();
            if (!isFree(level, next)) {
                next = next.add(0.0, 1.0, 0.0);
            }
        } else {
            next = this.at.add(this.way);
            if (this.laid.contains(BlockPos.containing(next))) {
                next = next.add(this.way);
            }
            if (!isFree(level, next)) {
                next = this.at.add(0.0, 1.0, 0.0);
            } else if (BlockPos.containing(next).getY() > this.firstLevel && isFree(level, next.add(0.0, -1.0, 0.0))) {
                next = next.add(0.0, -1.0, 0.0);
            }
        }
        BlockPos pos = BlockPos.containing(next);
        if (!isFree(level, next) || !level.isInWorldBounds(pos)) {
            this.ended = true;
            return;
        }
        if (!ActiveSeal.near(level, new AABB(pos), e -> true).isEmpty()) {
            return; // it waits for them to move
        }
        BlockState built = this.seal.build(level, pos);
        this.laid.add(pos);
        this.at = next;
        if (built != null) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(built));
        }
    }

    /** Straight out of a wall or a ceiling; along a floor, to the side of the signs or where the caster looks. */
    private Vec3 way() {
        if (this.seal.normal().y < 0.5) {
            return this.seal.normal();
        }
        double[] drawn = this.seal.seal().stretchWay();
        Vec3 way = this.seal.onSurface(Math.atan2(drawn[1], drawn[0]));
        return drawn[0] == 0.0 && drawn[1] == 0.0 ? Vec3.directionFromRotation(0.0F, this.seal.caster().getYRot()) : way;
    }

    private static boolean isFree(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return level.isLoaded(pos) && level.getBlockState(pos).isAir();
    }

    private void cushion(ServerLevel level) {
        if (this.laid.isEmpty()) {
            return;
        }
        AABB all = this.laid.stream().map(AABB::new).reduce(AABB::minmax).orElseThrow().expandTowards(0.0, CUSHION, 0.0);
        for (Entity entity : ActiveSeal.near(level, all, e -> e.fallDistance > 0.0)) {
            BlockPos under = entity.blockPosition();
            for (int i = 0; i <= CUSHION; i++) {
                if (this.laid.contains(under.below(i))) {
                    entity.resetFallDistance();
                    break;
                }
            }
        }
    }

    void release() {
        this.laid.clear();
        this.at = null;
        this.ended = false;
    }
}
