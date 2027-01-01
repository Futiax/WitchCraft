package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SealReader;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.InkSurface;
import com.witchatelier.mc.magic.SealBook;
import com.witchatelier.mc.block.BeastwardTabletBlock;
import com.witchatelier.mc.block.entity.SpellDetectorBlockEntity;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IntSummaryStatistics;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import com.witchatelier.mc.magic.Deeds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Turns ink into magic. Shortly after a stroke, the drawing around it is read; each closed ring starts its spell,
 * which lasts for as long as the ring is whole. Only spells that do everything at once use their ink up: it turns black
 * and is ignored from then on.
 */
public final class SealManager {
    /** Pause after the last stroke before the drawing is read. */
    private static final int READ_DELAY = 8;
    private static final int CHECK_INTERVAL = 10;
    /** Farthest a drawing is followed from the last stroke, in blocks. */
    private static final int MAX_EXTENT = 8;

    private record Face(BlockPos pos, Direction side) {
    }

    /** @param player null if it was there before */
    private record Stroke(@Nullable ServerPlayer player, long time) {
    }

    private static final Map<ServerLevel, Map<Face, Stroke>> PENDING = new HashMap<>();
    /** Grains that all the spells of a level may throw in one tick. */
    private static final int MOST_GRAINS = 1500;
    private static final int[] NO_GRAINS = new int[2];
    /** For each level, how many the last ticks called for, and how many were thrown in this one. */
    private static final Map<ServerLevel, int[]> GRAINS = new HashMap<>();
    private static final Map<ServerLevel, List<ActiveSeal>> SEALS = new HashMap<>();

    private SealManager() {
    }

    public static void onInkChanged(ServerLevel level, BlockPos pos, Direction side, ServerPlayer player) {
        PENDING.computeIfAbsent(level, k -> new LinkedHashMap<>())
                .put(new Face(pos.immutable(), side), new Stroke(player, level.getGameTime()));
    }

    /** Seals whose ink is being moved, and who will answer for the drawings it ends up in. */
    public record Disturbance(ServerLevel level, ServerPlayer caster) {
        public void readAgain(ChunkInkData.FaceKey face) {
            onInkChanged(this.level, face.pos(), face.face(), this.caster);
        }
    }

    /**
     * To be called before ink is taken away from some faces. The spells drawn there are not stopped at once, because
     * that may change blocks.
     */
    public static Disturbance disturb(ServerLevel level, Collection<ChunkInkData.FaceKey> faces) {
        ServerPlayer caster = null;
        for (ActiveSeal seal : seals(level)) {
            if (faces.stream().anyMatch(face -> seal.isOn(face.pos(), face.face()))) {
                seal.disturb();
                caster = caster == null ? seal.caster() : caster;
            }
        }
        return new Disturbance(level, caster == null ? FakePlayerFactory.getMinecraft(level) : caster);
    }

    /** Same for all the ink on a block. */
    public static void disturbBlock(ServerLevel level, BlockPos pos) {
        disturb(level, Arrays.stream(Direction.values()).map(side -> new ChunkInkData.FaceKey(pos.immutable(), side)).filter(face -> inkOn(level, pos, face.face()) != null).toList());
    }

    /** Seals whose ring is closed, whether or not they could be read. */
    public static List<ActiveSeal> seals(ServerLevel level) {
        return List.copyOf(SEALS.getOrDefault(level, List.of()));
    }

    /** Asked for each raindrop: most of the time there is nothing to look through. */
    static boolean shelters(ServerLevel level, BlockPos pos) {
        return everySeal(level).anyMatch(seal -> seal.shelters(pos));
    }

    /** Whether a spell keeps loose matter from falling there. */
    public static boolean binds(ServerLevel level, BlockPos pos) {
        return everySeal(level).anyMatch(seal -> isLoaded(level, seal) && seal.binds(pos));
    }

    /** Lays the soft beds again, after {@link com.witchatelier.core.magic.spell.BedShape} changed. */
    public static void layBedsAgain(ServerLevel level) {
        seals(level).stream().filter(seal -> isLoaded(level, seal) && seal.laysBed()).forEach(seal -> seal.startAgain(level));
    }

    /** Those drawn on blocks, and those under someone's feet. */
    static Stream<ActiveSeal> everySeal(ServerLevel level) {
        return Stream.concat(SEALS.getOrDefault(level, List.of()).stream(), JoinedFeet.seals(level));
    }

    /** Lets a detector feel the spells whose matter reaches it right now. */
    public static void feel(ServerLevel level, SpellDetectorBlockEntity detector) {
        BlockPos pos = detector.getBlockPos();
        everySeal(level).filter(seal -> isLoaded(level, seal) && seal.reaches(pos)).toList().forEach(seal -> seal.feltBy(detector));
    }

    /** The closest other running seal of the same caster that fits, loaded or not. */
    static @Nullable ActiveSeal nearest(ServerLevel level, ActiveSeal from, Predicate<ActiveSeal> fits) {
        return SEALS.getOrDefault(level, List.of()).stream()
                .filter(s -> s != from && !s.isInert() && !s.isDisturbed() && areFromSameCaster(s, from) && fits.test(s))
                .min(Comparator.comparingDouble(s -> s.center().distanceToSqr(from.center()))).orElse(null);
    }

    /** Nobody knows any more who drew what was already there when the world was loaded. */
    private static boolean areFromSameCaster(ActiveSeal first, ActiveSeal second) {
        return first.caster() instanceof FakePlayer || second.caster() instanceof FakePlayer || first.caster().getUUID().equals(second.caster().getUUID());
    }

    /** Whether an opposite spell runs close enough to undo this one: at most a block between their rings. */
    static boolean isOpposed(ServerLevel level, ActiveSeal seal) {
        return SEALS.getOrDefault(level, List.of()).stream()
                .anyMatch(s -> s != seal && !s.isInert() && !s.isDisturbed() && !s.isAsleep() && s.side() == seal.side() && s.seal().opposes(seal.seal())
                        && s.center().distanceTo(seal.center()) <= s.radius() + seal.radius() + 1.0);
    }

    /** Share of its grains that each spell may throw, so that a crowd of them does not slow the game down. */
    static double grainShare(ServerLevel level) {
        int[] grains = GRAINS.getOrDefault(level, NO_GRAINS);
        return grains[0] <= MOST_GRAINS ? 1.0 : (double) MOST_GRAINS / grains[0];
    }

    static void countGrains(ServerLevel level, int thrown) {
        GRAINS.computeIfAbsent(level, k -> new int[2])[1] += thrown;
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        int[] grains = GRAINS.get(level);
        if (grains != null) {
            // The usual number is worked out again from what was thrown and the share it was
            double share = grainShare(level);
            grains[0] = (int) (0.5 * grains[0] + 0.5 * grains[1] / share);
            grains[1] = 0;
        }
        ConjuredBlocks.takeOrphansBack(level);
        List<ActiveSeal> seals = SEALS.computeIfAbsent(level, k -> new ArrayList<>());
        for (ActiveSeal seal : List.copyOf(seals)) {
            if (!isLoaded(level, seal)) {
                continue;
            }
            if (seal.isDisturbed() || level.getGameTime() % CHECK_INTERVAL == 0 && !isClosed(level, seal)) {
                seal.stop(level);
                seals.remove(seal);
                // They work as one
                seal.partners().forEach(ActiveSeal::disturb);
                if (isWhole(level, seal.side(), seal.ring())) {
                    // Only its symbols, or what it was linked to or nested in, are gone
                    onInkChanged(level, seal.ring().keySet().iterator().next(), seal.side(), seal.caster());
                }
                continue;
            }
            if (!seal.isInert() && !seal.tick(level)) {
                finish(level, seal, InkSurface.blocks(level, seal.side()));
                seals.remove(seal);
            }
        }
        Mixture.act(level);
        Traces.tick(level);
        readPending(level, seals);
    }

    /** Only the ink is saved, not the spells: they end cleanly with the server, and start again with {@link #onChunkLoad}. */
    public static void onServerStopping(ServerStoppingEvent event) {
        for (Map.Entry<ServerLevel, List<ActiveSeal>> entry : SEALS.entrySet()) {
            for (ActiveSeal seal : entry.getValue()) {
                seal.stop(entry.getKey());
            }
        }
        SEALS.clear();
        PENDING.clear();
        GRAINS.clear();
        ConjuredBlocks.clear();
        Smoke.clear();
        Traces.clear();
    }

    /** Seals drawn before the world was last closed go on. */
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.isNewChunk() || !event.getChunk().hasData(ModAttachments.CHUNK_INK)) {
            return;
        }
        event.getChunk().getData(ModAttachments.CHUNK_INK).faces().forEach((face, grid) -> {
            // Those that were only out of sight are still known
            if (grid.hasFreshInk() && SEALS.getOrDefault(level, List.of()).stream().noneMatch(seal -> seal.isOn(face.pos(), face.face()))) {
                PENDING.computeIfAbsent(level, k -> new LinkedHashMap<>()).putIfAbsent(new Face(face.pos(), face.face()), new Stroke(null, level.getGameTime()));
            }
        });
    }

    private static void readPending(ServerLevel level, List<ActiveSeal> seals) {
        Map<Face, Stroke> pending = PENDING.get(level);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        List<Map.Entry<Face, Stroke>> ready = new ArrayList<>();
        for (Iterator<Map.Entry<Face, Stroke>> it = pending.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Face, Stroke> entry = it.next();
            if (level.getGameTime() - entry.getValue().time() >= READ_DELAY) {
                ready.add(Map.entry(entry.getKey(), entry.getValue()));
                it.remove();
            }
        }
        List<Drawing> done = new ArrayList<>();
        for (Map.Entry<Face, Stroke> entry : ready) {
            Face face = entry.getKey();
            // Strokes over several blocks are usually one drawing
            if (level.isLoaded(face.pos()) && done.stream().noneMatch(d -> d.side() == face.side() && d.blocks().contains(face.pos()))) {
                ServerPlayer player = entry.getValue().player();
                if (level.getBlockState(face.pos()).getBlock() instanceof BeastwardTabletBlock) {
                    if (BeastwardTabletBlock.syncWard(level, face.pos(), face.side(), player)) {
                        continue;
                    }
                }
                Drawing drawing = Drawing.around(level, face.pos(), face.side());
                done.add(drawing);
                read(level, drawing, player == null ? FakePlayerFactory.getMinecraft(level) : player, seals);
            }
        }
    }

    private static void read(ServerLevel level, Drawing drawing, ServerPlayer player, List<ActiveSeal> seals) {
        List<SealReader.Found> all = SealReader.find(drawing.ink(), drawing.width(), drawing.height());
        Component news = null;
        Map<Integer, List<ActiveSeal>> groups = new HashMap<>();
        Map<ActiveSeal, SealReader.Found> running = new LinkedHashMap<>();
        Set<ActiveSeal> fresh = new HashSet<>();
        for (SealReader.Found found : all) {
            Seal seal = found.seal();
            Map<BlockPos, BitSet> around = drawing.byBlock(found.around());
            Map<BlockPos, BitSet> ring = drawing.byBlock(seal.ring());
            Map<BlockPos, BitSet> content = drawing.byBlock(seal.content());
            ActiveSeal known = seals.stream().filter(s -> s.side() == drawing.side() && s.sharesRing(ring)).findFirst().orElse(null);
            if (known != null) {
                if (!found.waiting() && known.seal().sameSpell(seal)) {
                    known.redrawn(ring, content);
                    known.enclose(around);
                    running.put(known, found);
                    continue;
                }
                known.stop(level);
                seals.remove(known);
            }
            if (found.waiting()) {
                tell(player, Component.translatable("message.witch_atelier.seal.waiting").withStyle(ChatFormatting.GRAY));
                continue;
            }
            Vec3 center = drawing.toWorld(seal.centerU(), seal.centerV());
            ActiveSeal active = new ActiveSeal(seal, drawing.side(), center, ring, content, player);
            active.enclose(around);
            if (seal.empty()) {
                // Nothing tells the magic what to become: it bursts out at once
                active.discharge(level);
                burnOut(InkSurface.blocks(level, active.side()), active);
                tell(player, Component.translatable("message.witch_atelier.seal.empty").withStyle(ChatFormatting.GRAY));
                continue;
            }
            seals.add(active);
            if (active.isInert()) {
                if (known == null || !known.isInert()) {
                    tell(player, Component.translatable("message.witch_atelier.seal.unreadable").withStyle(ChatFormatting.GRAY));
                }
            } else {
                running.put(active, found);
                fresh.add(active);
            }
        }
        // None starts before it knows the others
        running.forEach((seal, found) -> groups.computeIfAbsent(found.group(), k -> new ArrayList<>()).add(seal));
        Set<ActiveSeal> changed = new HashSet<>();
        running.forEach((seal, found) -> {
            if (seal.join(groups.get(found.group()), found.reach() / InkFaceGrid.RESOLUTION) && !fresh.contains(seal)) {
                changed.add(seal);
            }
        });
        changed.forEach(seal -> seal.startAgain(level));
        ActiveSeal main = null;
        for (Map.Entry<ActiveSeal, SealReader.Found> entry : running.entrySet()) {
            ActiveSeal active = entry.getKey();
            if (!fresh.contains(active)) {
                continue;
            }
            active.start(level);
            if (entry.getValue().isNested()) {
                Deeds.done(player, Deeds.NESTED);
            }
            // Of those that work together, the one that makes something tells best what they do
            if (main == null || !main.laysBed()) {
                main = active;
            }
        }
        if (main != null) {
            news = describe(main);
            tell(player, news);
        }
        if (news != null && !(player instanceof FakePlayer)) {
            List<InkFaceGrid> grids = drawing.blocks().stream().map(pos -> inkOn(level, pos, drawing.side())).filter(Objects::nonNull).toList();
            Component practice = SealBook.onClosed(player, drawing.side(), all, drawing.width(), grids.stream().anyMatch(InkFaceGrid::isCopied));
            // Breaking its ring and closing it again teaches nothing
            grids.forEach(grid -> grid.setCopied(true));
            tell(player, Component.empty().append(news).append(practice));
        }
    }

    static void tell(ServerPlayer player, Component message) {
        if (!player.hasDisconnected()) {
            player.sendOverlayMessage(message);
        }
    }

    /** What to tell whoever closed the ring. */
    static Component describe(ActiveSeal active) {
        Seal seal = active.seal();
        int temperature = active.influence().temperature();
        if (active.isBarren()) {
            return Component.translatable("message.witch_atelier.seal." + (seal.element() == SpellElement.SAND ? "no_sand" : "no_earth")).withStyle(ChatFormatting.GRAY);
        }
        MutableComponent name = Component.translatable("spell.witch_atelier.element." + seal.element().symbolId());
        if (active.laysBed()) {
            return active(Component.translatable("spell.witch_atelier.bed"), seal);
        }
        if (seal.figure() != null && seal.figure() != seal.element()) {
            name.append(" (").append(Component.translatable("spell.witch_atelier.element." + seal.figure().symbolId())).append(")");
        }
        if (seal.feat() != null) {
            name.append(" + ").append(Component.translatable("spell.witch_atelier.feat." + seal.feat().name().toLowerCase(Locale.ROOT)));
            return active(name, seal);
        }
        String form = seal.form().name().toLowerCase(Locale.ROOT);
        name.append(" + ").append(Component.translatable("spell.witch_atelier.form." + form));
        if (seal.reversed()) {
            name.append(" ").append(Component.translatable("spell.witch_atelier.reversed"));
        }
        if (Math.abs(temperature - Influence.AMBIENT) >= 15) {
            // Nobody can tell to the degree
            name.append(" (~" + Math.round(temperature / 10.0F) * 10 + " \u00B0C)");
        }
        return active(name, seal);
    }

    private static Component active(Component name, Seal seal) {
        return Component.translatable("message.witch_atelier.seal.active", name,
                InkNetwork.formatPercent(Math.floor(seal.precision()))).withStyle(ChatFormatting.AQUA);
    }

    private static boolean isLoaded(ServerLevel level, ActiveSeal seal) {
        return Stream.concat(seal.ring().keySet().stream(), seal.around().keySet().stream()).allMatch(level::isLoaded);
    }

    private static boolean isClosed(ServerLevel level, ActiveSeal seal) {
        return isWhole(level, seal.side(), seal.ring()) && isWhole(level, seal.side(), seal.around());
    }

    private static boolean isWhole(ServerLevel level, Direction side, Map<BlockPos, BitSet> ring) {
        for (Map.Entry<BlockPos, BitSet> entry : ring.entrySet()) {
            InkFaceGrid grid = inkOn(level, entry.getKey(), side);
            if (grid == null || level.getBlockState(entry.getKey()).isAir()) {
                return false;
            }
            BitSet pixels = entry.getValue();
            for (int i = pixels.nextSetBit(0); i >= 0; i = pixels.nextSetBit(i + 1)) {
                if (!grid.pixelAt(i % InkFaceGrid.RESOLUTION, i / InkFaceGrid.RESOLUTION).fresh()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Ends a spell that did all it had to. */
    static void finish(ServerLevel level, ActiveSeal seal, InkSurface surface) {
        seal.stop(level);
        burnOut(surface, seal);
        level.playSound(null, BlockPos.containing(seal.center()), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.6F);
    }

    /** Blackens the whole seal. */
    static void burnOut(InkSurface surface, ActiveSeal seal) {
        inkOf(seal).forEach((pos, pixels) -> {
            InkFaceGrid grid = surface.ink(pos);
            if (grid == null) {
                return;
            }
            int size = InkFaceGrid.RESOLUTION;
            pixels.stream().filter(i -> grid.pixelAt(i % size, i / size).fresh()).forEach(i -> grid.setPixel(i % size, i / size, InkType.SPENT));
            if (!grid.hasFreshInk()) {
                // What is drawn over it later is a new drawing
                grid.setCopied(false);
                grid.setTraced(false);
                grid.setPracticed(false);
            }
            surface.changed(pos);
        });
    }

    private static Map<BlockPos, BitSet> inkOf(ActiveSeal seal) {
        Map<BlockPos, BitSet> ink = new HashMap<>();
        seal.ring().forEach((pos, pixels) -> ink.computeIfAbsent(pos, k -> new BitSet()).or(pixels));
        seal.content().forEach((pos, pixels) -> ink.computeIfAbsent(pos, k -> new BitSet()).or(pixels));
        return ink;
    }

    private static @Nullable InkFaceGrid inkOn(ServerLevel level, BlockPos pos, Direction side) {
        return level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, side);
    }

    /** Position of a block in the plane of a drawing. */
    private record Cell(int u, int v) {
    }

    /**
     * All the ink connected, block by block, to one face, and what lies inside or around it: blank blocks may
     * separate a large ring from its symbols. {@code corner} is the top-left block.
     */
    private record Drawing(BlockPos corner, Direction side, int columns, int rows, boolean[] ink, List<BlockPos> blocks) {
        private static Drawing around(ServerLevel level, BlockPos start, Direction side) {
            Map<Cell, InkFaceGrid> grids = new HashMap<>();
            Map<Cell, BlockPos> seen = new HashMap<>();
            flood(level, start, side, new Cell(0, 0), seen, grids);
            List<Map<Cell, InkFaceGrid>> others = new ArrayList<>();
            for (int v = -MAX_EXTENT; v <= MAX_EXTENT; v++) {
                for (int u = -MAX_EXTENT; u <= MAX_EXTENT; u++) {
                    Map<Cell, InkFaceGrid> other = new HashMap<>();
                    flood(level, start, side, new Cell(u, v), seen, other);
                    if (!other.isEmpty()) {
                        others.add(other);
                    }
                }
            }
            for (int i = 0; i < others.size() && !grids.isEmpty(); i++) {
                if (encloses(grids, others.get(i)) || encloses(others.get(i), grids)) {
                    grids.putAll(others.remove(i));
                    // The drawing has grown: look at the others again
                    i = -1;
                }
            }
            int minU = grids.keySet().stream().mapToInt(Cell::u).min().orElse(0);
            int minV = grids.keySet().stream().mapToInt(Cell::v).min().orElse(0);
            int columns = grids.keySet().stream().mapToInt(Cell::u).max().orElse(0) - minU + 1;
            int rows = grids.keySet().stream().mapToInt(Cell::v).max().orElse(0) - minV + 1;
            int size = InkFaceGrid.RESOLUTION;
            boolean[] ink = new boolean[columns * size * rows * size];
            grids.forEach((cell, grid) -> {
                int left = (cell.u() - minU) * size;
                int top = (cell.v() - minV) * size;
                for (int i = 0; i < InkFaceGrid.PIXEL_COUNT; i++) {
                    if (grid.pixelAt(i % size, i / size).fresh()) {
                        ink[(top + i / size) * columns * size + left + i % size] = true;
                    }
                }
            });
            List<BlockPos> blocks = new ArrayList<>(grids.keySet().stream().map(seen::get).toList());
            blocks.add(start);
            return new Drawing(offset(start, side, minU, minV), side, columns, rows, ink, blocks);
        }

        /** Collects the inked blocks connected to a cell. The stroke's own block may have just been erased. */
        private static void flood(ServerLevel level, BlockPos start, Direction side, Cell from, Map<Cell, BlockPos> seen, Map<Cell, InkFaceGrid> grids) {
            ArrayDeque<Cell> queue = new ArrayDeque<>();
            if (!seen.containsKey(from)) {
                seen.put(from, offset(start, side, from.u(), from.v()));
                queue.add(from);
            }
            while (!queue.isEmpty()) {
                Cell cell = queue.remove();
                BlockPos pos = seen.get(cell);
                InkFaceGrid grid = level.isLoaded(pos) ? inkOn(level, pos, side) : null;
                if (grid != null && grid.hasFreshInk()) {
                    grids.put(cell, grid);
                } else if (!pos.equals(start)) {
                    continue;
                }
                for (int i = 0; i < 9; i++) {
                    Cell next = new Cell(cell.u() + i % 3 - 1, cell.v() + i / 3 - 1);
                    if (Math.max(Math.abs(next.u()), Math.abs(next.v())) <= MAX_EXTENT && !seen.containsKey(next)) {
                        seen.put(next, offset(start, side, next.u(), next.v()));
                        queue.add(next);
                    }
                }
            }
        }

        private static boolean encloses(Map<Cell, InkFaceGrid> outer, Map<Cell, InkFaceGrid> inner) {
            IntSummaryStatistics outerU = outer.keySet().stream().mapToInt(Cell::u).summaryStatistics();
            IntSummaryStatistics outerV = outer.keySet().stream().mapToInt(Cell::v).summaryStatistics();
            return inner.keySet().stream().allMatch(cell -> cell.u() >= outerU.getMin() && cell.u() <= outerU.getMax()
                    && cell.v() >= outerV.getMin() && cell.v() <= outerV.getMax());
        }

        private static BlockPos offset(BlockPos from, Direction side, int u, int v) {
            Vec3 move = FaceProjection.uAxis(side).scale(u).add(FaceProjection.vAxis(side).scale(v));
            return from.offset((int) Math.round(move.x), (int) Math.round(move.y), (int) Math.round(move.z));
        }

        private int width() {
            return this.columns * InkFaceGrid.RESOLUTION;
        }

        private int height() {
            return this.rows * InkFaceGrid.RESOLUTION;
        }

        private Vec3 toWorld(double u, double v) {
            return FaceProjection.toWorld(this.corner, this.side, u / InkFaceGrid.RESOLUTION, v / InkFaceGrid.RESOLUTION, 0.05);
        }

        private Map<BlockPos, BitSet> byBlock(int[] pixels) {
            int size = InkFaceGrid.RESOLUTION;
            Map<BlockPos, BitSet> blocks = new HashMap<>();
            for (int pixel : pixels) {
                int u = pixel % width();
                int v = pixel / width();
                blocks.computeIfAbsent(offset(this.corner, this.side, u / size, v / size), k -> new BitSet(InkFaceGrid.PIXEL_COUNT))
                        .set(v % size * size + u % size);
            }
            return blocks;
        }
    }

    /** Whether something is drawn there. */
    static boolean isInked(ServerLevel level, BlockPos pos, Direction side) {
        InkFaceGrid grid = inkOn(level, pos, side);
        return grid != null && !grid.isEmpty();
    }

    /** Takes away the ink on a block. */
    public static void eraseInk(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        disturbBlock(level, pos);
        if (data.removeAllOnBlock(pos)) {
            chunk.markUnsaved();
            for (Direction side : Direction.values()) {
                InkNetwork.broadcastFaceUpdate(level, pos, side, null);
            }
        }
    }
}
