package com.witchatelier.mc.magic.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.spell.Conduction;
import com.witchatelier.core.magic.spell.Conduction.Warmth;
import com.witchatelier.core.magic.spell.Current;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.item.HeatTransfer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Heat and cold that spells leave in what conducts them, see {@link Matter}. Only the sources are kept: the way from
 * them to each block is looked for again when a block on it changes, and {@link Conduction} tells the rest. What
 * the heat will do to a block is known in advance, down to the tick. Lightning heats all that it runs through too, by itself.
 */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public final class HeatField extends SavedData {
    /** A source that no spell has fed for that long is gone, in ticks. */
    private static final int LINGERS = 60;
    /** Least time between two searches from the same source: whoever plays with its blocks does not slow the game down. */
    private static final int SEARCH_INTERVAL = 10;
    /** Nor does a huge mass of metal: a search waits for this many times what the last one took. */
    private static final int REST = 20;
    private static final long TICK = 50_000_000L;
    private static final int TOUCH_INTERVAL = 10;
    private static final int EDGE_INTERVAL = 20;
    /** Blocks that each source looks at again every tick: commands and structures change some without a word to their neighbors. */
    private static final int LOOKS = 128;
    /** Before trying again to set something ablaze. */
    private static final int AGAIN = 10;
    /** Times that a source came and went, that still matter. */
    private static final int MOST_SWITCHES = 16;
    /** Even water is cold again after that long, in ticks. */
    private static final int FORGOTTEN = 6000;

    private static final Codec<HeatField> CODEC = Source.CODEC.listOf().xmap(HeatField::new, field -> field.sources.values().stream().filter(source -> !source.isElectric()).toList());
    private static final SavedDataType<HeatField> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "heat"), HeatField::new, CODEC);

    /**
     * What a seal is drawn on, and which side of it: the same drawing made again goes on where it was.
     *
     * @param electric for the heat of its lightning. That is not saved: it comes back with the spell
     */
    record Place(BlockPos pos, Direction side, boolean electric) {
        private static final Codec<Place> CODEC = RecordCodecBuilder.create(place -> place.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Place::pos), Direction.CODEC.fieldOf("side").forGetter(Place::side)).apply(place, (pos, side) -> new Place(pos, side, false)));
    }

    private record Due(long time, BlockPos pos) {
    }

    /** On the way of the search. */
    private record Step(BlockPos pos, Matter matter, double cooling, double loss, double resistance, double capacity) {
    }

    private static final class Source {
        private static final Codec<Source> CODEC = RecordCodecBuilder.create(source -> source.group(
                Place.CODEC.fieldOf("place").forGetter(s -> s.place),
                Codec.INT.fieldOf("temperature").forGetter(s -> s.temperature),
                BlockPos.CODEC.listOf().fieldOf("contacts").forGetter(s -> List.copyOf(s.contacts)),
                Codec.LONG.listOf().fieldOf("switches").forGetter(s -> List.copyOf(s.switches))).apply(source, Source::new));

        private final Place place;
        private int temperature;
        /** Of the lightning, if it is what heats. */
        private double amperes;
        /** Blocks that the spell itself touches. */
        private final Set<BlockPos> contacts;
        /** When it came, went, came back... */
        private final List<Long> switches;
        private long fed;
        /** Not before that. */
        private long nextSearch;
        private boolean stale = true;
        /** Of the spell, once it runs. */
        private @Nullable SpellMatter matter;
        /** What conducts. */
        private Map<BlockPos, Warmth> warm = Map.of();
        /** Same, and what it touches: as hot as the hottest conductor next to it. */
        private Map<BlockPos, Warmth> felt = Map.of();
        /** What the spell touches and does not conduct: hot on its surface only, for a few seconds. */
        private Map<BlockPos, Warmth> skin = Map.of();
        /** Everything that the search looked at, as it was. */
        private Map<BlockPos, BlockState> seen = Map.of();
        /** Those that are still to be looked at again, before starting over. */
        private Iterator<Map.Entry<BlockPos, BlockState>> unchecked = Collections.emptyIterator();
        /** Where it stopped because nothing is loaded there. */
        private final Set<BlockPos> edges = new HashSet<>();
        private final PriorityQueue<Due> due = new PriorityQueue<>(Comparator.comparingLong(Due::time));
        /** Around the blocks that can hurt. */
        private @Nullable AABB harmful;

        private Source(Place place, int temperature, Collection<BlockPos> contacts, List<Long> switches) {
            this.place = place;
            this.temperature = temperature;
            this.contacts = new HashSet<>(contacts);
            this.switches = new ArrayList<>(switches);
        }

        private boolean isElectric() {
            return this.place.electric;
        }

        private boolean isOn() {
            return this.switches.size() % 2 == 1;
        }

        private double difference() {
            return this.temperature - Influence.AMBIENT;
        }

        private void turn(long now) {
            this.switches.add(now);
            if (this.switches.size() > MOST_SWITCHES) {
                this.switches.subList(0, 2).clear();
            }
        }

        /** Degrees above the air, or below. */
        private double warmth(BlockPos pos, long now) {
            Warmth inside = this.felt.get(pos);
            Warmth outside = this.skin.get(pos);
            return difference() * Math.max(inside == null ? 0.0 : inside.share() * inside.progress(this.switches, now),
                    outside == null ? 0.0 : outside.share() * outside.progress(this.switches, now));
        }
    }

    private final Map<Place, Source> sources = new HashMap<>();

    private HeatField() {
    }

    private HeatField(List<Source> sources) {
        sources.forEach(source -> this.sources.put(source.place, source));
    }

    static HeatField of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    // ------------------------------------------------------------------ what happens to it

    /** A spell heats, or cools, some blocks. To be called again and again for as long as it does. */
    void feed(ServerLevel level, Place place, int temperature, Collection<BlockPos> touched, SpellMatter matter) {
        long now = level.getGameTime();
        List<BlockPos> contacts = touched.stream().filter(pos -> level.isLoaded(pos) && holdsHeat(level, pos, level.getBlockState(pos))).toList();
        Source source = this.sources.get(place);
        if (contacts.isEmpty()) {
            return;
        }
        if (source == null || source.temperature > Influence.AMBIENT != temperature > Influence.AMBIENT) {
            source = new Source(place, temperature, contacts, List.of(now));
            this.sources.put(place, source);
            setDirty();
        }
        source.matter = matter;
        source.fed = now;
        if (!source.isOn()) {
            // The ways are still known
            source.turn(now);
            foresee(level, source);
            setDirty();
        }
        if (source.contacts.addAll(contacts) || source.temperature != temperature) {
            source.temperature = temperature;
            source.stale = true;
            setDirty();
        }
    }

    /** Whether it conducts, or else can be stood on. */
    private static boolean holdsHeat(ServerLevel level, BlockPos pos, BlockState state) {
        return Matter.of(state).conductsHeat() || !state.isAir() && !state.getCollisionShape(level, pos).isEmpty();
    }

    /** Lightning runs through some blocks: each gives off heat, as much as it resists. To be called again and again too. */
    void electrify(ServerLevel level, Place place, double amperes, Set<BlockPos> current, SpellMatter matter) {
        long now = level.getGameTime();
        Source source = this.sources.get(place);
        if (source == null) {
            source = new Source(place, Influence.AMBIENT, current, List.of(now));
            source.amperes = amperes;
            this.sources.put(place, source);
        }
        source.matter = matter;
        source.fed = now;
        if (!source.isOn()) {
            source.turn(now);
            foresee(level, source);
        }
        if (source.amperes != amperes || !source.contacts.equals(current)) {
            source.amperes = amperes;
            source.contacts.clear();
            source.contacts.addAll(current);
            source.stale = true;
        }
    }

    @SubscribeEvent
    static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (Source source : of(level).sources.values()) {
            // Most updates change nothing, or are elsewhere
            BlockState before = source.stale ? null : source.seen.get(event.getPos());
            if (before != null && before != event.getState()) {
                source.stale = true;
            }
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            HeatField field = of(level);
            if (!field.sources.isEmpty()) {
                field.tick(level);
            }
        }
    }

    private void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (Iterator<Source> it = this.sources.values().iterator(); it.hasNext(); ) {
            Source source = it.next();
            boolean loaded = level.isLoaded(source.place.pos);
            if (source.fed == 0 || !loaded) {
                // Its spell is only out of sight, or not back yet
                source.fed = now;
            }
            if (source.isOn() && now - source.fed > LINGERS) {
                source.turn(now);
                source.due.clear();
                setDirty();
            }
            if (!source.isOn() && isCold(source, now)) {
                it.remove();
                setDirty();
                continue;
            }
            if (now % EDGE_INTERVAL == 0 && source.edges.stream().anyMatch(level::isLoaded)) {
                source.stale = true;
            }
            if (!source.stale) {
                source.stale = hasChanged(level, source);
            }
            if (loaded && source.stale && now >= source.nextSearch) {
                long began = System.nanoTime();
                if (source.isElectric()) {
                    resist(level, source);
                } else {
                    search(level, source);
                }
                source.nextSearch = now + Math.max(SEARCH_INTERVAL, REST * (System.nanoTime() - began) / TICK);
                foresee(level, source);
            }
        }
        // These may change blocks, and so the sources
        for (Source source : List.copyOf(this.sources.values())) {
            while (source.matter != null && !source.due.isEmpty() && source.due.peek().time <= now) {
                react(level, source, source.due.remove().pos, now);
            }
        }
        if (now % TOUCH_INTERVAL == 0) {
            touch(level, now);
        }
    }

    private static boolean hasChanged(ServerLevel level, Source source) {
        if (!source.unchecked.hasNext()) {
            source.unchecked = source.seen.entrySet().iterator();
        }
        for (int i = 0; i < LOOKS && source.unchecked.hasNext(); i++) {
            Map.Entry<BlockPos, BlockState> block = source.unchecked.next();
            if (level.isLoaded(block.getKey()) && level.getBlockState(block.getKey()) != block.getValue()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCold(Source source, long now) {
        if (now - source.switches.getLast() > FORGOTTEN) {
            return true;
        }
        double left = Math.abs(source.difference());
        return !source.stale && Stream.concat(source.warm.values().stream(), source.skin.values().stream()).allMatch(warmth -> left * warmth.share() * warmth.progress(source.switches, now) < Conduction.LEAST);
    }

    // ------------------------------------------------------------------ where it goes

    /** From the hottest to the coldest, until there is no difference left with the air. */
    private static void search(ServerLevel level, Source source) {
        source.stale = false;
        source.edges.clear();
        double difference = Math.abs(source.difference());
        double farthest = Math.log(difference / Conduction.LEAST);
        Map<BlockPos, Warmth> warm = new HashMap<>();
        Map<BlockPos, Warmth> felt = new HashMap<>();
        Map<BlockPos, BlockState> seen = new HashMap<>();
        Map<BlockState, Matter> matters = new IdentityHashMap<>();
        PriorityQueue<Step> next = new PriorityQueue<>(Comparator.comparingDouble(Step::loss));
        Map<BlockPos, Warmth> skin = new HashMap<>();
        for (BlockPos pos : source.contacts) {
            if (!step(level, source, pos, null, difference, farthest, seen, matters, next)) {
                BlockState state = state(level, source, pos, seen);
                if (state != null && holdsHeat(level, pos, state)) {
                    Matter matter = matters.get(state);
                    skin.put(pos, Warmth.inside(1.0, Conduction.SKIN * matter.heatCapacity(), cooling(level, source, pos, state, matter, seen, matters)));
                }
            }
        }
        while (!next.isEmpty()) {
            Step step = next.remove();
            if (warm.containsKey(step.pos)) {
                continue;
            }
            Warmth warmth = Warmth.after(step.loss, step.resistance, step.capacity, step.matter.heatCapacity(), step.cooling);
            warm.put(step.pos, warmth);
            felt.put(step.pos, warmth);
            for (Direction side : Direction.values()) {
                BlockPos beside = step.pos.relative(side);
                if (!warm.containsKey(beside) && !step(level, source, beside, step, difference, farthest, seen, matters, next)) {
                    // The first to get there is the hottest
                    felt.putIfAbsent(beside, warmth);
                }
            }
        }
        settle(source, warm, felt, skin, seen);
    }

    /** What lightning gives off in each block that it runs through. */
    private static void resist(ServerLevel level, Source source) {
        source.stale = false;
        source.edges.clear();
        Map<BlockPos, BlockState> seen = new HashMap<>();
        Map<BlockState, Matter> matters = new IdentityHashMap<>();
        Map<BlockPos, Double> rises = new HashMap<>();
        Map<BlockPos, Double> coolings = new HashMap<>();
        for (BlockPos pos : source.contacts) {
            BlockState state = state(level, source, pos, seen);
            Matter matter = state == null ? Matter.INSULATOR : matters.computeIfAbsent(state, Matter::of);
            if (matter.conductsElectricity()) {
                double cooling = cooling(level, source, pos, state, matter, seen, matters);
                double rise = Conduction.rise(new Current(source.amperes, matter.electricResistance()).watts(), cooling);
                rises.put(pos, Math.min(rise, matter.hottest() - Influence.AMBIENT));
                coolings.put(pos, cooling);
            }
        }
        source.temperature = Influence.AMBIENT + (int) Math.ceil(rises.values().stream().mapToDouble(rise -> rise).max().orElse(0.0));
        Map<BlockPos, Warmth> warm = new HashMap<>();
        Map<BlockPos, Warmth> felt = new HashMap<>();
        rises.forEach((pos, rise) -> warm.put(pos, Warmth.inside(rise / source.difference(), matters.get(seen.get(pos)).heatCapacity(), coolings.get(pos))));
        warm.forEach((pos, warmth) -> {
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                if (!warm.containsKey(beside)) {
                    state(level, source, beside, seen);
                    felt.merge(beside, warmth, (one, other) -> one.share() >= other.share() ? one : other);
                }
            }
        });
        felt.putAll(warm);
        settle(source, warm, felt, Map.of(), seen);
    }

    private static void settle(Source source, Map<BlockPos, Warmth> warm, Map<BlockPos, Warmth> felt, Map<BlockPos, Warmth> skin, Map<BlockPos, BlockState> seen) {
        source.skin = skin;
        source.warm = warm;
        source.felt = felt;
        source.seen = seen;
        source.unchecked = Collections.emptyIterator();
        source.harmful = null;
        Stream.of(warm, skin).forEach(blocks -> blocks.forEach((pos, warmth) -> {
            double most = Influence.AMBIENT + source.difference() * warmth.share();
            if (most >= Influence.COOKS_FOOD || most <= Influence.FREEZES) {
                source.harmful = source.harmful == null ? new AABB(pos) : source.harmful.minmax(new AABB(pos));
            }
        }));
    }

    /** @return whether that block conducts */
    private static boolean step(ServerLevel level, Source source, BlockPos pos, @Nullable Step from, double difference, double farthest,
                                Map<BlockPos, BlockState> seen, Map<BlockState, Matter> matters, PriorityQueue<Step> next) {
        BlockState state = state(level, source, pos, seen);
        Matter matter = state == null ? Matter.INSULATOR : matters.computeIfAbsent(state, Matter::of);
        if (!matter.conductsHeat()) {
            return false;
        }
        double cooling = cooling(level, source, pos, state, matter, seen, matters);
        double loss = 0.0;
        double resistance = 0.5 * matter.heatResistance();
        double capacity = matter.heatCapacity();
        if (from != null) {
            // From the middle of one to the middle of the other
            loss = from.loss + 0.5 * (Conduction.loss(from.matter.heatResistance(), from.cooling) + Conduction.loss(matter.heatResistance(), cooling));
            resistance += from.resistance + 0.5 * from.matter.heatResistance();
            capacity += from.capacity;
        }
        if (source.difference() > 0.0 && matter.hottest() < Influence.AMBIENT + difference) {
            loss = Math.max(loss, Math.log(difference / Math.max(Conduction.LEAST, matter.hottest() - Influence.AMBIENT)));
        }
        if (loss < farthest) {
            next.add(new Step(pos, matter, cooling, loss, resistance, capacity));
        }
        return true;
    }

    /** What a block loses to the air, or to a fluid if one is there. */
    private static double cooling(ServerLevel level, Source source, BlockPos pos, BlockState state, Matter matter, Map<BlockPos, BlockState> seen, Map<BlockState, Matter> matters) {
        double cooling = Conduction.AIR;
        if (state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) {
            cooling = Math.max(cooling, matter.cooling());
            for (Direction side : Direction.values()) {
                BlockState beside = state(level, source, pos.relative(side), seen);
                if (beside != null && !beside.getFluidState().isEmpty()) {
                    cooling = Math.max(cooling, matters.computeIfAbsent(beside, Matter::of).cooling());
                }
            }
        }
        return cooling;
    }

    private static @Nullable BlockState state(ServerLevel level, Source source, BlockPos pos, Map<BlockPos, BlockState> seen) {
        BlockState known = seen.get(pos);
        if (known == null) {
            if (!level.isLoaded(pos)) {
                if (level.isInWorldBounds(pos)) {
                    source.edges.add(pos);
                }
                return null;
            }
            known = level.getBlockState(pos);
            seen.put(pos, known);
        }
        return known;
    }

    // ------------------------------------------------------------------ what it does

    /** Works out when each block will melt, catch fire or freeze. */
    private static void foresee(ServerLevel level, Source source) {
        source.due.clear();
        if (!source.isOn()) {
            return;
        }
        long now = level.getGameTime();
        double difference = source.difference();
        source.felt.forEach((pos, warmth) -> {
            BlockState state = source.seen.get(pos);
            int needed = state == null || state.isAir() || !level.isLoaded(pos) ? SpellMatter.NEVER : SpellMatter.changesAt(level, pos, state, difference > 0.0);
            if (needed != SpellMatter.NEVER) {
                long time = warmth.reaches((needed - Influence.AMBIENT) / (difference * warmth.share()), source.switches, now);
                if (time >= 0) {
                    source.due.add(new Due(time + SpellMatter.takes(needed), pos));
                }
            }
        });
    }

    private void react(ServerLevel level, Source source, BlockPos pos, long now) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        boolean hot = source.difference() > 0.0;
        int needed = SpellMatter.changesAt(level, pos, state, hot);
        if (needed == SpellMatter.NEVER) {
            return;
        }
        int temperature = (int) Math.round(temperature(pos, now));
        // Another source may work against this one
        if (hot ? temperature >= needed : temperature <= needed) {
            source.matter.conducted(level, pos, state, temperature);
        }
        if (level.getBlockState(pos) == state) {
            source.due.add(new Due(now + AGAIN, pos));
        }
    }

    /** Flames do not add up: two are no hotter than one. Heat and cold do, and so does what lightning gives off. */
    private double temperature(BlockPos pos, long now) {
        double given = 0.0;
        double hottest = 0.0;
        double coldest = 0.0;
        for (Source source : this.sources.values()) {
            double warmth = source.warmth(pos, now);
            given += source.isElectric() ? warmth : 0.0;
            hottest = source.isElectric() ? hottest : Math.max(hottest, warmth);
            coldest = Math.min(coldest, warmth);
        }
        return Influence.AMBIENT + hottest + coldest + given;
    }

    /** @param sources how many heat or cool it, @param settled what it is on its way to */
    record Reading(double temperature, double settled, int sources) {
    }

    Reading read(BlockPos pos, long now) {
        double given = 0.0;
        double hottest = 0.0;
        double coldest = 0.0;
        int count = 0;
        for (Source source : this.sources.values()) {
            Warmth warmth = source.skin.getOrDefault(pos, source.felt.get(pos));
            if (warmth != null) {
                count++;
                double settled = source.isOn() ? source.difference() * warmth.share() : 0.0;
                given += source.isElectric() ? settled : 0.0;
                hottest = source.isElectric() ? hottest : Math.max(hottest, settled);
                coldest = Math.min(coldest, settled);
            }
        }
        return new Reading(temperature(pos, now), Influence.AMBIENT + hottest + coldest + given, count);
    }

    private static boolean isUnderfoot(ServerLevel level, BlockPos pos, Entity entity) {
        return entity.getY() >= pos.getY() + level.getBlockState(pos).getCollisionShape(level, pos).max(Direction.Axis.Y) - 0.05;
    }

    private void touch(ServerLevel level, long now) {
        Set<Entity> done = new HashSet<>();
        for (Source source : List.copyOf(this.sources.values())) {
            if (source.harmful == null) {
                continue;
            }
            for (Entity entity : ActiveSeal.near(level, source.harmful.inflate(0.1), e -> e instanceof LivingEntity && !done.contains(e))) {
                double worst = Influence.AMBIENT;
                boolean underfoot = false;
                for (BlockPos pos : Mixture.touchedBy(level, entity)) {
                    double temperature = source.warm.containsKey(pos) || source.skin.containsKey(pos) ? temperature(pos, now) : Influence.AMBIENT;
                    boolean floor = isUnderfoot(level, pos, entity);
                    if (floor) {
                        temperature = Influence.AMBIENT + (temperature - Influence.AMBIENT) * HeatTransfer.of(((LivingEntity) entity).getItemBySlot(EquipmentSlot.FEET));
                    }
                    if (Math.abs(temperature - Influence.AMBIENT) > Math.abs(worst - Influence.AMBIENT)) {
                        worst = temperature;
                        underfoot = floor;
                    }
                }
                if (worst >= Influence.COOKS_FOOD || worst <= Influence.FREEZES) {
                    done.add(entity);
                    SpellMatter.touch(level, (LivingEntity) entity, (int) worst, underfoot);
                }
            }
        }
    }
}
