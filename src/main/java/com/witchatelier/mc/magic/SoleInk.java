package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.SymbolTrace;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.registry.ModDataComponents;
import org.jspecify.annotations.Nullable;

/**
 * Ink under a pair of boots: one drawing across both soles, whole only while the feet are together.
 * The soles are addressed like {@value #CELLS}x{@value #CELLS} blocks of a floor that no world has, so that strokes
 * and traced symbols travel as they do for blocks. Immutable, as anything kept in a component.
 */
public final class SoleInk {
    /** Blocks of drawing across both soles, and along them. */
    public static final int CELLS = 3;
    /** Ink pixels across both soles. */
    public static final int SIDE = CELLS * InkFaceGrid.RESOLUTION;
    /** Below any world, but within what a position can hold. */
    private static final int LEVEL = -2040;
    public static final BlockPos ANCHOR = new BlockPos(0, LEVEL, 0);
    public static final SoleInk BLANK = new SoleInk(new byte[SIDE * SIDE], false);

    public static final Codec<SoleInk> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BYTE_BUFFER.fieldOf("pixels").forGetter(ink -> ByteBuffer.wrap(ink.pixels.clone())),
            Codec.BOOL.optionalFieldOf("traced", false).forGetter(ink -> ink.traced)
    ).apply(instance, (buffer, traced) -> {
        ByteBuffer from = buffer.duplicate();
        byte[] pixels = new byte[SIDE * SIDE];
        from.get(pixels, 0, Math.min(from.remaining(), pixels.length));
        return new SoleInk(pixels, traced);
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, SoleInk> STREAM_CODEC = StreamCodec.of((buf, ink) -> {
        buf.writeBoolean(ink.traced);
        for (int cell = 0; cell < CELLS * CELLS; cell++) {
            InkNetwork.writePixels(buf, ink.cell(cell));
        }
    }, buf -> {
        boolean traced = buf.readBoolean();
        byte[] pixels = new byte[SIDE * SIDE];
        for (int cell = 0; cell < CELLS * CELLS; cell++) {
            byte[] read = InkNetwork.readPixels(buf);
            System.arraycopy(read, 0, pixels, cell * InkFaceGrid.PIXEL_COUNT, read.length);
        }
        return new SoleInk(pixels, traced);
    });

    /** One cell after the other. */
    private final byte[] pixels;
    private final boolean traced;

    private SoleInk(byte[] pixels, boolean traced) {
        this.pixels = pixels;
        this.traced = traced;
    }

    public static SoleInk of(Map<BlockPos, InkFaceGrid> grids) {
        byte[] pixels = new byte[SIDE * SIDE];
        boolean traced = false;
        for (Map.Entry<BlockPos, InkFaceGrid> entry : grids.entrySet()) {
            System.arraycopy(entry.getValue().rawPixels(), 0, pixels, index(entry.getKey()) * InkFaceGrid.PIXEL_COUNT, InkFaceGrid.PIXEL_COUNT);
            traced |= entry.getValue().isTraced();
        }
        return new SoleInk(pixels, traced);
    }

    private byte[] cell(int cell) {
        return Arrays.copyOfRange(this.pixels, cell * InkFaceGrid.PIXEL_COUNT, (cell + 1) * InkFaceGrid.PIXEL_COUNT);
    }

    private static int index(BlockPos pos) {
        return pos.getZ() * CELLS + pos.getX();
    }

    /** A copy to draw on, with every cell even if it is blank. */
    public Map<BlockPos, InkFaceGrid> grids() {
        Map<BlockPos, InkFaceGrid> grids = new LinkedHashMap<>();
        for (int cell = 0; cell < CELLS * CELLS; cell++) {
            InkFaceGrid grid = InkFaceGrid.fromRaw(cell(cell), 100, false);
            grid.setTraced(this.traced);
            grids.put(ANCHOR.offset(cell % CELLS, 0, cell / CELLS), grid);
        }
        return grids;
    }

    public boolean isBlank() {
        for (byte pixel : this.pixels) {
            if (pixel != 0) {
                return false;
            }
        }
        return true;
    }

    /** Only that drawing, around the middle of the soles, or null if it does not fit. */
    public static @Nullable SoleInk of(List<SymbolTrace.Pixel> drawing, InkType ink) {
        Map<BlockPos, InkFaceGrid> grids = BLANK.grids();
        for (SymbolTrace.Pixel pixel : drawing) {
            int u = SIDE / 2 + pixel.u();
            int v = SIDE / 2 + pixel.v();
            if (u < 0 || u >= SIDE || v < 0 || v >= SIDE) {
                return null;
            }
            InkFaceGrid grid = grids.get(ANCHOR.offset(u / InkFaceGrid.RESOLUTION, 0, v / InkFaceGrid.RESOLUTION));
            grid.setPixel(u % InkFaceGrid.RESOLUTION, v % InkFaceGrid.RESOLUTION, ink);
            grid.setTraced(true);
        }
        return of(grids);
    }

    // ------------------------------------------------------------------ boots

    public static boolean isSole(BlockPos pos) {
        return pos.getY() == LEVEL && pos.getX() >= 0 && pos.getX() < CELLS && pos.getZ() >= 0 && pos.getZ() < CELLS;
    }

    public static boolean isBoots(ItemStack stack) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.FEET;
    }

    public static SoleInk under(ItemStack boots) {
        return boots.getOrDefault(ModDataComponents.SOLE_INK.get(), BLANK);
    }

    public static void put(ItemStack boots, SoleInk ink) {
        if (ink.isBlank()) {
            boots.remove(ModDataComponents.SOLE_INK.get());
        } else {
            boots.set(ModDataComponents.SOLE_INK.get(), ink);
        }
    }

    /** The boots in one hand with a brush in the other, or else the ones worn. Null without a brush or boots. */
    public static @Nullable ItemStack drawnBy(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (main.getItem() instanceof MagicPenItem && isBoots(off)) {
            return off;
        }
        if (off.getItem() instanceof MagicPenItem && isBoots(main)) {
            return main;
        }
        ItemStack worn = player.getItemBySlot(EquipmentSlot.FEET);
        return (main.getItem() instanceof MagicPenItem || off.getItem() instanceof MagicPenItem) && isBoots(worn) ? worn : null;
    }

    /** Changes one cell of the boots being drawn on. */
    public static void edit(ItemStack boots, BlockPos pos, Consumer<InkFaceGrid> change) {
        Map<BlockPos, InkFaceGrid> grids = under(boots).grids();
        change.accept(grids.get(pos));
        if (grids.values().stream().allMatch(InkFaceGrid::isEmpty)) {
            // What is drawn later is a new drawing
            boots.remove(ModDataComponents.SOLE_INK.get());
        } else {
            put(boots, of(grids));
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SoleInk ink && this.traced == ink.traced && Arrays.equals(this.pixels, ink.pixels);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(this.pixels) + Boolean.hashCode(this.traced);
    }
}
