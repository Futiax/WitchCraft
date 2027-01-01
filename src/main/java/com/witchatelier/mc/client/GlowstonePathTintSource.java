package com.witchatelier.mc.client;

import com.witchatelier.mc.block.GlowstonePathBlock;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tints the carved rune seam of {@link GlowstonePathBlock} to a warm, luminous variant
 * of its {@link DyeColor} when lit, or subdued carved slate when unlit.
 */
public final class GlowstonePathTintSource implements BlockTintSource {
    @Override
    public int color(BlockState state) {
        DyeColor dye = state.hasProperty(GlowstonePathBlock.COLOR)
                ? state.getValue(GlowstonePathBlock.COLOR)
                : DyeColor.YELLOW;
        boolean lit = state.hasProperty(GlowstonePathBlock.LIT) && state.getValue(GlowstonePathBlock.LIT);
        int base = rgbFor(dye);
        if (!lit) {
            return ARGB.opaque(mix(base, 0x3D3A42, 0.72F));
        }
        return ARGB.opaque(mix(base, 0xFFFDF2, 0.35F));
    }

    private static int rgbFor(DyeColor dye) {
        return switch (dye) {
            case WHITE -> 0xF5F3EC;
            case ORANGE -> 0xF59A3D;
            case MAGENTA -> 0xD96CD6;
            case LIGHT_BLUE -> 0x7AD3F6;
            case YELLOW -> 0xFFE38E;
            case LIME -> 0x99E550;
            case PINK -> 0xF69EC4;
            case GRAY -> 0x7A7E86;
            case LIGHT_GRAY -> 0xC4C8CE;
            case CYAN -> 0x4ED3CF;
            case PURPLE -> 0xA86EF0;
            case BLUE -> 0x5B8EF4;
            case BROWN -> 0xB88052;
            case GREEN -> 0x5CC96E;
            case RED -> 0xF05D5E;
            case BLACK -> 0x554E63;
        };
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return color(state);
    }

    private static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
