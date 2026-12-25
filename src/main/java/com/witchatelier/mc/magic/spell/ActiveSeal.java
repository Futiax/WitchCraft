package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellSign;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkNetwork;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

public final class ActiveSeal {
    private static final int TOUCH_INTERVAL = 10;
    private static final double MAX_RANGE = 24.0;
    private static final int PARTICLE_INTERVAL = 10;
    private static final double VISIBLE_RANGE = 96.0;
    public static final int VISUAL_INTERVAL = 20;
    private static int lastId = 0;
    private static final int LAUNCH_INTERVAL = 10;
    private final int id = ++lastId;
    private final Seal seal;
    private final Direction side;
    private final Vec3 center;
    private Map<BlockPos, BitSet> ring;
    private Map<BlockPos, BitSet> content;
    private List<Map<BlockPos, BitSet>> lasting;
    private final ServerPlayer caster;
    private final Vec3 normal;
    private final Vec3 aim;
    private final double power;
    private final double radius;
    private final double beam;
    private int age;
    private boolean done;
    private final Map<UUID, Integer> launched = new HashMap<>();
    private boolean disturbed;
    private int unpaidTicks;
    private final Map<BlockPos, BlockState[]> conjured = new LinkedHashMap<>();
    private final Influence influence;
    private final SpellMatter matter;

    ActiveSeal(
        Seal seal,
        Direction side,
        Vec3 center,
        Map<BlockPos, BitSet> ring,
        Map<BlockPos, BitSet> content,
        List<Map<BlockPos, BitSet>> lasting,
        ServerPlayer caster
    ) {
        this.seal = seal;
        this.side = side;
        this.center = center;
        this.ring = ring;
        this.content = content;
        this.lasting = lasting;
        this.caster = caster;
        this.normal = FaceProjection.normal(side);
        double[] drift = seal.aim();
        Vec3 sideways = FaceProjection.uAxis(side).scale(drift[0]).add(FaceProjection.vAxis(side).scale(drift[1]));
        this.aim = seal.form() == Seal.Form.RAIN ? new Vec3(0.0, -1.0, 0.0) : this.normal.add(sideways.scale(2.0)).normalize();
        this.power = seal.power();
        this.radius = Math.max(0.5, seal.side() / 64.0);
        this.beam = seal.sights() > 0 ? 0.6 * this.radius : this.radius;
        this.influence = Influence.of(seal);
        this.matter = new SpellMatter(this.influence, caster, pos -> this.isOn(pos, side));
    }

    public Seal seal() {
        return this.seal;
    }

    public Direction side() {
        return this.side;
    }

    public Vec3 center() {
        return this.center;
    }

    Map<BlockPos, BitSet> ring() {
        return this.ring;
    }

    Map<BlockPos, BitSet> content() {
        return this.content;
    }

    int resistance(BlockPos pos, int pixel) {
        for (int i = 0; i < this.lasting.size(); i++) {
            BitSet pixels = this.lasting.get(i).get(pos);
            if (pixels != null && pixels.get(pixel)) {
                return Seal.resistance(i + 1);
            }
        }

        return 1;
    }

    void redrawn(Map<BlockPos, BitSet> ring, Map<BlockPos, BitSet> content, List<Map<BlockPos, BitSet>> lasting) {
        this.ring = ring;
        this.content = content;
        this.lasting = lasting;
    }

    public boolean isInert() {
        return this.seal.element() == null;
    }

    boolean sharesRing(Map<BlockPos, BitSet> other) {
        for (Entry<BlockPos, BitSet> entry : other.entrySet()) {
            BitSet mine = this.ring.get(entry.getKey());
            if (mine != null && mine.intersects(entry.getValue())) {
                return true;
            }
        }

        return false;
    }

    void start(ServerLevel level) {
        level.playSound(null, BlockPos.containing(this.center), this.sound(), SoundSource.BLOCKS, 0.8F, 1.0F);
        this.show(level);
        switch (this.seal.form()) {
            case CRUSH:
                this.crush(level);
                break;
            case DISPERSION:
                if (this.seal.element() == SpellElement.WATER && this.influence.isWet() && !level.dimension().equals(Level.NETHER)) {
                    this.conjure(
                        level,
                        BlockPos.containing(this.center.add(this.normal.scale(0.3))),
                        (this.influence.hardness() > 0.0 ? Blocks.ICE : Blocks.WATER).defaultBlockState()
                    );
                }
                break;
            case LEVITATION:
                if (this.seal.element().kin() == SpellElement.EARTH) {
                    this.raisePlatform(level);
                }
        }

        if (this.influence.light() > 0.0) {
            this.lightUp(level);
        }
    }

    ServerPlayer caster() {
        return this.caster;
    }

    boolean isOn(BlockPos pos, Direction side) {
        return side == this.side && (this.ring.containsKey(pos) || this.content.containsKey(pos));
    }

    public Influence influence() {
        return this.influence;
    }

    void disturb() {
        this.disturbed = true;
    }

    boolean isDisturbed() {
        return this.disturbed;
    }

    int unpaidTicks() {
        return this.unpaidTicks;
    }

    int payWear(int capacity, RandomSource random) {
        double due = (double)capacity * this.unpaidTicks / this.seal.durationTicks();
        this.unpaidTicks = 0;
        return (int)(due + random.nextDouble());
    }

    boolean tick(ServerLevel level) {
        this.age++;
        this.unpaidTicks++;
        if (this.done && this.age > 1) {
            return false;
        }

        if (this.age % 20 == 0) {
            this.show(level);
        }

        if (this.age % 2 != 0) {
            return true;
        }

        boolean touching = this.age % 10 == 0;
        switch (this.seal.form()) {
            case CRUSH:
                this.particles(level, this.center, 1, this.radius * 0.6);
                break;
            case DISPERSION:
            case RAW:
                this.disperse(level, touching);
                break;
            case LEVITATION:
                this.levitate(level, touching);
                break;
            case COLUMN:
                if (this.seal.reversed()) {
                    this.radiate(level, touching);
                } else {
                    this.column(level, touching);
                }
                break;
            case PULL:
                this.pull(level, touching);
                break;
            case CONVERGENCE:
                this.converge(level, touching);
                break;
            case RAIN:
                this.rain(level, touching);
                break;
            case REFUSE:
                this.refuse(level, touching);
                break;
            case LAUNCH:
                this.launch(level);
                break;
            case PROJECTION:
                this.project(level, touching);
                break;
            case ORB:
                this.fill(level, this.center.add(this.normal.scale(this.orbRadius())), this.orbRadius(), touching);
        }

        if (touching && this.seal.element() == SpellElement.FLICKER) {
            this.flicker(level);
        }

        if (this.seal.count(SpellSign.GATHERING) + this.seal.count(SpellSign.COLLECTION) > 0) {
            this.gather(level);
        }

        if (touching) {
            level.sendParticles(
                ParticleTypes.ENCHANT, this.center.x, this.center.y, this.center.z, 3, this.radius * 0.5, this.radius * 0.5, this.radius * 0.5, 0.0
            );
        }

        return true;
    }

    void stop(ServerLevel level) {
        if (!this.isInert()) {
            this.hide(level);
        }

        List<Entry<BlockPos, BlockState[]>> blocks = List.copyOf(this.conjured.entrySet());

        for (int i = blocks.size() - 1; i >= 0; i--) {
            BlockPos pos = blocks.get(i).getKey();
            if (level.getBlockState(pos).is(blocks.get(i).getValue()[0].getBlock())) {
                level.setBlockAndUpdate(pos, blocks.get(i).getValue()[1]);
            }
        }

        this.conjured.clear();
    }

    void discharge(ServerLevel level) {
        double reach = 2.0 + 2.0 * this.radius;
        this.show(level);
        this.hide(level);
        level.playSound(null, BlockPos.containing(this.center), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.POOF, this.center.x, this.center.y, this.center.z, 10, this.radius * 0.5, this.radius * 0.5, this.radius * 0.5, 0.15);

        for (Entity entity : entities(level, AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
            Vec3 away = middle(entity).subtract(this.center);
            if (away.length() < reach) {
                push(entity, away.normalize().add(this.normal.scale(0.5)).scale(0.8 * (1.0 - away.length() / reach) + 0.2), 1.0);
            }
        }
    }

    private void show(ServerLevel level) {
        PacketDistributor.sendToPlayersNear(
            level,
            null,
            this.center.x,
            this.center.y,
            this.center.z,
            96.0,
            new InkNetwork.SpellVisualPayload(this.id, this.center, this.side, this.age, this.shape()),
            new CustomPacketPayload[0]
        );
    }

    private void hide(ServerLevel level) {
        PacketDistributor.sendToPlayersNear(
            level, null, this.center.x, this.center.y, this.center.z, 144.0, new InkNetwork.SpellEndPayload(this.id), new CustomPacketPayload[0]
        );
    }

    private SpellVisual.Shape shape() {
        SpellVisual.Kind kind = this.isInert() ? SpellVisual.Kind.BURST : SpellVisual.Kind.of(this.seal.form(), this.seal.reversed());

        double size = switch (kind) {
            case JET -> this.seal.form() == Seal.Form.LAUNCH ? 1.5 + 0.5 * this.power : this.columnLength();
            case SPREAD -> this.spreadReach();
            case HALO -> this.haloReach();
            case ORB -> this.seal.element().kin() == SpellElement.WIND ? this.levitationHeight() : this.focusHeight();
            case STREAM -> this.pullReach();
            case BALL -> this.orbRadius();
            case SHOT -> this.projectionLength();
            case STAR -> this.pointHeight();
            case RAIN -> this.rainReach();
            case BURST -> 2.0 + 2.0 * this.radius;
        };
        SpellVisual.Point aim = new SpellVisual.Point(
            this.aim.dot(FaceProjection.uAxis(this.side)), this.aim.dot(this.normal), this.aim.dot(FaceProjection.vAxis(this.side))
        );
        double spin = this.seal.form() == Seal.Form.PULL ? this.seal.spin() : Math.min(1.0, this.influence.swirl());

        double inwards = switch (kind) {
            case JET, SHOT -> this.pierced();
            case STREAM -> this.seal.form() == Seal.Form.REFUSE ? -1.0 : this.pullInwards();
            default -> 0.0;
        };
        return new SpellVisual.Shape(
            kind, this.seal.element(), kind == SpellVisual.Kind.JET ? this.beam : this.radius, size, this.power, spin, inwards, aim, false
        );
    }

    private double columnLength() {
        return Math.min(24.0, (3.0 + 5.0 * this.power) * this.seal.reach());
    }

    private double spreadReach() {
        return Math.min(
            12.0, this.seal.form() == Seal.Form.RAW ? (1.0 + 0.5 * this.power) * this.seal.expansion() : (1.5 + 1.5 * this.power) * this.seal.reach()
        );
    }

    private double haloReach() {
        return (2.0 + 2.0 * this.power) * this.seal.reach();
    }

    private double levitationHeight() {
        return Math.min(24.0, (1.5 + 2.0 * this.power) * this.seal.reach());
    }

    private double focusHeight() {
        return Math.min(this.levitationHeight(), 1.0 + 0.5 * this.power);
    }

    private double pullReach() {
        return Math.min(12.0, (3.0 + 3.0 * this.power) * this.seal.reach());
    }

    private double pullInwards() {
        return Math.abs(this.seal.spin()) > 0.9 ? 0.0 : (this.seal.reversed() ? -1.0 : 1.0);
    }

    private double rainReach() {
        return Math.min(12.0, (1.5 + this.power) * this.seal.expansion());
    }

    private double orbRadius() {
        return Math.min(8.0, (1.0 + 0.7 * this.power) * this.seal.expansion());
    }

    private double projectionLength() {
        return Math.min(24.0, (5.0 + 6.0 * this.power) * this.seal.reach());
    }

    private int pierced() {
        return 3 * Math.min(4, this.seal.count(SpellSign.PIERCING));
    }

    private double pointHeight() {
        return 0.6 + 0.4 * this.power;
    }

    private void column(ServerLevel level, boolean touching) {
        double length = this.columnLength();
        if (this.seal.element() == SpellElement.EARTH) {
            this.growPillar(level, length);
        } else {
            double beamLength = SpellPath.length(level, this.center, this.aim, length, this.pierced());
            Vec3 end = this.center.add(this.aim.scale(beamLength));

            for (double d = 0.3; d < beamLength; d += 1.5) {
                this.particles(level, this.center.add(this.aim.scale(d)), 1, this.beam * 0.3);
            }

            for (Entity entity : entities(level, new AABB(this.center, end).inflate(this.beam + 0.5), e -> true)) {
                Vec3 to = middle(entity).subtract(this.center);
                double along = Math.clamp(to.dot(this.aim), 0.0, beamLength);
                if (to.distanceTo(this.aim.scale(along)) <= this.beam + entity.getBbWidth() / 2.0 + entity.getBbHeight() / 2.0) {
                    this.carry(
                        entity,
                        this.aim.scale((0.35 + 0.35 * this.power) * this.influence.force()),
                        0.4,
                        this.center.add(this.aim.scale(beamLength / 2.0)),
                        beamLength / 2.0
                    );
                    if (touching) {
                        this.touch(level, entity);
                    }
                }
            }

            if (touching) {
                Set<BlockPos> reached = new HashSet<>();

                for (double d = 0.5; d < beamLength; d++) {
                    reached.add(BlockPos.containing(this.center.add(this.aim.scale(d))));
                }

                Vec3 tip = this.aim.scale(beamLength + 0.6);
                BlockPos hitPos = BlockPos.containing(this.center.add(tip));
                int r = (int)Math.ceil(this.beam);

                for (BlockPos pos : BlockPos.betweenClosed(hitPos.offset(-r, -r, -r), hitPos.offset(r, r, r))) {
                    Vec3 to = Vec3.atCenterOf(pos).subtract(this.center);
                    double along = to.dot(this.aim);
                    if (Math.abs(along - beamLength) <= 1.0 && to.distanceTo(this.aim.scale(along)) <= Math.max(0.75, this.beam)) {
                        reached.add(pos.immutable());
                    }
                }

                reached.forEach(posx -> this.soak(level, posx));
            }
        }
    }

    private void disperse(ServerLevel level, boolean touching) {
        double reach = this.spreadReach();
        RandomSource random = level.getRandom();

        for (int i = 0; i < 2.0 + reach; i++) {
            Vec3 out = this.onSurface(random.nextDouble() * Math.PI * 2.0);
            this.particles(level, this.center.add(out.scale(random.nextDouble() * reach)), 1, 0.1);
        }

        for (Entity entity : entities(level, AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
            Vec3 away = middle(entity).subtract(this.center);
            if (away.length() <= reach + 0.5) {
                this.carry(
                    entity, away.normalize().add(this.normal.scale(0.2)).scale((0.2 + 0.2 * this.power) * this.influence.force()), 0.3, this.center, reach
                );
                if (touching) {
                    this.touch(level, entity);
                }
            }
        }

        if (touching) {
            this.soakAround(level, this.center, reach);
        }
    }

    private void radiate(ServerLevel level, boolean touching) {
        double reach = this.haloReach();
        if (touching) {
            this.particles(level, this.center, 1, this.radius * 0.4);

            for (Entity entity : entities(level, AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0), LivingEntity.class::isInstance)) {
                if (this.influence.temperature() > 20) {
                    entity.setTicksFrozen(0);
                }

                if (this.influence.smothersFire()) {
                    entity.extinguishFire();
                }

                if (this.seal.element() == SpellElement.WIND || this.influence.softensFalls()) {
                    entity.resetFallDistance();
                }

                if (this.influence.air() > 0.0) {
                    entity.setAirSupply(entity.getMaxAirSupply());
                }
            }

            this.soakAround(level, this.center, reach);
        }
    }

    private void levitate(ServerLevel level, boolean touching) {
        double[] drift = this.seal.aim();
        boolean thrust = Math.hypot(drift[0], drift[1]) > 0.0;
        double height = this.levitationHeight();
        Vec3 up = !thrust && this.seal.reversed() ? this.normal.scale(-1.0) : this.aim;
        Vec3 focus = this.center.add(this.normal.scale(this.focusHeight()));
        SpellElement element = this.seal.element().kin();
        if (element == SpellElement.WIND) {
            for (double d = 0.3; d < height; d += 0.9) {
                this.particles(level, this.center.add(this.normal.scale(d)), 1, this.radius * 0.5);
            }
        } else {
            this.particles(level, focus, 3, 0.15 + 0.15 * this.power);
        }

        AABB zone = new AABB(this.center, this.center.add(this.normal.scale(height))).inflate(this.radius + 0.3);

        for (Entity entity : entities(level, zone, e -> true)) {
            double lifted = entity.position().subtract(this.center).dot(this.normal);
            if (!(entity instanceof ItemEntity item && (element == SpellElement.FIRE || element == SpellElement.WATER))) {
                if (this.influence.force() > 0.0) {
                    double ease = thrust ? 1.0 : Math.clamp((height - lifted) / 1.5, 0.0, 1.0);
                    this.carry(entity, up.scale((0.15 + 0.2 * this.power) * ease + 0.04), 0.35, focus, height);
                    entity.resetFallDistance();
                } else {
                    this.carry(entity, Vec3.ZERO, 0.35, focus, height);
                }

                if (touching && middle(entity).distanceTo(focus) < 0.8 + 0.4 * this.power + entity.getBbHeight() / 2.0) {
                    this.touch(level, entity);
                }
            } else {
                Vec3 to = focus.subtract(middle(item));
                item.setDeltaMovement(to.scale(0.2).add(0.0, item.getGravity(), 0.0));
                item.needsSync = true;
                this.matter.cook(level, item, 2);
            }
        }
    }

    private void pull(ServerLevel level, boolean touching) {
        double reach = this.pullReach();
        double spin = this.seal.spin();
        double inwards = this.pullInwards();
        RandomSource random = level.getRandom();

        for (int i = 0; this.age % 10 == 0 && i < reach / 2.0; i++) {
            Vec3 at = this.onSurface(random.nextDouble() * Math.PI * 2.0)
                .scale(random.nextDouble() * reach)
                .add(this.normal.scale(random.nextDouble() * reach * 0.6));
            Vec3 speed = at.scale(-0.08 * inwards).add(this.whirl(at).scale(0.3 * spin));
            level.sendParticles(this.particle(), this.center.x + at.x, this.center.y + at.y, this.center.z + at.z, 0, speed.x, speed.y, speed.z, 1.0);
        }

        Vec3 middle = this.center.add(this.normal.scale(reach * 0.5));

        for (Entity entity : entities(level, AABB.ofSize(middle, reach * 2.0, reach * 2.0, reach * 2.0), this::isSameNature)) {
            Vec3 to = this.center.subtract(middle(entity));
            double distance = to.length();
            if (!(distance > reach) && (!(distance < 0.6) || !(inwards > 0.0))) {
                Vec3 force = to.normalize().scale(inwards).add(this.whirl(to.scale(-1.0)).scale(spin));
                Vec3 pulled = force.scale(0.35 + 0.25 * this.power);
                push(entity, entity.onGround() ? pulled.add(this.normal.scale(0.12)) : pulled, 0.5);
                if (touching) {
                    entity.resetFallDistance();
                }
            }
        }
    }

    private void converge(ServerLevel level, boolean touching) {
        Vec3 point = this.center.add(this.normal.scale(this.pointHeight()));
        double reach = 1.0 + this.power;
        this.particles(level, point, 3, 0.05);

        for (Entity entity : entities(level, AABB.ofSize(point, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
            Vec3 to = point.subtract(middle(entity));
            if (!(to.length() > reach)) {
                this.carry(entity, this.influence.force() > 0.0 ? to.scale(0.3) : Vec3.ZERO, 0.5, point, reach);
                if (touching && to.length() < 1.0 + 0.3 * this.power + entity.getBbHeight() / 2.0) {
                    this.touch(level, entity);
                }
            }
        }

        if (touching) {
            this.soak(level, BlockPos.containing(point));
        }
    }

    private void rain(ServerLevel level, boolean touching) {
        if (touching) {
            double reach = this.rainReach();
            SpellVisual.Point down = new SpellVisual.Point(
                this.aim.dot(FaceProjection.uAxis(this.side)), this.aim.dot(this.normal), this.aim.dot(FaceProjection.vAxis(this.side))
            );
            SpellVisual.Point local = SpellVisual.rainTop(down, reach);
            Vec3 top = this.center
                .add(FaceProjection.uAxis(this.side).scale(local.x()))
                .add(this.normal.scale(local.y()))
                .add(FaceProjection.vAxis(this.side).scale(local.z()));
            int fall = (int)Math.ceil(SpellVisual.rainFall(down)) + 1;
            int r = (int)Math.ceil(reach);
            Map<Long, Integer> ground = new HashMap<>();
            BlockPos start = BlockPos.containing(top);

            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (!(x * x + z * z > reach * reach)) {
                        MutableBlockPos pos = start.offset(x, 0, z).mutable();

                        for (int i = 0; i <= fall && level.isLoaded(pos); i++) {
                            this.soak(level, pos);
                            ground.put(BlockPos.asLong(pos.getX(), 0, pos.getZ()), pos.getY());
                            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                                break;
                            }

                            pos.move(Direction.DOWN);
                        }
                    }
                }
            }

            for (Entity entity : entities(level, new AABB(top, top.add(0.0, -fall, 0.0)).inflate(reach, 0.5, reach), e -> true)) {
                Integer lowest = ground.get(BlockPos.asLong(entity.getBlockX(), 0, entity.getBlockZ()));
                if (lowest != null && entity.getBoundingBox().maxY >= lowest.intValue()) {
                    this.touch(level, entity);
                }
            }
        }
    }

    private void gather(ServerLevel level) {
        boolean collects = this.seal.count(SpellSign.COLLECTION) > 0;
        double reach = Math.min(12.0, (4.0 + 2.0 * this.power) * this.seal.expansion() * (collects ? 2.0 : 1.0));

        Vec3 goal = this.center.add(this.normal.scale(switch (this.seal.form()) {
            case LEVITATION -> this.focusHeight();
            case CONVERGENCE -> this.pointHeight();
            default -> 0.3;
        }));
        Container container = collects ? this.container(level) : null;

        for (Entity entity : entities(
            level, AABB.ofSize(goal, reach * 2.0, reach * 2.0, reach * 2.0), e -> e instanceof ItemEntity || collects && e instanceof ExperienceOrb
        )) {
            Vec3 to = goal.subtract(middle(entity));
            if (container != null && entity instanceof ItemEntity item && to.length() < 1.5) {
                HopperBlockEntity.addItem(container, item);
            } else if (to.length() > 0.7 && to.length() <= reach) {
                push(entity, to.normalize().scale(0.3).add(0.0, 0.1, 0.0), 0.5);
            }
        }
    }

    private @Nullable Container container(ServerLevel level) {
        for (BlockPos pos : this.ring.keySet()) {
            Container container = level.mayInteract(this.caster, pos) ? HopperBlockEntity.getContainerAt(level, pos) : null;
            if (container != null) {
                return container;
            }
        }

        return null;
    }

    private void refuse(ServerLevel level, boolean touching) {
        double reach = this.pullReach();
        Vec3 way = this.aim.subtract(this.normal.scale(this.aim.dot(this.normal)));

        for (Entity entity : entities(level, AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
            Vec3 away = middle(entity).subtract(this.center);
            if (!(away.length() > reach)) {
                Vec3 pushed = (way.lengthSqr() > 1.0E-6 ? way : away).normalize().scale(0.45 + 0.25 * this.power);
                push(entity, entity.onGround() ? pushed.add(this.normal.scale(0.12)) : pushed, entity instanceof Projectile ? 1.0 : 0.5);
                if (touching && away.length() < 1.0 + 0.5 * this.power) {
                    this.touch(level, entity);
                }
            }
        }
    }

    private void launch(ServerLevel level) {
        AABB zone = new AABB(this.center, this.center.add(this.normal.scale(0.8))).inflate(this.radius * 0.7);

        for (Entity entity : entities(level, zone, e -> !e.isPassenger())) {
            if (this.age - this.launched.getOrDefault(entity.getUUID(), -10) >= 10) {
                this.launched.put(entity.getUUID(), this.age);
                entity.setDeltaMovement(this.aim.scale(Math.min(3.5, (0.9 + 0.4 * this.power) * Math.sqrt(this.seal.reach()))));
                entity.needsSync = true;
                entity.syncVelocity = entity instanceof ServerPlayer;
                entity.resetFallDistance();
                this.touch(level, entity);
                level.playSound(null, BlockPos.containing(this.center), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 0.7F, 1.2F);
            }
        }
    }

    private void project(ServerLevel level, boolean touching) {
        double length = SpellPath.length(level, this.center, this.aim, this.projectionLength(), this.pierced());
        this.fill(level, this.center.add(this.aim.scale(Math.max(0.0, length - 0.1))), SpellVisual.shotRadius(this.power), touching);
    }

    private void fill(ServerLevel level, Vec3 middle, double reach, boolean touching) {
        this.particles(level, middle, 3, reach * 0.4);

        for (Entity entity : entities(level, AABB.ofSize(middle, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
            Vec3 away = middle(entity).subtract(middle);
            if (!(away.length() > reach + entity.getBbHeight() / 2.0)) {
                this.carry(entity, away.normalize().scale((0.2 + 0.2 * this.power) * this.influence.force()), 0.3, middle, reach);
                if (touching) {
                    this.touch(level, entity);
                }
            }
        }

        if (touching) {
            this.soakAround(level, middle, reach);
        }
    }

    private void flicker(ServerLevel level) {
        for (BlockPos pos : this.conjured.keySet()) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.LIGHT)) {
                level.setBlock(pos, state.setValue(LightBlock.LEVEL, 4 + level.getRandom().nextInt(12)), 2);
            }
        }
    }

    private void crush(ServerLevel level) {
        int depth = Math.clamp(Math.round(1.5 * this.power), 1, 8);
        boolean rebuild = this.seal.reversed();
        Set<BlockPos> blocks = new HashSet<>();

        for (int d = 0; d < depth; d++) {
            for (double u = -this.radius + 0.25; u <= this.radius - 0.25 + 1.0E-6; u += 0.5) {
                for (double v = -this.radius + 0.25; v <= this.radius - 0.25 + 1.0E-6; v += 0.5) {
                    if (Math.hypot(u, v) <= this.radius) {
                        blocks.add(
                            BlockPos.containing(
                                this.center
                                    .subtract(this.normal.scale(0.5 + d))
                                    .add(FaceProjection.uAxis(this.side).scale(u))
                                    .add(FaceProjection.vAxis(this.side).scale(v))
                            )
                        );
                    }
                }
            }
        }

        for (BlockPos pos : blocks) {
            if (level.isLoaded(pos) && level.mayInteract(this.caster, pos)) {
                BlockState state = level.getBlockState(pos);
                if (rebuild) {
                    BlockState packed = SpellMatter.packed(state);
                    if (packed != null && this.seal.element().kin() == SpellElement.EARTH) {
                        BlockState[] change = new BlockState[]{packed, state};
                        level.setBlockAndUpdate(pos, packed);
                        this.conjured.put(pos.immutable(), change);
                    }
                } else if (this.seal.element() == SpellElement.WATER && state.is(Blocks.WATER)) {
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                } else if (this.isGround(state) && this.canCrush(level, pos, state)) {
                    level.destroyBlock(pos, false, this.caster);
                    SealManager.eraseInk(level, pos);
                }
            }
        }

        if (!rebuild) {
            this.done = true;
        }
    }

    private boolean isGround(BlockState state) {
        return switch (this.seal.element()) {
            case EARTH -> true;
            case ICE -> state.is(BlockTags.ICE);
            case SAND -> state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE);
            default -> false;
        };
    }

    private boolean canCrush(ServerLevel level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        return !state.isAir()
            && hardness >= 0.0F
            && hardness < 25.0F
            && !state.hasBlockEntity()
            && state.getFluidState().isEmpty()
            && SpellMatter.mayBreak(level, pos, state, this.caster);
    }

    private void touch(ServerLevel level, Entity entity) {
        if (this.influence.smothersFire()) {
            entity.extinguishFire();
        }

        if (this.influence.softensFalls()) {
            entity.resetFallDistance();
        }

        if (entity instanceof ItemEntity item) {
            this.matter.cook(level, item, 10);
        }

        if (entity instanceof LivingEntity living) {
            if (this.influence.burn() > 0.0) {
                this.matter.meltArmor(living);
                if (!living.fireImmune()) {
                    living.igniteForSeconds(2.0F);
                    living.hurtServer(
                        level, this.matter.goesThroughArmor() ? level.damageSources().onFire() : level.damageSources().inFire(), (float)this.influence.burn()
                    );
                }
            }

            if (this.influence.isWet() && living.isSensitiveToWater()) {
                living.hurtServer(level, level.damageSources().drown(), 1.0F);
            }

            if (this.influence.isFreezing() && living.canFreeze()) {
                living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze() + 40, living.getTicksFrozen() + 45));
                if (living.isFullyFrozen()) {
                    living.hurtServer(level, level.damageSources().freeze(), (float)this.influence.frostbite());
                }
            }

            if (this.influence.charge() > 0.0) {
                this.shock(level, living);
            }

            if (this.influence.slows()) {
                living.addEffect(
                    new MobEffectInstance(MobEffects.SLOWNESS, this.influence.pinsDown() ? 15 : 40, this.influence.pinsDown() ? 6 : 0, true, false)
                );
            }

            if (this.influence.pinsDown()) {
                living.setDeltaMovement(0.0, Math.min(0.0, living.getDeltaMovement().y), 0.0);
            }

            if (this.influence.cut() > 0.0) {
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, living.getX(), living.getY(0.5), living.getZ(), 1, 0.2, 0.2, 0.2, 0.0);
                living.hurtServer(
                    level,
                    this.influence.pierces() ? level.damageSources().magic() : level.damageSources().playerAttack(this.caster),
                    (float)this.influence.cut()
                );
            }

            if (this.influence.air() > 0.0) {
                living.setAirSupply(living.getMaxAirSupply());
            }

            if (this.influence.dazzles() && living instanceof Mob mob) {
                mob.setTarget(null);
            }

            if (this.influence.blinds()) {
                living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, true, false));
            }

            if (this.influence.lift() > 0.0) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false));
            }

            if (this.influence.lifts() && !this.influence.pinsDown() && !this.influence.stills()) {
                living.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 12, 2, true, false));
            }

            if (this.influence.light() > 0.0) {
                living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
            }

            if (this.influence.purity() > 0.0) {
                for (MobEffectInstance effect : List.copyOf(living.getActiveEffects())) {
                    if (isHarmful(effect)) {
                        living.removeEffect(effect.getEffect());
                    }
                }
            }
        }
    }

    private void shock(ServerLevel level, LivingEntity living) {
        if (living instanceof Creeper creeper && !creeper.isPowered()) {
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                creeper.thunderHit(level, bolt);
            }
        } else {
            living.hurtServer(
                level, level.damageSources().lightningBolt(), (float)this.influence.shock(living.isInWaterOrRain() || SpellMatter.wearsMetal(living))
            );
        }
    }

    private static boolean isHarmful(MobEffectInstance effect) {
        return effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
    }

    private void soak(ServerLevel level, BlockPos pos) {
        this.matter.soak(level, pos, 10);
    }

    private void soakAround(ServerLevel level, Vec3 around, double reach) {
        if (this.influence.changesBlocks()) {
            BlockPos middle = BlockPos.containing(around);
            int r = (int)Math.ceil(reach);

            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
                if (pos.distSqr(middle) <= reach * reach) {
                    this.soak(level, pos);
                }
            }
        }
    }

    private void lightUp(ServerLevel level) {
        BlockState light = Blocks.LIGHT.defaultBlockState();

        double length = switch (this.seal.form()) {
            case LEVITATION -> 1.0 + 0.5 * this.power;
            case COLUMN -> this.seal.reversed() ? 0.5 : this.columnLength();
            default -> 0.5;
        };

        for (double d = length; d > 0.0; d -= 4.0) {
            this.conjure(level, BlockPos.containing(this.center.add(this.aim.scale(d))), light);
        }

        this.conjure(level, BlockPos.containing(this.center.add(this.normal.scale(0.4))), light);
    }

    private void growPillar(ServerLevel level, double length) {
        int height = this.conjured.size();
        if (this.age % 4 == 0 && height < Math.min(12, (int)Math.round(length / 2.0))) {
            BlockPos pos = BlockPos.containing(this.center.add(this.normal.scale(0.4)).add(this.aim.scale(height)));
            if (!this.conjured.containsKey(pos) && level.getBlockState(pos).isAir()) {
                for (Entity entity : entities(level, new AABB(pos), e -> true)) {
                    Vec3 to = entity.position().add(0.0, pos.getY() + 1.0 - entity.getY(), 0.0);
                    if (!level.noCollision(entity, entity.getBoundingBox().move(to.subtract(entity.position())))) {
                        return;
                    }

                    entity.teleportTo(to.x, to.y, to.z);
                }

                this.conjure(level, pos, this.ground());
                level.levelEvent(2014, pos, Block.getId(this.ground()));
            }
        }
    }

    private BlockState ground() {
        return (this.seal.element() == SpellElement.SAND ? Blocks.SANDSTONE : (this.influence.hardness() > 0.0 ? Blocks.STONE : Blocks.COARSE_DIRT))
            .defaultBlockState();
    }

    private void raisePlatform(ServerLevel level) {
        Vec3 middle = this.center.add(this.normal.scale(1.5 + this.power));
        int r = (int)Math.min(4.0, Math.floor(this.power));

        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-r, 0, -r), BlockPos.containing(middle).offset(r, 0, r))) {
            if (entities(level, new AABB(pos), e -> true).isEmpty()) {
                this.conjure(level, pos, this.ground());
            }
        }
    }

    private void conjure(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState before = level.isLoaded(pos) ? level.getBlockState(pos) : null;
        if (before != null && before.isAir() && level.isInWorldBounds(pos)) {
            this.conjured.put(pos.immutable(), new BlockState[]{state, before});
            level.setBlockAndUpdate(pos, state);
        }
    }

    private boolean isSameNature(Entity entity) {
        return switch (this.seal.element()) {
            case EARTH, SAND -> entity instanceof ItemEntity || entity instanceof FallingBlockEntity;
            case ICE -> entity.isFreezing();
            case WIND, AIR, UPDRAFT, WHIRLWIND -> true;
            case WATER, CLOUD -> entity.isInWaterOrRain();
            case FIRE, SMOKE -> entity.isOnFire() || entity.fireImmune();
            case LIGHT, FLICKER -> entity.isCurrentlyGlowing();
            case LIGHTNING -> {
                if (entity instanceof LivingEntity living && SpellMatter.wearsMetal(living)) {
                    yield true;
                }

                yield false;
            }
            case PURIFICATION -> {
                if (entity instanceof LivingEntity living && living.getActiveEffects().stream().anyMatch(ActiveSeal::isHarmful)) {
                    yield true;
                }

                yield false;
            }
        };
    }

    private ParticleOptions particle() {
        return switch (this.seal.element()) {
            case EARTH -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());
            case ICE -> ParticleTypes.SNOWFLAKE;
            case SAND -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
            case WIND, AIR, UPDRAFT, WHIRLWIND, CLOUD -> ParticleTypes.CLOUD;
            case WATER -> ParticleTypes.SPLASH;
            case FIRE -> ParticleTypes.FLAME;
            case SMOKE -> ParticleTypes.LARGE_SMOKE;
            case LIGHT, FLICKER -> ParticleTypes.END_ROD;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            case PURIFICATION -> ParticleTypes.HAPPY_VILLAGER;
        };
    }

    private SoundEvent sound() {
        return switch (this.seal.element()) {
            case EARTH, SAND -> SoundEvents.BRUSH_GRAVEL_COMPLETED;
            case ICE -> SoundEvents.SNOWBALL_THROW;
            case WIND, AIR, UPDRAFT, WHIRLWIND, CLOUD -> SoundEvents.BREEZE_JUMP;
            case WATER -> SoundEvents.BUCKET_EMPTY;
            case FIRE -> SoundEvents.FIRECHARGE_USE;
            case SMOKE -> SoundEvents.FIRE_EXTINGUISH;
            case LIGHT, FLICKER -> SoundEvents.BEACON_ACTIVATE;
            case LIGHTNING -> SoundEvents.LIGHTNING_BOLT_IMPACT;
            case PURIFICATION -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
    }

    private void particles(ServerLevel level, Vec3 at, int count, double spread) {
        if (this.age % 10 == 0) {
            level.sendParticles(this.particle(), at.x, at.y, at.z, count, spread, spread, spread, 0.01);
        }
    }

    private Vec3 onSurface(double angle) {
        return FaceProjection.uAxis(this.side).scale(Math.cos(angle)).add(FaceProjection.vAxis(this.side).scale(Math.sin(angle)));
    }

    private Vec3 whirl(Vec3 offset) {
        Vec3 u = FaceProjection.uAxis(this.side);
        Vec3 v = FaceProjection.vAxis(this.side);
        return u.scale(-offset.dot(v)).add(v.scale(offset.dot(u))).normalize();
    }

    private static List<Entity> entities(ServerLevel level, AABB zone, Predicate<Entity> filter) {
        return level.getEntitiesOfClass(
            Entity.class, zone, e -> e.isAlive() && !e.isSpectator() && !(e instanceof Player player && player.getAbilities().flying) && filter.test(e)
        );
    }

    private static Vec3 middle(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    private void carry(Entity entity, Vec3 wanted, double share, Vec3 middle, double reach) {
        if (this.influence.stills() && !(entity instanceof LivingEntity)) {
            entity.setDeltaMovement(0.0, entity.getGravity(), 0.0);
            entity.needsSync = true;
        } else {
            Vec3 way = wanted;
            if (this.influence.swirl() > 0.0) {
                Vec3 out = middle(entity).subtract(this.center);
                out = out.subtract(this.normal.scale(out.dot(this.normal)));
                double far = out.length();
                double turning = Math.min(this.influence.swirl() * (0.25 + 0.2 * this.power), 0.1 + 0.35 * far);
                Vec3 around = this.whirl(out).scale(turning);
                Vec3 outwards = out.normalize();
                if (!(entity instanceof Player) && !this.influence.holds() && far > 0.0) {
                    Vec3 rise = this.normal.scale(entity.getDeltaMovement().dot(this.normal));
                    entity.setDeltaMovement(rise.add(around).add(outwards.scale(Math.clamp(0.3 * (0.6 * reach - far), -0.3, 0.15))));
                    entity.needsSync = true;
                    push(entity, this.normal.scale(way.dot(this.normal)), share);
                    return;
                }

                way = far > 0.4 * reach ? around.subtract(outwards.scale(Math.min(turning, 2.0 * turning * turning / far + 0.05))) : way.add(around);
            }

            if (this.influence.holds()) {
                Vec3 back = middle.subtract(middle(entity));
                if (back.length() > 0.5 * reach) {
                    way = back.normalize().scale(0.3 + 0.1 * this.power);
                }
            }

            push(entity, way, share);
        }
    }

    private static void push(Entity entity, Vec3 wanted, double share) {
        if (!(wanted.lengthSqr() < 1.0E-6) && !entity.isPassenger()) {
            Vec3 now = entity instanceof ServerPlayer player ? player.getKnownMovement() : entity.getDeltaMovement();
            Vec3 way = wanted.normalize();
            double missing = wanted.length() - now.dot(way);
            if (missing > 0.0) {
                entity.setDeltaMovement(now.add(way.scale(missing * share)));
                entity.needsSync = true;
                entity.syncVelocity = entity instanceof ServerPlayer;
            }
        }
    }
}
