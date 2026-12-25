package com.witchatelier.mc.client;

import com.witchatelier.mc.block.entity.InkwellBlockEntity;
import com.witchatelier.mc.item.MagicInkItem;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;

/// Tints the liquid inside an inkwell with the color of the ink it holds.
///
/// The inkwell models use two tint layers on the liquid:
///  - [#BODY] (`tintindex` 0): the liquid itself, in the ink's ARGB color. A low alpha makes it see-through.
///  - [#EDGE] (`tintindex` 1): a highlight overlay on the meniscus and the liquid's edges. Faint on
///    regular inks, strong on see-through ones so the liquid stays readable.
public final class InkwellTintSource implements BlockTintSource {
    public static final InkwellTintSource BODY = new InkwellTintSource(false);
    public static final InkwellTintSource EDGE = new InkwellTintSource(true);

    /// Below this alpha the liquid counts as see-through and gets a strong outline.
    private static final int SEE_THROUGH_ALPHA = 0x80;
    private static final int SEE_THROUGH_EDGE = 0xFFDCEBFF;
    private static final int EDGE_ALPHA = 0x70;

    private final boolean edge;

    private InkwellTintSource(boolean edge) {
        this.edge = edge;
    }

    @Override
    public int color(BlockState state) {
        return this.forLiquid(MagicInkItem.DEFAULT_LIQUID_COLOR);
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof InkwellBlockEntity inkwell) {
            return this.forLiquid(inkwell.getStoredInkItem().getLiquidColor());
        }
        return this.color(state);
    }

    @Override
    public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        // The particle texture is the glass, which has no tint.
        return -1;
    }

    private int forLiquid(int liquid) {
        if (!this.edge) {
            return liquid;
        }
        if (ARGB.alpha(liquid) < SEE_THROUGH_ALPHA) {
            return SEE_THROUGH_EDGE;
        }
        // Lighter shade of the ink, blended softly over the liquid.
        return ARGB.color(EDGE_ALPHA, ARGB.srgbLerp(0.5F, ARGB.opaque(liquid), 0xFFFFFFFF));
    }
}
