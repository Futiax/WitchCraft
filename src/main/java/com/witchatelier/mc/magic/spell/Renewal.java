package com.witchatelier.mc.magic.spell;

import com.witchatelier.mc.item.MagicInkItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jspecify.annotations.Nullable;

/**
 * What Repetition does: everything around the seal goes back to what it was. Broken blocks come back, so they leave
 * nothing behind, and damaged things lying there mend little by little. Living beings are left alone.
 */
public final class Renewal {
    /** Time before a block comes back. */
    private static final int DELAY = 40;
    private static final int MEND_INTERVAL = 20;
    /** Neighbors must not notice: the magic undoes a change, it does not make another one. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** @param drops what there would have been to pick up */
    private record Lost(BlockPos pos, BlockState state, List<ItemStack> drops, int due) {
    }

    private final ActiveSeal spell;
    private final List<Lost> lost = new ArrayList<>();

    Renewal(ActiveSeal spell) {
        this.spell = spell;
    }

    // ------------------------------------------------------------------ what gets broken

    public static void onBlockDrops(BlockDropsEvent event) {
        BlockState state = event.getState();
        Renewal renewal = isSimple(state) ? at(event.getLevel(), event.getPos()) : null;
        if (renewal != null && renewal.remember(event.getPos(), state, event.getDrops().stream().map(ItemEntity::getItem).toList())) {
            event.setCanceled(true);
        }
    }

    public static void onExplosion(ExplosionEvent.Detonate event) {
        Explosion.BlockInteraction effect = event.getExplosion().getBlockInteraction();
        if (!(event.getLevel() instanceof ServerLevel level)
                || effect != Explosion.BlockInteraction.DESTROY && effect != Explosion.BlockInteraction.DESTROY_WITH_DECAY) {
            return;
        }
        event.getAffectedBlocks().removeIf(pos -> {
            BlockState state = level.getBlockState(pos);
            Renewal renewal = state.isAir() || !isSimple(state) || state.is(Blocks.TNT) ? null : at(level, pos);
            if (renewal == null || !renewal.remember(pos, state, ConjuredBlocks.isConjured(level, pos, state) ? List.of() : Block.getDrops(state, level, pos, null, null, ItemStack.EMPTY))) {
                return false;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIETLY);
            return true;
        });
    }

    /** What a chest held cannot be brought back with it. */
    private static boolean isSimple(BlockState state) {
        return !state.hasBlockEntity();
    }

    private static @Nullable Renewal at(ServerLevel level, BlockPos pos) {
        return SealManager.seals(level).stream().filter(seal -> seal.renews(pos)).findFirst().map(ActiveSeal::renewal).orElse(null);
    }

    /** @return false if something else is already to come back there */
    private boolean remember(BlockPos pos, BlockState state, List<ItemStack> drops) {
        if (this.lost.stream().anyMatch(l -> l.pos().equals(pos))) {
            return false;
        }
        this.lost.add(new Lost(pos.immutable(), state, drops, this.spell.age() + DELAY));
        return true;
    }

    // ------------------------------------------------------------------ and what comes back

    void tick(ServerLevel level) {
        restoreAll(level, this.spell.age());
        if (this.spell.age() % MEND_INTERVAL == 0) {
            for (Entity entity : ActiveSeal.near(level, this.spell.around(this.spell.renewalReach()), e -> e instanceof ItemEntity item && item.getItem().isDamaged() && !(item.getItem().getItem() instanceof MagicInkItem))) {
                ItemStack mended = ((ItemEntity) entity).getItem().copy();
                mended.setDamageValue(mended.getDamageValue() - Math.max(1, mended.getMaxDamage() / 100));
                ((ItemEntity) entity).setItem(mended);
                level.sendParticles(ParticleTypes.ENCHANT, entity.getX(), entity.getY() + 0.4, entity.getZ(), 4, 0.2, 0.2, 0.2, 0.0);
            }
        }
    }

    /** One block coming back may break another. */
    private boolean restoreAll(ServerLevel level, int age) {
        List<Lost> back = List.copyOf(this.lost).stream().filter(l -> l.due() <= age && restore(level, l)).toList();
        return this.lost.removeAll(back);
    }

    /** The spell ends: everything it still holds comes back at once, or is dropped where there is no more room for it. */
    void finish(ServerLevel level) {
        // Some need others to stand on
        while (restoreAll(level, Integer.MAX_VALUE)) {
        }
        this.lost.forEach(l -> drop(level, l));
        this.lost.clear();
    }

    /** @return false if it has to wait */
    private static boolean restore(ServerLevel level, Lost lost) {
        BlockState now = level.getBlockState(lost.pos());
        if (now.equals(lost.state())) {
            return true;
        }
        if (!now.canBeReplaced()) {
            drop(level, lost);
            return true;
        }
        if (!lost.state().canSurvive(level, lost.pos()) || !level.isUnobstructed(lost.state(), lost.pos(), CollisionContext.empty())) {
            return false;
        }
        level.setBlock(lost.pos(), lost.state(), QUIETLY);
        level.sendParticles(ParticleTypes.ENCHANT, lost.pos().getX() + 0.5, lost.pos().getY() + 0.8, lost.pos().getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0.0);
        level.playSound(null, lost.pos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, 1.4F);
        return true;
    }

    private static void drop(ServerLevel level, Lost lost) {
        lost.drops().forEach(stack -> Block.popResource(level, lost.pos(), stack));
    }
}
