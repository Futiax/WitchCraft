package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Seal;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class Ribbon {
    private static final int LAY_INTERVAL = 2;
    private static final double CUSHION = 4.0;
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
        if (this.seal.seal().feat() == Seal.Feat.RIBBON && this.seal.wearer() == null) {
            if (!this.ended && this.seal.age() % 2 == 0) {
                this.lay(level);
            }

            this.cushion(level);
        }
    }

    private void lay(ServerLevel level) {
        if (this.laid.size() >= this.seal.geometry().ribbonLength()) {
            this.ended = true;
        } else {
            Vec3 next;
            if (this.at == null) {
                this.way = this.way();
                boolean flat = Math.abs(this.way.dot(this.seal.normal())) < 0.5;
                next = Vec3.atCenterOf(
                    BlockPos.containing(this.seal.center().add(this.seal.normal().scale(0.4)).add(this.way.scale(flat ? this.seal.radius() + 0.5 : 0.0)))
                );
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
            if (isFree(level, next) && level.isInWorldBounds(pos)) {
                if (ActiveSeal.near(level, new AABB(pos), e -> true).isEmpty()) {
                    this.seal.conjure(level, pos, this.seal.ground());
                    this.laid.add(pos);
                    this.at = next;
                    level.levelEvent(2014, pos, Block.getId(this.seal.ground()));
                }
            } else {
                this.ended = true;
            }
        }
    }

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
        if (!this.laid.isEmpty()) {
            AABB all = this.laid.stream().map(AABB::new).reduce(AABB::minmax).orElseThrow().expandTowards(0.0, 4.0, 0.0);

            for (Entity entity : ActiveSeal.near(level, all, e -> e.fallDistance > 0.0)) {
                BlockPos under = entity.blockPosition();

                for (int i = 0; i <= 4.0; i++) {
                    if (this.laid.contains(under.below(i))) {
                        entity.resetFallDistance();
                        break;
                    }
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
