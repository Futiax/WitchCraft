package com.witchatelier.mc.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Persists the monster-repelling ward zones centered on every Mage Island's central tower.
 * Radius = 5x the island's base radius (~300-355 blocks), matching the canon anti-monster barrier tower.
 */
public final class MageIslandWardData extends SavedData {
    /** Radius of the ward, relative to the island's. */
    public static final int RADIUS_FACTOR = 5;
    /** How far piers go out from the shore. */
    private static final int PIER_REACH = 24;

    public record WardZone(int centerX, int centerZ, int radius) {
        public static final Codec<WardZone> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("center_x").forGetter(WardZone::centerX),
                Codec.INT.fieldOf("center_z").forGetter(WardZone::centerZ),
                Codec.INT.fieldOf("radius").forGetter(WardZone::radius)
        ).apply(instance, WardZone::new));

        public boolean contains(int x, int z) {
            long dx = (long) x - this.centerX;
            long dz = (long) z - this.centerZ;
            long r = this.radius;
            return dx * dx + dz * dz <= r * r;
        }
    }

    public static final Codec<MageIslandWardData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WardZone.CODEC.listOf().optionalFieldOf("wards", List.of()).forGetter(d -> d.wards)
    ).apply(instance, MageIslandWardData::new));

    public static final SavedDataType<MageIslandWardData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "mage_island_wards"),
            MageIslandWardData::new,
            CODEC
    );

    private final List<WardZone> wards = new ArrayList<>();

    public MageIslandWardData() {
    }

    private MageIslandWardData(List<WardZone> initial) {
        this.wards.addAll(initial);
    }

    public static MageIslandWardData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public synchronized void registerWard(int centerX, int centerZ, int radius) {
        for (WardZone existing : this.wards) {
            if (existing.centerX() == centerX && existing.centerZ() == centerZ) {
                if (existing.radius() >= radius) {
                    return;
                }
                this.wards.remove(existing);
                break;
            }
        }
        this.wards.add(new WardZone(centerX, centerZ, radius));
        this.setDirty();
    }

    public synchronized void unregisterWard(int centerX, int centerZ) {
        if (this.wards.removeIf(w -> w.centerX() == centerX && w.centerZ() == centerZ)) {
            this.setDirty();
        }
    }

    public synchronized boolean isProtected(int x, int z) {
        for (WardZone ward : this.wards) {
            if (ward.contains(x, z)) {
                return true;
            }
        }
        return false;
    }

    /** Whether this is the island itself, piers included, and not just the waters its ward protects. */
    public static boolean isOnIsland(ServerLevel level, BlockPos pos) {
        MageIslandWardData data = get(level);
        synchronized (data) {
            for (WardZone ward : data.wards) {
                // Small Beastward Spires (radius <= 64) protect roads, not Mage Islands
                if (ward.radius() <= 64) {
                    continue;
                }
                int radius = ward.radius() / RADIUS_FACTOR + PIER_REACH;
                if (new WardZone(ward.centerX(), ward.centerZ(), radius).contains(pos.getX(), pos.getZ())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isProtected(ServerLevel level, BlockPos pos) {
        return get(level).isProtected(pos.getX(), pos.getZ());
    }
}
