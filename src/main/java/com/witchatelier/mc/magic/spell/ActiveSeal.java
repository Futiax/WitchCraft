package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellGeometry;
import com.witchatelier.core.magic.spell.SpellSign;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkNetwork.SpellEndPayload;
import com.witchatelier.mc.magic.InkNetwork.SpellVisualPayload;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Predicate;
import java.util.stream.Stream;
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
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

public final class ActiveSeal {
    private static final int TOUCH_INTERVAL = 10;
    private static final double MAX_RANGE = 24.0;
    private static final int PARTICLE_INTERVAL = 10;
    private static final double VISIBLE_RANGE = 96.0;
    public static final int VISUAL_INTERVAL = 20;
    private static int lastId = 0;
    private static final int LAUNCH_TICKS = 5;
    private static final int LAUNCH_INTERVAL = 10;
    private static final int STAYS_AWAKE = 60;
    private static final double LOWEST_AIM = 0.12;
    private final int id = ++lastId;
    private final Seal seal;
    private final Direction side;
    private Vec3 center;
    private Map<BlockPos, BitSet> ring;
    private Map<BlockPos, BitSet> content;
    private Map<BlockPos, BitSet> around = Map.of();
    private final ServerPlayer caster;
    private final Vec3 normal;
    private Vec3 aim;
    private Vec3 firstAim;
    private final SpellVisual.Point drawnAim;
    private Vec3 uAxis;
    private Vec3 vAxis;
    private @Nullable ServerPlayer wearer;
    private SoleThrust shownThrust = SoleThrust.NONE;
    private @Nullable Vec3 shownExhaust;
    private Vec3 shownAim;
    private final SpellGeometry geometry;
    private final double power;
    private final double radius;
    private final double beam;
    private int age;
    private @Nullable BlockState matterBehind;
    private boolean barren;
    private int spikeRow;
    private int layers;
    private boolean done;
    private int bridgeRow;
    private @Nullable Vec3 bridgeWay;
    private final Map<UUID, Integer> launched = new HashMap<>();
    private boolean disturbed;
    private final Map<BlockPos, BlockState[]> conjured = new LinkedHashMap<>();
    private final Influence influence;
    private final SpellMatter matter;
    private final SpellTricks tricks;
    private final Renewal renewal;
    private final Resizing resizing;
    private final Ribbon ribbon;
    private final Set<UUID> touched = new HashSet<>();
    private boolean undone;
    private boolean asleep;
    private int awakeUntil;

    ActiveSeal(Seal seal, Direction side, Vec3 center, Map<BlockPos, BitSet> ring, Map<BlockPos, BitSet> content, ServerPlayer caster) {
        this.seal = seal;
        this.side = side;
        this.center = center;
        this.ring = ring;
        this.content = content;
        this.caster = caster;
        this.normal = FaceProjection.normal(side);
        SpellVisual.Point aim = SpellGeometry.aim(seal);
        this.aim = seal.form() == Seal.Form.RAIN
            ? new Vec3(0.0, -1.0, 0.0)
            : this.normal.scale(aim.y()).add(FaceProjection.uAxis(side).scale(aim.x())).add(FaceProjection.vAxis(side).scale(aim.z()));
        this.firstAim = this.aim;
        this.drawnAim = aim;
        this.uAxis = FaceProjection.uAxis(side);
        this.vAxis = FaceProjection.vAxis(side);
        this.shownAim = this.aim;
        this.geometry = new SpellGeometry(seal);
        this.power = this.geometry.power();
        this.radius = this.geometry.radius();
        this.beam = this.geometry.beam();
        this.influence = Influence.of(seal);
        this.matter = new SpellMatter(this.influence, caster, pos -> this.isOn(pos, side));
        this.tricks = new SpellTricks(this);
        this.renewal = new Renewal(this);
        this.resizing = new Resizing(this);
        this.ribbon = new Ribbon(this);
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

    Vec3 normal() {
        return this.normal;
    }

    void lead(Vec3 way) {
        this.aim = way;
        this.firstAim = way;
        this.shownAim = way;
    }

    Vec3 aim() {
        return this.aim;
    }

    double radius() {
        return this.radius;
    }

    double power() {
        return this.power;
    }

    int age() {
        return this.age;
    }

    int id() {
        return this.id;
    }

    SpellGeometry geometry() {
        return this.geometry;
    }

    @Nullable ServerPlayer wearer() {
        return this.wearer;
    }

    boolean isSpared(Entity entity) {
        return this.isWrapped(entity) || this.seal.count(SpellSign.SELECTION) > 0 && !this.isBorne(entity) || !this.covers(middle(entity));
    }

    Renewal renewal() {
        return this.renewal;
    }

    double renewalReach() {
        return Math.clamp((1.5 + this.radius + this.power) * this.seal.expansion(), 2.0, 8.0);
    }

    boolean renews(BlockPos pos) {
        return this.seal.renews()
            && this.wearer == null
            && !this.asleep
            && !this.undone
            && !this.barren
            && !this.disturbed
            && this.seal.count(SpellSign.DIAMOND) == 0
            && !this.isOn(pos, this.side)
            && Vec3.atCenterOf(pos).distanceTo(this.center) <= this.renewalReach();
    }

    SpellTricks tricks() {
        return this.tricks;
    }

    Map<BlockPos, BitSet> ring() {
        return this.ring;
    }

    Map<BlockPos, BitSet> around() {
        return this.around;
    }

    void enclose(Map<BlockPos, BitSet> around) {
        this.around = around;
    }

    Map<BlockPos, BitSet> content() {
        return this.content;
    }

    void redrawn(Map<BlockPos, BitSet> ring, Map<BlockPos, BitSet> content) {
        this.ring = ring;
        this.content = content;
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
        if (this.seal.count(SpellSign.DETECTION) > 0) {
            this.asleep = true;
        } else {
            this.wake(level);
        }
    }

    private void wake(ServerLevel level) {
        this.asleep = false;
        if (this.seal.element().kin() == SpellElement.EARTH) {
            this.matterBehind = EarthMatter.under(level, this.center, this.side, this.seal.element(), this.influence.hardness() > 0.0);
            this.barren = this.matterBehind == null && this.seal.form() != Seal.Form.CRUSH;
            if (this.barren) {
                return;
            }
        }

        this.ribbon.start();
        level.playSound(null, BlockPos.containing(this.center), this.sound(), SoundSource.BLOCKS, 0.8F, 1.0F);
        this.show(level);
        if (this.seal.count(SpellSign.DIAMOND) <= 0) {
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
                    if (this.seal.element().isSolid()) {
                        this.raisePlatform(level);
                    }
                    break;
                case PARTITION:
                    if (this.hasSolidWall()) {
                        this.raiseWall(level);
                    }
            }

            if (this.influence.light() > 0.0) {
                this.lightUp(level);
            }
        }
    }

    ServerPlayer caster() {
        return this.caster;
    }

    boolean isOn(BlockPos pos, Direction side) {
        return side == this.side && (this.ring.containsKey(pos) || this.content.containsKey(pos) || this.around.containsKey(pos));
    }

    public Influence influence() {
        return this.influence;
    }

    void disturb() {
        this.disturbed = true;
    }

    boolean isBarren() {
        return this.barren;
    }

    boolean isAsleep() {
        return this.asleep;
    }

    boolean isDisturbed() {
        return this.disturbed;
    }

    boolean tick(ServerLevel level) {
        this.age++;
        if (this.seal.count(SpellSign.DETECTION) > 0 && !this.watch(level)) {
            return true;
        }

        if (this.barren) {
            if (this.age % 10 == 0) {
                this.wake(level);
            }

            return true;
        } else {
            if (this.done && this.age > 1) {
                return false;
            }

            if (this.age % 10 == 1 && this.undone != SealManager.isOpposed(level, this)) {
                this.undone = !this.undone;
                if (this.undone) {
                    this.hide(level);
                    this.withdraw(level);
                } else {
                    this.wake(level);
                }
            }

            if (this.undone) {
                return true;
            }

            if (this.age % 20 == 0) {
                this.show(level);
            }

            if (this.wearer != null) {
                this.shelter(this.wearer);
            }

            this.tricks.everyTick(level);
            this.resizing.tick(level);
            this.ribbon.tick(level);
            if (this.influence.softens()) {
                this.cushion(level);
            }

            if (this.age % 2 != 0) {
                return true;
            }

            boolean touching = this.age % 10 == 0;
            if (touching) {
                this.touched.clear();
                this.work(level);
            }

            if (this.seal.follows() && !this.seal.element().isSolid()) {
                this.follow(level);
            }

            Vec3 exhaust = this.exhaust();
            if (exhaust != null) {
                this.blow(level, touching, exhaust, this.exhaustLength(), this.exhaustWidth());
            } else if (this.ribbon.isDrawn()) {
                this.ribbon.act(level, touching);
            } else {
                label99:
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
                    case PARTITION:
                        this.wall(level, touching);
                        break;
                    case COLUMN:
                        switch (this.seal.overflow()) {
                            case NONE:
                                if (this.seal.carries()) {
                                    this.surge(level, touching);
                                } else {
                                    this.column(level, touching);
                                }
                                break label99;
                            case HELD:
                                this.radiate(level, touching);
                                break label99;
                            case WALL:
                                this.wall(level, touching);
                                break label99;
                            case POUR:
                                this.disperse(level, touching);
                                break label99;
                            case SPIKES:
                                this.growSpikes(level);
                                this.radiate(level, touching);
                            default:
                                break label99;
                        }
                    case PULL:
                        this.pull(level, touching);
                        break;
                    case CONVERGENCE:
                        this.converge(level, touching);
                        break;
                    case RAIN:
                        this.rain(level, touching);
                        break;
                    case LAUNCH:
                        this.launch(level);
                        break;
                    case PROJECTION:
                        this.project(level, touching);
                        break;
                    case ORB:
                        this.fill(level, this.center.add(this.normal.scale(this.geometry.orbRadius())), this.geometry.orbRadius(), touching);
                        break;
                    case PIERCING:
                        this.shoot(level);
                }
            }

            this.tricks.tick(level, touching);
            if (touching && this.seal.renews() && this.wearer == null && this.seal.count(SpellSign.DIAMOND) == 0) {
                this.renewal.tick(level);
            }

            if (touching && this.seal.element() == SpellElement.FLICKER) {
                this.flicker(level);
            }

            if (this.seal.count(SpellSign.GATHERING) + this.seal.count(SpellSign.COLLECTION) > 0) {
                this.gather(level);
            }

            if (this.seal.count(SpellSign.REFUSE) > 0) {
                this.sortOut(level);
            }

            if (touching) {
                level.sendParticles(
                    ParticleTypes.ENCHANT, this.center.x, this.center.y, this.center.z, 3, this.radius * 0.5, this.radius * 0.5, this.radius * 0.5, 0.0
                );
            }

            return true;
        }
    }

    void stop(ServerLevel level) {
        if (!this.isInert()) {
            this.hide(level);
        }

        this.withdraw(level);
    }

    private void withdraw(ServerLevel level) {
        this.renewal.finish(level);
        this.resizing.release();
        this.ribbon.release();
        List<Entry<BlockPos, BlockState[]>> blocks = List.copyOf(this.conjured.entrySet());

        for (int i = blocks.size() - 1; i >= 0; i--) {
            BlockPos pos = blocks.get(i).getKey();
            BlockState made = blocks.get(i).getValue()[0];
            BlockState now = level.getBlockState(pos);
            if (now.is(made.getBlock()) || made.isAir() && now.is(Blocks.WATER)) {
                level.setBlockAndUpdate(pos, blocks.get(i).getValue()[1]);
            }
        }

        this.conjured.clear();
        this.bridgeRow = 0;
        this.spikeRow = 0;
        this.layers = 0;
    }

    void discharge(ServerLevel level) {
        double reach = 2.0 + 2.0 * this.radius;
        this.show(level);
        this.hide(level);
        level.playSound(null, BlockPos.containing(this.center), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.POOF, this.center.x, this.center.y, this.center.z, 10, this.radius * 0.5, this.radius * 0.5, this.radius * 0.5, 0.15);

        for (Entity entity : near(level, AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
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
            new SpellVisualPayload(this.id, this.wearer == null ? -1 : this.wearer.getId(), this.center, this.side, this.age, this.shape()),
            new CustomPacketPayload[0]
        );
    }

    private void hide(ServerLevel level) {
        PacketDistributor.sendToPlayersNear(
            level, null, this.center.x, this.center.y, this.center.z, 144.0, new SpellEndPayload(this.id), new CustomPacketPayload[0]
        );
    }

    private SpellVisual.Shape shape() {
        SpellVisual.Point aim = new SpellVisual.Point(this.aim.dot(this.uAxis), this.aim.dot(this.normal), this.aim.dot(this.vAxis));
        SpellVisual.Shape shape = this.geometry.shape(aim, this.influence);
        if (this.wearer == null) {
            return shape;
        }

        Vec3 exhaust = this.exhaust();
        if (exhaust != null) {
            return new SpellVisual.Shape(
                SpellVisual.Kind.JET,
                shape.element(),
                this.exhaustWidth(),
                this.exhaustLength(),
                shape.power(),
                shape.spin(),
                this.geometry.tapers() ? 1.0 : 0.0,
                new SpellVisual.Point(exhaust.dot(FaceProjection.uAxis(this.side)), exhaust.dot(this.normal), exhaust.dot(FaceProjection.vAxis(this.side))),
                false
            );
        }

        Vec3 way = this.uAxis.scale(shape.aim().x()).add(this.normal.scale(shape.aim().y())).add(this.vAxis.scale(shape.aim().z()));
        return new SpellVisual.Shape(
            shape.kind(),
            shape.element(),
            shape.ring(),
            shape.size(),
            shape.power(),
            shape.spin(),
            shape.inwards(),
            new SpellVisual.Point(way.dot(FaceProjection.uAxis(this.side)), way.dot(this.normal), way.dot(FaceProjection.vAxis(this.side))),
            shape.blocked()
        );
    }

    void attach(ServerLevel level, ServerPlayer player) {
        this.wearer = player;
        this.keepUp(level);
    }

    void keepUp(ServerLevel level) {
        if (this.wearer != null) {
            BlockPos before = BlockPos.containing(this.center);
            this.center = this.wearer.position().add(0.0, 0.05, 0.0);
            this.uAxis = SoleThrust.right(this.wearer.getYRot());
            this.vAxis = SoleThrust.forward(this.wearer.getYRot()).scale(-1.0);
            if (this.seal.form() != Seal.Form.RAIN) {
                this.firstAim = this.normal.scale(this.drawnAim.y()).add(this.uAxis.scale(this.drawnAim.x())).add(this.vAxis.scale(this.drawnAim.z()));
                if (!this.seal.follows()) {
                    this.aim = this.firstAim;
                    if (this.age > 0 && !this.asleep && this.aim.dot(this.shownAim) < 0.9995) {
                        this.shownAim = this.aim;
                        this.show(level);
                    }
                }
            }

            Vec3 exhaust = this.exhaust();
            if (exhaust != null && this.age > 0 && !this.asleep && (this.shownExhaust == null || exhaust.dot(this.shownExhaust) < 0.998)) {
                this.shownExhaust = exhaust;
                this.show(level);
            }

            if (this.influence.light() > 0.0 && !before.equals(BlockPos.containing(this.center)) && this.takeLightsBack(level)) {
                this.lightUp(level);
            }
        }
    }

    private boolean takeLightsBack(ServerLevel level) {
        List<BlockPos> lights = this.conjured.entrySet().stream().filter(entry -> entry.getValue()[0].is(Blocks.LIGHT)).map(Entry::getKey).toList();

        for (BlockPos pos : lights) {
            BlockState[] change = this.conjured.remove(pos);
            if (level.getBlockState(pos).is(Blocks.LIGHT)) {
                level.setBlockAndUpdate(pos, change[1]);
            }
        }

        return !lights.isEmpty();
    }

    private void shelter(ServerPlayer player) {
        if (this.influence.softensFalls()) {
            player.resetFallDistance();
        }

        if (this.influence.smothersFire()) {
            player.extinguishFire();
        }

        if (this.influence.temperature() > 20) {
            player.setTicksFrozen(0);
        }

        if (this.influence.air() > 0.0) {
            player.setAirSupply(player.getMaxAirSupply());
        }

        if (this.influence.hides() && this.age % 10 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, true, false));
        }
    }

    private @Nullable Vec3 exhaust() {
        SoleThrust thrust = this.wearer != null && this.seal.element() != null && !this.seal.element().isSolid() ? this.thrust(0) : SoleThrust.NONE;
        if (!thrust.isNone() && this.wearer.isFallFlying()) {
            return thrust.lying(this.wearer.getYRot(), this.wearer.getXRot()).scale(-1.0);
        } else {
            return thrust.isNone()
                ? null
                : this.uAxis.scale(-thrust.right()).add(this.normal.scale(-thrust.up())).add(this.vAxis.scale(thrust.forward())).normalize();
        }
    }

    private double exhaustLength() {
        return switch (this.seal.form()) {
            case COLUMN -> this.geometry.columnLength();
            default -> Math.min(8.0, 2.0 + this.power);
        };
    }

    private double exhaustWidth() {
        return this.seal.form() == Seal.Form.COLUMN ? this.beam : 0.6 * this.radius;
    }

    SoleThrust thrust() {
        return this.thrust(this.age);
    }

    private SoleThrust thrust(int age) {
        double force = this.influence.force();
        if (this.wearer != null
            && !this.isInert()
            && !this.asleep
            && !this.undone
            && !this.barren
            && !this.done
            && !this.influence.stills()
            && !this.influence.holds()
            && this.seal.count(SpellSign.DIAMOND) <= 0) {
            double speed = 0.0;
            double ceiling = 0.0;
            double way = 1.0;
            SpellVisual.Point aim = this.drawnAim;
            switch (this.seal.form()) {
                case DISPERSION:
                case RAW:
                    speed = this.influence.lift() > 0.0 ? 0.25 + 0.2 * this.power : 0.0;
                    break;
                case LEVITATION:
                    speed = force > 0.0 ? 0.25 + 0.1 * this.power : 0.0;
                    boolean straight = Math.hypot(aim.x(), aim.z()) < 0.001;
                    way = straight && this.seal.reversed() ? -1.0 : 1.0;
                    ceiling = straight && this.seal.element() != SpellElement.UPDRAFT ? this.geometry.levitationHeight() : 0.0;
                case PARTITION:
                case PULL:
                case CONVERGENCE:
                case RAIN:
                default:
                    break;
                case COLUMN:
                    if (this.seal.overflow() == Seal.Overflow.NONE) {
                        speed = (0.35 + 0.35 * this.power) * force;
                    }
                    break;
                case LAUNCH:
                    speed = age < 5 ? Math.min(3.5, (0.9 + 0.4 * this.power) * Math.sqrt(this.seal.reach())) : 0.0;
            }

            speed = Math.min(speed, 2.0) * way;
            return speed == 0.0
                ? SoleThrust.NONE
                : new SoleThrust((float)(-aim.x() * speed), (float)(aim.y() * speed), (float)(aim.z() * speed), (float)ceiling);
        } else {
            return SoleThrust.NONE;
        }
    }

    boolean thrustChanged() {
        SoleThrust now = this.thrust();
        boolean changed = !now.equals(this.shownThrust);
        this.shownThrust = now;
        return changed;
    }

    double reach() {
        SpellVisual.Shape shape = this.shape();

        return switch (shape.kind()) {
            case SPREAD, STREAM, RAIN, HALO, BALL -> Math.clamp(shape.size(), 1.0, 12.0);
            default -> Math.clamp(1.5 + this.radius + this.power, 1.0, 12.0);
        };
    }

    AABB around(double reach) {
        return AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0);
    }

    AABB over(double height) {
        Vec3 u = this.uAxis.scale(0.7 * this.radius);
        Vec3 v = this.vAxis.scale(0.7 * this.radius);
        return new AABB(this.center.subtract(u).subtract(v), this.center.add(u).add(v)).expandTowards(this.normal.scale(height));
    }

    private boolean covers(Vec3 at) {
        Vec3 offset = at.subtract(this.center);
        return this.seal.covers(offset.dot(this.uAxis), offset.dot(this.vAxis));
    }

    boolean isWrapped(Entity entity) {
        return this.seal.count(SpellSign.ENVELOPMENT) > 0 && entity instanceof LivingEntity && entity.getBoundingBox().intersects(this.over(2.5));
    }

    boolean mayFeel(Entity entity) {
        return this.seal.count(SpellSign.DIAMOND) == 0 && !this.isWrapped(entity) && (this.seal.count(SpellSign.SELECTION) == 0 || this.isBorne(entity));
    }

    private boolean isBorne(Entity entity) {
        return entity == this.wearer || entity.getBoundingBox().intersects(this.over(0.6));
    }

    List<Entity> entities(ServerLevel level, AABB zone, Predicate<Entity> filter) {
        return near(level, zone, e -> e != this.wearer && this.mayFeel(e) && this.covers(middle(e)) && filter.test(e));
    }

    static List<Entity> near(ServerLevel level, AABB zone, Predicate<Entity> filter) {
        return level.getEntitiesOfClass(
            Entity.class, zone, e -> e.isAlive() && !e.isSpectator() && !(e instanceof Player player && player.getAbilities().flying) && filter.test(e)
        );
    }

    private boolean watch(ServerLevel level) {
        if (this.age % 10 == 0) {
            double reach = Math.min(12.0, (2.0 + 2.0 * this.power) * this.seal.expansion());
            boolean only = this.seal.count(SpellSign.SELECTION) > 0;
            if (!near(
                    level,
                    this.around(reach),
                    e -> e instanceof LivingEntity && e != this.wearer && (!only || this.isBorne(e)) && middle(e).distanceTo(this.center) <= reach + 1.0
                )
                .isEmpty()) {
                this.awakeUntil = this.age + 60;
                if (this.asleep) {
                    this.wake(level);
                }
            } else if (!this.asleep && this.age > this.awakeUntil) {
                this.asleep = true;
                this.hide(level);
                this.withdraw(level);
            }
        }

        return !this.asleep;
    }

    private void follow(ServerLevel level) {
        Vec3 wanted = this.nearestTarget(level);
        Vec3 way = wanted == null ? this.firstAim : wanted.subtract(this.center).normalize();
        double out = way.dot(this.normal);
        if (out < 0.12) {
            way = way.add(this.normal.scale(0.12 - out)).normalize();
        }

        this.aim = this.aim.lerp(way, 0.35).normalize();
        if (this.aim.dot(this.shownAim) < 0.9995) {
            this.shownAim = this.aim;
            this.show(level);
        }
    }

    private @Nullable Vec3 nearestTarget(ServerLevel level) {
        double reach = switch (this.seal.form()) {
            case PROJECTION -> this.geometry.projectionLength();
            case PIERCING -> this.geometry.boltLength();
            default -> Math.max(6.0, this.geometry.columnLength());
        };
        Vec3 target = this.nearest(level, reach, e -> e instanceof LivingEntity && e != this.caster);
        return target != null ? target : this.nearest(level, reach, e -> !(e instanceof LivingEntity));
    }

    private @Nullable Vec3 nearest(ServerLevel level, double reach, Predicate<Entity> filter) {
        Vec3 from = this.center.add(this.normal.scale(0.2));
        return this.entities(level, this.around(reach), filter)
            .stream()
            .map(ActiveSeal::middle)
            .filter(
                at -> at.distanceTo(from) <= reach
                    && at.subtract(from).dot(this.normal) > 0.0
                    && level.clip(new ClipContext(from, at, Block.COLLIDER, Fluid.NONE, CollisionContext.empty())).getType() == Type.MISS
            )
            .min(Comparator.comparingDouble(from::distanceToSqr))
            .orElse(null);
    }

    private void work(ServerLevel level) {
        if (this.seal.count(SpellSign.DIAMOND) > 0) {
            Container container = this.container(level);
            if (container != null) {
                this.matter.cookIn(level, container, this.center, 10);
            }
        } else {
            if (this.seal.count(SpellSign.AIR) > 0) {
                this.pushWaterBack(level);
                if (this.influence.light() > 0.0) {
                    this.lightUp(level);
                }
            }

            if (this.seal.element() == SpellElement.BRIDGE) {
                switch (this.seal.form()) {
                    case CRUSH:
                    case LEVITATION:
                    case PARTITION:
                        break;
                    case DISPERSION:
                    default:
                        this.growBridge(level);
                }
            }
        }
    }

    private void pushWaterBack(ServerLevel level) {
        double reach = Math.min(5.0, this.reach());
        int r = (int)Math.ceil(reach);
        BlockPos middle = BlockPos.containing(this.center.add(this.normal.scale(0.5)));
        BlockState air = Blocks.AIR.defaultBlockState();

        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (!(pos.distSqr(middle) > reach * reach) && level.isLoaded(pos) && this.covers(Vec3.atCenterOf(pos)) && level.mayInteract(this.caster, pos)) {
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.WATER)) {
                    this.conjured.putIfAbsent(pos.immutable(), new BlockState[]{air, state});
                    level.setBlock(pos, air, 18);
                }
            }
        }
    }

    private void growBridge(ServerLevel level) {
        if (this.bridgeWay == null) {
            Vec3 way = this.side.getAxis().isHorizontal() ? this.normal : new Vec3(this.aim.x, 0.0, this.aim.z);
            if (way.length() < 0.1) {
                way = Vec3.directionFromRotation(0.0F, this.caster.getYRot());
            }

            this.bridgeWay = way.normalize();
        }

        int half = Math.min(2, (int)(0.5 * this.power));
        Vec3 across = new Vec3(-this.bridgeWay.z, 0.0, this.bridgeWay.x);
        Vec3 start = this.center.subtract(this.normal.scale(this.side.getAxis().isHorizontal() ? 0.0 : 0.5));

        for (int step = 0; step < 4 && this.bridgeRow < 2 * this.geometry.bridgeLength(); this.bridgeRow++) {
            for (double d = -half; d <= half; d += 0.5) {
                BlockPos pos = BlockPos.containing(start.add(this.bridgeWay.scale(0.5 + 0.5 * this.bridgeRow)).add(across.scale(d)));
                if (near(level, new AABB(pos), e -> true).isEmpty()) {
                    this.conjure(level, pos, Blocks.GLASS.defaultBlockState());
                }
            }

            step++;
        }
    }

    private boolean hasSolidWall() {
        return this.seal.element().isSolid() || this.seal.element() == SpellElement.ICE;
    }

    private Set<BlockPos> wallBlocks() {
        Set<BlockPos> blocks = new LinkedHashSet<>();

        for (SpellVisual.Point point : this.geometry.wall()) {
            blocks.add(this.toWorld(point));
        }

        return blocks;
    }

    private void raiseWall(ServerLevel level) {
        for (BlockPos pos : this.wallBlocks()) {
            if (near(level, new AABB(pos), e -> true).isEmpty()) {
                this.conjure(level, pos, this.ground());
            }
        }
    }

    private void wall(ServerLevel level, boolean touching) {
        if (!this.hasSolidWall()) {
            double half = this.geometry.wallHalfWidth();
            double far = this.geometry.wallDistance();
            double height = this.geometry.wallHeight();
            double[] drift = this.seal.drift();
            Vec3 only = this.uAxis.scale(drift[0]).add(this.vAxis.scale(drift[1])).normalize();
            double reach = Math.max(Math.hypot(half, far), height) + 1.0;

            for (Entity entity : this.entities(level, this.around(reach), e -> e != this.caster)) {
                Vec3 offset = middle(entity).subtract(this.center);
                double up = offset.dot(this.normal);
                Vec3 flat = offset.subtract(this.normal.scale(up));
                Vec3 out = half > 0.0 ? only : flat.normalize();
                double beyond = flat.dot(out) - far;
                double aside = half > 0.0 ? flat.subtract(out.scale(flat.dot(out))).length() : 0.0;
                if (!(up < -0.5) && !(up > height + 0.5) && !(aside > half + 0.3) && !(Math.abs(beyond) > 0.6 + entity.getBbWidth() / 2.0)) {
                    Vec3 back = out.scale(beyond >= 0.0 ? 0.35 : -0.35);
                    if (entity instanceof Projectile) {
                        if (entity.getDeltaMovement().dot(back) < 0.0) {
                            entity.setDeltaMovement(entity.getDeltaMovement().scale(-0.3));
                            entity.needsSync = true;
                        }
                    } else {
                        push(entity, back, 0.9);
                    }

                    this.touch(level, entity);
                }
            }

            if (touching) {
                this.wallBlocks().forEach(pos -> this.soak(level, pos));
            }
        }
    }

    private void column(ServerLevel level, boolean touching) {
        double length = this.geometry.columnLength();
        if (!this.seal.element().isGround()) {
            this.blow(level, touching, this.aim, length, this.beam);
        } else {
            if (this.seal.feat() == Seal.Feat.PLATEAU && this.wearer == null) {
                this.raiseGround(level);
            } else {
                this.growPillar(level, length);
            }
        }
    }

    private void blow(ServerLevel level, boolean touching, Vec3 aim, double length, double beam) {
        double beamLength = SpellPath.length(level, this.center, aim, length);
        Vec3 end = this.center.add(aim.scale(beamLength));

        for (double d = 0.3; d < beamLength; d += 1.5) {
            this.particles(level, this.center.add(aim.scale(d)), 1, beam * 0.3);
        }

        for (Entity entity : this.entities(level, new AABB(this.center, end).inflate(beam + 0.5), e -> true)) {
            Vec3 to = middle(entity).subtract(this.center);
            double along = Math.clamp(to.dot(aim), 0.0, beamLength);
            if (to.distanceTo(aim.scale(along))
                <= this.geometry.beamAt(beam, along / Math.max(1.0E-6, length)) + entity.getBbWidth() / 2.0 + entity.getBbHeight() / 2.0) {
                this.carry(
                    entity, aim.scale((0.35 + 0.35 * this.power) * this.influence.force()), 0.4, this.center.add(aim.scale(beamLength / 2.0)), beamLength / 2.0
                );
                if (touching) {
                    this.touch(level, entity);
                }
            }
        }

        if (touching) {
            Set<BlockPos> reached = new HashSet<>();

            for (double d = 0.5; d < beamLength; d++) {
                reached.add(BlockPos.containing(this.center.add(aim.scale(d))));
            }

            Vec3 tip = aim.scale(beamLength + 0.6);
            BlockPos hitPos = BlockPos.containing(this.center.add(tip));
            int r = (int)Math.ceil(beam);

            for (BlockPos pos : BlockPos.betweenClosed(hitPos.offset(-r, -r, -r), hitPos.offset(r, r, r))) {
                Vec3 to = Vec3.atCenterOf(pos).subtract(this.center);
                double along = to.dot(aim);
                if (Math.abs(along - beamLength) <= 1.0 && to.distanceTo(aim.scale(along)) <= Math.max(0.75, beam)) {
                    reached.add(pos.immutable());
                }
            }

            reached.forEach(posx -> this.soak(level, posx));
        }
    }

    private void disperse(ServerLevel level, boolean touching) {
        double reach = this.geometry.spreadReach();
        RandomSource random = level.getRandom();

        for (int i = 0; i < 2.0 + reach; i++) {
            Vec3 out = this.onSurface(random.nextDouble() * Math.PI * 2.0);
            this.particles(level, this.center.add(out.scale(random.nextDouble() * reach)), 1, 0.1);
        }

        for (Entity entity : this.entities(level, AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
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

    private void surge(ServerLevel level, boolean touching) {
        double height = SpellPath.length(level, this.center, this.normal, this.geometry.surgeHeight());

        for (double d = 0.3; d < height; d += 0.9) {
            this.particles(level, this.center.add(this.normal.scale(d)), 2, this.radius * 0.5);
        }

        Vec3 middle = this.center.add(this.normal.scale(height / 2.0));
        double wide = this.radius + 0.3;

        for (Entity entity : this.entities(level, new AABB(this.center, this.center.add(this.normal.scale(height + 0.5))).inflate(wide), e -> true)) {
            Vec3 offset = entity.position().subtract(this.center);
            double lifted = offset.dot(this.normal);
            if (!(lifted < -0.5) && !(offset.subtract(this.normal.scale(lifted)).length() > wide)) {
                double ease = Math.clamp((height - lifted) / 1.5, 0.0, 1.0);
                this.carry(entity, this.normal.scale((0.45 + 0.2 * this.power) * ease + 0.04), 0.35, middle, height);
                entity.resetFallDistance();
                if (touching) {
                    this.touch(level, entity);
                }
            }
        }

        if (touching) {
            for (double d = 0.5; d < height; d++) {
                this.soak(level, BlockPos.containing(this.center.add(this.normal.scale(d))));
            }
        }
    }

    private void growSpikes(ServerLevel level) {
        if (this.age % 4 == 0 && this.spikeRow < 6) {
            for (List<SpellVisual.Point> spike : this.geometry.spikes()) {
                if (this.spikeRow < spike.size()) {
                    BlockPos pos = this.toWorld(spike.get(this.spikeRow));
                    boolean rooted = this.spikeRow == 0 || this.conjured.containsKey(this.toWorld(spike.get(this.spikeRow - 1)));
                    if (rooted && near(level, new AABB(pos), e -> true).isEmpty()) {
                        this.conjure(level, pos, this.ground());
                    }
                }
            }

            this.spikeRow++;
        }
    }

    private BlockPos toWorld(SpellVisual.Point point) {
        return BlockPos.containing(this.center.add(this.uAxis.scale(point.x())).add(this.normal.scale(point.y())).add(this.vAxis.scale(point.z())));
    }

    private void radiate(ServerLevel level, boolean touching) {
        double reach = this.geometry.haloReach();
        if (touching) {
            this.particles(level, this.center, 1, this.radius * 0.4);

            for (Entity entity : this.entities(level, AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0), LivingEntity.class::isInstance)) {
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

                if (this.influence.isFreezing()) {
                    this.touch(level, entity);
                }
            }

            this.soakAround(level, this.center, reach);
        }
    }

    private void levitate(ServerLevel level, boolean touching) {
        double[] drift = this.seal.aim();
        boolean thrust = Math.hypot(drift[0], drift[1]) > 0.0;
        double height = this.geometry.levitationHeight();
        Vec3 up = !thrust && this.seal.reversed() ? this.normal.scale(-1.0) : this.aim;
        Vec3 focus = this.center.add(this.normal.scale(this.geometry.focusHeight()));
        SpellElement element = this.seal.element().kin();
        if (element == SpellElement.WIND) {
            for (double d = 0.3; d < height; d += 0.9) {
                this.particles(level, this.center.add(this.normal.scale(d)), 1, this.radius * 0.5);
            }
        } else {
            this.particles(level, focus, 3, 0.15 + 0.15 * this.power);
        }

        AABB zone = new AABB(this.center, this.center.add(this.normal.scale(height))).inflate(this.radius + 0.3);

        for (Entity entity : this.entities(level, zone, e -> true)) {
            double lifted = entity.position().subtract(this.center).dot(this.normal);
            if (!(entity instanceof ItemEntity item && (element == SpellElement.FIRE || element == SpellElement.WATER))) {
                if (this.influence.force() > 0.0) {
                    double ease = thrust ? 1.0 : Math.clamp((height - lifted) / 1.5, 0.0, 1.0);
                    double least = !thrust && !this.seal.reversed() ? 0.45 : 0.15;
                    this.carry(entity, up.scale((least + 0.2 * this.power) * ease + 0.04), 0.35, focus, height);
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
                this.matter.purify(level, item);
                this.matter.cook(level, item, 2);
            }
        }
    }

    private void pull(ServerLevel level, boolean touching) {
        double reach = this.geometry.pullReach();
        double spin = this.seal.spin();
        double inwards = this.geometry.pullInwards();
        RandomSource random = level.getRandom();

        for (int i = 0; this.age % 10 == 0 && i < reach / 2.0; i++) {
            Vec3 at = this.onSurface(random.nextDouble() * Math.PI * 2.0)
                .scale(random.nextDouble() * reach)
                .add(this.normal.scale(random.nextDouble() * reach * 0.6));
            Vec3 speed = at.scale(-0.08 * inwards).add(this.whirl(at).scale(0.3 * spin));
            level.sendParticles(this.particle(), this.center.x + at.x, this.center.y + at.y, this.center.z + at.z, 0, speed.x, speed.y, speed.z, 1.0);
        }

        Vec3 middle = this.center.add(this.normal.scale(reach * 0.5));

        for (Entity entity : this.entities(level, AABB.ofSize(middle, reach * 2.0, reach * 2.0, reach * 2.0), this::isSameNature)) {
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
        Vec3 point = this.center.add(this.normal.scale(this.geometry.pointHeight()));
        double reach = 1.0 + this.power;
        this.particles(level, point, 3, 0.05);

        for (Entity entity : this.entities(level, AABB.ofSize(point, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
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
            double reach = this.geometry.rainReach();
            SpellVisual.Point down = new SpellVisual.Point(this.aim.dot(this.uAxis), this.aim.dot(this.normal), this.aim.dot(this.vAxis));
            SpellVisual.Point local = SpellVisual.rainTop(down, reach);
            Vec3 top = this.center.add(this.uAxis.scale(local.x())).add(this.normal.scale(local.y())).add(this.vAxis.scale(local.z()));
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

            for (Entity entity : this.entities(level, new AABB(top, top.add(0.0, -fall, 0.0)).inflate(reach, 0.5, reach), e -> true)) {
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
            case LEVITATION -> this.geometry.focusHeight();
            case CONVERGENCE -> this.geometry.pointHeight();
            default -> 0.3;
        }));
        Container container = collects ? this.container(level) : null;

        for (Entity entity : this.entities(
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
        for (BlockPos pos : Stream.concat(this.content.keySet().stream(), this.ring.keySet().stream()).toList()) {
            Container container = level.mayInteract(this.caster, pos) ? HopperBlockEntity.getContainerAt(level, pos) : null;
            if (container != null) {
                return container;
            }
        }

        return null;
    }

    private void sortOut(ServerLevel level) {
        double reach = this.geometry.pullReach();
        double[] way = this.seal.wasteWay();
        Vec3 aside = this.uAxis.scale(way[0]).add(this.vAxis.scale(way[1]));
        Container container = way[2] > 0.0 ? this.container(level) : null;

        for (Entity entity : this.entities(level, this.around(reach), e -> e instanceof ItemEntity item && SpellMatter.isWaste(item.getItem()))) {
            Vec3 to = this.center.add(this.normal.scale(0.3)).subtract(middle(entity));
            if (!(to.length() > reach)) {
                if (container != null && to.length() < 1.5) {
                    HopperBlockEntity.addItem(container, (ItemEntity)entity);
                } else if (aside.lengthSqr() > 0.0 || way[2] < 0.0 || to.length() > 0.7) {
                    push(entity, (aside.lengthSqr() > 0.0 ? aside : to.scale(way[2])).normalize().scale(0.3).add(0.0, 0.1, 0.0), 0.5);
                }
            }
        }
    }

    private void cushion(ServerLevel level) {
        double reach = this.reach();

        for (Entity entity : this.entities(level, this.around(reach).expandTowards(this.normal.scale(3.0)), e -> e.fallDistance > 0.0)) {
            entity.resetFallDistance();
            Vec3 speed = entity.getDeltaMovement();
            if (speed.y < -0.25 && !level.noCollision(entity, entity.getBoundingBox().expandTowards(0.0, 2.0 * speed.y, 0.0))) {
                entity.setDeltaMovement(speed.x, -0.6 * speed.y, speed.z);
                entity.needsSync = true;
                entity.syncVelocity = entity instanceof ServerPlayer;
            }
        }
    }

    private void shoot(ServerLevel level) {
        if (this.age % 20 == 0) {
            Vec3 flat = this.aim.subtract(this.normal.scale(this.aim.dot(this.normal)));
            Vec3 across = flat.length() < 0.001 ? this.uAxis : flat.cross(this.normal).normalize();
            double longest = this.geometry.boltLength();
            int bolts = this.geometry.bolts();

            for (int i = 0; i < bolts; i++) {
                Vec3 from = this.center.add(this.normal.scale(0.1)).add(across.scale(SpellGeometry.boltLane(i, bolts, this.radius)));
                double length = SpellPath.length(level, from, this.aim, longest);
                Entity hit = null;

                for (Entity entity : this.entities(
                    level, new AABB(from, from.add(this.aim.scale(length))).inflate(1.0), e -> e != this.caster && !(e instanceof ItemEntity)
                )) {
                    double along = entity.getBoundingBox()
                        .inflate(0.2)
                        .clip(from, from.add(this.aim.scale(length)))
                        .map(from::distanceTo)
                        .orElse(Double.MAX_VALUE);
                    if (along < length) {
                        length = along;
                        hit = entity;
                    }
                }

                if (hit instanceof LivingEntity living) {
                    living.hurtServer(level, level.damageSources().playerAttack(this.caster), (float)Math.min(8.0, 1.0 + 1.5 * this.power));
                    push(living, this.aim.scale(0.4 + 0.2 * this.power), 0.7);
                }

                if (hit != null) {
                    this.touched.remove(hit.getUUID());
                    this.touch(level, hit);
                }

                this.soak(level, BlockPos.containing(from.add(this.aim.scale(length + 0.1))));
            }
        }
    }

    private void launch(ServerLevel level) {
        AABB zone = new AABB(this.center, this.center.add(this.normal.scale(0.8))).inflate(this.radius * 0.7);

        for (Entity entity : this.entities(level, zone, e -> !e.isPassenger())) {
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
        double length = SpellPath.length(level, this.center, this.aim, this.geometry.projectionLength());
        this.fill(level, this.center.add(this.aim.scale(Math.max(0.0, length - 0.1))), SpellVisual.shotRadius(this.power), touching);
    }

    private void fill(ServerLevel level, Vec3 middle, double reach, boolean touching) {
        this.particles(level, middle, 3, reach * 0.4);

        for (Entity entity : this.entities(level, AABB.ofSize(middle, reach * 2.0, reach * 2.0, reach * 2.0), e -> true)) {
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
                        blocks.add(BlockPos.containing(this.center.subtract(this.normal.scale(0.5 + d)).add(this.uAxis.scale(u)).add(this.vAxis.scale(v))));
                    }
                }
            }
        }

        for (BlockPos pos : blocks) {
            if (level.isLoaded(pos) && level.mayInteract(this.caster, pos)) {
                BlockState state = level.getBlockState(pos);
                if (rebuild) {
                    BlockState packed = EarthMatter.packed(state);
                    if (packed != null && this.seal.element().kin() == SpellElement.EARTH) {
                        BlockState[] change = new BlockState[]{packed, state};
                        level.setBlockAndUpdate(pos, packed);
                        this.conjured.put(pos.immutable(), change);
                    }
                } else if (this.seal.element() == SpellElement.WATER && state.is(Blocks.WATER)) {
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                } else if (this.isGround(state) && this.canCrush(level, pos, state)) {
                    BlockState finer = EarthMatter.ground(state);
                    if (finer == null) {
                        level.destroyBlock(pos, false, this.caster);
                    } else if (finer != state) {
                        level.levelEvent(2014, pos, net.minecraft.world.level.block.Block.getId(state));
                        level.setBlockAndUpdate(pos, finer);
                    }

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

    void touch(ServerLevel level, Entity entity) {
        if (this.touched.add(entity.getUUID())) {
            this.affect(level, entity);
            if (this.seal.count(SpellSign.LINK) > 0 && entity instanceof LivingEntity living) {
                this.tricks.chain(level, living, this.touched, next -> this.affect(level, next));
            }
        }
    }

    private void affect(ServerLevel level, Entity entity) {
        if (this.influence.smothersFire()) {
            entity.extinguishFire();
        }

        if (this.influence.softensFalls()) {
            entity.resetFallDistance();
        }

        if (entity instanceof ItemEntity item) {
            this.matter.purify(level, item);
            this.matter.cook(level, item, 10);
            if (this.seal.count(SpellSign.BINDING) > 0) {
                SpellMatter.pack(level, item);
            }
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
                living.hurtServer(level, level.damageSources().playerAttack(this.caster), (float)this.influence.cut());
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

            this.tricks.touch(level, living);
            if (this.influence.lift() > 0.0 || this.influence.levels()) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false));
            }

            if (this.influence.lifts() && !this.influence.pinsDown() && !this.influence.stills()) {
                living.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 12, 2, true, false));
            }

            if (this.influence.light() > 0.0) {
                living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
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

    void soak(ServerLevel level, BlockPos pos) {
        boolean concerned = this.seal.count(SpellSign.SELECTION) == 0 || this.wearer == null && this.isOn(pos, this.side);
        if (concerned && this.seal.count(SpellSign.DIAMOND) == 0 && this.covers(Vec3.atCenterOf(pos))) {
            this.matter.soak(level, pos, 10);
        }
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
        double var10000;
        if (this.ribbon.isDrawn()) {
            var10000 = this.geometry.ribbonLength();
        } else {
            switch (this.seal.form()) {
                case LEVITATION:
                    var10000 = 1.0 + 0.5 * this.power;
                    break;
                case COLUMN:
                    var10000 = this.seal.reversed() ? 0.5 : this.geometry.columnLength();
                    break;
                default:
                    var10000 = 0.5;
            }
        }

        double length = var10000;
        Vec3 exhaust = this.exhaust();

        for (double d = length; d > 0.0; d -= 4.0) {
            this.conjure(level, BlockPos.containing(this.center.add((exhaust == null ? this.aim : exhaust).scale(d))), light);
        }

        this.conjure(level, BlockPos.containing(this.center.add(this.normal.scale(0.4))), light);
    }

    private void growPillar(ServerLevel level, double length) {
        int height = (int)this.conjured.values().stream().filter(change -> !change[0].isAir()).count();
        if (this.age % 4 == 0 && height < this.geometry.pillarHeight()) {
            BlockPos pos = BlockPos.containing(this.center.add(this.normal.scale(0.4)).add(this.aim.scale(this.wearer == null ? height : 0.0)));
            if (level.getBlockState(pos).isAir()) {
                if (liftFrom(level, new AABB(pos))) {
                    this.conjure(level, pos, this.ground());
                    level.levelEvent(2014, pos, net.minecraft.world.level.block.Block.getId(this.ground()));
                }
            }
        }
    }

    private static boolean liftFrom(ServerLevel level, AABB blocks) {
        for (Entity entity : near(level, blocks, e -> true)) {
            Vec3 to = entity.position().add(0.0, blocks.maxY - entity.getY(), 0.0);
            if (!level.noCollision(entity, entity.getBoundingBox().move(to.subtract(entity.position())))) {
                return false;
            }

            entity.teleportTo(to.x, to.y, to.z);
        }

        return true;
    }

    private void raiseGround(ServerLevel level) {
        if (this.age % 4 == 0 && this.layers < this.geometry.pillarHeight()) {
            double radius = this.geometry.plateauRadius();
            BlockPos middle = BlockPos.containing(this.center.add(this.normal.scale(0.4 + this.layers)));
            int r = (int)Math.ceil(radius);
            List<BlockPos> layer = new ArrayList<>();

            for (int u = -r; u <= r; u++) {
                for (int v = -r; v <= r; v++) {
                    BlockPos pos = BlockPos.containing(Vec3.atCenterOf(middle).add(this.uAxis.scale(u)).add(this.vAxis.scale(v)));
                    Vec3 offset = Vec3.atCenterOf(pos).subtract(this.center);
                    if (offset.subtract(this.normal.scale(offset.dot(this.normal))).length() <= radius
                        && level.isLoaded(pos)
                        && level.getBlockState(pos).isAir()) {
                        layer.add(pos);
                    }
                }
            }

            if (!layer.isEmpty() && level.getBlockState(middle).isAir()) {
                for (BlockPos pos : layer) {
                    if (!liftFrom(level, new AABB(pos))) {
                        return;
                    }
                }

                layer.forEach(posx -> this.conjure(level, posx, this.ground()));
                this.layers++;
                level.levelEvent(2014, middle, net.minecraft.world.level.block.Block.getId(this.ground()));
            }
        }
    }

    BlockState ground() {
        return this.matterBehind != null
            ? this.matterBehind
            : (this.seal.element() == SpellElement.BRIDGE ? Blocks.GLASS : Blocks.PACKED_ICE).defaultBlockState();
    }

    private void raisePlatform(ServerLevel level) {
        Vec3 middle = this.center.add(this.normal.scale(1.5 + this.power));
        int r = (int)Math.min(4.0, Math.floor(this.power));

        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-r, 0, -r), BlockPos.containing(middle).offset(r, 0, r))) {
            if (near(level, new AABB(pos), e -> true).isEmpty()) {
                this.conjure(level, pos, this.ground());
            }
        }
    }

    void conjure(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState before = level.isLoaded(pos) ? level.getBlockState(pos) : null;
        if (before != null && before.isAir() && level.isInWorldBounds(pos)) {
            BlockState[] earlier = this.conjured.get(pos);
            this.conjured.put(pos.immutable(), new BlockState[]{state, earlier == null ? before : earlier[1]});
            level.setBlockAndUpdate(pos, state);
        }
    }

    private boolean isSameNature(Entity entity) {
        return switch (this.seal.element()) {
            case EARTH, SAND -> entity instanceof ItemEntity || entity instanceof FallingBlockEntity;
            case ICE -> entity.isFreezing();
            case WIND, AIR, UPDRAFT, WHIRLWIND -> true;
            case WATER, CLOUD -> entity.isInWaterOrRain();
            case SWORD -> {
                if (entity instanceof ItemEntity item && item.getItem().is(ItemTags.SWORDS)) {
                    yield true;
                }

                yield false;
            }
            case WAVES -> entity.isInWater();
            case GUIDANCE, CALLING -> entity instanceof LivingEntity;
            case BRIDGE -> {
                if (entity instanceof ItemEntity item && item.getItem().getItem() instanceof BlockItem) {
                    yield true;
                }

                yield false;
            }
            case DOORWAY -> true;
            case REPETITION -> entity instanceof ItemEntity;
            case SELECTION -> true;
            case FLOWER, WATER_DRAGON_FLOWER, LIGHT_FLOWER, WATER_ROSE -> entity instanceof Animal || entity instanceof WaterAnimal;
            case FIRE, SMOKE -> entity.isOnFire() || entity.fireImmune();
            case LIGHT, FLICKER -> entity.isCurrentlyGlowing();
            case LIGHTNING -> {
                if (entity instanceof LivingEntity living && SpellMatter.wearsMetal(living)) {
                    yield true;
                }

                yield false;
            }
            case PURIFICATION -> {
                if (entity instanceof ItemEntity item && !SpellMatter.purified(item.getItem()).isEmpty()) {
                    yield true;
                }

                yield false;
            }
        };
    }

    private ParticleOptions particle() {
        return switch (this.seal.element()) {
            case EARTH -> new BlockParticleOption(ParticleTypes.BLOCK, this.matterBehind != null ? this.matterBehind : Blocks.COARSE_DIRT.defaultBlockState());
            case ICE -> ParticleTypes.SNOWFLAKE;
            case SAND -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
            case WIND, AIR, UPDRAFT, WHIRLWIND, CLOUD -> ParticleTypes.CLOUD;
            case WATER, WAVES, WATER_DRAGON_FLOWER, WATER_ROSE -> ParticleTypes.SPLASH;
            case SWORD -> ParticleTypes.CRIT;
            case GUIDANCE, BRIDGE, LIGHT, FLICKER -> ParticleTypes.END_ROD;
            case CALLING -> ParticleTypes.NOTE;
            case DOORWAY -> ParticleTypes.REVERSE_PORTAL;
            case REPETITION, SELECTION -> ParticleTypes.ENCHANT;
            case FLOWER, LIGHT_FLOWER, PURIFICATION -> ParticleTypes.HAPPY_VILLAGER;
            case FIRE -> ParticleTypes.FLAME;
            case SMOKE -> ParticleTypes.LARGE_SMOKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
        };
    }

    private SoundEvent sound() {
        return switch (this.seal.element()) {
            case EARTH, SAND -> SoundEvents.BRUSH_GRAVEL_COMPLETED;
            case ICE -> SoundEvents.SNOWBALL_THROW;
            case WIND, AIR, UPDRAFT, WHIRLWIND, CLOUD -> SoundEvents.BREEZE_JUMP;
            case WATER, WAVES, WATER_DRAGON_FLOWER, WATER_ROSE -> SoundEvents.BUCKET_EMPTY;
            case SWORD -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case GUIDANCE -> SoundEvents.LODESTONE_COMPASS_LOCK;
            case CALLING -> SoundEvents.BELL_BLOCK;
            case BRIDGE -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case DOORWAY -> SoundEvents.CHORUS_FRUIT_TELEPORT;
            case REPETITION, SELECTION -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case FLOWER, LIGHT_FLOWER, PURIFICATION -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case FIRE -> SoundEvents.FIRECHARGE_USE;
            case SMOKE -> SoundEvents.FIRE_EXTINGUISH;
            case LIGHT, FLICKER -> SoundEvents.BEACON_ACTIVATE;
            case LIGHTNING -> SoundEvents.LIGHTNING_BOLT_IMPACT;
        };
    }

    private void particles(ServerLevel level, Vec3 at, int count, double spread) {
        if (this.age % 10 == 0) {
            level.sendParticles(this.particle(), at.x, at.y, at.z, count, spread, spread, spread, 0.01);
        }
    }

    Vec3 onSurface(double angle) {
        return this.uAxis.scale(Math.cos(angle)).add(this.vAxis.scale(Math.sin(angle)));
    }

    private Vec3 whirl(Vec3 offset) {
        Vec3 u = this.uAxis;
        Vec3 v = this.vAxis;
        return u.scale(-offset.dot(v)).add(v.scale(offset.dot(u))).normalize();
    }

    static Vec3 middle(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    private void carry(Entity entity, Vec3 wanted, double share, Vec3 middle, double reach) {
        if (this.influence.stills() && !(entity instanceof LivingEntity)) {
            entity.setDeltaMovement(0.0, entity.getGravity(), 0.0);
            entity.needsSync = true;
        } else {
            Vec3 way = wanted;
            if (this.influence.wave() > 0.0) {
                Vec3 out = middle(entity).subtract(this.center);
                out = out.subtract(this.normal.scale(out.dot(this.normal)));
                double crest = Math.sin(0.26 * this.age - 1.3 * out.length());
                push(entity, this.normal.scale(Math.max(0.0, (0.3 + 0.08 * this.power) * crest)), 0.8);
                entity.resetFallDistance();
            }

            if (this.influence.levels()) {
                way = new Vec3(way.x, Math.max(0.0, way.y), way.z);
                entity.resetFallDistance();
                if (!(entity instanceof Player) && entity.getDeltaMovement().y < 0.0) {
                    entity.setDeltaMovement(entity.getDeltaMovement().multiply(1.0, 0.0, 1.0).add(0.0, entity.getGravity(), 0.0));
                    entity.needsSync = true;
                }
            }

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

    static void push(Entity entity, Vec3 wanted, double share) {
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
