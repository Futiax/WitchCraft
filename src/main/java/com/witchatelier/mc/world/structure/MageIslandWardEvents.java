package com.witchatelier.mc.world.structure;

import com.witchatelier.mc.block.BeastwardTabletBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * Enforces the Mage Island central tower's monster-repelling ward (5x island radius)
 * and automatically discovers Mage Island towers in both new and already-generated worlds.
 */
public final class MageIslandWardEvents {
    private MageIslandWardEvents() {
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        LevelChunk chunk = event.getChunk();
        for (StructureStart start : chunk.getAllStarts().values()) {
            if (start == null || start.getPieces().isEmpty()) {
                continue;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof MageIslandPiece island) {
                    MageIslandWardData.get(serverLevel).registerWard(
                            island.centerX(),
                            island.centerZ(),
                            island.wardRadius()
                    );
                } else if (piece instanceof BeastwardSpirePiece spire && spire.isIntact()) {
                    MageIslandWardData.get(serverLevel).registerWard(
                            spire.centerX(),
                            spire.centerZ(),
                            BeastwardTabletBlock.WARD_RADIUS
                    );
                }
            }
        }
    }

    public static void onSpawnPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType().getCategory() != MobCategory.MONSTER) {
            return;
        }
        if (isExplicitPlayerOrCommandSpawn(event.getSpawnType())) {
            return;
        }
        ServerLevel serverLevel = event.getLevel().getLevel();
        if (MageIslandWardData.isProtected(serverLevel, event.getPos())) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER) {
            return;
        }
        if (isExplicitPlayerOrCommandSpawn(event.getSpawnType())) {
            return;
        }
        ServerLevel serverLevel = event.getLevel().getLevel();
        if (MageIslandWardData.isProtected(serverLevel, event.getEntity().blockPosition())) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    private static boolean isExplicitPlayerOrCommandSpawn(EntitySpawnReason reason) {
        return reason == EntitySpawnReason.SPAWN_ITEM_USE
                || reason == EntitySpawnReason.COMMAND
                || reason == EntitySpawnReason.BUCKET
                || reason == EntitySpawnReason.DISPENSER;
    }
}
