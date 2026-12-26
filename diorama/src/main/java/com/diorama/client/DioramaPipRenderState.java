package com.diorama.client;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record DioramaPipRenderState(
        List<DioramaScenePlayer.BlockEntry> blocks,
        List<DioramaScenePlayer.ItemEntry> items,
        List<DioramaScenePlayer.HighlightEntry> highlights,
        @Nullable DioramaPainter painter,
        float time,
        float centerX,
        float centerY,
        float centerZ,
        float yaw,
        float pitch,
        int x0,
        int y0,
        int x1,
        int y1,
        float scale,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {
    public DioramaPipRenderState(
            List<DioramaScenePlayer.BlockEntry> blocks,
            List<DioramaScenePlayer.ItemEntry> items,
            List<DioramaScenePlayer.HighlightEntry> highlights,
            @Nullable DioramaPainter painter,
            float time,
            float centerX,
            float centerY,
            float centerZ,
            float yaw,
            float pitch,
            int x0,
            int y0,
            int x1,
            int y1,
            float scale,
            @Nullable ScreenRectangle scissorArea
    ) {
        this(
                blocks,
                items,
                highlights,
                painter,
                time,
                centerX,
                centerY,
                centerZ,
                yaw,
                pitch,
                x0,
                y0,
                x1,
                y1,
                scale,
                scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea)
        );
    }
}
