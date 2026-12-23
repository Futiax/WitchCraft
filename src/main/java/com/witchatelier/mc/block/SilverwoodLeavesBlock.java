package com.witchatelier.mc.block;

import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public class SilverwoodLeavesBlock extends Block {
    private static final float SEED_DROP_CHANCE = 0.001F;

    public SilverwoodLeavesBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        if (random.nextFloat() < SEED_DROP_CHANCE
                && level.isBrightOutside()
                && level.getBlockState(pos.below()).is(Blocks.AIR)) {
            ItemEntity seed = new ItemEntity(
                    level,
                    pos.getX() + 0.5,
                    pos.getY() - 0.5,
                    pos.getZ() + 0.5,
                    new ItemStack(ModItems.SILVERWOOD_SEED.get())
            );
            seed.setPickUpDelay(10);
            level.addFreshEntity(seed);
        }
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean willHarvest, FluidState fluid) {
        boolean result = super.onDestroyedByPlayer(state, level, pos, player, tool, willHarvest, fluid);
        if (!level.isClientSide() && tool.is(Items.SHEARS) && level instanceof ServerLevel serverLevel) {
            ItemEntity leaves = new ItemEntity(
                    serverLevel,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    new ItemStack(ModBlocks.SILVERWOOD_LEAVES.get())
            );
            leaves.setPickUpDelay(10);
            serverLevel.addFreshEntity(leaves);
        }
        return result;
    }
}
