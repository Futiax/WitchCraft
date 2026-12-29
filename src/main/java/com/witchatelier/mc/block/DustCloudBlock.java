package com.witchatelier.mc.block;

import com.witchatelier.core.magic.spell.BedShape;
import com.witchatelier.mc.magic.spell.EarthMatter;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Cloud of ground matter, packed enough to lie on. It sinks under a weight; only the spell gives it its shape back. */
public class DustCloudBlock extends TransparentBlock {
    /** What the ground was crushed into. */
    public enum Matter implements StringRepresentable {
        SAND, RED_SAND, DIRT, GRAVEL;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Matter> MATTER = EnumProperty.create("matter", Matter.class);
    public static final IntegerProperty SUNK = IntegerProperty.create("sunk", 0, 3);
    /** By Convergence: one sinks less into it. */
    public static final BooleanProperty PACKED = BooleanProperty.create("packed");
    private static final VoxelShape[] SHAPES = {Shapes.block(), Block.box(0, 0, 0, 16, 13, 16), Block.box(0, 0, 0, 16, 10, 16), Block.box(0, 0, 0, 16, 8, 16)};
    /** Width of an entity from which on it is as heavy as can be. */
    private static final double HUGE = 1.3;

    public DustCloudBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MATTER, Matter.SAND).setValue(SUNK, 0).setValue(PACKED, true));
    }

    /** @param raised what a spell of Earth would make of the ground, see {@link EarthMatter#raised} */
    public BlockState of(BlockState raised, boolean packed) {
        return defaultBlockState().setValue(MATTER, EarthMatter.dust(raised)).setValue(PACKED, packed);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MATTER, SUNK, PACKED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SUNK)];
    }

    /** From all sides, unlike {@link CloudBlock}: one climbs on it instead of walking into it. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SUNK)];
    }

    /** Only the outside of the whole cloud is seen. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction direction) {
        if (!neighbor.is(this)) {
            return super.skipRendering(state, neighbor, direction);
        }
        return switch (direction) {
            case UP -> state.getValue(SUNK) == 0;
            case DOWN -> neighbor.getValue(SUNK) == 0;
            default -> neighbor.getValue(SUNK) <= state.getValue(SUNK);
        };
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel && entity instanceof LivingEntity) {
            int deepest = (int) Math.clamp(Math.round(BedShape.now().sink()) + (state.getValue(PACKED) ? 0 : 1) + (entity.getBbWidth() >= HUGE ? 1 : 0) - (entity.isCrouching() ? 1 : 0), 0, 3);
            if (state.getValue(SUNK) < deepest) {
                level.setBlockAndUpdate(pos, state.setValue(SUNK, state.getValue(SUNK) + 1));
            }
        }
        super.stepOn(level, pos, state, entity);
    }

    /** One step back to its full height, once nobody lies on it. */
    public static void rise(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getValue(SUNK) > 0 && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).expandTowards(0.0, 0.2, 0.0)).isEmpty()) {
            level.setBlockAndUpdate(pos, state.setValue(SUNK, state.getValue(SUNK) - 1));
        }
    }
}
