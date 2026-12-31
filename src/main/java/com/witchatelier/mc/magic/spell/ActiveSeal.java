package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.BedShape;
import com.witchatelier.core.magic.spell.Climate;
import com.witchatelier.core.magic.spell.Grains;
import com.witchatelier.core.magic.spell.Current;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SpellEffect;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellGeometry;
import com.witchatelier.core.magic.spell.SpellGrains;
import com.witchatelier.core.magic.spell.SpellSign;
import com.witchatelier.core.magic.spell.TraceKind;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.entity.SpellDetectorBlockEntity;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkNetwork;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;
import com.witchatelier.mc.magic.Deeds;
import com.witchatelier.mc.block.DustCloudBlock;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModGameEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * A closed seal in the world. The sign decides where the element goes and how it moves things
 * ({@link #tick}), {@link Influence} what it does to them ({@link #touch}, {@link SpellMatter}).
 */
public final class ActiveSeal {
    /** How many blocks with gaps light gets through. */
    private static final int SEEPS = 2;
    /** Before looking for water to gather again, in ticks. */
    private static final int POOL_LASTS = 100;
    /** Blocks and entities are affected twice a second, movement and particles every other tick. */
    private static final int TOUCH_INTERVAL = 10;
    /** Spikes of ice only grow in a bitter cold, where its trace is dense, and are not that many. */
    private static final int BITTER = -60;
    private static final int SPIKY = 2;
    private static final int SPIKE_CHANCE = 60;
    private static final int MOST_SPIKES = 14;
    /** What lightning draws in. */
    private static final TagKey<Item> MAGNETIC = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "magnetic"));
    /** Time before a spell notices that the weather has turned. */
    private static final int CLIMATE_INTERVAL = 100;
    private static final double MAX_RANGE = 24.0;
    /** Vanilla particles only add a touch to the drawn effects, see {@link SpellVisual}. */
    private static final int PARTICLE_INTERVAL = 10;
    private static final double VISIBLE_RANGE = 96.0;
    /** Clients forget a spell that is not shown again for a while. */
    public static final int VISUAL_INTERVAL = 20;
    private static int lastId = 0;
    /** For how long it throws up its own wearer. */
    private static final int LAUNCH_TICKS = 5;
    private static final int LAUNCH_INTERVAL = 10;
    /** How long a spell that watches keeps going once nobody is there. */
    private static final int STAYS_AWAKE = 60;
    /** Least it must rise from the surface when it follows someone. */
    private static final double LOWEST_AIM = 0.12;

    private final int id = ++lastId;
    private final Seal seal;
    private final Direction side;
    private Vec3 center;
    private Map<BlockPos, BitSet> ring;
    /** Ink inside the ring. */
    private Map<BlockPos, BitSet> content;
    /** Rings around this one, or seals linked to it: it only works while they are whole. */
    private Map<BlockPos, BitSet> around = Map.of();
    /** Those it hands matter to, or gets some from, see {@link Seal#workTogether}. */
    private List<ActiveSeal> partners = List.of();
    /** Radius of the widest ring around it, in blocks. */
    private double span;
    /** Where it laid a soft bed. */
    private final List<BlockPos> bed = new ArrayList<>();
    /** Where it may still spread, the nearest first, while it is taking shape. */
    private final Deque<BlockPos> bedAhead = new ArrayDeque<>();
    private Grains<BlockState> bedMatter = new Grains<>();
    private @Nullable BedPlan bedPlan;
    /** Someone else once they died or came back: see {@link #isCaster}. */
    private ServerPlayer caster;
    private final Vec3 normal;
    /** Where the spell is aimed: straight out of the surface, unless the signs pull it to one side. */
    private Vec3 aim;
    private Vec3 firstAim;
    /** Aim in the frame of the drawing. */
    private final SpellVisual.Point drawnAim;
    /** To the right and down the drawing, in the world. */
    private Vec3 uAxis;
    private Vec3 vAxis;
    /** Who has it under their feet, if it is not drawn on a block. */
    private @Nullable ServerPlayer wearer;
    private SoleThrust shownThrust = SoleThrust.NONE;
    private @Nullable Vec3 shownExhaust;
    private Vec3 shownAim;
    private final SpellGeometry geometry;
    private final double power;
    private final double radius;
    /** Half width of what comes out of it, when it is aimed. */
    private final double beam;
    private int age;
    private final Set<BlockPos> steam = new HashSet<>();
    /** Creatures that its lightning turned into something else. */
    private final Set<UUID> transformed = new HashSet<>();
    /** What a spell of Earth or Sand has to work with, see {@link EarthMatter}. Null for the others, which make their own. */
    private @Nullable Grains<BlockState> matterBehind;
    /** There is none of it here. */
    private boolean barren;
    /** Water it can gather around, and when it was last looked for. */
    private double pool = -1.0;
    private long poolSeen;
    /** Layers of crystals already out. */
    private int spikeRow;
    /** Layers of ground already raised. */
    private int layers;
    /** The spell did all it had to at once. */
    private boolean done;
    /** Half blocks of bridge already built, and where to. */
    private int bridgeRow;
    private @Nullable Vec3 bridgeWay;
    /** Age at which each entity was last thrown. */
    private final Map<UUID, Integer> launched = new HashMap<>();
    private boolean disturbed;
    /** Where its lightning last ran. */
    private Set<BlockPos> current = Set.of();
    private int currentAge;
    /** Blocks conjured for as long as the spell lasts, with what they replaced. */
    private final Map<BlockPos, BlockState[]> conjured = new LinkedHashMap<>();
    /** What it took things apart into. */
    private final Set<UUID> parts = new HashSet<>();
    /** Depends on the place and the weather, see {@link #feel}. */
    private Influence influence;
    private final SpellMatter matter;
    private final SpellTricks tricks;
    private final Renewal renewal;
    private final Resizing resizing;
    private final Ribbon ribbon;
    /** What the spell throws: it only acts where they go. */
    private final SpellGrains grains = new SpellGrains(false);
    /** Those who already felt the spell this time round. */
    private final Set<UUID> touched = new HashSet<>();
    /** An opposite spell nearby undoes this one. */
    private boolean undone;
    /** Waiting for someone, see {@link SpellSign#DETECTION}. */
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
        this.aim = seal.form() == Seal.Form.RAIN ? new Vec3(0.0, -1.0, 0.0)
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
        this.matter = new SpellMatter(seal.element() == null ? SpellElement.BEARER : seal.element(), this.influence, this::caster, pos -> !seal.keepsToBearer() && isOn(pos, side));
        this.tricks = new SpellTricks(this);
        this.renewal = new Renewal(this);
        this.resizing = new Resizing(this);
        this.ribbon = new Ribbon(this);
    }

    /** Whether it keeps the rain off a place. */
    boolean shelters(BlockPos pos) {
        return this.seal.element() == SpellElement.SHELTER && !isInert() && !isDisturbed() && !this.asleep && RainShelter.covers(this.center, this.geometry.shelterReach(), pos);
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

    /** Takes a way of its own from now on. */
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
        return isWrapped(entity) || this.seal.keepsToBearer() && !isBorne(entity) || !covers(middle(entity));
    }

    Renewal renewal() {
        return this.renewal;
    }

    double renewalReach() {
        if (this.seal.element() == SpellElement.BEARER) {
            return this.radius + 1.0;
        }
        return Math.clamp((1.5 + this.radius + this.power) * this.seal.expansion(), 2.0, 8.0);
    }

    /** Whether what is broken there comes back. What it is drawn on does not: there must be a way to stop it. */
    boolean renews(BlockPos pos) {
        return this.seal.renews() && !laysBed() && this.wearer == null && !this.asleep && !this.undone && !this.barren && !this.disturbed && this.seal.count(SpellSign.DIAMOND) == 0
                && !isOn(pos, this.side) && Vec3.atCenterOf(pos).distanceTo(this.center) <= renewalReach();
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

    /** @return whether it no longer does the same thing, and must start again */
    boolean join(List<ActiveSeal> group, double span) {
        boolean gave = gives();
        boolean lay = laysBed();
        this.span = span;
        this.partners = Seal.workTogether(group.stream().map(ActiveSeal::seal).toList()) ? group.stream().filter(seal -> seal != this).toList() : List.of();
        return gave != gives() || lay != laysBed();
    }

    List<ActiveSeal> partners() {
        return this.partners;
    }

    void startAgain(ServerLevel level) {
        stop(level);
        start(level);
    }

    /** Whether what it takes out of the ground is for another seal, which decides how much that is. */
    private boolean gives() {
        return this.seal.givesMatter() && this.partners.stream().anyMatch(partner -> partner.seal().placesMatter());
    }

    /** Whether it makes a bed out of what others take out of the ground. */
    boolean laysBed() {
        return this.seal.takesMatter() && this.partners.stream().anyMatch(partner -> partner.seal().givesMatter());
    }

    Map<BlockPos, BitSet> content() {
        return this.content;
    }

    /** Strokes were added to the drawing without changing the spell. */
    void redrawn(Map<BlockPos, BitSet> ring, Map<BlockPos, BitSet> content) {
        this.ring = ring;
        this.content = content;
    }

    /** Closed, but without a readable sigil. */
    public boolean isInert() {
        return this.seal.element() == null;
    }

    boolean sharesRing(Map<BlockPos, BitSet> other) {
        for (Map.Entry<BlockPos, BitSet> entry : other.entrySet()) {
            BitSet mine = this.ring.get(entry.getKey());
            if (mine != null && mine.intersects(entry.getValue())) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ life

    void start(ServerLevel level) {
        feel(level);
        if (this.seal.count(SpellSign.DETECTION) > 0) {
            this.asleep = true;
        } else {
            wake(level);
        }
    }

    /** For the advancements of whoever drew it. */
    private void remember(ServerLevel level) {
        Deeds.done(this.caster, Deeds.SEAL);
        Deeds.done(this.caster, Deeds.ELEMENT + this.seal.element().symbolId());
        if (this.seal.linked() > 1) {
            Deeds.done(this.caster, Deeds.LINKED);
        }
        if (level.dimension() == Level.NETHER) {
            Deeds.done(this.caster, Deeds.NETHER);
        }
        if (this.seal.element() == SpellElement.LIGHTNING && level.isThundering() && level.canSeeSky(BlockPos.containing(this.center.add(this.normal.scale(0.3))))) {
            Deeds.done(this.caster, Deeds.STORM);
        }
    }

    /** The weather may turn, and whoever wears the seal may go elsewhere. */
    private void feel(ServerLevel level) {
        Climate climate = LocalClimate.at(level, BlockPos.containing(this.center.add(this.normal.scale(0.3))));
        if (this.seal.gathering() > 1.0 && Influence.of(this.seal).humidity() > 0.0) {
            if (this.pool < 0.0 || level.getGameTime() - this.poolSeen >= POOL_LASTS) {
                this.pool = LocalClimate.pool(level, this.center, EarthMatter.reach(this.radius, this.seal.gathering()));
                this.poolSeen = level.getGameTime();
            }
            climate = climate.withPool(this.pool);
        }
        Influence now = Influence.of(this.seal, climate);
        if (!now.equals(this.influence)) {
            this.influence = now;
            this.matter.setInfluence(now);
        }
    }

    private void wake(ServerLevel level) {
        this.asleep = false;
        if (this.seal.element().kin() == SpellElement.EARTH) {
            this.matterBehind = EarthMatter.under(level, this.center, this.side, this.radius, this.seal.gathering(), this.seal.element(), this.influence.hardness() > 0.0);
            // Grinding looks at each block by itself
            this.barren = this.matterBehind.isEmpty() && this.seal.form() != Seal.Form.CRUSH;
            if (this.barren) {
                return;
            }
        }
        if (laysBed() && !layBed(level)) {
            this.barren = true;
            return;
        }
        this.barren = false;
        this.ribbon.start();
        level.playSound(null, BlockPos.containing(this.center), sound(), SoundSource.BLOCKS, 0.8F, 1.0F);
        level.gameEvent(this.caster, ModGameEvents.SPELL, this.center);
        remember(level);
        show(level);
        if (this.seal.count(SpellSign.DIAMOND) > 0) {
            return; // nothing of it comes out of the container
        }
        if (laysBed()) {
            return;
        }
        switch (this.seal.form()) {
            case CRUSH -> crush(level);
            case DISPERSION -> {
                if (this.seal.element() == SpellElement.WATER && this.influence.isWet() && !level.dimension().equals(Level.NETHER)) {
                    conjure(level, BlockPos.containing(this.center.add(this.normal.scale(0.3))), (this.influence.hardness() > 0.0 ? Blocks.ICE : Blocks.WATER).defaultBlockState());
                }
            }
            case LEVITATION -> {
                if (this.seal.element().isSolid() || this.seal.element() == SpellElement.CLOUD) {
                    raisePlatform(level);
                }
            }
            case PARTITION -> {
                if (hasSolidWall()) {
                    raiseWall(level);
                }
            }
            default -> {
            }
        }
        if (this.influence.light() > 0.0) {
            lightUp(level);
        }
    }

    ServerPlayer caster() {
        return this.caster;
    }

    private boolean isCaster(Entity entity) {
        return entity.getUUID().equals(this.caster.getUUID());
    }

    /** Whether that block is there through this spell. */
    boolean holds(BlockPos pos) {
        return this.conjured.containsKey(pos);
    }

    /** Something else was built there. */
    void forget(BlockPos pos) {
        this.conjured.remove(pos);
    }

    boolean isOn(BlockPos pos, Direction side) {
        return side == this.side && (this.ring.containsKey(pos) || this.content.containsKey(pos) || this.around.containsKey(pos));
    }

    public Influence influence() {
        return this.influence;
    }

    /** Its blocks have moved: it ends at the next tick. */
    void disturb() {
        // Unless it is ending by itself, with whatever it grinds
        this.disturbed |= !this.done;
    }

    /** Nothing here is made of its element: it waits. */
    boolean isBarren() {
        return this.barren;
    }

    boolean isAsleep() {
        return this.asleep;
    }

    boolean isDisturbed() {
        return this.disturbed;
    }

    /** @return false once the spell has nothing more to do */
    boolean tick(ServerLevel level) {
        this.age++;
        if (this.caster.isRemoved() && level.getServer().getPlayerList().getPlayer(this.caster.getUUID()) instanceof ServerPlayer back) {
            this.caster = back;
        }
        if (this.age % CLIMATE_INTERVAL == 0 && !isInert()) {
            feel(level);
        }
        if (this.seal.count(SpellSign.DETECTION) > 0 && !watch(level)) {
            return true;
        }
        if (this.barren) {
            if (this.age % TOUCH_INTERVAL == 0) {
                wake(level);
            }
            return true;
        }
        if (this.done && this.age > 1) {
            return false;
        }
        if (this.age % TOUCH_INTERVAL == 1 && this.undone != SealManager.isOpposed(level, this)) {
            this.undone = !this.undone;
            if (this.undone) {
                hide(level);
                withdraw(level);
            } else {
                wake(level);
            }
        }
        if (this.undone) {
            return true;
        }
        if (this.age % VISUAL_INTERVAL == 0) {
            show(level);
        }
        if (this.wearer != null) {
            shelter(this.wearer);
        }
        if (gives()) {
            return true;
        }
        if (laysBed()) {
            spreadBed(level);
            if (this.age % TOUCH_INTERVAL == 0 && this.seal.renews()) {
                reshapeBed(level);
            }
            return true;
        }
        this.tricks.everyTick(level);
        this.resizing.tick(level);
        this.ribbon.tick(level);
        if (this.influence.softens()) {
            cushion(level);
        }
        if (this.age % 2 != 0) {
            return true;
        }
        boolean touching = this.age % TOUCH_INTERVAL == 0;
        if (touching) {
            this.touched.clear();
            work(level);
        }
        if (this.seal.follows() && !this.seal.element().isSolid()) {
            follow(level);
        }
        throwGrains(level);
        Vec3 exhaust = exhaust();
        if (this.seal.count(SpellSign.DIAMOND) > 0) {
            // Nothing of it comes out of the container
        } else if (exhaust != null) {
            blow(level, touching, exhaust, exhaustLength(), exhaustWidth());
        } else if (this.ribbon.isDrawn()) {
            this.ribbon.act(level, touching);
        } else switch (this.seal.form()) {
            case COLUMN -> {
                switch (this.seal.overflow()) {
                    case NONE -> {
                        if (this.seal.carries()) {
                            surge(level, touching);
                        } else {
                            column(level, touching);
                        }
                    }
                    case HELD -> radiate(level, touching);
                    case WALL -> wall(level, touching);
                    case POUR -> disperse(level, touching);
                    case SPIKES -> {
                        growSpikes(level);
                        radiate(level, touching);
                    }
                }
            }
            case DISPERSION, RAW -> disperse(level, touching);
            case LEVITATION -> levitate(level, touching);
            case PULL -> pull(level, touching);
            case CONVERGENCE -> converge(level, touching);
            case CRUSH -> {
                particles(level, this.center, 1, this.radius * 0.6);
                if (touching && this.seal.reversed() && this.seal.element().kin() == SpellElement.EARTH && this.seal.count(SpellSign.DIAMOND) == 0) {
                    takeApart(level);
                    takeBlocksApart(level);
                }
            }
            case RAIN -> rain(level, touching);
            case LAUNCH -> launch(level);
            case PROJECTION -> project(level, touching);
            case ORB -> fill(level, this.center.add(this.normal.scale(this.geometry.orbRadius())), this.geometry.orbRadius(), touching, true);
            case PARTITION -> wall(level, touching);
            case PIERCING -> shoot(level);
        }
        this.tricks.tick(level, touching);
        if (this.seal.count(SpellSign.BINDING) > 0) {
            // Too fast to wait for the next touch
            for (Entity falling : near(level, around(farthest()), e -> e instanceof FallingBlockEntity)) {
                catchFalling(level, (FallingBlockEntity) falling);
            }
        }
        if (touching && this.seal.renews() && this.wearer == null && this.seal.count(SpellSign.DIAMOND) == 0) {
            this.renewal.tick(level);
        }
        if (touching && this.seal.element() == SpellElement.FLICKER) {
            flicker(level);
        }
        if (this.seal.count(SpellSign.GATHERING) + this.seal.count(SpellSign.COLLECTION) > 0) {
            gather(level);
        }
        if (this.seal.count(SpellSign.REFUSE) > 0) {
            sortOut(level);
        }
        if (touching) {
            level.sendParticles(ParticleTypes.ENCHANT, this.center.x, this.center.y, this.center.z, 3,
                    this.radius * 0.5, this.radius * 0.5, this.radius * 0.5, 0.0);
        }
        return true;
    }

    /** Takes back everything that only existed through the spell. */
    void stop(ServerLevel level) {
        if (!isInert()) {
            hide(level);
        }
        withdraw(level);
    }

    private void withdraw(ServerLevel level) {
        this.current = Set.of();
        this.grains.clear();
        this.renewal.finish(level);
        this.resizing.release();
        this.ribbon.release();
        List<Map.Entry<BlockPos, BlockState[]>> blocks = List.copyOf(this.conjured.entrySet());
        for (int i = blocks.size() - 1; i >= 0; i--) {
            ConjuredBlocks.takeBack(level, blocks.get(i).getKey(), blocks.get(i).getValue()[0], blocks.get(i).getValue()[1]);
        }
        this.conjured.clear();
        this.bed.clear();
        this.bedAhead.clear();
        this.bridgeRow = 0;
        this.spikeRow = 0;
        this.layers = 0;
    }

    /** What a ring with nothing in it does. */
    void discharge(ServerLevel level) {
        double reach = 2.0 + 2.0 * this.radius;
        show(level);
        hide(level);
        level.playSound(null, BlockPos.containing(this.center), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 1.0F, 0.8F);
        level.gameEvent(this.caster, ModGameEvents.SPELL, this.center);
        Deeds.done(this.caster, Deeds.BURST);
        level.sendParticles(ParticleTypes.POOF, this.center.x, this.center.y, this.center.z, 10, this.radius * 0.5, this.radius * 0.5, this.radius * 0.5, 0.15);
        for (Entity entity : near(level, AABB.ofSize(this.center, reach * 2, reach * 2, reach * 2), e -> sees(level, e))) {
            Vec3 away = middle(entity).subtract(this.center);
            if (away.length() < reach) {
                push(entity, away.normalize().add(this.normal.scale(0.5)).scale(0.8 * (1.0 - away.length() / reach) + 0.2), 1.0);
            }
        }
    }

    private void show(ServerLevel level) {
        PacketDistributor.sendToPlayersNear(level, null, this.center.x, this.center.y, this.center.z, VISIBLE_RANGE,
                new InkNetwork.SpellVisualPayload(this.id, this.wearer == null ? -1 : this.wearer.getId(), this.center, this.side, this.age, shape()));
    }

    private void hide(ServerLevel level) {
        PacketDistributor.sendToPlayersNear(level, null, this.center.x, this.center.y, this.center.z, VISIBLE_RANGE * 1.5, new InkNetwork.SpellEndPayload(this.id));
    }

    private SpellVisual.Shape shape() {
        if (laysBed()) {
            return new SpellVisual.Shape(SpellVisual.Kind.HALO, SpellElement.EARTH, this.span, this.span, this.power, 0.0, 0.0, new SpellVisual.Point(0.0, 1.0, 0.0), false, null);
        }
        SpellVisual.Point aim = new SpellVisual.Point(this.aim.dot(this.uAxis), this.aim.dot(this.normal), this.aim.dot(this.vAxis));
        SpellVisual.Shape shape = this.geometry.shape(aim, this.influence);
        if (this.wearer == null) {
            return shape;
        }
        Vec3 exhaust = exhaust();
        if (exhaust != null) {
            return new SpellVisual.Shape(SpellVisual.Kind.JET, shape.element(), exhaustWidth(), exhaustLength(), shape.power(), shape.spin(), this.geometry.tapers() ? 1.0 : 0.0,
                    new SpellVisual.Point(exhaust.dot(FaceProjection.uAxis(this.side)), exhaust.dot(this.normal), exhaust.dot(FaceProjection.vAxis(this.side))), false, shape.figure(), shape.hold());
        }
        // It is drawn along the axes of the world, whichever way the feet point
        Vec3 way = this.uAxis.scale(shape.aim().x()).add(this.normal.scale(shape.aim().y())).add(this.vAxis.scale(shape.aim().z()));
        return new SpellVisual.Shape(shape.kind(), shape.element(), shape.ring(), shape.size(), shape.power(), shape.spin(), shape.inwards(),
                new SpellVisual.Point(way.dot(FaceProjection.uAxis(this.side)), way.dot(this.normal), way.dot(FaceProjection.vAxis(this.side))), shape.blocked(), shape.figure(), shape.hold());
    }

    // ------------------------------------------------------------------ under someone's feet

    /** To be called before it starts: from now on it follows them, and spares them. */
    void attach(ServerLevel level, ServerPlayer player) {
        this.wearer = player;
        keepUp(level);
    }

    /** Comes along with its wearer. The top of the drawing is where their toes are. */
    void keepUp(ServerLevel level) {
        if (this.wearer == null) {
            return;
        }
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
                    show(level);
                }
            }
        }
        Vec3 exhaust = exhaust();
        if (exhaust != null && this.age > 0 && !this.asleep && (this.shownExhaust == null || exhaust.dot(this.shownExhaust) < 0.998)) {
            this.shownExhaust = exhaust;
            show(level);
        }
        if (this.influence.light() > 0.0 && !before.equals(BlockPos.containing(this.center)) && takeLightsBack(level)) {
            lightUp(level);
        }
    }

    /** Returns false if there were none. */
    private boolean takeLightsBack(ServerLevel level) {
        List<BlockPos> lights = this.conjured.entrySet().stream().filter(entry -> entry.getValue()[0].is(Blocks.LIGHT)).map(Map.Entry::getKey).toList();
        for (BlockPos pos : lights) {
            BlockState[] change = this.conjured.remove(pos);
            ConjuredBlocks.takeBack(level, pos, change[0], change[1]);
        }
        return !lights.isEmpty();
    }

    /** What the wearer gets out of it besides being carried. */
    private void shelter(ServerPlayer player) {
        if (this.influence.softensFalls()) {
            player.resetFallDistance();
        }
        if (this.influence.smothersFire()) {
            player.extinguishFire();
        }
        if (this.influence.temperature() > Influence.AMBIENT) {
            player.setTicksFrozen(0);
        }
        if (this.influence.air() > 0.0) {
            player.setAirSupply(player.getMaxAirSupply());
        }
        if (this.influence.hides() && this.age % TOUCH_INTERVAL == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 2 * TOUCH_INTERVAL, 0, true, false));
            Deeds.done(player, Deeds.HIDDEN);
        }
    }

    /**
     * Where it blows so that its wearer goes the other way, or null if it does not move them by blowing: to every action
     * there is an equal and opposite reaction. Earth pushes against the ground instead.
     */
    private @Nullable Vec3 exhaust() {
        SoleThrust thrust = this.wearer == null || this.seal.element() == null || this.seal.element().isSolid() ? SoleThrust.NONE : thrust(0);
        if (!thrust.isNone() && this.wearer.isFallFlying()) {
            if (this.age % TOUCH_INTERVAL == 0) {
                Deeds.done(this.wearer, Deeds.FLIGHT);
            }
            return thrust.lying(this.wearer.getYRot(), this.wearer.getXRot()).scale(-1.0);
        }
        return thrust.isNone() ? null
                : this.uAxis.scale(-thrust.right()).add(this.normal.scale(-thrust.up())).add(this.vAxis.scale(thrust.forward())).normalize();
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

    /** How it moves its wearer now: as fast as anyone else who would stand in it. */
    SoleThrust thrust() {
        return thrust(this.age);
    }

    private SoleThrust thrust(int age) {
        double force = this.influence.force();
        if (this.wearer == null || isInert() || this.asleep || this.undone || this.barren || this.done || this.influence.stills() || this.influence.holds()
                || this.seal.count(SpellSign.DIAMOND) > 0) {
            return SoleThrust.NONE;
        }
        double speed = 0.0;
        double ceiling = 0.0;
        double way = 1.0;
        SpellVisual.Point aim = this.drawnAim;
        switch (this.seal.form()) {
            case COLUMN -> {
                if (this.seal.overflow() == Seal.Overflow.NONE) {
                    speed = (0.35 + 0.35 * this.power) * this.seal.push() * force;
                }
            }
            case LEVITATION -> {
                // Less than what others get from it: this one does not end after a few blocks
                speed = force > 0.0 ? 0.25 + 0.1 * this.power : 0.0;
                boolean straight = Math.hypot(aim.x(), aim.z()) < 1.0E-3;
                way = straight && this.seal.reversed() ? -1.0 : 1.0;
                // The wind of the Sylph Shoes knows no height
                ceiling = straight && this.seal.element() != SpellElement.UPDRAFT ? this.geometry.levitationHeight() : 0.0;
            }
            case LAUNCH -> speed = age < LAUNCH_TICKS ? Math.min(3.5, (0.9 + 0.4 * this.power) * Math.sqrt(this.seal.reach())) : 0.0;
            case RAW, DISPERSION -> speed = this.influence.lift() > 0.0 ? 0.25 + 0.2 * this.power : 0.0;
            default -> {
                // It acts around them
            }
        }
        speed = Math.min(speed, 2.0) * way;
        // Under a sole, the drawing faces the ground: it blows down and to the side its signs lean to, and its wearer goes the other way.
        // Levitation is no jet: it takes them where it points
        double side = this.seal.form() == Seal.Form.LEVITATION ? -Math.abs(speed) : speed;
        return speed == 0.0 ? SoleThrust.NONE : new SoleThrust((float) (-aim.x() * side), (float) (aim.y() * speed), (float) (aim.z() * side), (float) ceiling);
    }

    /** Whether it moves its wearer otherwise than the last time this was asked. */
    boolean thrustChanged() {
        SoleThrust now = thrust();
        boolean changed = !now.equals(this.shownThrust);
        this.shownThrust = now;
        return changed;
    }

    // ------------------------------------------------------------------ who and where

    /** How far around the spell reaches, whatever its form. */
    double reach() {
        SpellVisual.Shape shape = shape();
        return switch (shape.kind()) {
            case SPREAD, STREAM, RAIN, HALO, BALL -> Math.clamp(shape.size(), 1.0, MAX_RANGE / 2.0);
            default -> Math.clamp(1.5 + this.radius + this.power, 1.0, MAX_RANGE / 2.0);
        };
    }

    AABB around(double reach) {
        return AABB.ofSize(this.center, reach * 2.0, reach * 2.0, reach * 2.0);
    }

    /** What stands in the ring. */
    AABB over(double height) {
        Vec3 u = this.uAxis.scale(0.7 * this.radius);
        Vec3 v = this.vAxis.scale(0.7 * this.radius);
        return new AABB(this.center.subtract(u).subtract(v), this.center.add(u).add(v)).expandTowards(this.normal.scale(height));
    }

    private boolean covers(Vec3 at) {
        Vec3 offset = at.subtract(this.center);
        return this.seal.covers(offset.dot(this.uAxis), offset.dot(this.vAxis));
    }

    /** Whether the signs of Envelopment look after that one. */
    boolean isWrapped(Entity entity) {
        return this.seal.count(SpellSign.ENVELOPMENT) > 0 && entity instanceof LivingEntity && entity.getBoundingBox().intersects(over(2.5));
    }

    /** Whether the signs let that one feel the spell, wherever it is. */
    boolean mayFeel(Entity entity) {
        return this.seal.count(SpellSign.DIAMOND) == 0 && !isWrapped(entity) && (!this.seal.keepsToBearer() || isBorne(entity))
                && !(this.seal.element() == SpellElement.CONCEALMENT && this.seal.count(SpellSign.ENVELOPMENT) > 0);
    }

    /** Whether it stands on what the seal is drawn on. */
    private boolean isBorne(Entity entity) {
        return entity == this.wearer || entity.getBoundingBox().intersects(over(0.6));
    }

    /** Those in a zone that the spell acts on. */
    List<Entity> entities(ServerLevel level, AABB zone, Predicate<Entity> filter) {
        return near(level, zone, e -> e != this.wearer && mayFeel(e) && covers(middle(e)) && filter.test(e));
    }

    /** Everything in a zone, whether or not the spell acts on it. */
    static List<Entity> near(ServerLevel level, AABB zone, Predicate<Entity> filter) {
        return level.getEntitiesOfClass(Entity.class, zone, e -> e.isAlive() && !e.isSpectator()
                && !(e instanceof Player player && player.getAbilities().flying) && filter.test(e));
    }

    /** Twice as many as in one tick: this happens every other one. */
    private void throwGrains(ServerLevel level) {
        SpellVisual.Shape shape = shape();
        if (!SpellGrains.throwsAny(shape)) {
            return;
        }
        // Neither what it made itself nor something small standing right on the seal is in its way
        BlockPos source = BlockPos.containing(this.center.add(this.normal.scale(0.15)));
        SpellSpace space = new SpellSpace(level, pos -> pos.equals(source) || holds(pos));
        SpellGrains.Frame frame = SpellSpace.frame(this.center, this.side, this.wearer != null, this.geometry.levitationHeight(), this.geometry.focusHeight(),
                SpellSpace.target(level, this.center, this.side, shape));
        double share = SealManager.grainShare(level);
        int thrown = this.grains.tick(shape, frame, this.age - 1, share, space) + this.grains.tick(shape, frame, this.age, share, space);
        SealManager.countGrains(level, thrown);
    }

    /** Whether the matter of the spell gets to someone, or something. */
    private boolean gets(ServerLevel level, Entity entity) {
        return !SpellGrains.throwsAny(shape()) || SpellSpace.meets(this.grains, level, entity, this.age);
    }

    /** Whether a spell without matter of its own gets there: straight, from just over the seal. */
    private boolean sees(ServerLevel level, Entity entity) {
        return SpellSpace.sees(level, this.center.add(this.normal.scale(0.3)), entity);
    }

    /** Works on every block that the matter of the spell goes through or hits, or that is close enough if it has none. */
    private void soakReached(ServerLevel level, Vec3 around, double reach) {
        if (!this.matter.changesBlocks()) {
            return;
        }
        List<BlockPos> reached = new ArrayList<>();
        if (SpellGrains.throwsAny(shape())) {
            this.grains.forEach(this.age, (x, y, z) -> reached.add(new BlockPos(x, y, z)));
        } else {
            BlockPos middle = BlockPos.containing(around);
            int r = (int) Math.ceil(reach);
            BlockPos.betweenClosedStream(middle.offset(-r, -r, -r), middle.offset(r, r, r)).filter(pos -> pos.distSqr(middle) <= reach * reach).map(BlockPos::immutable).forEach(reached::add);
        }
        reached.forEach(pos -> soak(level, pos));
        if (this.influence.charge() > 0.0) {
            this.current = Mixture.current(level, reached.stream().filter(this::concerns).toList());
            this.currentAge = this.age;
            if (!this.current.isEmpty()) {
                Mixture.electrocute(level, this, this.current);
            }
            if (this.wearer == null && !this.current.isEmpty()) {
                HeatField.of(level).electrify(level, new HeatField.Place(drawnOn(), this.side, true), Current.of(this.influence.charge(), 0.0).amperes(), this.current, this.matter);
            }
        }
        if (this.wearer == null && (this.influence.isHot(Influence.COOKS_FOOD) || this.influence.isFreezing())) {
            HeatField.of(level).feed(level, new HeatField.Place(drawnOn(), this.side, false), this.influence.temperature(),
                    reached.stream().filter(pos -> concerns(pos) && !this.steam.contains(pos)).toList(), this.matter);
        }
    }

    private BlockPos drawnOn() {
        return BlockPos.containing(this.center.subtract(this.normal.scale(0.3)));
    }

    /** @return whether the spell runs: someone is there, or was a moment ago */
    private boolean watch(ServerLevel level) {
        if (this.age % TOUCH_INTERVAL == 0) {
            double reach = Math.min(MAX_RANGE / 2.0, (2.0 + 2.0 * this.power) * this.seal.expansion());
            boolean only = this.seal.keepsToBearer();
            if (!near(level, around(reach), e -> e instanceof LivingEntity && e != this.wearer && (!only || isBorne(e))
                    && middle(e).distanceTo(this.center) <= reach + 1.0).isEmpty()) {
                this.awakeUntil = this.age + STAYS_AWAKE;
                if (this.undone) {
                    this.asleep = false;
                } else if (this.asleep) {
                    wake(level);
                }
            } else if (!this.asleep && this.age > this.awakeUntil) {
                this.asleep = true;
                hide(level);
                withdraw(level);
            }
        }
        return !this.asleep;
    }

    /** Turns what comes out of the seal towards its target, little by little. */
    private void follow(ServerLevel level) {
        Vec3 wanted = nearestTarget(level);
        Vec3 way = wanted == null ? this.firstAim : wanted.subtract(this.center).normalize();
        double out = way.dot(this.normal);
        if (out < LOWEST_AIM) {
            // It cannot go through the surface it is drawn on
            way = way.add(this.normal.scale(LOWEST_AIM - out)).normalize();
        }
        this.aim = this.aim.lerp(way, 0.35).normalize();
        if (this.aim.dot(this.shownAim) < 0.9995) {
            this.shownAim = this.aim;
            show(level);
        }
    }

    private @Nullable Vec3 nearestTarget(ServerLevel level) {
        double reach = switch (this.seal.form()) {
            case PROJECTION -> this.geometry.projectionLength();
            case PIERCING -> this.geometry.boltLength();
            default -> Math.max(6.0, this.geometry.columnLength());
        };
        Vec3 target = nearest(level, reach, e -> e instanceof LivingEntity && !isCaster(e));
        return target != null ? target : nearest(level, reach, e -> !(e instanceof LivingEntity));
    }

    private @Nullable Vec3 nearest(ServerLevel level, double reach, Predicate<Entity> filter) {
        Vec3 from = this.center.add(this.normal.scale(0.2));
        return entities(level, around(reach), filter).stream().map(ActiveSeal::middle)
                .filter(at -> at.distanceTo(from) <= reach && at.subtract(from).dot(this.normal) > 0.0
                        && level.clip(new ClipContext(from, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS)
                .min(Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
    }

    // ------------------------------------------------------------------ signs

    /** Iron flies to lightning, even through the air around it. */
    private void attract(ServerLevel level) {
        double reach = Math.min(8.0, 3.0 + 2.0 * this.power);
        for (Entity entity : entities(level, around(reach), e -> e instanceof ItemEntity item && item.getItem().is(MAGNETIC) && sees(level, e))) {
            Vec3 to = this.center.add(this.normal.scale(0.5)).subtract(middle(entity));
            if (to.length() <= reach && to.length() > 0.5) {
                push(entity, to.normalize().scale(0.25 + 0.1 * this.power).add(this.normal.scale(entity.onGround() ? 0.12 : 0.0)), 0.5);
            }
        }
    }

    /** What is neither a movement nor an effect on someone. */
    private void work(ServerLevel level) {
        if (this.seal.count(SpellSign.DIAMOND) > 0) {
            Container container = container(level);
            if (container != null) {
                this.matter.cookIn(level, container, this.center, TOUCH_INTERVAL);
                if (this.seal.renews()) {
                    SpellMatter.renewIn(level, container, this.center);
                }
            }
            return;
        }
        this.matter.setPassing(this.wearer != null);
        if (this.wearer != null && this.influence.isFreezing() && this.wearer.onGround()) {
            freezePath(level);
        }
        if (this.seal.element() == SpellElement.LIGHTNING) {
            attract(level);
        }
        if (this.seal.count(SpellSign.AIR) > 0 || this.seal.element() == SpellElement.AIR) {
            pushWaterBack(level);
            if (this.influence.light() > 0.0) {
                lightUp(level); // there was no room for it under water
            }
        }
        if (this.seal.element() == SpellElement.BRIDGE) {
            switch (this.seal.form()) {
                case LEVITATION, PARTITION, CRUSH -> {
                    // These build something else
                }
                default -> growBridge(level);
            }
        }
    }

    /** Water freezes ahead of whoever wears the seal, long enough to walk on. */
    private void freezePath(ServerLevel level) {
        int r = (int) Math.min(4.0, 2.0 + this.power);
        BlockPos under = BlockPos.containing(this.center).below();
        for (BlockPos pos : BlockPos.betweenClosed(under.offset(-r, 0, -r), under.offset(r, 0, r))) {
            if (pos.distSqr(under) <= r * r && level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.WATER) && level.isEmptyBlock(pos.above())) {
                this.matter.soak(level, pos.immutable(), TOUCH_INTERVAL);
            }
        }
    }

    /** Air that appears all around the ring closes over it: no water is left standing in the middle of a bubble. */
    private boolean isOverRing(Vec3 at) {
        Vec3 offset = at.subtract(this.center);
        return offset.subtract(this.normal.scale(offset.dot(this.normal))).length() <= this.radius + 0.1;
    }

    /** Leaves a bubble of air. The water around does not notice until the end. */
    private void pushWaterBack(ServerLevel level) {
        double reach = Math.min(5.0, reach());
        int r = (int) Math.ceil(reach);
        BlockPos middle = BlockPos.containing(this.center.add(this.normal.scale(0.5)));
        BlockState air = Blocks.AIR.defaultBlockState();
        if (this.wearer != null) {
            // It does not leave a tunnel behind
            for (BlockPos pos : this.conjured.entrySet().stream().filter(e -> e.getValue()[0].isAir() && e.getKey().distSqr(middle) > reach * reach).map(Map.Entry::getKey).toList()) {
                BlockState[] change = this.conjured.remove(pos);
                ConjuredBlocks.takeBack(level, pos, change[0], change[1]);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (pos.distSqr(middle) > reach * reach || !level.isLoaded(pos) || !covers(Vec3.atCenterOf(pos)) && !isOverRing(Vec3.atCenterOf(pos)) || !level.mayInteract(this.caster, pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.WATER)) {
                if (this.conjured.putIfAbsent(pos.immutable(), new BlockState[]{air, state}) == null) {
                    ConjuredBlocks.remember(level, pos, air, state);
                }
                level.setBlock(pos, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    /** Glass from the edge of the ring, the way the signs point or else to the top of the sigil, over whatever is not there. */
    private void growBridge(ServerLevel level) {
        if (this.bridgeWay == null) {
            Vec3 way = this.side.getAxis().isHorizontal() ? this.normal : new Vec3(this.aim.x, 0.0, this.aim.z);
            if (way.length() < 0.1) {
                double[] top = this.seal.top();
                way = this.uAxis.scale(top[0]).add(this.vAxis.scale(top[1])).multiply(1.0, 0.0, 1.0);
            }
            this.bridgeWay = way.normalize();
        }
        int half = Math.min(2, (int) (0.5 * this.power));
        Vec3 across = new Vec3(-this.bridgeWay.z, 0.0, this.bridgeWay.x);
        // Level with the block the seal is drawn on
        Vec3 start = this.center.subtract(this.normal.scale(this.side.getAxis().isHorizontal() ? 0.0 : 0.5));
        for (int step = 0; step < 4 && this.bridgeRow < 2 * this.geometry.bridgeLength(); step++, this.bridgeRow++) {
            for (double d = -half; d <= half; d += 0.5) {
                BlockPos pos = BlockPos.containing(start.add(this.bridgeWay.scale(0.5 + 0.5 * this.bridgeRow)).add(across.scale(d)));
                if (near(level, new AABB(pos), e -> true).isEmpty()) {
                    conjure(level, pos, Blocks.GLASS.defaultBlockState());
                }
            }
        }
    }

    private boolean hasSolidWall() {
        return this.seal.element().isSolid() || this.seal.element() == SpellElement.ICE;
    }

    private Set<BlockPos> wallBlocks() {
        Set<BlockPos> blocks = new LinkedHashSet<>();
        for (SpellVisual.Point point : this.geometry.wall()) {
            blocks.add(toWorld(point));
        }
        return blocks;
    }

    private void raiseWall(ServerLevel level) {
        for (BlockPos pos : wallBlocks()) {
            if (near(level, new AABB(pos), e -> true).isEmpty()) {
                build(level, pos);
            }
        }
    }

    /** A curtain of the element: it does its usual work on whoever touches it, and lets nobody through but the caster. */
    private void wall(ServerLevel level, boolean touching) {
        if (hasSolidWall()) {
            return;
        }
        double half = this.geometry.wallHalfWidth();
        double far = this.geometry.wallDistance();
        double height = this.geometry.wallHeight();
        double[] drift = this.seal.drift();
        Vec3 only = this.uAxis.scale(drift[0]).add(this.vAxis.scale(drift[1])).normalize();
        double reach = Math.max(Math.hypot(half, far), height) + 1.0;
        for (Entity entity : entities(level, around(reach), e -> !isCaster(e) && gets(level, e))) {
            Vec3 offset = middle(entity).subtract(this.center);
            double up = offset.dot(this.normal);
            Vec3 flat = offset.subtract(this.normal.scale(up));
            Vec3 out = half > 0.0 ? only : flat.normalize();
            double beyond = flat.dot(out) - far;
            double aside = half > 0.0 ? flat.subtract(out.scale(flat.dot(out))).length() : 0.0;
            if (up < -0.5 || up > height + 0.5 || aside > half + 0.3 || Math.abs(beyond) > 0.6 + entity.getBbWidth() / 2.0) {
                continue;
            }
            Vec3 back = out.scale(beyond >= 0.0 ? 0.35 : -0.35);
            if (entity instanceof Projectile) {
                // Coming from either side, it bounces off
                if (entity.getDeltaMovement().dot(back) < 0.0) {
                    entity.setDeltaMovement(entity.getDeltaMovement().scale(-0.3));
                    entity.needsSync = true;
                }
            } else {
                push(entity, back, 0.9);
            }
            // At once: it will not stay there
            touch(level, entity);
        }
        if (touching) {
            soakReached(level, this.center, 1.0);
        }
    }

    /** Jet or beam, stopped by the first solid block. */
    private void column(ServerLevel level, boolean touching) {
        double length = this.geometry.columnLength();
        if (this.seal.element().isGround()) {
            if (this.seal.feat() == Seal.Feat.PLATEAU && this.wearer == null) {
                raiseGround(level);
            } else {
                growPillar(level, length);
            }
            return;
        }
        blow(level, touching, this.aim, length, this.beam);
    }

    private void blow(ServerLevel level, boolean touching, Vec3 aim, double length, double beam) {
        double beamLength = SpellPath.length(level, this.center, aim, length);
        Vec3 end = this.center.add(aim.scale(beamLength));
        for (double d = 0.3; d < beamLength && !this.geometry.standsOnRing(); d += 1.5) {
            particles(level, this.center.add(aim.scale(d)), 1, beam * 0.3);
        }
        for (Entity entity : entities(level, new AABB(this.center, end).inflate(beam + 0.5), e -> gets(level, e))) {
            Vec3 to = middle(entity).subtract(this.center);
            double along = Math.clamp(to.dot(aim), 0.0, beamLength);
            if (to.distanceTo(aim.scale(along)) <= this.geometry.beamAt(beam, along / Math.max(1.0E-6, length)) + entity.getBbWidth() / 2.0 + entity.getBbHeight() / 2.0) {
                carry(entity, aim.scale(this.influence.holds() ? 0.0 : (0.35 + 0.35 * this.power) * this.seal.push() * this.influence.force()), 0.4, this.center.add(aim.scale(beamLength / 2.0)), beamLength / 2.0);
                if (touching) {
                    touch(level, entity);
                }
            }
        }
        if (touching) {
            soakReached(level, this.center, 1.0);
        }
    }

    /** Pours over the surface on all sides. Without any sign the element does the same, only weaker. */
    private void disperse(ServerLevel level, boolean touching) {
        double reach = this.geometry.spreadReach();
        double[] drift = this.seal.form() == Seal.Form.DISPERSION ? this.seal.drift() : new double[]{0.0, 0.0};
        // It flows more to the side the longest signs point to
        Vec3 lean = this.uAxis.scale(drift[0]).add(this.vAxis.scale(drift[1])).scale(2.0);
        RandomSource random = level.getRandom();
        for (int i = 0; i < 2 + reach; i++) {
            Vec3 out = onSurface(random.nextDouble() * Math.PI * 2.0);
            particles(level, this.center.add(out.scale(random.nextDouble() * reach)), 1, 0.1);
        }
        for (Entity entity : entities(level, AABB.ofSize(this.center, reach * 2, reach * 2, reach * 2), e -> gets(level, e))) {
            Vec3 away = middle(entity).subtract(this.center);
            if (away.length() <= reach + 0.5) {
                carry(entity, away.normalize().add(lean).normalize().add(this.normal.scale(0.2)).scale((0.2 + 0.2 * this.power) * this.influence.force()), 0.3, this.center, reach);
                if (touching) {
                    touch(level, entity);
                }
            }
        }
        if (touching) {
            soakReached(level, this.center, reach);
        }
    }

    /** As wide as the ring: whatever is on it goes up and stays there. */
    private void surge(ServerLevel level, boolean touching) {
        double height = SpellPath.length(level, this.center, this.normal, this.geometry.surgeHeight());
        for (double d = 0.3; d < height; d += 0.9) {
            particles(level, this.center.add(this.normal.scale(d)), 2, this.radius * 0.5);
        }
        Vec3 middle = this.center.add(this.normal.scale(height / 2.0));
        double wide = this.radius + 0.3;
        for (Entity entity : entities(level, new AABB(this.center, this.center.add(this.normal.scale(height + 0.5))).inflate(wide), e -> gets(level, e))) {
            Vec3 offset = entity.position().subtract(this.center);
            double lifted = offset.dot(this.normal);
            if (lifted < -0.5 || offset.subtract(this.normal.scale(lifted)).length() > wide) {
                continue;
            }
            // Same balance as Levitation: it wins against gravity, then eases off near the top
            double ease = Math.clamp((height - lifted) / 1.5, 0.0, 1.0);
            carry(entity, this.normal.scale((0.45 + 0.2 * this.power) * ease + 0.04), 0.35, middle, height);
            entity.resetFallDistance();
            if (touching) {
                touch(level, entity);
            }
        }
        if (touching) {
            soakReached(level, this.center, 1.0);
        }
    }

    /** Crystals burst out around the ring, one layer after the other. */
    private void growSpikes(ServerLevel level) {
        if (this.age % 4 != 0 || this.spikeRow >= 6) {
            return;
        }
        for (List<SpellVisual.Point> spike : this.geometry.spikes()) {
            if (this.spikeRow >= spike.size()) {
                continue;
            }
            BlockPos pos = toWorld(spike.get(this.spikeRow));
            boolean rooted = this.spikeRow == 0 || this.conjured.containsKey(toWorld(spike.get(this.spikeRow - 1)));
            if (rooted && near(level, new AABB(pos), e -> true).isEmpty()) {
                build(level, pos);
            }
        }
        this.spikeRow++;
    }

    private BlockPos toWorld(SpellVisual.Point point) {
        return BlockPos.containing(this.center.add(this.uAxis.scale(point.x()))
                .add(this.normal.scale(point.y())).add(this.vAxis.scale(point.z())));
    }

    /** Reversed columns keep the element's force in: only a gentle influence comes out, such as warmth. */
    private void radiate(ServerLevel level, boolean touching) {
        double reach = this.geometry.haloReach();
        if (!touching) {
            return;
        }
        particles(level, this.center, 1, this.radius * 0.4);
        for (Entity entity : entities(level, AABB.ofSize(this.center, reach * 2, reach * 2, reach * 2), e -> e instanceof LivingEntity && gets(level, e))) {
            if (this.influence.temperature() > Influence.AMBIENT) {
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
                touch(level, entity);
            }
        }
        soakReached(level, this.center, reach);
    }

    /**
     * The element floats over the seal and carries what stands there. Signs pointing the same way
     * give thrust in that direction instead; reversed ones press down.
     */
    private void levitate(ServerLevel level, boolean touching) {
        double[] drift = this.seal.aim();
        boolean thrust = Math.hypot(drift[0], drift[1]) > 0.2;
        double height = this.geometry.levitationHeight();
        Vec3 up = !thrust && this.seal.reversed() ? this.normal.scale(-1.0) : this.aim;
        Vec3 focus = this.center.add((thrust ? this.aim : this.normal).scale(this.geometry.focusHeight()));
        SpellElement element = this.seal.element().kin();
        if (element == SpellElement.WIND) {
            for (double d = 0.3; d < height; d += 0.9) {
                particles(level, this.center.add(this.normal.scale(d)), 1, this.radius * 0.5);
            }
        } else {
            particles(level, focus, 3, 0.15 + 0.15 * this.power);
        }
        AABB zone = new AABB(this.center, this.center.add(this.normal.scale(height))).minmax(new AABB(focus, focus)).inflate(this.radius + 0.3);
        for (Entity entity : entities(level, zone, e -> gets(level, e))) {
            double lifted = entity.position().subtract(this.center).dot(this.normal);
            if (entity instanceof ItemEntity item && (element == SpellElement.FIRE || element == SpellElement.WATER)) {
                // Light things hang in the middle of the element
                Vec3 to = focus.subtract(middle(item));
                item.setDeltaMovement(to.scale(0.2).add(0.0, item.getGravity(), 0.0));
                item.needsSync = true;
                this.matter.purify(level, item);
                this.matter.cook(level, item, 2);
                continue;
            }
            // What the spell singles out floats by itself
            if (this.influence.force() > 0.0 || this.seal.element() == SpellElement.SELECTION) {
                // Eases off near the top, where things float
                double ease = thrust ? 1.0 : Math.clamp((height - lifted) / 1.5, 0.0, 1.0);
                // Straight up, it has to win against gravity first
                double least = thrust || this.seal.reversed() ? 0.15 : 0.45;
                carry(entity, up.scale((least + 0.2 * this.power) * ease + 0.04), 0.35, focus, height);
                entity.resetFallDistance();
            } else {
                carry(entity, Vec3.ZERO, 0.35, focus, height);
            }
            if (touching && middle(entity).distanceTo(focus) < this.geometry.focusRadius() + entity.getBbHeight() / 2.0) {
                touch(level, entity);
            }
        }
    }

    /** Draws in what is of the same nature as the element; signs drawn sideways make it whirl. */
    private void pull(ServerLevel level, boolean touching) {
        double reach = this.geometry.pullReach();
        double spin = this.seal.spin();
        double inwards = this.geometry.pullInwards();
        double[] drift = this.seal.drift();
        // All one way, they drag things along instead of to the seal
        Vec3 along = Math.hypot(drift[0], drift[1]) > 0.5 ? this.uAxis.scale(drift[0]).add(this.vAxis.scale(drift[1])).normalize() : null;
        RandomSource random = level.getRandom();
        for (int i = 0; this.age % PARTICLE_INTERVAL == 0 && i < reach / 2.0; i++) {
            Vec3 at = onSurface(random.nextDouble() * Math.PI * 2.0).scale(random.nextDouble() * reach)
                    .add(this.normal.scale(random.nextDouble() * reach * 0.6));
            Vec3 speed = along != null ? along.scale(0.4) : at.scale(-0.08 * inwards).add(whirl(at).scale(0.3 * spin));
            level.sendParticles(particle(), this.center.x + at.x, this.center.y + at.y, this.center.z + at.z, 0, speed.x, speed.y, speed.z, 1.0);
        }
        Vec3 middle = this.center.add(this.normal.scale(reach * 0.5));
        for (Entity entity : entities(level, AABB.ofSize(middle, reach * 2, reach * 2, reach * 2), e -> isSameNature(e) && gets(level, e))) {
            Vec3 to = this.center.subtract(middle(entity));
            double distance = to.length();
            if (distance > reach || distance < 0.6 && inwards > 0.0 && along == null) {
                continue;
            }
            Vec3 force = along != null ? along : to.normalize().scale(inwards).add(whirl(to.scale(-1.0)).scale(spin));
            // A little lift keeps the ground from holding things back
            Vec3 pulled = force.scale(0.35 + 0.25 * this.power);
            push(entity, entity.onGround() ? pulled.add(this.normal.scale(0.12)) : pulled, 0.5);
            if (touching) {
                entity.resetFallDistance();
            }
        }
    }

    /** Everything gathers in one dense point over the seal. */
    private void converge(ServerLevel level, boolean touching) {
        Vec3 point = this.center.add(this.normal.scale(this.geometry.pointHeight()));
        double reach = 1.0 + this.power;
        particles(level, point, 3, 0.05);
        for (Entity entity : entities(level, AABB.ofSize(point, reach * 2, reach * 2, reach * 2), e -> gets(level, e))) {
            Vec3 to = point.subtract(middle(entity));
            if (to.length() > reach) {
                continue;
            }
            carry(entity, this.influence.force() > 0.0 ? to.scale(0.3) : Vec3.ZERO, 0.5, point, reach);
            if (touching && to.length() < 1.0 + 0.3 * this.power + entity.getBbHeight() / 2.0) {
                touch(level, entity);
            }
        }
        if (touching) {
            BlockPos dense = BlockPos.containing(point);
            if (!SpellGrains.throwsAny(shape()) || this.grains.passes(dense.getX(), dense.getY(), dense.getZ(), this.age) || this.grains.strikes(dense.getX(), dense.getY(), dense.getZ(), this.age)) {
                soak(level, dense);
            }
        }
    }

    /** The element falls down over a disc, until something stops it. */
    private void rain(ServerLevel level, boolean touching) {
        if (!touching) {
            return;
        }
        double reach = this.geometry.rainReach();
        SpellVisual.Point down = new SpellVisual.Point(this.aim.dot(this.uAxis), this.aim.dot(this.normal), this.aim.dot(this.vAxis));
        SpellVisual.Point local = SpellVisual.rainTop(down, reach);
        Vec3 top = this.center.add(this.uAxis.scale(local.x())).add(this.normal.scale(local.y())).add(this.vAxis.scale(local.z()));
        int fall = (int) Math.ceil(SpellVisual.rainFall(down)) + 1;
        soakReached(level, this.center, reach);
        for (Entity entity : entities(level, new AABB(top, top.add(0.0, -fall, 0.0)).inflate(reach, 0.5, reach), e -> gets(level, e))) {
            touch(level, entity);
        }
    }

    /** Items around come to where the element is; when collected, they end up in the container the seal is drawn on. */
    private void gather(ServerLevel level) {
        boolean collects = this.seal.count(SpellSign.COLLECTION) > 0;
        double reach = Math.min(MAX_RANGE / 2.0, (4.0 + 2.0 * this.power) * this.seal.expansion() * (collects ? 2.0 : 1.0));
        Vec3 goal = this.center.add(this.normal.scale(switch (this.seal.form()) {
            case LEVITATION -> this.geometry.focusHeight();
            case CONVERGENCE -> this.geometry.pointHeight();
            default -> 0.3;
        }));
        Container container = collects ? container(level) : null;
        for (Entity entity : entities(level, AABB.ofSize(goal, reach * 2, reach * 2, reach * 2), e -> (e instanceof ItemEntity || collects && e instanceof ExperienceOrb) && sees(level, e))) {
            Vec3 to = goal.subtract(middle(entity));
            if (container != null && entity instanceof ItemEntity item && to.length() < 1.5) {
                HopperBlockEntity.addItem(container, item);
            } else if (to.length() > 0.7 && to.length() <= reach) {
                push(entity, to.normalize().scale(0.3).add(0.0, 0.1, 0.0), 0.5);
            }
        }
    }

    private @Nullable Container container(ServerLevel level) {
        // Under the symbols first: a wide ring may go around it without touching it
        for (BlockPos pos : Stream.concat(this.content.keySet().stream(), this.ring.keySet().stream()).toList()) {
            Container container = level.mayInteract(this.caster, pos) ? HopperBlockEntity.getContainerAt(level, pos) : null;
            if (container != null) {
                return container;
            }
        }
        return null;
    }

    /**
     * Takes what is spoiled or useless out of the rest, to where the signs point: into the seal, away from it or to one
     * side. What it is drawn on keeps it, if it can.
     */
    private void sortOut(ServerLevel level) {
        double reach = this.geometry.pullReach();
        double[] way = this.seal.wasteWay();
        Vec3 aside = this.uAxis.scale(way[0]).add(this.vAxis.scale(way[1]));
        Container container = way[2] > 0.0 ? container(level) : null;
        for (Entity entity : entities(level, around(reach), e -> e instanceof ItemEntity item && SpellMatter.isWaste(item.getItem()) && sees(level, e))) {
            Vec3 to = this.center.add(this.normal.scale(0.3)).subtract(middle(entity));
            if (to.length() > reach) {
                continue;
            }
            if (container != null && to.length() < 1.5) {
                HopperBlockEntity.addItem(container, (ItemEntity) entity);
            } else if (aside.lengthSqr() > 0.0 || way[2] < 0.0 || to.length() > 0.7) {
                push(entity, (aside.lengthSqr() > 0.0 ? aside : to.scale(way[2])).normalize().scale(0.3).add(0.0, 0.1, 0.0), 0.5);
            }
        }
    }

    /** Falls end softly, and what is not alive bounces. */
    private void cushion(ServerLevel level) {
        double reach = reach();
        for (Entity entity : entities(level, around(reach).expandTowards(this.normal.scale(3.0)), e -> e.fallDistance > 0.0 && sees(level, e))) {
            entity.resetFallDistance();
            Vec3 speed = entity.getDeltaMovement();
            if (speed.y < -0.25 && !level.noCollision(entity, entity.getBoundingBox().expandTowards(0.0, 2.0 * speed.y, 0.0))) {
                entity.setDeltaMovement(speed.x, -0.6 * speed.y, speed.z);
                entity.needsSync = true;
                entity.syncVelocity = entity instanceof ServerPlayer;
            }
        }
    }

    /** A volley of bolts side by side. Each one stops at the first thing it meets. */
    private void shoot(ServerLevel level) {
        if (this.age % SpellVisual.BOLT_INTERVAL != 0) {
            return;
        }
        Vec3 flat = this.aim.subtract(this.normal.scale(this.aim.dot(this.normal)));
        Vec3 across = flat.length() < 1.0E-3 ? this.uAxis : flat.cross(this.normal).normalize();
        double longest = this.geometry.boltLength();
        int bolts = this.geometry.bolts();
        for (int i = 0; i < bolts; i++) {
            Vec3 from = this.center.add(this.normal.scale(0.1)).add(across.scale(SpellGeometry.boltLane(i, bolts, this.radius)));
            double length = SpellPath.length(level, from, this.aim, longest);
            Entity hit = null;
            for (Entity entity : entities(level, new AABB(from, from.add(this.aim.scale(length))).inflate(1.0), e -> !isCaster(e) && !(e instanceof ItemEntity))) {
                double along = entity.getBoundingBox().inflate(0.2).clip(from, from.add(this.aim.scale(length))).map(from::distanceTo).orElse(Double.MAX_VALUE);
                if (along < length) {
                    length = along;
                    hit = entity;
                }
            }
            if (hit instanceof LivingEntity living) {
                living.hurtServer(level, level.damageSources().playerAttack(this.caster), (float) Math.min(8.0, 1.0 + 1.5 * this.power));
                push(living, this.aim.scale(0.4 + 0.2 * this.power), 0.7);
            }
            if (hit != null) {
                this.touched.remove(hit.getUUID());
                touch(level, hit);
            }
            soak(level, BlockPos.containing(from.add(this.aim.scale(length + 0.1))));
        }
    }

    /** Whoever steps on the seal is thrown along the aim. */
    private void launch(ServerLevel level) {
        AABB zone = new AABB(this.center, this.center.add(this.normal.scale(0.8))).inflate(this.radius * 0.7);
        for (Entity entity : entities(level, zone, e -> !e.isPassenger())) {
            if (this.age - this.launched.getOrDefault(entity.getUUID(), -LAUNCH_INTERVAL) < LAUNCH_INTERVAL) {
                continue;
            }
            this.launched.put(entity.getUUID(), this.age);
            entity.setDeltaMovement(this.aim.scale(Math.min(3.5, (0.9 + 0.4 * this.power) * Math.sqrt(this.seal.reach()))));
            entity.needsSync = true;
            entity.syncVelocity = entity instanceof ServerPlayer;
            entity.resetFallDistance();
            touch(level, entity);
            level.playSound(null, BlockPos.containing(this.center), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 0.7F, 1.2F);
        }
    }

    /** The element bursts out where the aim meets something, or at the end of its range. */
    private void project(ServerLevel level, boolean touching) {
        double length = SpellPath.length(level, this.center, this.aim, this.geometry.projectionLength());
        fill(level, this.center.add(this.aim.scale(Math.max(0.0, length - 0.1))), this.geometry.shotRadius(), touching, false);
    }

    /** The element fills a ball, and stays in it if it is contained. */
    private void fill(ServerLevel level, Vec3 middle, double reach, boolean touching, boolean contained) {
        particles(level, middle, 3, reach * 0.4);
        for (Entity entity : entities(level, AABB.ofSize(middle, reach * 2, reach * 2, reach * 2), e -> gets(level, e))) {
            Vec3 away = middle(entity).subtract(middle);
            if (away.length() > reach + entity.getBbHeight() / 2.0) {
                continue;
            }
            double out = contained ? -Math.min(1.0, away.length() / reach) : 1.0;
            carry(entity, away.normalize().scale(out * (0.2 + 0.2 * this.power) * this.influence.force()), 0.3, middle, reach);
            if (touching) {
                touch(level, entity);
            }
        }
        if (touching) {
            soakReached(level, middle, reach);
        }
    }

    /** The lights it conjured waver. */
    private void flicker(ServerLevel level) {
        for (BlockPos pos : this.conjured.keySet()) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.LIGHT)) {
                level.setBlock(pos, state.setValue(LightBlock.LEVEL, 4 + level.getRandom().nextInt(12)), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Grinds the matter of the sigil behind the seal, each time one step finer; reversed, packs loose matter together until the spell ends. */
    private void crush(ServerLevel level) {
        boolean rebuild = this.seal.reversed();
        this.done = !rebuild && !gives();
        for (BlockPos pos : gives() ? askedFor(level) : crushed(0)) {
            if (!level.isLoaded(pos) || !level.mayInteract(this.caster, pos) || !covers(Vec3.atCenterOf(pos))) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.SPELL_DETECTOR)) {
                feltAt(level, pos, rebuild ? SpellEffect.REBUILDS : SpellEffect.CRUSHES);
            } else if (rebuild) {
                BlockState before = CrushedBlocks.before(level, pos, state);
                BlockState packed = before == null ? EarthMatter.packed(state) : before;
                if (packed != null && this.seal.element().kin() == SpellElement.EARTH) {
                    BlockState[] change = {packed, state};
                    level.setBlockAndUpdate(pos, packed);
                    this.conjured.put(pos.immutable(), change);
                    ConjuredBlocks.remember(level, pos, packed, state);
                }
            } else if (this.seal.element() == SpellElement.WATER && state.is(Blocks.WATER)) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            } else if (isGround(state) && canCrush(level, pos, state)) {
                BlockState finer = EarthMatter.ground(state);
                if (finer == null) {
                    level.destroyBlock(pos, false, this.caster);
                } else if (finer != state) {
                    level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
                    CrushedBlocks.remember(level, pos, state, finer);
                    level.setBlockAndUpdate(pos, finer);
                }
                SealManager.eraseInk(level, pos);
                if (finer != state) {
                    Deeds.done(this.caster, Deeds.GRIND);
                }
            }
        }
    }

    /**
     * The whole blocks that the seals it gives matter to need: none for a bed, which only takes some grains out of each. The
     * deepest go first, and never those it is drawn on.
     */
    private List<BlockPos> askedFor(ServerLevel level) {
        double grains = 0.0;
        for (ActiveSeal partner : this.partners) {
            // A bed only takes a share of each block
            if (partner.seal().placesMatter() && !partner.laysBed()) {
                grains += partner.grainsNeeded() / partner.partners().stream().filter(other -> other.seal().givesMatter()).count();
            }
        }
        List<BlockPos> blocks = crushed(0).stream().filter(pos -> !isOn(pos, this.side) && level.isLoaded(pos) && givesFrom(level, pos)).toList().reversed();
        return blocks.subList(0, (int) Math.min(blocks.size(), Math.floor(grains / Grains.PER_BLOCK)));
    }

    /** What it makes, in grains. */
    private double grainsNeeded() {
        double wide = Math.floor(this.power);
        double blocks = switch (this.seal.form()) {
            case COLUMN -> Math.PI * this.geometry.plateauRadius() * this.geometry.plateauRadius() * this.geometry.pillarHeight();
            case LEVITATION -> Math.pow(2.0 * Math.min(4.0, wide) + 1.0, 2.0);
            default -> this.geometry.wall().size();
        };
        return blocks * this.seal.density() * Grains.PER_BLOCK;
    }

    private boolean givesFrom(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return isGround(state) && isSoftEnough(level, pos, state) && level.mayInteract(this.caster, pos) && EarthMatter.raised(state, this.seal.element(), false) != null;
    }

    /**
     * What it is going to be.
     *
     * @param dome   what its drawing asks for
     * @param blocks what the ground can give
     */
    public record BedPlan(BedShape.Dome dome, long offered, int blocks) {
    }

    /** Null if it lays none. */
    public @Nullable BedPlan bedPlan() {
        return laysBed() ? this.bedPlan : null;
    }

    public int bedBlocks() {
        return this.bed.size();
    }

    private boolean isPacked() {
        return this.seal.count(SpellSign.CONVERGENCE) > 0;
    }

    /** All the places it can spread to from the drawing without going through anything: first straight up, then all around. */
    private List<BlockPos> bedPlaces(ServerLevel level, BedShape.Dome dome, double scale) {
        // Some more than its size, for what other beds and walls leave no room for
        double farthest = 1.5 * scale + 0.5;
        Map<BlockPos, Double> places = new HashMap<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        next.add(BlockPos.containing(this.center.add(this.normal.scale(0.5))));
        Set<BlockPos> seen = new HashSet<>(next);
        while (!next.isEmpty()) {
            BlockPos pos = next.remove();
            Vec3 from = Vec3.atCenterOf(pos).subtract(this.center);
            double up = from.dot(this.normal);
            double away = from.subtract(this.normal.scale(up)).length();
            double at = dome.at(away, up);
            if (up < 0.0 || at > farthest && !places.isEmpty() || !level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.DUST_CLOUD) && !state.getCollisionShape(level, pos).isEmpty()) {
                continue;
            }
            places.put(pos, away < 0.75 && up < dome.height() * scale ? up / 1000.0 : at);
            for (Direction way : Direction.values()) {
                BlockPos beside = pos.relative(way);
                if (seen.add(beside)) {
                    next.add(beside);
                }
            }
        }
        return places.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
    }

    /**
     * Gets ready to make a cloud to lie on out of a share of each block that its partners reach. They keep the rest, so that
     * the ground they are drawn on holds, and what is close to the surface goes first.
     *
     * @return false if they reach nothing it could be made of
     */
    private boolean layBed(ServerLevel level) {
        BedShape shape = BedShape.now();
        BedShape.Dome dome = shape.dome(this.span, this.seal.count(SpellSign.COLUMN), isPacked());
        Map<Long, Set<BlockPos>> layers = new TreeMap<>();
        Map<BlockPos, BlockState> matters = new HashMap<>();
        for (ActiveSeal partner : this.partners) {
            if (!partner.seal().givesMatter()) {
                continue;
            }
            for (BlockPos pos : partner.crushed(0)) {
                if (!matters.containsKey(pos) && level.isLoaded(pos) && partner.givesFrom(level, pos)) {
                    matters.put(pos, EarthMatter.raised(level.getBlockState(pos), partner.seal().element(), false));
                    layers.computeIfAbsent(Math.round(this.center.subtract(Vec3.atCenterOf(pos)).dot(this.normal)), k -> new LinkedHashSet<>()).add(pos);
                }
            }
        }
        long share = Math.round(shape.share() * Grains.PER_BLOCK);
        this.bedMatter = new Grains<>();
        long offered = 0L;
        for (Set<BlockPos> layer : layers.values()) {
            // No need to dig deeper than that
            if (offered >= dome.grains()) {
                break;
            }
            for (BlockPos pos : layer) {
                this.bedMatter.add(matters.get(pos), share);
                offered += share;
            }
        }
        int blocks = dome.blocksOutOf(offered);
        this.bedPlan = new BedPlan(dome, offered, blocks);
        this.bed.clear();
        this.bedAhead.clear();
        if (blocks == 0) {
            return false;
        }
        this.bedAhead.addAll(bedPlaces(level, dome, dome.scale(blocks)));
        return true;
    }

    /** It gushes out in the middle, then spreads. Where another bed already is, it goes further: together they make a larger one. */
    private void spreadBed(ServerLevel level) {
        if (this.bedAhead.isEmpty() || this.bedPlan == null) {
            return;
        }
        double ticks = Math.max(1.0, BedShape.now().spread() * 20.0);
        int more = (int) Math.min(Math.ceil(this.bedPlan.blocks() / ticks), this.bedPlan.blocks() - this.bed.size());
        while (more > 0 && !this.bedAhead.isEmpty()) {
            BlockPos pos = this.bedAhead.remove();
            BlockState matter = this.bedMatter.next();
            if (level.isLoaded(pos) && level.getBlockState(pos).isAir() && liftFrom(level, new AABB(pos))
                    && conjure(level, pos, ModBlocks.DUST_CLOUD.get().of(matter, isPacked()))) {
                this.bedMatter.made(matter);
                this.bed.add(pos);
                more--;
            }
        }
        if (this.bed.size() >= this.bedPlan.blocks()) {
            this.bedAhead.clear();
        }
        BlockState matter = this.bedMatter.next();
        if (matter != null && this.age % 2 == 0) {
            Vec3 top = this.center.add(this.normal.scale(0.2 + Math.min(this.bed.size(), this.bedPlan.dome().height())));
            level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, ModBlocks.DUST_CLOUD.get().of(matter, true)), top.x, top.y, top.z, 12, 0.4, 0.2, 0.4, 0.1);
        }
    }

    /** What Repetition does for it: it is made of the same grains again, wherever it was pressed down or scattered. */
    private void reshapeBed(ServerLevel level) {
        for (BlockPos pos : this.bed) {
            BlockState[] made = this.conjured.get(pos);
            if (made == null || !level.isLoaded(pos)) {
                continue;
            }
            BlockState now = level.getBlockState(pos);
            if (now.is(ModBlocks.DUST_CLOUD)) {
                DustCloudBlock.rise(level, pos, now);
            } else if (now.isAir() && liftFrom(level, new AABB(pos))) {
                conjure(level, pos, made[0]);
            }
        }
    }

    /** The blocks behind the seal that its Crushing reaches, and as many layers in front of it. */
    private Set<BlockPos> crushed(int front) {
        int depth = (int) Math.clamp(Math.round(1.5 * this.power), 1, 8);
        Set<BlockPos> blocks = new LinkedHashSet<>();
        for (int d = -front; d < depth; d++) {
            for (double u = -this.radius + 0.25; u <= this.radius - 0.25 + 1.0E-6; u += 0.5) {
                for (double v = -this.radius + 0.25; v <= this.radius - 0.25 + 1.0E-6; v += 0.5) {
                    if (Math.hypot(u, v) <= this.radius) {
                        blocks.add(BlockPos.containing(this.center.subtract(this.normal.scale(0.5 + d))
                                .add(this.uAxis.scale(u)).add(this.vAxis.scale(v))));
                    }
                }
            }
        }
        return blocks;
    }

    /** Blocks on the seal and behind it that someone crafted come apart the same way. */
    private void takeBlocksApart(ServerLevel level) {
        List<ItemStack> kinds = new ArrayList<>();
        List<List<BlockPos>> places = new ArrayList<>();
        for (BlockPos pos : crushed(1)) {
            if (!level.isLoaded(pos) || !level.mayInteract(this.caster, pos) || !covers(Vec3.atCenterOf(pos))) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            float hardness = state.getDestroySpeed(level, pos);
            ItemStack placed = state.isAir() || hardness < 0.0F || hardness >= 25.0F || holds(pos) || ConjuredBlocks.isConjured(level, pos, state)
                    ? ItemStack.EMPTY : Uncrafting.placed(level, pos, state);
            if (placed.isEmpty()) {
                continue;
            }
            int kind = 0;
            while (kind < kinds.size() && !ItemStack.isSameItemSameComponents(kinds.get(kind), placed)) {
                kind++;
            }
            if (kind == kinds.size()) {
                kinds.add(placed.copyWithCount(1));
                places.add(new ArrayList<>());
            }
            for (int i = 0; i < placed.getCount(); i++) {
                places.get(kind).add(pos);
            }
        }
        for (int kind = 0; kind < kinds.size(); kind++) {
            // Four stairs are made at once: they come apart by four as well
            int batch = Uncrafting.batch(level, kinds.get(kind));
            List<BlockPos> all = places.get(kind);
            for (int from = 0; from + batch <= all.size(); from += batch) {
                takeApart(level, kinds.get(kind), all.subList(from, from + batch));
            }
        }
    }

    /** @param places one for each item; a block may stand for several */
    private void takeApart(ServerLevel level, ItemStack kind, List<BlockPos> places) {
        Set<BlockPos> blocks = new LinkedHashSet<>(places);
        // Half of a double slab is not taken away: the whole block waits for a batch it fits in
        if (blocks.stream().mapToInt(pos -> Uncrafting.placed(level, pos, level.getBlockState(pos)).getCount()).sum() != places.size()
                || !blocks.stream().allMatch(pos -> SpellMatter.mayBreak(level, pos, level.getBlockState(pos), this.caster))) {
            return;
        }
        List<ItemStack> parts = Uncrafting.takeApart(level, kind.copyWithCount(places.size()));
        if (parts.isEmpty()) {
            return;
        }
        for (BlockPos pos : blocks) {
            level.destroyBlock(pos, false, this.caster);
            SealManager.eraseInk(level, pos);
            // What a chest held was not laid on the seal
            near(level, new AABB(pos).inflate(1.0), e -> e instanceof ItemEntity && e.tickCount == 0).forEach(e -> this.parts.add(e.getUUID()));
        }
        Deeds.done(this.caster, Deeds.TAKE_APART);
        Vec3 at = Vec3.atCenterOf(places.getFirst());
        parts.forEach(part -> dropPart(level, at, part));
    }

    private void dropPart(ServerLevel level, Vec3 at, ItemStack part) {
        ItemEntity drop = new ItemEntity(level, at.x, at.y, at.z, part);
        drop.setDefaultPickUpDelay();
        // Or a stick would go on to be planks
        this.parts.add(drop.getUUID());
        level.addFreshEntity(drop);
    }

    /** Things lying on the seal become what they were crafted from, one step only. */
    private void takeApart(ServerLevel level) {
        for (Entity entity : entities(level, over(1.0), e -> e instanceof ItemEntity && !this.parts.contains(e.getUUID()))) {
            if (!level.mayInteract(this.caster, entity.blockPosition())) {
                continue;
            }
            ItemEntity item = (ItemEntity) entity;
            ItemStack left = item.getItem().copy();
            List<ItemStack> parts = Uncrafting.takeApart(level, left);
            if (left.getCount() == item.getItem().getCount()) {
                continue;
            }
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, item.getItem().getItem()), item.getX(), item.getY() + 0.2, item.getZ(), 10, 0.1, 0.1, 0.1, 0.05);
            level.playSound(null, item.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
            parts.forEach(part -> dropPart(level, item.position(), part));
            Deeds.done(this.caster, Deeds.TAKE_APART);
            if (left.isEmpty()) {
                item.discard();
            } else {
                item.setItem(left);
            }
        }
    }

    /** Earth grinds anything, frost only ice and sand only sand. */
    private boolean isGround(BlockState state) {
        return switch (this.seal.element()) {
            case EARTH -> true;
            case ICE -> state.is(BlockTags.ICE);
            case SAND -> state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE);
            default -> false;
        };
    }

    private boolean canCrush(ServerLevel level, BlockPos pos, BlockState state) {
        return isSoftEnough(level, pos, state) && SpellMatter.mayBreak(level, pos, state, this.caster);
    }

    /** Same, without announcing that it is about to break: that takes the ink off it. */
    private static boolean isSoftEnough(ServerLevel level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        return !state.isAir() && hardness >= 0.0F && hardness < 25.0F && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && !ConjuredBlocks.isConjured(level, pos, state);
    }

    // ------------------------------------------------------------------ elements

    /** What the spell does to someone, or something, standing in it. */
    void touch(ServerLevel level, Entity entity) {
        if (!this.steam.isEmpty() && this.steam.contains(BlockPos.containing(middle(entity)))) {
            return;
        }
        if (!this.touched.add(entity.getUUID())) {
            return; // the link was faster
        }
        affect(level, entity);
        if (this.seal.count(SpellSign.LINK) > 0 && entity instanceof LivingEntity living) {
            this.tricks.chain(level, living, this.touched, next -> affect(level, next));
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
            this.matter.cook(level, item, TOUCH_INTERVAL);
            this.matter.smoke(level, item, TOUCH_INTERVAL);
            if (this.seal.count(SpellSign.BINDING) > 0) {
                SpellMatter.pack(level, item);
            }
        }
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        if (this.influence.burn() > 0.0) {
            this.matter.meltArmor(living);
            if (!living.fireImmune()) {
                living.igniteForSeconds(2.0F);
                living.hurtServer(level, this.matter.goesThroughArmor() ? level.damageSources().onFire() : level.damageSources().inFire(), (float) this.influence.burn());
            }
        }
        if (this.influence.isWet() && living.isSensitiveToWater()) {
            living.hurtServer(level, level.damageSources().drown(), 1.0F);
        }
        if (this.influence.isFreezing() && living.canFreeze()) {
            living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze() + 40, living.getTicksFrozen() + 45));
            if (living.isFullyFrozen()) {
                living.hurtServer(level, level.damageSources().freeze(), (float) this.influence.frostbite());
            }
        }
        if (this.influence.charge() > 0.0) {
            shock(level, living);
        }
        if (this.influence.light() >= 1.0 && living.typeHolder().is(EntityTypeTags.BURN_IN_DAYLIGHT)) {
            sunburn(living);
        }
        if (this.seal.element() == SpellElement.SMOKE) {
            Smoke.hide(level, living);
            if (living instanceof Bee bee) {
                bee.stopBeingAngry();
            }
        }
        if (this.influence.slows()) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, this.influence.pinsDown() ? 15 : 40, this.influence.slowness(), true, false));
        }
        if (this.influence.pinsDown()) {
            living.setDeltaMovement(0.0, Math.min(0.0, living.getDeltaMovement().y), 0.0);
        }
        if (this.influence.cut() > 0.0) {
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, living.getX(), living.getY(0.5), living.getZ(), 1, 0.2, 0.2, 0.2, 0.0);
            living.hurtServer(level, level.damageSources().playerAttack(this.caster), (float) this.influence.cut());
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

    /** As the sun does: a helmet takes it instead. */
    /** What falls into bound matter sticks to it, and is a block again. */
    private void catchFalling(ServerLevel level, FallingBlockEntity falling) {
        BlockPos pos = falling.blockPosition();
        BlockState state = falling.getBlockState();
        if (falling.blockData == null && state.getBlock() instanceof FallingBlock && level.getBlockState(pos).isAir() && binds(pos) && level.mayInteract(this.caster, pos)) {
            falling.discard();
            level.setBlockAndUpdate(pos, state);
        }
    }

    /** Whether the loose matter there holds together, whatever is under it. */
    boolean binds(BlockPos pos) {
        return this.seal.count(SpellSign.BINDING) > 0 && !isDisturbed() && (this.conjured.containsKey(pos) || reaches(pos));
    }

    private static void sunburn(LivingEntity living) {
        ItemStack helmet = living.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet.isEmpty()) {
            living.igniteForSeconds(4.0F);
        } else if (helmet.isDamageableItem()) {
            helmet.hurtAndBreak(1, living, EquipmentSlot.HEAD);
        }
    }

    /** Whether a real bolt would turn it into something else. A creature only changes once by the same spell. */
    private boolean transforms(LivingEntity living) {
        return living instanceof Creeper creeper ? !creeper.isPowered()
                : (living instanceof Pig || living instanceof Villager || living instanceof MushroomCow) && this.transformed.add(living.getUUID());
    }

    private void shock(ServerLevel level, LivingEntity living) {
        if (SpellMatter.isCaged(living)) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, living.getX(), living.getY(0.5), living.getZ(), 4, 0.3, 0.5, 0.3, 0.05);
            return;
        }
        if (transforms(living)) {
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                living.thunderHit(level, bolt);
            }
        } else {
            living.hurtServer(level, level.damageSources().lightningBolt(),
                    (float) this.influence.shock(living.isInWaterOrRain() || SpellMatter.wearsMetal(living)));
        }
    }

    void soak(ServerLevel level, BlockPos pos) {
        if (concerns(pos) && !this.steam.contains(pos)) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SpellDetectorBlockEntity detector) {
                feltBy(detector);
            }
            if (BlockReactions.blows(this.influence) && level.isLoaded(pos) && level.getBlockState(pos).is(BlockTags.FIRE)
                    && Mixture.fan(level, pos, flow(Vec3.atCenterOf(pos)), this.caster)) {
                return;
            }
            this.matter.soak(level, pos, TOUCH_INTERVAL);
            leaveTrace(level, pos);
        }
    }

    /** Tells a detector that it reaches what this spell is and does. */
    void feltBy(SpellDetectorBlockEntity detector) {
        detector.feel(this.seal.element());
        if (this.steam.contains(detector.getBlockPos())) {
            detector.feel(SpellEffect.STEAMS);
        } else {
            SpellEffect.of(this.influence).forEach(detector::feel);
        }
    }

    /** Same, for something that it does there only. */
    void feltAt(ServerLevel level, BlockPos pos, SpellEffect effect) {
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SpellDetectorBlockEntity detector) {
            detector.feel(this.seal.element());
            detector.feel(effect);
        }
    }

    private void leaveTrace(ServerLevel level, BlockPos pos) {
        TraceKind kind = TraceKind.of(this.influence, BlockReactions.blows(this.influence));
        if (kind == null || !level.isLoaded(pos) || level.isEmptyBlock(pos) || !Traces.areOn(level) || !level.mayInteract(this.caster, pos)) {
            return;
        }
        boolean grains = SpellGrains.throwsAny(shape());
        Vec3 middle = Vec3.atCenterOf(pos);
        int faces = 0;
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            boolean hit = grains ? this.grains.passes(beside.getX(), beside.getY(), beside.getZ(), this.age) : side.getUnitVec3().dot(this.center.subtract(middle)) > 0.0;
            if (hit && !level.getBlockState(beside).isFaceSturdy(level, beside, side.getOpposite())) {
                faces |= 1 << side.ordinal();
            }
        }
        int most = TraceKind.strength(this.power, this.center.distanceTo(middle) / (shape().size() + this.radius + 0.5));
        Traces.mark(level, pos, kind, most, faces, flow(middle));
        if (kind == TraceKind.FROSTED && most >= SPIKY && this.influence.temperature() <= BITTER && level.getRandom().nextInt(SPIKE_CHANCE) == 0) {
            growIce(level, pos);
        }
    }

    /** The strongest frost stands up in spikes, which melt with it. */
    private void growIce(ServerLevel level, BlockPos ground) {
        BlockState ice = Blocks.PACKED_ICE.defaultBlockState();
        int height = 1 + level.getRandom().nextInt(3);
        if (conjured(ice) + height > MOST_SPIKES || this.center.distanceTo(Vec3.atCenterOf(ground)) < this.radius
                || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP) || level.getBlockState(ground).is(BlockTags.ICE)
                || SealManager.isInked(level, ground, Direction.UP) || !near(level, new AABB(ground.above()).expandTowards(0.0, height - 1.0, 0.0), e -> true).isEmpty()) {
            return;
        }
        if (level.getBlockState(ground.above()).is(Blocks.SNOW)) {
            // The snow that the same frost laid
            level.removeBlock(ground.above(), false);
        }
        for (int i = 1; i <= height; i++) {
            conjure(level, ground.above(i), ice);
        }
    }

    /** Which way what it throws goes by there. */
    Vec3 flow(Vec3 at) {
        Vec3 away = at.subtract(this.center);
        return this.seal.form() == Seal.Form.COLUMN || this.seal.form() == Seal.Form.PROJECTION || away.length() < 0.1 ? this.aim
                : away.normalize().scale(this.seal.form() == Seal.Form.PULL ? -1.0 : 1.0);
    }

    /** Whether it runs, and throws grains. */
    boolean throwsMatter() {
        return !isInert() && !this.barren && !this.undone && !this.asleep && SpellGrains.throwsAny(shape());
    }

    /** Every block that its grains fly through or hit right now. */
    List<BlockPos> cells() {
        List<BlockPos> cells = new ArrayList<>();
        this.grains.forEach(this.age, (x, y, z) -> cells.add(new BlockPos(x, y, z)));
        return cells;
    }

    /** Where it has turned to steam with another spell, and does nothing else. */
    Set<BlockPos> steam() {
        return this.steam;
    }

    /** How many blocks like that one it holds. */
    int conjured(BlockState state) {
        return (int) this.conjured.values().stream().filter(change -> change[0] == state).count();
    }

    /** How far its grains go at most. */
    double farthest() {
        return Math.min(MAX_RANGE, shape().size() + this.radius + SpellVisual.RAIN_HEIGHT);
    }

    private boolean concerns(BlockPos pos) {
        return (!this.seal.keepsToBearer() || this.wearer == null && isOn(pos, this.side)) && this.seal.count(SpellSign.DIAMOND) == 0 && covers(Vec3.atCenterOf(pos));
    }

    /** Whether its lightning runs through that block right now. */
    boolean electrifies(BlockPos pos) {
        return this.age - this.currentAge <= 2 * TOUCH_INTERVAL && this.current.contains(pos);
    }

    /** Whether the matter it throws goes through that block, or hits it, right now. */
    boolean reaches(BlockPos pos) {
        return !isInert() && !this.undone && !this.asleep && concerns(pos)
                && (this.grains.passes(pos.getX(), pos.getY(), pos.getZ(), this.age) || this.grains.strikes(pos.getX(), pos.getY(), pos.getZ(), this.age));
    }

    private void lightUp(ServerLevel level) {
        // Twice the strength is four levels brighter
        int brightness = (int) Math.clamp(Math.round(11.0 + 4.0 * Math.log(this.seal.intensity()) / Math.log(2.0)), 3, 15);
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, brightness);
        double length = this.ribbon.isDrawn() ? this.geometry.ribbonLength() : switch (this.seal.form()) {
            case COLUMN -> this.seal.reversed() ? 0.5 : this.geometry.columnLength();
            case LEVITATION -> 1.0 + 0.5 * this.power;
            default -> 0.5;
        };
        Vec3 exhaust = exhaust();
        for (double d = length; d > 0.0; d -= 4.0) {
            conjure(level, uncovered(level, BlockPos.containing(this.center.add((exhaust == null ? this.aim : exhaust).scale(d)))), light);
        }
        conjure(level, uncovered(level, BlockPos.containing(this.center.add(this.normal.scale(0.4)))), light);
    }

    /** Light comes out between the stones laid over the seal, unless they leave no gap. */
    private BlockPos uncovered(ServerLevel level, BlockPos pos) {
        BlockPos out = pos;
        for (int i = 0; i < SEEPS && !level.getBlockState(out).isAir(); i++) {
            if (level.getBlockState(out).isSolidRender()) {
                return pos;
            }
            out = out.relative(this.side);
        }
        return out;
    }

    /** One block more every few ticks, carrying whoever stands on top. */
    private void growPillar(ServerLevel level, double length) {
        if (this.age % 4 != 0 || this.layers >= this.geometry.pillarHeight()) {
            return;
        }
        BlockPos pos = BlockPos.containing(this.center.add(this.normal.scale(0.4)).add(this.aim.scale(this.wearer == null ? this.layers : 0)));
        if (this.wearer == null && this.conjured.containsKey(pos)) {
            // Slanted, two steps may end in the same block
            this.layers++;
            return;
        }
        if (!level.getBlockState(pos).isAir()) {
            return;
        }
        if (!liftFrom(level, new AABB(pos))) {
            return;
        }
        BlockState raised = build(level, pos);
        this.layers++;
        if (raised != null) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(raised));
        }
    }

    /** Puts whoever is there on top. Returns false if that would bury someone. */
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

    /** A whole layer at a time, so that what stands on it stays level. */
    private void raiseGround(ServerLevel level) {
        if (this.age % 4 != 0 || this.layers >= this.geometry.pillarHeight()) {
            return;
        }
        double radius = this.geometry.plateauRadius();
        BlockPos middle = BlockPos.containing(this.center.add(this.normal.scale(0.4 + this.layers)));
        int r = (int) Math.ceil(radius);
        List<BlockPos> layer = new ArrayList<>();
        for (int u = -r; u <= r; u++) {
            for (int v = -r; v <= r; v++) {
                BlockPos pos = BlockPos.containing(Vec3.atCenterOf(middle).add(this.uAxis.scale(u)).add(this.vAxis.scale(v)));
                Vec3 offset = Vec3.atCenterOf(pos).subtract(this.center);
                if (offset.subtract(this.normal.scale(offset.dot(this.normal))).length() <= radius && level.isLoaded(pos) && level.getBlockState(pos).isAir()) {
                    layer.add(pos);
                }
            }
        }
        // Something hard over it stops the whole of it
        if (layer.isEmpty() || !level.getBlockState(middle).isAir()) {
            return;
        }
        for (BlockPos pos : layer) {
            if (!liftFrom(level, new AABB(pos))) {
                return;
            }
        }
        layer.forEach(pos -> build(level, pos));
        this.layers++;
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, middle, Block.getId(level.getBlockState(middle)));
    }

    /** One more block of its walls, pillars and platforms. Returns null if it could not be there. */
    @Nullable BlockState build(ServerLevel level, BlockPos pos) {
        BlockState block = this.matterBehind == null ? madeOf() : this.matterBehind.next();
        if (block == null) {
            return null;
        }
        // Bound, sand needs no packing to stand
        boolean loose = this.seal.count(SpellSign.BINDING) > 0 && this.influence.hardness() <= 0.0;
        if (!conjure(level, pos, loose ? EarthMatter.loose(block) : block)) {
            return null;
        }
        if (this.matterBehind != null) {
            this.matterBehind.made(block);
        }
        return block;
    }

    private BlockState madeOf() {
        return switch (this.seal.element()) {
            case BRIDGE -> Blocks.GLASS.defaultBlockState();
            case CLOUD -> ModBlocks.CLOUD.get().defaultBlockState();
            default -> Blocks.PACKED_ICE.defaultBlockState();
        };
    }

    private void raisePlatform(ServerLevel level) {
        Vec3 middle = this.center.add(this.aim.scale(1.5 + this.power));
        int r = (int) Math.min(4, Math.floor(this.power));
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-r, 0, -r), BlockPos.containing(middle).offset(r, 0, r))) {
            if (near(level, new AABB(pos), e -> true).isEmpty()) {
                build(level, pos);
            }
        }
    }

    /** Returns false if there is no room for it. */
    boolean conjure(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState before = level.isLoaded(pos) ? level.getBlockState(pos) : null;
        if (before != null && before.isAir() && level.isInWorldBounds(pos) && covers(Vec3.atCenterOf(pos)) && level.mayInteract(this.caster, pos)) {
            // There may have been water before the spell made room for air
            BlockState[] earlier = this.conjured.get(pos);
            this.conjured.put(pos.immutable(), new BlockState[]{state, earlier == null ? before : earlier[1]});
            ConjuredBlocks.remember(level, pos, state, earlier == null ? before : earlier[1]);
            level.setBlockAndUpdate(pos, state);
            return true;
        }
        return false;
    }

    /** Pulling only affects matter akin to the sigil. */
    private boolean isSameNature(Entity entity) {
        return switch (this.seal.element()) {
            case WIND, AIR, UPDRAFT, WHIRLWIND -> true;
            case WATER, CLOUD -> entity.isInWaterOrRain();
            case SWORD -> entity instanceof ItemEntity item && item.getItem().is(ItemTags.SWORDS);
            case WAVES -> entity.isInWater();
            case GUIDANCE, CALLING -> entity instanceof LivingEntity;
            case BRIDGE -> entity instanceof ItemEntity item && item.getItem().getItem() instanceof BlockItem;
            case DOORWAY -> true;
            case REPETITION -> entity instanceof ItemEntity;
            case SELECTION, SHELTER, BEARER -> true;
            case CONCEALMENT -> entity instanceof LivingEntity;
            case FLOWER, WATER_DRAGON_FLOWER, LIGHT_FLOWER, WATER_ROSE -> entity instanceof Animal || entity instanceof WaterAnimal;
            case FIRE, SMOKE -> entity.isOnFire() || entity.fireImmune();
            case EARTH, SAND -> entity instanceof ItemEntity || entity instanceof FallingBlockEntity;
            case LIGHT, FLICKER -> entity.isCurrentlyGlowing();
            case ICE -> entity.isFreezing();
            case LIGHTNING -> entity instanceof LivingEntity living && SpellMatter.wearsMetal(living) || entity instanceof ItemEntity item && item.getItem().is(MAGNETIC);
            case PURIFICATION -> entity instanceof ItemEntity item && !SpellMatter.purified(item.getItem()).isEmpty();
        };
    }

    private ParticleOptions particle() {
        return switch (this.seal.element()) {
            case FIRE -> ParticleTypes.FLAME;
            case WATER, WAVES, WATER_DRAGON_FLOWER, WATER_ROSE -> ParticleTypes.SPLASH;
            case WIND, AIR, UPDRAFT, WHIRLWIND, CLOUD -> ParticleTypes.CLOUD;
            case EARTH -> new BlockParticleOption(ParticleTypes.BLOCK, this.matterBehind != null && !this.matterBehind.isEmpty() ? this.matterBehind.pick(Math.random()) : Blocks.COARSE_DIRT.defaultBlockState());
            case SAND -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
            case SMOKE -> ParticleTypes.LARGE_SMOKE;
            case LIGHT, FLICKER, GUIDANCE, BRIDGE -> ParticleTypes.END_ROD;
            case SWORD -> ParticleTypes.CRIT;
            case CALLING -> ParticleTypes.NOTE;
            case DOORWAY -> ParticleTypes.REVERSE_PORTAL;
            case REPETITION, SELECTION, SHELTER, BEARER -> ParticleTypes.ENCHANT;
            case CONCEALMENT -> ParticleTypes.SMOKE;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            case PURIFICATION, FLOWER, LIGHT_FLOWER -> ParticleTypes.HAPPY_VILLAGER;
        };
    }

    private SoundEvent sound() {
        return switch (this.seal.element()) {
            case FIRE -> SoundEvents.FIRECHARGE_USE;
            case WATER, WAVES, WATER_DRAGON_FLOWER, WATER_ROSE -> SoundEvents.BUCKET_EMPTY;
            case WIND, AIR, UPDRAFT, WHIRLWIND, CLOUD -> SoundEvents.BREEZE_JUMP;
            case EARTH, SAND -> SoundEvents.BRUSH_GRAVEL_COMPLETED;
            case SMOKE -> SoundEvents.FIRE_EXTINGUISH;
            case LIGHT, FLICKER -> SoundEvents.BEACON_ACTIVATE;
            case ICE -> SoundEvents.SNOWBALL_THROW;
            case LIGHTNING -> SoundEvents.LIGHTNING_BOLT_IMPACT;
            case SWORD -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case CALLING -> SoundEvents.BELL_BLOCK;
            case GUIDANCE -> SoundEvents.LODESTONE_COMPASS_LOCK;
            case BRIDGE -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case DOORWAY -> SoundEvents.CHORUS_FRUIT_TELEPORT;
            case REPETITION, SELECTION, SHELTER, BEARER -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case CONCEALMENT -> SoundEvents.ILLUSIONER_MIRROR_MOVE;
            case PURIFICATION, FLOWER, LIGHT_FLOWER -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
    }

    // ------------------------------------------------------------------ helpers

    private void particles(ServerLevel level, Vec3 at, int count, double spread) {
        if (this.age % PARTICLE_INTERVAL != 0) {
            return;
        }
        level.sendParticles(particle(), at.x, at.y, at.z, count, spread, spread, spread, 0.01);
    }

    Vec3 onSurface(double angle) {
        return this.uAxis.scale(Math.cos(angle)).add(this.vAxis.scale(Math.sin(angle)));
    }

    /** Direction of a clockwise turn, seen on the drawing, for something at {@code offset} from the center. */
    private Vec3 whirl(Vec3 offset) {
        Vec3 u = this.uAxis;
        Vec3 v = this.vAxis;
        return u.scale(-offset.dot(v)).add(v.scale(offset.dot(u))).normalize();
    }

    static Vec3 middle(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    /** Moves what is in the spell, as its signs allow. The reach is that of the spell around its middle. */
    private void carry(Entity entity, Vec3 wanted, double share, Vec3 middle, double reach) {
        if (this.influence.stills()) {
            if (!(entity instanceof LivingEntity)) {
                entity.setDeltaMovement(0.0, entity.getGravity(), 0.0);
                entity.needsSync = true;
                return;
            }
        }
        Vec3 way = wanted;
        if (this.influence.wave() > 0.0) {
            // Crests run outwards, one after the other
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
            // Slower near the middle, where turns are tight
            double turning = Math.min(this.influence.swirl() * (0.25 + 0.2 * this.power), 0.1 + 0.35 * far);
            Vec3 around = whirl(out).scale(turning * this.geometry.turning());
            Vec3 outwards = out.normalize();
            if (!(entity instanceof Player) && !this.influence.holds() && far > 0.0) {
                // Round and round rather than flung away: kept on a circle inside the spell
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

    /** Brings the entity's speed closer to the wanted one; players are moved by their own game, so they are told. */
    static void push(Entity entity, Vec3 wanted, double share) {
        if (wanted.lengthSqr() < 1.0E-6 || entity.isPassenger()) {
            return;
        }
        Vec3 now = entity instanceof ServerPlayer player ? player.getKnownMovement() : entity.getDeltaMovement();
        // Only the part of the speed along the push changes, so that one can still walk across
        Vec3 way = wanted.normalize();
        double missing = wanted.length() - now.dot(way);
        if (missing > 0.0) {
            entity.setDeltaMovement(now.add(way.scale(missing * share)));
            entity.needsSync = true;
            entity.syncVelocity = entity instanceof ServerPlayer;
        }
    }
}
