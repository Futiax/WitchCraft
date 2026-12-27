package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealReader;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.InkSurface;
import com.witchatelier.mc.magic.SoleInk;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import com.witchatelier.mc.magic.Deeds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Seals drawn across the soles of a pair of boots: the ring is cut in two until its wearer puts their feet together,
 * and again as soon as they part. In between it works like one drawn on the ground, that follows them.
 */
public final class JoinedFeet {
    /** Reading a drawing takes a while, and the same ones come back all the time. */
    private static final int REMEMBERED = 32;
    private static final Map<BitSet, List<SealReader.Found>> READ = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<BitSet, List<SealReader.Found>> eldest) {
            return size() > REMEMBERED;
        }
    };

    private record Pair(ServerPlayer player, ServerLevel level, ItemStack boots, InkSurface ink, List<ActiveSeal> seals) {
    }

    private static final Map<UUID, Pair> JOINED = new HashMap<>();

    private JoinedFeet() {
    }

    public static void join(ServerPlayer player) {
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (JOINED.containsKey(player.getUUID()) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        SoleInk drawing = SoleInk.under(boots);
        if (drawing.isBlank()) {
            SealManager.tell(player, Component.translatable("message.witch_atelier.soles.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        ServerLevel level = player.level();
        Pair pair = new Pair(player, level, boots, InkSurface.soles(boots), new ArrayList<>());
        boolean closed = false;
        for (SealReader.Found found : read(drawing)) {
            if (found.waiting()) {
                continue;
            }
            closed = true;
            Seal seal = found.seal();
            ActiveSeal active = new ActiveSeal(seal, Direction.UP, player.position(), byCell(seal.ring()), byCell(seal.content()), player);
            active.attach(level, player);
            if (seal.empty()) {
                active.discharge(level);
                SealManager.burnOut(pair.ink(), active);
                continue;
            }
            if (active.isInert()) {
                SealManager.tell(player, Component.translatable("message.witch_atelier.seal.unreadable").withStyle(ChatFormatting.GRAY));
            } else {
                pair.seals().add(active);
                active.start(level);
                Deeds.done(player, Deeds.SOLES);
                SealManager.tell(player, SealManager.describe(active));
            }
        }
        if (!closed) {
            SealManager.tell(player, Component.translatable("message.witch_atelier.soles.open").withStyle(ChatFormatting.GRAY));
        }
        JOINED.put(player.getUUID(), pair);
        push(pair);
    }

    public static void part(ServerPlayer player) {
        Pair pair = JOINED.remove(player.getUUID());
        if (pair != null) {
            pair.seals().forEach(seal -> seal.stop(pair.level()));
            pair.seals().clear();
            push(pair);
        }
    }

    public static boolean areJoined(ServerPlayer player) {
        return JOINED.containsKey(player.getUUID());
    }

    /** The spells under someone's feet. */
    public static List<ActiveSeal> seals(ServerPlayer player) {
        Pair pair = JOINED.get(player.getUUID());
        return pair == null ? List.of() : List.copyOf(pair.seals());
    }

    static Stream<ActiveSeal> seals(ServerLevel level) {
        return JOINED.values().stream().filter(pair -> pair.level() == level).flatMap(pair -> pair.seals().stream());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Pair pair = JOINED.get(player.getUUID());
        if (pair == null) {
            return;
        }
        if (pair.player() != player || pair.level() != player.level() || !player.isAlive() || player.isSpectator()
                || player.getItemBySlot(EquipmentSlot.FEET) != pair.boots()) {
            part(player);
            return;
        }
        for (ActiveSeal seal : List.copyOf(pair.seals())) {
            seal.keepUp(pair.level());
            if (!seal.tick(pair.level())) {
                SealManager.finish(pair.level(), seal, pair.ink());
                pair.seals().remove(seal);
                push(pair);
            } else if (seal.thrustChanged()) {
                push(pair);
            }
        }
        if (pair.seals().stream().anyMatch(seal -> !seal.thrust().isNone())) {
            player.resetFallDistance();
            if (player.connection != null) {
                player.connection.resetFlyingTicks();
            }
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            part(player);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        List.copyOf(JOINED.values()).forEach(pair -> part(pair.player()));
        JOINED.clear();
    }

    /** Tells the wearer's game how the strongest of the spells moves them. */
    private static void push(Pair pair) {
        SoleThrust strongest = SoleThrust.NONE;
        for (ActiveSeal seal : pair.seals()) {
            SoleThrust thrust = seal.thrust();
            if (Math.hypot(Math.hypot(thrust.right(), thrust.up()), thrust.forward()) > Math.hypot(Math.hypot(strongest.right(), strongest.up()), strongest.forward())) {
                strongest = thrust;
            }
        }
        SoleFlight.allow(pair.player(), strongest.canGlide());
        PacketDistributor.sendToPlayer(pair.player(), new InkNetwork.SoleThrustPayload(strongest));
    }

    private static List<SealReader.Found> read(SoleInk drawing) {
        BitSet pixels = new BitSet(SoleInk.SIDE * SoleInk.SIDE);
        drawing.grids().forEach((pos, grid) -> {
            for (int i = 0; i < InkFaceGrid.PIXEL_COUNT; i++) {
                int u = i % InkFaceGrid.RESOLUTION;
                int v = i / InkFaceGrid.RESOLUTION;
                if (grid.pixelAt(u, v).fresh()) {
                    pixels.set((pos.getZ() * InkFaceGrid.RESOLUTION + v) * SoleInk.SIDE + pos.getX() * InkFaceGrid.RESOLUTION + u);
                }
            }
        });
        return READ.computeIfAbsent(pixels, k -> {
            boolean[] ink = new boolean[SoleInk.SIDE * SoleInk.SIDE];
            pixels.stream().forEach(i -> ink[i] = true);
            return SealReader.find(ink, SoleInk.SIDE, SoleInk.SIDE);
        });
    }

    private static Map<BlockPos, BitSet> byCell(int[] pixels) {
        int size = InkFaceGrid.RESOLUTION;
        Map<BlockPos, BitSet> cells = new HashMap<>();
        for (int pixel : pixels) {
            int u = pixel % SoleInk.SIDE;
            int v = pixel / SoleInk.SIDE;
            cells.computeIfAbsent(SoleInk.ANCHOR.offset(u / size, 0, v / size), k -> new BitSet(InkFaceGrid.PIXEL_COUNT)).set(v % size * size + u % size);
        }
        return cells;
    }
}
