package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.InkFaceGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parallel ink layer ("paradimension") attached to a {@code LevelChunk}.
 * Stores a sparse map of {@link FaceKey} -> {@link InkFaceGrid} (one per inked block face),
 * occupying zero air blocks and requiring no block replacement.
 */
public final class ChunkInkData {
    public record FaceKey(BlockPos pos, Direction face) {
    }

    public record SerializedFace(BlockPos pos, Direction face, ByteBuffer pixels, int precision, boolean engraved,
                                 boolean traced, boolean practiced) {
        public static final Codec<SerializedFace> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(SerializedFace::pos),
                Direction.CODEC.fieldOf("face").forGetter(SerializedFace::face),
                Codec.BYTE_BUFFER.fieldOf("pixels").forGetter(SerializedFace::pixels),
                Codec.INT.optionalFieldOf("precision", 100).forGetter(SerializedFace::precision),
                Codec.BOOL.optionalFieldOf("engraved", false).forGetter(SerializedFace::engraved),
                Codec.BOOL.optionalFieldOf("traced", false).forGetter(SerializedFace::traced),
                Codec.BOOL.optionalFieldOf("practiced", false).forGetter(SerializedFace::practiced)
        ).apply(instance, SerializedFace::new));
    }

    public static final MapCodec<ChunkInkData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SerializedFace.CODEC.listOf().optionalFieldOf("faces", List.of()).forGetter(ChunkInkData::toSerializedList)
    ).apply(instance, ChunkInkData::fromSerializedList));

    private final Map<FaceKey, InkFaceGrid> faces = new LinkedHashMap<>();

    public ChunkInkData() {
    }

    private List<SerializedFace> toSerializedList() {
        if (this.faces.isEmpty()) {
            return List.of();
        }
        List<SerializedFace> out = new ArrayList<>(this.faces.size());
        for (Map.Entry<FaceKey, InkFaceGrid> entry : this.faces.entrySet()) {
            InkFaceGrid grid = entry.getValue();
            if (!grid.isEmpty()) {
                out.add(new SerializedFace(
                        entry.getKey().pos(),
                        entry.getKey().face(),
                        ByteBuffer.wrap(grid.rawPixels()),
                        grid.precisionScore(),
                        grid.isEngraved(),
                        grid.isTraced(),
                        grid.isPracticed()
                ));
            }
        }
        return out;
    }

    private static ChunkInkData fromSerializedList(List<SerializedFace> serialized) {
        ChunkInkData data = new ChunkInkData();
        for (SerializedFace f : serialized) {
            ByteBuffer buf = f.pixels().duplicate();
            byte[] raw = new byte[Math.min(buf.remaining(), InkFaceGrid.PIXEL_COUNT)];
            buf.get(raw);
            InkFaceGrid grid = InkFaceGrid.fromRaw(raw, f.precision(), f.engraved());
            grid.setTraced(f.traced());
            grid.setPracticed(f.practiced());
            if (!grid.isEmpty()) {
                data.faces.put(new FaceKey(f.pos().immutable(), f.face()), grid);
            }
        }
        return data;
    }

    public boolean isEmpty() {
        return this.faces.isEmpty();
    }

    public Map<FaceKey, InkFaceGrid> faces() {
        return Collections.unmodifiableMap(this.faces);
    }

    public @Nullable InkFaceGrid getFace(BlockPos pos, Direction face) {
        return this.faces.get(new FaceKey(pos.immutable(), face));
    }

    public InkFaceGrid getOrCreateFace(BlockPos pos, Direction face) {
        return this.faces.computeIfAbsent(new FaceKey(pos.immutable(), face), k -> new InkFaceGrid());
    }

    public void setFace(BlockPos pos, Direction face, @Nullable InkFaceGrid grid) {
        FaceKey key = new FaceKey(pos.immutable(), face);
        if (grid == null || grid.isEmpty()) {
            this.faces.remove(key);
        } else {
            this.faces.put(key, grid);
        }
    }

    public boolean removeFace(BlockPos pos, Direction face) {
        return this.faces.remove(new FaceKey(pos.immutable(), face)) != null;
    }

    public boolean removeAllOnBlock(BlockPos pos) {
        boolean removed = false;
        BlockPos imm = pos.immutable();
        for (Direction dir : Direction.values()) {
            if (this.faces.remove(new FaceKey(imm, dir)) != null) {
                removed = true;
            }
        }
        return removed;
    }

    public void replaceAll(Map<FaceKey, InkFaceGrid> replacement) {
        this.faces.clear();
        this.faces.putAll(replacement);
    }
}
