package com.witchatelier.mc.client.blockentity;

import com.witchatelier.mc.block.entity.ApothecaryVialRackBlockEntity;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;

public class ApothecaryVialRackRenderState extends BlockEntityRenderState {
    public final ItemStackRenderState[] items = new ItemStackRenderState[ApothecaryVialRackBlockEntity.SLOT_COUNT];
    public Direction facing = Direction.NORTH;
}
