package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Where the ink of a seal is kept. */
public interface InkSurface {
    /** Null if there is none, or if it cannot be reached now. */
    @Nullable InkFaceGrid ink(BlockPos pos);

    /** To be called after changing one of its grids. */
    void changed(BlockPos pos);

    static InkSurface blocks(ServerLevel level, Direction side) {
        return new InkSurface() {
            @Override
            public @Nullable InkFaceGrid ink(BlockPos pos) {
                return level.isLoaded(pos) ? level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, side) : null;
            }

            @Override
            public void changed(BlockPos pos) {
                level.getChunkAt(pos).markUnsaved();
                InkNetwork.broadcastFaceUpdate(level, pos, side, ink(pos));
            }
        };
    }

    static InkSurface soles(ItemStack boots) {
        Map<BlockPos, InkFaceGrid> grids = SoleInk.under(boots).grids();
        return new InkSurface() {
            @Override
            public @Nullable InkFaceGrid ink(BlockPos pos) {
                return grids.get(pos);
            }

            @Override
            public void changed(BlockPos pos) {
                SoleInk.put(boots, SoleInk.of(grids));
            }
        };
    }
}
