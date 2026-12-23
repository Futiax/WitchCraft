package com.witchatelier.mc.item;

import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class SilverwoodKnifeItem extends Item {
    public SilverwoodKnifeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (!level.isClientSide() && state.getDestroySpeed(level, pos) != 0.0F) {
            stack.hurtAndBreak(1, entity, entity.getUsedItemHand());
        }
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);

        ItemStack drop = null;
        if (state.is(ModBlocks.SILVERWOOD_BRANCH_YOUNG.get())) {
            drop = new ItemStack(ModItems.SILVERWOOD_TWIG.get());
        } else if (state.is(ModBlocks.SILVERWOOD_BRANCH_MATURE.get())) {
            drop = new ItemStack(ModItems.SILVERWOOD_FIBER.get());
        }

        if (drop == null) {
            return InteractionResult.PASS;
        }

        if (level instanceof ServerLevel serverLevel) {
            Player player = context.getPlayer();
            if (player != null) {
                context.getItemInHand().hurtAndBreak(1, player, context.getHand());
            }
            serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            serverLevel.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, 1.1F);

            ItemEntity dropped = new ItemEntity(
                    serverLevel,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    drop
            );
            dropped.setPickUpDelay(10);
            serverLevel.addFreshEntity(dropped);
        }

        return InteractionResult.SUCCESS;
    }
}
