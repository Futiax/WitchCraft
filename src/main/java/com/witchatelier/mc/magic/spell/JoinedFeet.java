package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealReader;
import com.witchatelier.core.magic.spell.SealReader.Found;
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
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

public final class JoinedFeet {
    private static final int REMEMBERED = 32;
    private static final Map<BitSet, List<Found>> READ = new LinkedHashMap<BitSet, List<Found>>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<BitSet, List<Found>> eldest) {
            return this.size() > 32;
        }
    };
    private static final Map<UUID, JoinedFeet.Pair> JOINED = new HashMap<>();

    private JoinedFeet() {
    }

    public static void join(ServerPlayer player) {
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (!JOINED.containsKey(player.getUUID()) && player.isAlive() && !player.isSpectator()) {
            SoleInk drawing = SoleInk.under(boots);
            if (drawing.isBlank()) {
                SealManager.tell(player, Component.translatable("message.witch_atelier.soles.blank").withStyle(ChatFormatting.GRAY));
            } else {
                ServerLevel level = player.level();
                JoinedFeet.Pair pair = new JoinedFeet.Pair(player, level, boots, InkSurface.soles(boots), new ArrayList<>());
                boolean closed = false;

                for (Found found : read(drawing)) {
                    if (!found.waiting()) {
                        closed = true;
                        Seal seal = found.seal();
                        ActiveSeal active = new ActiveSeal(
                            seal,
                            Direction.UP,
                            player.position(),
                            byCell(seal.ring()),
                            byCell(seal.content()),
                            seal.lasting().stream().map(JoinedFeet::byCell).toList(),
                            player
                        );
                        active.attach(level, player);
                        if (seal.empty()) {
                            active.discharge(level);
                            SealManager.burnOut(pair.ink(), active);
                        } else {
                            double charge = SealManager.charge(pair.ink(), active);
                            if (charge == 0.0) {
                                SealManager.burnOut(pair.ink(), active);
                            } else if (active.isInert()) {
                                SealManager.tell(player, Component.translatable("message.witch_atelier.seal.unreadable").withStyle(ChatFormatting.GRAY));
                            } else {
                                pair.seals().add(active);
                                active.start(level);
                                SealManager.tell(player, SealManager.describe(active, charge));
                            }
                        }
                    }
                }

                if (!closed) {
                    SealManager.tell(player, Component.translatable("message.witch_atelier.soles.open").withStyle(ChatFormatting.GRAY));
                }

                JOINED.put(player.getUUID(), pair);
                push(pair);
            }
        }
    }

    public static void part(ServerPlayer player) {
        JoinedFeet.Pair pair = JOINED.remove(player.getUUID());
        if (pair != null) {
            pair.seals().forEach(seal -> SealManager.interrupt(pair.level(), seal, pair.ink()));
            pair.seals().clear();
            push(pair);
        }
    }

    public static void glide(ServerPlayer player, boolean gliding) {
        seals(player).forEach(seal -> seal.glide(gliding));
    }

    public static boolean areJoined(ServerPlayer player) {
        return JOINED.containsKey(player.getUUID());
    }

    public static List<ActiveSeal> seals(ServerPlayer player) {
        JoinedFeet.Pair pair = JOINED.get(player.getUUID());
        return pair == null ? List.of() : List.copyOf(pair.seals());
    }

    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            JoinedFeet.Pair pair = JOINED.get(player.getUUID());
            if (pair != null) {
                if (pair.player() == player
                    && pair.level() == player.level()
                    && player.isAlive()
                    && !player.isSpectator()
                    && player.getItemBySlot(EquipmentSlot.FEET) == pair.boots()) {
                    for (ActiveSeal seal : List.copyOf(pair.seals())) {
                        seal.keepUp(pair.level());
                        if (seal.tick(pair.level()) && (seal.unpaidTicks() < 20 || SealManager.wear(pair.level(), seal, pair.ink()))) {
                            if (seal.thrustChanged()) {
                                push(pair);
                            }
                        } else {
                            SealManager.wearOut(pair.level(), seal, pair.ink());
                            pair.seals().remove(seal);
                            push(pair);
                        }
                    }

                    if (pair.seals().stream().anyMatch(sealx -> !sealx.thrust().isNone())) {
                        player.resetFallDistance();
                        if (player.connection != null) {
                            player.connection.resetFlyingTicks();
                        }
                    }
                } else {
                    part(player);
                }
            }
        }
    }

    public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            part(player);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        List.copyOf(JOINED.values()).forEach(pair -> part(pair.player()));
        JOINED.clear();
    }

    private static void push(JoinedFeet.Pair pair) {
        SoleThrust strongest = SoleThrust.NONE;

        for (ActiveSeal seal : pair.seals()) {
            SoleThrust thrust = seal.thrust();
            if (Math.hypot(Math.hypot(thrust.right(), thrust.up()), thrust.forward())
                > Math.hypot(Math.hypot(strongest.right(), strongest.up()), strongest.forward())) {
                strongest = thrust;
            }
        }

        PacketDistributor.sendToPlayer(pair.player(), new InkNetwork.SoleThrustPayload(strongest), new CustomPacketPayload[0]);
    }

    private static List<Found> read(SoleInk drawing) {
        BitSet pixels = new BitSet(9216);
        drawing.grids().forEach((pos, grid) -> {
            for (int i = 0; i < 1024; i++) {
                int u = i % 32;
                int v = i / 32;
                if (grid.pixelAt(u, v).fresh()) {
                    pixels.set((pos.getZ() * 32 + v) * 96 + pos.getX() * 32 + u);
                }
            }
        });
        return READ.computeIfAbsent(pixels, k -> {
            boolean[] ink = new boolean[9216];
            pixels.stream().forEach(i -> ink[i] = true);
            return SealReader.find(ink, 96, 96);
        });
    }

    private static Map<BlockPos, BitSet> byCell(int[] pixels) {
        int size = 32;
        Map<BlockPos, BitSet> cells = new HashMap<>();

        for (int pixel : pixels) {
            int u = pixel % 96;
            int v = pixel / 96;
            cells.computeIfAbsent(SoleInk.ANCHOR.offset(u / size, 0, v / size), k -> new BitSet(1024)).set(v % size * size + u % size);
        }

        return cells;
    }

    private record Pair(ServerPlayer player, ServerLevel level, ItemStack boots, InkSurface ink, List<ActiveSeal> seals) {
    }
}
