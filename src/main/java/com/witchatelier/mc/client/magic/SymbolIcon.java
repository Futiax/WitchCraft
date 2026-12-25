package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.SymbolShapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class SymbolIcon {
    private static final int MIN_GRID_SCALE = 4;

    private SymbolIcon() {
    }

    static void draw(GuiGraphicsExtractor graphics, SymbolShapes.Pixels art, int x, int y, int size, int color) {
        draw(graphics, art, x, y, size, color, 0);
    }

    static void draw(GuiGraphicsExtractor graphics, SymbolShapes.Pixels art, int x, int y, int size, int color, int gridColor) {
        int guiScale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        int area = size * guiScale;
        int scale = Math.max(1, area / Math.max(art.width(), art.height()));
        int width = art.width() * scale;
        int height = art.height() * scale;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(1.0F / guiScale, 1.0F / guiScale);
        int left = (area - width) / 2;
        int top = (area - height) / 2;

        for (int row = 0; row < art.height(); row++) {
            int start = -1;

            for (int column = 0; column <= art.width(); column++) {
                boolean set = art.isSet(column, row);
                if (set && start < 0) {
                    start = column;
                } else if (!set && start >= 0) {
                    graphics.fill(left + start * scale, top + row * scale, left + column * scale, top + (row + 1) * scale, color);
                    start = -1;
                }
            }
        }

        if (gridColor != 0 && scale >= 4) {
            for (int column = 0; column <= art.width(); column++) {
                graphics.fill(left + column * scale, top, left + column * scale + 1, top + height, gridColor);
            }

            for (int row = 0; row <= art.height(); row++) {
                graphics.fill(left, top + row * scale, left + width, top + row * scale + 1, gridColor);
            }
        }

        graphics.pose().popMatrix();
    }
}
