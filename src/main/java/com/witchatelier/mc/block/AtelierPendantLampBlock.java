package com.witchatelier.mc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wide flared bronze-shade pendant lamp hanging on a slender chain with a glowing glass globe,
 * hanging from Silverwood branches, studio beams and vaulted Carn street arches.
 */
public class AtelierPendantLampBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(7.0, 10.0, 7.0, 9.0, 16.0, 9.0),
            Block.box(3.0, 6.0, 3.0, 13.0, 10.0, 13.0),
            Block.box(5.0, 2.0, 5.0, 11.0, 6.0, 11.0)
    );

    public AtelierPendantLampBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
