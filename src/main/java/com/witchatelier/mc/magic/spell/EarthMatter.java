package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Grains;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.mc.block.DustCloudBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The spells of Earth and Sand make no matter, they move what is there: stone rises from stone and dirt from dirt.
 * Where several lie behind the seal, what rises is their mix. Ground down, stone becomes gravel and then sand.
 */
public final class EarthMatter {
    /** How far they reach around the ring, in blocks: enough for a floor laid over the ground. */
    private static final double REACH = 3.5;
    /** However large the seal and however much it gathers. */
    private static final double MAX_REACH = 12.0;

    private EarthMatter() {
    }

    /** How far a spell finds what it works with, in blocks: also water, see {@link LocalClimate#pool}. */
    static double reach(double radius, double gathering) {
        return Math.min(MAX_REACH, (REACH + radius) * gathering);
    }

    /**
     * What the spell makes: the mix of all that answers it in the half sphere behind the seal, which stays as it is.
     *
     * @param radius    of the ring
     * @param gathering how many times further than usual it reaches, see {@link com.witchatelier.core.magic.spell.Seal#gathering()}
     */
    public static Grains<BlockState> under(BlockGetter level, Vec3 center, Direction side, double radius, double gathering, SpellElement element, boolean hard) {
        Grains<BlockState> grains = new Grains<>();
        double reach = reach(radius, gathering);
        int r = (int) Math.ceil(reach);
        BlockPos surface = BlockPos.containing(center.subtract(side.getUnitVec3().scale(0.5)));
        Direction.Axis axis = side.getAxis();
        for (int depth = 0; depth <= r; depth++) {
            for (int u = -r; u <= r; u++) {
                for (int v = -r; v <= r; v++) {
                    BlockPos pos = surface.relative(side.getOpposite(), depth).offset(axis == Direction.Axis.X ? 0 : u, axis == Direction.Axis.Y ? 0 : axis == Direction.Axis.X ? u : v, axis == Direction.Axis.Z ? 0 : v);
                    if (Vec3.atCenterOf(pos).distanceTo(center) > reach || level instanceof Level world && !world.isLoaded(pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    BlockState raised = raised(state, element, hard);
                    if (raised != null) {
                        // A path or a field is a little lower than a full block
                        double height = Math.clamp(state.getShape(level, pos).max(Direction.Axis.Y), 0.0, 1.0);
                        grains.add(raised, Math.round(height * Grains.PER_BLOCK));
                    }
                }
            }
        }
        return grains;
    }

    /** Loose matter that would fall is packed. Nothing precious is copied: ore, metal and the like do not answer. */
    public static @Nullable BlockState raised(BlockState ground, SpellElement element, boolean hard) {
        Block sandstone = sandstone(ground);
        if (sandstone != null) {
            return sandstone.defaultBlockState();
        }
        if (element == SpellElement.SAND) {
            return null;
        }
        if (isDirt(ground)) {
            return (hard ? Blocks.PACKED_MUD : ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.MUD) || ground.is(Blocks.PACKED_MUD) ? ground.getBlock() : Blocks.DIRT).defaultBlockState();
        }
        if (ground.is(Blocks.GRAVEL) || ground.is(Blocks.COBBLESTONE)) {
            return (hard ? Blocks.STONE : Blocks.COBBLESTONE).defaultBlockState();
        }
        return isStone(ground) || ground.is(Blocks.END_STONE) || ground.is(Blocks.CLAY) ? ground.getBlock().defaultBlockState() : null;
    }

    /** One step finer, the block itself if it cannot be any finer, or null if grinding only leaves dust. */
    public static @Nullable BlockState ground(BlockState block) {
        if (block.is(Blocks.SAND) || block.is(Blocks.RED_SAND)) {
            return block;
        }
        Block sandstone = sandstone(block);
        if (sandstone != null) {
            return (sandstone == Blocks.RED_SANDSTONE ? Blocks.RED_SAND : Blocks.SAND).defaultBlockState();
        }
        if (block.is(Blocks.GRAVEL) || block.is(Blocks.GLASS) || block.is(Blocks.END_STONE)) {
            return Blocks.SAND.defaultBlockState();
        }
        if (isDirt(block)) {
            // Loose already: only what grows on it goes
            return block.is(Blocks.COARSE_DIRT) || block.is(BlockTags.MUD) ? block : Blocks.DIRT.defaultBlockState();
        }
        return isStone(block) ? Blocks.GRAVEL.defaultBlockState() : null;
    }

    public static @Nullable BlockState packed(BlockState loose) {
        if (loose.is(Blocks.SAND)) {
            return Blocks.SANDSTONE.defaultBlockState();
        }
        if (loose.is(Blocks.RED_SAND)) {
            return Blocks.RED_SANDSTONE.defaultBlockState();
        }
        if (loose.is(Blocks.GRAVEL)) {
            return Blocks.COBBLESTONE.defaultBlockState();
        }
        return loose.is(Blocks.COBBLESTONE) ? Blocks.STONE.defaultBlockState() : null;
    }

    /** Sand as it was before it was packed to stand. */
    static BlockState loose(BlockState raised) {
        return raised.is(Blocks.SANDSTONE) ? Blocks.SAND.defaultBlockState() : raised.is(Blocks.RED_SANDSTONE) ? Blocks.RED_SAND.defaultBlockState() : raised;
    }

    /** What a cloud of it is made of. */
    public static DustCloudBlock.Matter dust(BlockState raised) {
        return raised.is(Blocks.SANDSTONE) ? DustCloudBlock.Matter.SAND : raised.is(Blocks.RED_SANDSTONE) ? DustCloudBlock.Matter.RED_SAND
                : isDirt(raised) ? DustCloudBlock.Matter.DIRT : DustCloudBlock.Matter.GRAVEL;
    }

    public static int color(BlockState matter) {
        return matter.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
    }

    private static @Nullable Block sandstone(BlockState state) {
        if (state.is(Blocks.SAND) || state.is(Blocks.SANDSTONE) || state.is(Blocks.CUT_SANDSTONE) || state.is(Blocks.CHISELED_SANDSTONE) || state.is(Blocks.SMOOTH_SANDSTONE)) {
            return Blocks.SANDSTONE;
        }
        return state.is(Blocks.RED_SAND) || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.CUT_RED_SANDSTONE) || state.is(Blocks.CHISELED_RED_SANDSTONE)
                || state.is(Blocks.SMOOTH_RED_SANDSTONE) ? Blocks.RED_SANDSTONE : null;
    }

    private static boolean isDirt(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.GRASS_BLOCKS) || state.is(BlockTags.MUD) || state.is(Blocks.PACKED_MUD)
                || state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM);
    }

    private static boolean isStone(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.STONE_BRICKS)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.COBBLED_DEEPSLATE)
                || state.is(Blocks.SMOOTH_STONE) || state.is(Blocks.CALCITE) || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.POLISHED_DIORITE) || state.is(Blocks.POLISHED_GRANITE) || state.is(Blocks.POLISHED_DEEPSLATE);
    }
}
