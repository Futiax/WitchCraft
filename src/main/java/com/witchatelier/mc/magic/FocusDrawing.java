package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.reading.SymbolReader;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * The square of block faces framed by Focus Mode, read as one drawing. Shared by the client (live score)
 * and the server (the score that counts).
 */
public final class FocusDrawing {
    private FocusDrawing() {
    }

    /** Blocks of the frame, row by row from its top-left corner. {@code gridSize} is odd. */
    public static List<BlockPos> positions(BlockPos anchor, Direction face, int gridSize) {
        int half = gridSize / 2;
        List<BlockPos> positions = new ArrayList<>(gridSize * gridSize);
        for (int cellV = -half; cellV <= half; cellV++) {
            for (int cellU = -half; cellU <= half; cellU++) {
                positions.add(FaceProjection.cell(anchor, face, cellU, cellV));
            }
        }
        return positions;
    }

    /** Every face of the frame with ink on it, not counting what spells have used up. */
    public static List<InkFaceGrid> inkedFaces(Level level, BlockPos anchor, Direction face, int gridSize) {
        List<InkFaceGrid> faces = new ArrayList<>();
        for (BlockPos pos : positions(anchor, face, gridSize)) {
            InkFaceGrid grid = level.isLoaded(pos) ? level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, face) : null;
            if (grid != null && grid.hasFreshInk()) {
                faces.add(grid);
            }
        }
        return faces;
    }

    public static double score(Level level, BlockPos anchor, Direction face, int gridSize, String symbolId) {
        int side = gridSize * InkFaceGrid.RESOLUTION;
        boolean[] ink = new boolean[side * side];
        List<BlockPos> positions = positions(anchor, face, gridSize);
        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            InkFaceGrid grid = level.isLoaded(pos)
                    ? level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, face)
                    : null;
            if (grid == null) {
                continue;
            }
            int left = i % gridSize * InkFaceGrid.RESOLUTION;
            int top = i / gridSize * InkFaceGrid.RESOLUTION;
            for (int v = 0; v < InkFaceGrid.RESOLUTION; v++) {
                for (int u = 0; u < InkFaceGrid.RESOLUTION; u++) {
                    ink[(top + v) * side + left + u] = grid.pixelAt(u, v).fresh();
                }
            }
        }
        return SymbolReader.score(ink, side, symbolId, face.getAxis() == Direction.Axis.Y);
    }
}
