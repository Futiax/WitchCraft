package com.witchatelier.mc.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class MageIslandWardData extends SavedData {
    public static final Codec<MageIslandWardData> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(MageIslandWardData.WardZone.CODEC.listOf().optionalFieldOf("wards", List.of()).forGetter(d -> d.wards))
            .apply(instance, MageIslandWardData::new)
    );
    public static final SavedDataType<MageIslandWardData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath("witch_atelier", "mage_island_wards"), MageIslandWardData::new, CODEC
    );
    private final List<MageIslandWardData.WardZone> wards = new ArrayList<>();

    public MageIslandWardData() {
    }

    private MageIslandWardData(List<MageIslandWardData.WardZone> initial) {
        this.wards.addAll(initial);
    }

    public static MageIslandWardData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public synchronized void registerWard(int centerX, int centerZ, int radius) {
        for (MageIslandWardData.WardZone existing : this.wards) {
            if (existing.centerX() == centerX && existing.centerZ() == centerZ) {
                if (existing.radius() >= radius) {
                    return;
                }

                this.wards.remove(existing);
                break;
            }
        }

        this.wards.add(new MageIslandWardData.WardZone(centerX, centerZ, radius));
        this.setDirty();
    }

    public synchronized boolean isProtected(int x, int z) {
        for (MageIslandWardData.WardZone ward : this.wards) {
            if (ward.contains(x, z)) {
                return true;
            }
        }

        return false;
    }

    public static boolean isProtected(ServerLevel level, BlockPos pos) {
        return get(level).isProtected(pos.getX(), pos.getZ());
    }

    public record WardZone(int centerX, int centerZ, int radius) {
        public static final Codec<MageIslandWardData.WardZone> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    Codec.INT.fieldOf("center_x").forGetter(MageIslandWardData.WardZone::centerX),
                    Codec.INT.fieldOf("center_z").forGetter(MageIslandWardData.WardZone::centerZ),
                    Codec.INT.fieldOf("radius").forGetter(MageIslandWardData.WardZone::radius)
                )
                .apply(instance, MageIslandWardData.WardZone::new)
        );

        public boolean contains(int x, int z) {
            long dx = (long)x - this.centerX;
            long dz = (long)z - this.centerZ;
            long r = this.radius;
            return dx * dx + dz * dz <= r * r;
        }
    }
}
