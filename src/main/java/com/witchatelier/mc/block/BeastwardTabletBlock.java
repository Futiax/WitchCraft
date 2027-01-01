package com.witchatelier.mc.block;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.mc.registry.ModAttachments;
import com.witchatelier.mc.world.structure.MageIslandWardData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;

/**
 * Framed hide-and-stone ward backing housed inside a Beastward Spire behind its side hatch.
 * Whenever a closed ring with a sigil inside is drawn on its front ({@link #FACING}) face,
 * the tablet activates a {@value #WARD_RADIUS}-block monster-repelling ward around the spire.
 */
public class BeastwardTabletBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final int WARD_RADIUS = 48;

    public BeastwardTabletBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(ACTIVE, false);
    }

    /**
     * Checks the ink drawn on the tablet's front face and synchronizes both its {@link #ACTIVE}
     * blockstate and the corresponding {@link MageIslandWardData} ward zone.
     *
     * @return {@code true} if the tablet is active and absorbed the seal as a peaceful Beastward
     */
    public static boolean syncWard(ServerLevel level, BlockPos pos, Direction side, @Nullable ServerPlayer player) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BeastwardTabletBlock) || state.getValue(FACING) != side) {
            return false;
        }
        InkFaceGrid grid = level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).getFace(pos, side);
        boolean closedWithContent = hasClosedSeal(grid);
        boolean wasActive = state.getValue(ACTIVE);

        if (closedWithContent) {
            MageIslandWardData.get(level).registerWard(pos.getX(), pos.getZ(), WARD_RADIUS);
            if (!wasActive) {
                level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7F, 1.35F);
                level.sendParticles(
                        ParticleTypes.END_ROD,
                        pos.getX() + 0.5 + side.getStepX() * 0.65,
                        pos.getY() + 0.5,
                        pos.getZ() + 0.5 + side.getStepZ() * 0.65,
                        18, 0.35, 0.4, 0.35, 0.03
                );
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.witch_atelier.beastward.activated")
                            .withStyle(ChatFormatting.GOLD));
                }
            }
            return true;
        } else {
            if (wasActive) {
                level.setBlock(pos, state.setValue(ACTIVE, false), Block.UPDATE_ALL);
                MageIslandWardData.get(level).unregisterWard(pos.getX(), pos.getZ());
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.witch_atelier.beastward.deactivated")
                            .withStyle(ChatFormatting.GRAY));
                }
            }
            return false;
        }
    }

    public static void onBroken(ServerLevel level, BlockPos pos) {
        MageIslandWardData.get(level).unregisterWard(pos.getX(), pos.getZ());
    }

    /**
     * Returns {@code true} when the tablet carries a closed ink ring enclosing both open space
     * (&ge; 60 interior pixels) and an interior sigil (&ge; 10 fresh ink pixels isolated from the outside).
     */
    private static boolean hasClosedSeal(@Nullable InkFaceGrid grid) {
        if (grid == null || !grid.hasFreshInk()) {
            return false;
        }
        int res = InkFaceGrid.RESOLUTION;
        boolean[] ink = new boolean[res * res];
        for (int v = 0; v < res; v++) {
            for (int u = 0; u < res; u++) {
                ink[v * res + u] = grid.pixelAt(u, v).fresh();
            }
        }

        // Flood-fill 4-connected non-ink space starting from the 32x32 border
        boolean[] outside = new boolean[res * res];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < res; i++) {
            enqueueBorder(i, 0, res, ink, outside, queue);
            enqueueBorder(i, res - 1, res, ink, outside, queue);
            enqueueBorder(0, i, res, ink, outside, queue);
            enqueueBorder(res - 1, i, res, ink, outside, queue);
        }
        while (!queue.isEmpty()) {
            int cur = queue.poll();
            int u = cur % res;
            int v = cur / res;
            if (u > 0) enqueueBorder(u - 1, v, res, ink, outside, queue);
            if (u + 1 < res) enqueueBorder(u + 1, v, res, ink, outside, queue);
            if (v > 0) enqueueBorder(u, v - 1, res, ink, outside, queue);
            if (v + 1 < res) enqueueBorder(u, v + 1, res, ink, outside, queue);
        }

        // Count enclosed empty space & enclosed interior sigil ink (ink not touching outside space)
        int enclosedSpace = 0;
        int interiorSigilInk = 0;
        for (int v = 1; v < res - 1; v++) {
            for (int u = 1; u < res - 1; u++) {
                int idx = v * res + u;
                if (!ink[idx]) {
                    if (!outside[idx]) {
                        enclosedSpace++;
                    }
                } else {
                    boolean touchesOutside =
                            outside[idx - 1] || outside[idx + 1]
                            || outside[idx - res] || outside[idx + res]
                            || outside[idx - res - 1] || outside[idx - res + 1]
                            || outside[idx + res - 1] || outside[idx + res + 1];
                    if (!touchesOutside) {
                        interiorSigilInk++;
                    }
                }
            }
        }
        return enclosedSpace >= 60 && interiorSigilInk >= 10;
    }

    private static void enqueueBorder(int u, int v, int res, boolean[] ink, boolean[] outside, ArrayDeque<Integer> queue) {
        int idx = v * res + u;
        if (!ink[idx] && !outside[idx]) {
            outside[idx] = true;
            queue.add(idx);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE) && random.nextInt(6) == 0) {
            Direction facing = state.getValue(FACING);
            level.addParticle(
                    ParticleTypes.ENCHANT,
                    pos.getX() + 0.5 + facing.getStepX() * 0.58 + (random.nextDouble() - 0.5) * 0.3,
                    pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 0.3,
                    pos.getZ() + 0.5 + facing.getStepZ() * 0.58 + (random.nextDouble() - 0.5) * 0.3,
                    0.0, 0.02, 0.0
            );
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
