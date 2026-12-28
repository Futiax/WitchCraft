package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SpellElement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DriedGhastBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

/** What Minecraft's own blocks do when wind, smoke, water, frost or sand reaches them. */
final class BlockReactions {
    /** One in so many chances, each time a spell reaches a block. */
    private static final int OFTEN = 4;
    private static final int RARELY = 12;
    /** Between two strokes of a bell, in ticks. */
    private static final int BELL_INTERVAL = 60;
    /** For a dried ghast to drink one step of the way, in ticks. */
    private static final int GHAST_TICKS = 100;
    /** Snow that a spell lays, in layers, without gathering any moisture. */
    private static final int DEEPEST_SNOW = 3;
    /** A mere mist does not soak the ground. */
    private static final double POURS = 0.5;

    private final Predicate<BlockPos> isSeal;
    /** What the wind has already opened: whoever closes it again has the last word. */
    private final Set<BlockPos> opened = new HashSet<>();
    private final Map<BlockPos, Long> rung = new HashMap<>();
    private final Map<BlockPos, Integer> soaked = new HashMap<>();

    BlockReactions(Predicate<BlockPos> isSeal) {
        this.isSeal = isSeal;
    }

    static boolean blows(Influence influence) {
        return influence.isGale() || influence.swirl() >= 0.9;
    }

    /** Whether there is something to do that {@link Influence#changesBlocks} does not tell. */
    static boolean concerns(SpellElement element, Influence influence) {
        return blows(influence) || element == SpellElement.SMOKE || element == SpellElement.SAND;
    }

    void soak(ServerLevel level, BlockPos pos, BlockState state, SpellElement element, Influence influence, int ticks) {
        if (element == SpellElement.SMOKE && state.is(BlockTags.BEEHIVES)) {
            Smoke.fill(level, pos);
        }
        if (this.isSeal.test(pos)) {
            return;
        }
        if (blows(influence)) {
            blow(level, pos, state);
        }
        if (influence.isWet() && influence.humidity() >= POURS) {
            drench(level, pos, state, ticks, Math.max(1.0, influence.humidity()));
        }
        if (influence.isFreezing()) {
            snow(level, pos, state, influence.humidity());
        }
        if (element == SpellElement.SAND) {
            wear(level, pos, state);
        }
    }

    // ------------------------------------------------------------------ wind

    private void blow(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof BellBlock bell) {
            long now = level.getGameTime();
            if (now - this.rung.getOrDefault(pos, -1000L) >= BELL_INTERVAL && bell.attemptToRing(level, pos, null)) {
                this.rung.put(pos.immutable(), now);
            }
        } else if (state.is(Blocks.LEAF_LITTER)) {
            if (level.getRandom().nextInt(OFTEN) == 0) {
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
                level.removeBlock(pos, false);
            }
        } else if (state.is(Blocks.SNOW)) {
            if (level.getRandom().nextInt(OFTEN) == 0) {
                int layers = state.getValue(SnowLayerBlock.LAYERS);
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
                level.setBlockAndUpdate(pos, layers > 1 ? state.setValue(SnowLayerBlock.LAYERS, layers - 1) : Blocks.AIR.defaultBlockState());
            }
        } else {
            open(level, pos, state);
        }
    }

    /** Same doors as a wind charge: not those of iron, nor those that redstone holds. */
    private void open(ServerLevel level, BlockPos pos, BlockState state) {
        boolean gives = state.getBlock() instanceof DoorBlock door && door.type().canOpenByWindCharge()
                || state.getBlock() instanceof TrapDoorBlock && !state.is(Blocks.IRON_TRAPDOOR) || state.getBlock() instanceof FenceGateBlock;
        if (!gives || state.getValue(BlockStateProperties.OPEN) || state.getValue(BlockStateProperties.POWERED)) {
            return;
        }
        BlockPos foot = state.getBlock() instanceof DoorBlock && level.getBlockState(pos.below()).is(state.getBlock()) ? pos.below() : pos;
        if (!this.opened.add(foot.immutable())) {
            return;
        }
        if (state.getBlock() instanceof DoorBlock door) {
            door.setOpen(null, level, state, pos, true);
        } else {
            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.OPEN, true));
            level.playSound(null, pos, state.getBlock() instanceof FenceGateBlock ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    // ------------------------------------------------------------------ water and frost

    /** @param dense how many times more water than usual */
    private void drench(ServerLevel level, BlockPos pos, BlockState state, int ticks, double dense) {
        if (state.is(BlockTags.CONVERTIBLE_TO_MUD)) {
            if (level.getRandom().nextDouble() * RARELY < dense) {
                level.setBlockAndUpdate(pos, Blocks.MUD.defaultBlockState());
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(Blocks.MUD.defaultBlockState()));
            }
        } else if (state.is(Blocks.SPONGE)) {
            level.setBlockAndUpdate(pos, Blocks.WET_SPONGE.defaultBlockState());
            level.playSound(null, pos, SoundEvents.SPONGE_ABSORB, SoundSource.BLOCKS, 0.6F, 1.0F);
        } else if (state.is(Blocks.DRIED_GHAST) && this.soaked.merge(pos.immutable(), (int) Math.round(ticks * dense), Integer::sum) >= GHAST_TICKS) {
            this.soaked.remove(pos);
            int drunk = state.getValue(DriedGhastBlock.HYDRATION_LEVEL);
            if (drunk < DriedGhastBlock.MAX_HYDRATION_LEVEL) {
                level.setBlock(pos, state.setValue(DriedGhastBlock.HYDRATION_LEVEL, drunk + 1), Block.UPDATE_CLIENTS);
                level.playSound(null, pos, SoundEvents.DRIED_GHAST_TRANSITION, SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
                // It only wakes up under water
                BlockState drowned = state.setValue(BlockStateProperties.WATERLOGGED, true);
                level.setBlock(pos, drowned, Block.UPDATE_CLIENTS);
                drowned.tick(level, pos, level.getRandom());
            }
        }
    }

    /** Snow settles on what the frost hits, but not over a drawing. */
    private void snow(ServerLevel level, BlockPos pos, BlockState state, double moisture) {
        if (level.getRandom().nextDouble() * RARELY > 1.0 + 4.0 * moisture) {
            return;
        }
        if (state.is(Blocks.SNOW)) {
            int layers = state.getValue(SnowLayerBlock.LAYERS);
            if (layers < Math.min(SnowLayerBlock.MAX_HEIGHT - 1, DEEPEST_SNOW + Math.round(2.0 * moisture))) {
                level.setBlockAndUpdate(pos, state.setValue(SnowLayerBlock.LAYERS, layers + 1));
            }
            return;
        }
        BlockPos above = pos.above();
        BlockState layer = Blocks.SNOW.defaultBlockState();
        if (level.isLoaded(above) && level.isEmptyBlock(above) && layer.canSurvive(level, above) && !SealManager.isInked(level, pos, Direction.UP)) {
            level.setBlockAndUpdate(above, layer);
        }
    }

    // ------------------------------------------------------------------ sand

    /** Thrown sand grinds what it hits: moss comes off, bricks crack, stone is reduced to cobbles. */
    private static void wear(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getRandom().nextInt(RARELY) != 0) {
            return;
        }
        BlockState worn = worn(state);
        if (worn != null) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
            level.setBlockAndUpdate(pos, worn);
        }
    }

    private static @Nullable BlockState worn(BlockState state) {
        if (state.is(Blocks.STONE)) {
            return Blocks.COBBLESTONE.defaultBlockState();
        }
        if (state.is(Blocks.DEEPSLATE)) {
            return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = id.getPath();
        String after = path.startsWith("mossy_") ? path.substring("mossy_".length()) : "cracked_" + path;
        return BuiltInRegistries.BLOCK.getOptional(id.withPath(after)).map(block -> block.withPropertiesOf(state)).orElse(null);
    }
}
