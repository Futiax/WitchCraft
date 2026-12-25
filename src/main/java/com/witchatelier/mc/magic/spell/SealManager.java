package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealReader;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SealReader.Found;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.InkSurface;
import com.witchatelier.mc.magic.ChunkInkData.FaceKey;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayDeque;
import java.util.ArrayList;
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
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import org.jspecify.annotations.Nullable;

public final class SealManager {
    private static final int READ_DELAY = 8;
    private static final int CHECK_INTERVAL = 10;
    static final int WEAR_INTERVAL = 20;
    private static final int SHIELDING = 20;
    private static final int MAX_EXTENT = 8;
    private static final Map<ServerLevel, Map<SealManager.Face, SealManager.Stroke>> PENDING = new HashMap<>();
    private static final Map<ServerLevel, List<ActiveSeal>> SEALS = new HashMap<>();

    private SealManager() {
    }

    public static void onInkChanged(ServerLevel level, BlockPos pos, Direction side, ServerPlayer player) {
        PENDING.computeIfAbsent(level, k -> new LinkedHashMap<>())
            .put(new SealManager.Face(pos.immutable(), side), new SealManager.Stroke(player, level.getGameTime()));
    }

    public static SealManager.Disturbance disturb(ServerLevel level, Collection<FaceKey> faces) {
        ServerPlayer caster = null;

        for (ActiveSeal seal : seals(level)) {
            if (faces.stream().anyMatch(face -> seal.isOn(face.pos(), face.face()))) {
                if (!seal.isInert()) {
                    wear(level, seal, InkSurface.blocks(level, seal.side()));
                }

                seal.disturb();
                caster = caster == null ? seal.caster() : caster;
            }
        }

        return new SealManager.Disturbance(level, (ServerPlayer)(caster == null ? FakePlayerFactory.getMinecraft(level) : caster));
    }

    public static List<ActiveSeal> seals(ServerLevel level) {
        return List.copyOf(SEALS.getOrDefault(level, List.of()));
    }

    static @Nullable ActiveSeal nearest(ServerLevel level, ActiveSeal from, Predicate<ActiveSeal> fits) {
        return SEALS.getOrDefault(level, List.of())
            .stream()
            .filter(s -> s != from && !s.isInert() && !s.isDisturbed() && s.caster().getUUID().equals(from.caster().getUUID()) && fits.test(s))
            .min(Comparator.comparingDouble(s -> s.center().distanceToSqr(from.center())))
            .orElse(null);
    }

    static boolean isOpposed(ServerLevel level, ActiveSeal seal) {
        return SEALS.getOrDefault(level, List.of())
            .stream()
            .anyMatch(
                s -> s != seal
                    && !s.isInert()
                    && !s.isDisturbed()
                    && !s.isAsleep()
                    && s.side() == seal.side()
                    && s.seal().opposes(seal.seal())
                    && s.center().distanceTo(seal.center()) <= s.radius() + seal.radius() + 1.0
            );
    }

    public static void onLevelTick(Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            List<ActiveSeal> seals = SEALS.computeIfAbsent(level, k -> new ArrayList<>());

            for (ActiveSeal seal : List.copyOf(seals)) {
                if (isLoaded(level, seal)) {
                    if (!seal.isDisturbed() && (level.getGameTime() % 10L != 0L || isClosed(level, seal))) {
                        if (!seal.isInert() && (!seal.tick(level) || seal.unpaidTicks() >= 20 && !wear(level, seal, InkSurface.blocks(level, seal.side())))) {
                            wearOut(level, seal, InkSurface.blocks(level, seal.side()));
                            seals.remove(seal);
                        }
                    } else {
                        interrupt(level, seal);
                        seals.remove(seal);
                        if (!seal.around().isEmpty() && isWhole(level, seal.side(), seal.ring())) {
                            onInkChanged(level, seal.ring().keySet().iterator().next(), seal.side(), seal.caster());
                        }
                    }
                }
            }

            readPending(level, seals);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        for (Entry<ServerLevel, List<ActiveSeal>> entry : SEALS.entrySet()) {
            for (ActiveSeal seal : entry.getValue()) {
                interrupt(entry.getKey(), seal);
            }
        }

        SEALS.clear();
        PENDING.clear();
    }

    private static void readPending(ServerLevel level, List<ActiveSeal> seals) {
        Map<SealManager.Face, SealManager.Stroke> pending = PENDING.get(level);
        if (pending != null && !pending.isEmpty()) {
            List<Entry<SealManager.Face, SealManager.Stroke>> ready = new ArrayList<>();
            Iterator<Entry<SealManager.Face, SealManager.Stroke>> it = pending.entrySet().iterator();

            while (it.hasNext()) {
                Entry<SealManager.Face, SealManager.Stroke> entry = it.next();
                if (level.getGameTime() - entry.getValue().time() >= 8L) {
                    ready.add(Map.entry(entry.getKey(), entry.getValue()));
                    it.remove();
                }
            }

            List<SealManager.Drawing> done = new ArrayList<>();

            for (Entry<SealManager.Face, SealManager.Stroke> entry : ready) {
                SealManager.Face face = entry.getKey();
                if (level.isLoaded(face.pos()) && done.stream().noneMatch(d -> d.side() == face.side() && d.blocks().contains(face.pos()))) {
                    SealManager.Drawing drawing = SealManager.Drawing.around(level, face.pos(), face.side());
                    done.add(drawing);
                    read(level, drawing, entry.getValue().player(), seals);
                }
            }
        }
    }

    private static void read(ServerLevel level, SealManager.Drawing drawing, ServerPlayer player, List<ActiveSeal> seals) {
        for (Found found : SealReader.find(drawing.ink(), drawing.width(), drawing.height())) {
            Seal seal = found.seal();
            Map<BlockPos, BitSet> around = drawing.byBlock(found.around());
            Map<BlockPos, BitSet> ring = drawing.byBlock(seal.ring());
            Map<BlockPos, BitSet> content = drawing.byBlock(seal.content());
            List<Map<BlockPos, BitSet>> lasting = seal.lasting().stream().map(drawing::byBlock).toList();
            ActiveSeal known = seals.stream().filter(s -> s.side() == drawing.side() && s.sharesRing(ring)).findFirst().orElse(null);
            if (known != null) {
                if (!found.waiting() && known.seal().sameSpell(seal)) {
                    known.redrawn(ring, content, lasting);
                    known.enclose(around);
                    continue;
                }

                interrupt(level, known);
                seals.remove(known);
            }

            if (found.waiting()) {
                tell(player, Component.translatable("message.witch_atelier.seal.waiting").withStyle(ChatFormatting.GRAY));
            } else {
                Vec3 center = drawing.toWorld(seal.centerU(), seal.centerV());
                ActiveSeal active = new ActiveSeal(seal, drawing.side(), center, ring, content, lasting, player);
                active.enclose(around);
                if (seal.empty()) {
                    active.discharge(level);
                    burnOut(InkSurface.blocks(level, active.side()), active);
                    tell(player, Component.translatable("message.witch_atelier.seal.empty").withStyle(ChatFormatting.GRAY));
                } else {
                    double charge = charge(InkSurface.blocks(level, active.side()), active);
                    if (charge == 0.0) {
                        burnOut(InkSurface.blocks(level, active.side()), active);
                    } else {
                        seals.add(active);
                        if (active.isInert()) {
                            if (known == null || !known.isInert()) {
                                tell(player, Component.translatable("message.witch_atelier.seal.unreadable").withStyle(ChatFormatting.GRAY));
                            }
                        } else {
                            active.start(level);
                            tell(player, describe(active, charge));
                        }
                    }
                }
            }
        }
    }

    static void tell(ServerPlayer player, Component message) {
        if (!player.hasDisconnected()) {
            player.sendOverlayMessage(message);
        }
    }

    static Component describe(ActiveSeal active, double charge) {
        Seal seal = active.seal();
        int temperature = active.influence().temperature();
        if (active.isBarren()) {
            return Component.translatable("message.witch_atelier.seal." + (seal.element() == SpellElement.SAND ? "no_sand" : "no_earth"))
                .withStyle(ChatFormatting.GRAY);
        }

        MutableComponent name = Component.translatable("spell.witch_atelier.element." + seal.element().symbolId());
        String form = seal.form().name().toLowerCase(Locale.ROOT);
        name.append(" + ").append(Component.translatable("spell.witch_atelier.form." + form));
        if (seal.reversed()) {
            name.append(" ").append(Component.translatable("spell.witch_atelier.reversed"));
        }

        if (Math.abs(temperature - 20) >= 15) {
            name.append(" (~" + Math.round(temperature / 10.0F) * 10 + " °C)");
        }

        return Component.translatable(
                "message.witch_atelier.seal.active",
                name,
                InkNetwork.formatPercent(Math.floor(seal.precision())),
                (int)Math.ceil(charge * seal.durationTicks() / 20.0)
            )
            .withStyle(ChatFormatting.AQUA);
    }

    private static boolean isLoaded(ServerLevel level, ActiveSeal seal) {
        return Stream.concat(seal.ring().keySet().stream(), seal.around().keySet().stream()).allMatch(level::isLoaded);
    }

    private static boolean isClosed(ServerLevel level, ActiveSeal seal) {
        return isWhole(level, seal.side(), seal.ring()) && isWhole(level, seal.side(), seal.around());
    }

    private static boolean isWhole(ServerLevel level, Direction side, Map<BlockPos, BitSet> ring) {
        for (Entry<BlockPos, BitSet> entry : ring.entrySet()) {
            InkFaceGrid grid = inkOn(level, entry.getKey(), side);
            if (grid == null || level.getBlockState(entry.getKey()).isAir()) {
                return false;
            }

            BitSet pixels = entry.getValue();

            for (int i = pixels.nextSetBit(0); i >= 0; i = pixels.nextSetBit(i + 1)) {
                if (!grid.pixelAt(i % 32, i / 32).fresh()) {
                    return false;
                }
            }
        }

        return true;
    }

    private static void interrupt(ServerLevel level, ActiveSeal seal) {
        interrupt(level, seal, InkSurface.blocks(level, seal.side()));
    }

    static void interrupt(ServerLevel level, ActiveSeal seal, InkSurface ink) {
        if (!seal.isInert()) {
            wear(level, seal, ink);
        }

        seal.stop(level);
    }

    static void wearOut(ServerLevel level, ActiveSeal seal, InkSurface surface) {
        seal.stop(level);
        burnOut(surface, seal);
        level.playSound(null, BlockPos.containing(seal.center()), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.6F);
    }

    static void burnOut(InkSurface surface, ActiveSeal seal) {
        inkOf(seal).forEach((pos, pixels) -> {
            InkFaceGrid grid = surface.ink(pos);
            if (grid != null) {
                int size = 32;
                pixels.stream().filter(i -> grid.pixelAt(i % size, i / size).fresh()).forEach(i -> grid.setPixel(i % size, i / size, InkType.SPENT));
                if (!grid.hasFreshInk()) {
                    grid.setTraced(false);
                    grid.setPracticed(false);
                }

                surface.changed(pos);
            }
        });
    }

    private static Map<BlockPos, BitSet> inkOf(ActiveSeal seal) {
        Map<BlockPos, BitSet> ink = new HashMap<>();
        seal.ring().forEach((pos, pixels) -> ink.computeIfAbsent(pos, k -> new BitSet()).or(pixels));
        seal.content().forEach((pos, pixels) -> ink.computeIfAbsent(pos, k -> new BitSet()).or(pixels));
        return ink;
    }

    private static List<SealManager.Pixel> pixelsOf(InkSurface surface, ActiveSeal seal) {
        List<SealManager.Pixel> all = new ArrayList<>();
        int size = 32;
        inkOf(seal)
            .forEach(
                (pos, pixels) -> {
                    InkFaceGrid grid = surface.ink(pos);
                    if (grid != null) {
                        pixels.stream()
                            .filter(i -> grid.pixelAt(i % size, i / size).fresh())
                            .forEach(i -> all.add(new SealManager.Pixel(pos, grid, i % size, i / size, seal.resistance(pos, i))));
                    }
                }
            );
        return all;
    }

    static double charge(InkSurface surface, ActiveSeal seal) {
        List<SealManager.Pixel> pixels = pixelsOf(surface, seal);
        return pixels.isEmpty() ? 0.0 : (double)pixels.stream().mapToLong(pixel -> (long)pixel.left() * pixel.resistance()).sum() / (pixels.size() * 15);
    }

    private static int pickResistance(Map<Integer, List<SealManager.Pixel>> usable, RandomSource random) {
        double total = 0.0;

        for (Entry<Integer, List<SealManager.Pixel>> entry : usable.entrySet()) {
            total += wearWeight(entry.getKey()) * entry.getValue().size();
        }

        double at = random.nextDouble() * total;
        int picked = 1;

        for (Entry<Integer, List<SealManager.Pixel>> entry : usable.entrySet()) {
            picked = entry.getKey();
            at -= wearWeight(picked) * entry.getValue().size();
            if (at < 0.0) {
                break;
            }
        }

        return picked;
    }

    private static double wearWeight(int resistance) {
        return resistance == 1 ? 1.0 : 20.0 * resistance;
    }

    static boolean wear(ServerLevel level, ActiveSeal seal, InkSurface surface) {
        List<SealManager.Pixel> pixels = pixelsOf(surface, seal);
        int steps = seal.payWear(pixels.size() * 15, level.getRandom());
        Map<Integer, List<SealManager.Pixel>> usable = new TreeMap<>();

        for (SealManager.Pixel pixel : pixels) {
            if (pixel.left() > 0) {
                usable.computeIfAbsent(pixel.resistance(), k -> new ArrayList<>()).add(pixel);
            }
        }

        RandomSource random = level.getRandom();
        Set<BlockPos> changed = new HashSet<>();

        for (int i = 0; i < steps && !usable.isEmpty(); i++) {
            int resistance = pickResistance(usable, random);
            if (random.nextInt(resistance) == 0) {
                List<SealManager.Pixel> group = usable.get(resistance);
                int pick = random.nextInt(group.size());
                SealManager.Pixel pixel = group.get(pick);
                pixel.grid().setWear(pixel.u(), pixel.v(), 15 - pixel.left() + 1);
                changed.add(pixel.pos());
                if (pixel.left() == 0) {
                    SealManager.Pixel last = group.removeLast();
                    if (pick < group.size()) {
                        group.set(pick, last);
                    } else if (group.isEmpty()) {
                        usable.remove(resistance);
                    }
                }
            }
        }

        for (BlockPos pos : changed) {
            surface.changed(pos);
        }

        return !usable.isEmpty();
    }

    private static @Nullable InkFaceGrid inkOn(ServerLevel level, BlockPos pos, Direction side) {
        return ((ChunkInkData)level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK)).getFace(pos, side);
    }

    static void eraseInk(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkInkData data = (ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK);
        if (data.removeAllOnBlock(pos)) {
            chunk.markUnsaved();

            for (Direction side : Direction.values()) {
                InkNetwork.broadcastFaceUpdate(level, pos, side, null);
            }
        }
    }

    private record Cell(int u, int v) {
    }

    public record Disturbance(ServerLevel level, ServerPlayer caster) {
        public void readAgain(FaceKey face) {
            SealManager.onInkChanged(this.level, face.pos(), face.face(), this.caster);
        }
    }

    private record Drawing(BlockPos corner, Direction side, int columns, int rows, boolean[] ink, List<BlockPos> blocks) {
        private static SealManager.Drawing around(ServerLevel level, BlockPos start, Direction side) {
            Map<SealManager.Cell, InkFaceGrid> grids = new HashMap<>();
            Map<SealManager.Cell, BlockPos> seen = new HashMap<>();
            flood(level, start, side, new SealManager.Cell(0, 0), seen, grids);
            List<Map<SealManager.Cell, InkFaceGrid>> others = new ArrayList<>();

            for (int v = -8; v <= 8; v++) {
                for (int u = -8; u <= 8; u++) {
                    Map<SealManager.Cell, InkFaceGrid> other = new HashMap<>();
                    flood(level, start, side, new SealManager.Cell(u, v), seen, other);
                    if (!other.isEmpty()) {
                        others.add(other);
                    }
                }
            }

            for (int i = 0; i < others.size() && !grids.isEmpty(); i++) {
                if (encloses(grids, others.get(i)) || encloses(others.get(i), grids)) {
                    grids.putAll(others.remove(i));
                    i = -1;
                }
            }

            int minU = grids.keySet().stream().mapToInt(SealManager.Cell::u).min().orElse(0);
            int minV = grids.keySet().stream().mapToInt(SealManager.Cell::v).min().orElse(0);
            int columns = grids.keySet().stream().mapToInt(SealManager.Cell::u).max().orElse(0) - minU + 1;
            int rows = grids.keySet().stream().mapToInt(SealManager.Cell::v).max().orElse(0) - minV + 1;
            int size = 32;
            boolean[] ink = new boolean[columns * size * rows * size];
            grids.forEach((cell, grid) -> {
                int left = (cell.u() - minU) * size;
                int top = (cell.v() - minV) * size;

                for (int i = 0; i < 1024; i++) {
                    if (grid.pixelAt(i % size, i / size).fresh()) {
                        ink[(top + i / size) * columns * size + left + i % size] = true;
                    }
                }
            });
            List<BlockPos> blocks = new ArrayList<>(grids.keySet().stream().map(seen::get).toList());
            blocks.add(start);
            return new SealManager.Drawing(offset(start, side, minU, minV), side, columns, rows, ink, blocks);
        }

        private static void flood(
            ServerLevel level,
            BlockPos start,
            Direction side,
            SealManager.Cell from,
            Map<SealManager.Cell, BlockPos> seen,
            Map<SealManager.Cell, InkFaceGrid> grids
        ) {
            ArrayDeque<SealManager.Cell> queue = new ArrayDeque<>();
            if (!seen.containsKey(from)) {
                seen.put(from, offset(start, side, from.u(), from.v()));
                queue.add(from);
            }

            while (true) {
                SealManager.Cell cell;
                BlockPos pos;
                do {
                    if (queue.isEmpty()) {
                        return;
                    }

                    cell = queue.remove();
                    pos = seen.get(cell);
                    InkFaceGrid grid = level.isLoaded(pos) ? SealManager.inkOn(level, pos, side) : null;
                    if (grid != null && grid.hasFreshInk()) {
                        grids.put(cell, grid);
                        break;
                    }
                } while (!pos.equals(start));

                for (int i = 0; i < 9; i++) {
                    SealManager.Cell next = new SealManager.Cell(cell.u() + i % 3 - 1, cell.v() + i / 3 - 1);
                    if (Math.max(Math.abs(next.u()), Math.abs(next.v())) <= 8 && !seen.containsKey(next)) {
                        seen.put(next, offset(start, side, next.u(), next.v()));
                        queue.add(next);
                    }
                }
            }
        }

        private static boolean encloses(Map<SealManager.Cell, InkFaceGrid> outer, Map<SealManager.Cell, InkFaceGrid> inner) {
            IntSummaryStatistics outerU = outer.keySet().stream().mapToInt(SealManager.Cell::u).summaryStatistics();
            IntSummaryStatistics outerV = outer.keySet().stream().mapToInt(SealManager.Cell::v).summaryStatistics();
            return inner.keySet()
                .stream()
                .allMatch(cell -> cell.u() >= outerU.getMin() && cell.u() <= outerU.getMax() && cell.v() >= outerV.getMin() && cell.v() <= outerV.getMax());
        }

        private static BlockPos offset(BlockPos from, Direction side, int u, int v) {
            Vec3 move = FaceProjection.uAxis(side).scale(u).add(FaceProjection.vAxis(side).scale(v));
            return from.offset((int)Math.round(move.x), (int)Math.round(move.y), (int)Math.round(move.z));
        }

        private int width() {
            return this.columns * 32;
        }

        private int height() {
            return this.rows * 32;
        }

        private Vec3 toWorld(double u, double v) {
            return FaceProjection.toWorld(this.corner, this.side, u / 32.0, v / 32.0, 0.05);
        }

        private Map<BlockPos, BitSet> byBlock(int[] pixels) {
            int size = 32;
            Map<BlockPos, BitSet> blocks = new HashMap<>();

            for (int pixel : pixels) {
                int u = pixel % this.width();
                int v = pixel / this.width();
                blocks.computeIfAbsent(offset(this.corner, this.side, u / size, v / size), k -> new BitSet(1024)).set(v % size * size + u % size);
            }

            return blocks;
        }
    }

    private record Face(BlockPos pos, Direction side) {
    }

    private record Pixel(BlockPos pos, InkFaceGrid grid, int u, int v, int resistance) {
        private int left() {
            return 15 - this.grid.wearAt(this.u, this.v);
        }
    }

    private record Stroke(ServerPlayer player, long time) {
    }
}
