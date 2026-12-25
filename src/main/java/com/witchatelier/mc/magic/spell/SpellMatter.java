package com.witchatelier.mc.magic.spell;

import com.witchatelier.core.magic.spell.Influence;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

final class SpellMatter {
    private static final int COOKING_TICKS = 100;
    private static final int BLOCK_TICKS = 160;
    private static final int RARELY = 8;
    private static final int GROWTH = 24;
    private final Influence influence;
    private final ServerPlayer caster;
    private final Predicate<BlockPos> isSeal;
    private final Map<UUID, Integer> cooking = new HashMap<>();
    private final Map<BlockPos, Integer> heated = new HashMap<>();
    private int stored;
    private final Map<Block, Optional<Block>> smelted = new HashMap<>();

    SpellMatter(Influence influence, ServerPlayer caster, Predicate<BlockPos> isSeal) {
        this.influence = influence;
        this.caster = caster;
        this.isSeal = isSeal;
    }

    void soak(ServerLevel level, BlockPos pos, int ticks) {
        if (level.isLoaded(pos)) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && level.mayInteract(this.caster, pos)) {
                if (!(this.influence.edge() > 0.0) || !this.cut(level, pos, state)) {
                    if (!(this.influence.hardness() > 0.0) || !this.harden(level, pos, state)) {
                        if (!(this.influence.purity() > 0.0) || !clean(level, pos, state)) {
                            if (this.influence.growth() > 0.0 && level.getRandom().nextInt(24) == 0) {
                                grow(level, pos, state);
                            }

                            if (this.influence.temperature() > 20) {
                                this.heat(level, pos.immutable(), state, ticks);
                            }

                            if (this.influence.smothersFire() || this.influence.isGale() && !CampfireBlock.isLitCampfire(state)) {
                                putOut(level, pos, state);
                            }

                            if (this.influence.isWet() || this.influence.isFreezing()) {
                                this.wet(level, pos, state);
                            }

                            if (this.influence.charge() > 0.0) {
                                strike(level, pos, state);
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean clean(ServerLevel level, BlockPos pos, BlockState state) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = id.getPath().replaceFirst("^infested_", "").replaceFirst("^mossy_", "");
        Block pure = path.equals(id.getPath()) ? null : BuiltInRegistries.BLOCK.getOptional(id.withPath(path)).orElse(null);
        if (pure == null) {
            return false;
        }

        level.setBlockAndUpdate(pos, pure.withPropertiesOf(state));
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.0);
        return true;
    }

    static ItemStack purified(ItemStack stack) {
        return stack.is(Items.POISONOUS_POTATO) ? new ItemStack(Items.POTATO) : ItemStack.EMPTY;
    }

    void purify(ServerLevel level, ItemEntity item) {
        ItemStack pure = this.influence.purity() > 0.0 ? purified(item.getItem()) : ItemStack.EMPTY;
        if (!pure.isEmpty()) {
            item.setItem(pure.copyWithCount(item.getItem().getCount()));
            sound(level, item.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME);
        }
    }

    private static void grow(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof VegetationBlock
            && !state.is(BlockTags.REPLACEABLE)
            && state.getBlock() instanceof BonemealableBlock plant
            && plant.isValidBonemealTarget(level, pos, state, BonemealSource.MOB)) {
            if (plant.isBonemealSuccess(level, level.getRandom(), pos, state, BonemealSource.MOB)) {
                plant.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.MOB);
            }

            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.0);
        }
    }

    private void heat(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
        if (state.is(Blocks.SNOW)) {
            level.removeBlock(pos, false);
        } else if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }

        if (this.influence.isHot(250)) {
            light(level, pos, state);
        }

        if (!this.isSeal.test(pos) && isExposed(level, pos)) {
            if (!this.influence.isHot(150) || !state.is(BlockTags.ICE) && !state.is(Blocks.SNOW_BLOCK) && !state.is(Blocks.POWDER_SNOW)) {
                if (this.influence.isHot(600) && level.canSpreadFireAround(pos) && level.getRandom().nextInt(8) == 0) {
                    this.setAblaze(level, pos, state);
                }

                if (this.influence.isHot(1000)) {
                    this.melt(level, pos, state, ticks);
                }
            } else {
                level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            }
        }
    }

    private static void light(ServerLevel level, BlockPos pos, BlockState state) {
        if (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), 11);
            sound(level, pos, SoundEvents.FLINTANDSTEEL_USE);
        }
    }

    private void setAblaze(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.TNT)) {
            if (state.onCaughtFire(level, pos, null, this.caster, ItemStack.EMPTY)) {
                level.removeBlock(pos, false);
            }
        } else {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (state.isFlammable(level, pos, side) && level.isEmptyBlock(next) && !this.isSeal.test(next.below())) {
                    level.setBlockAndUpdate(next, BaseFireBlock.getState(level, next));
                    return;
                }
            }
        }
    }

    private void melt(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
        Optional<Block> result = this.smelted.computeIfAbsent(state.getBlock(), block -> smeltedBlock(level, state));
        boolean magma = result.isEmpty()
            && this.influence.isHot(2500)
            && (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(Blocks.SMOOTH_STONE));
        if (!result.isEmpty() || magma) {
            int time = this.heated.merge(pos, ticks, Integer::sum);
            if (!((double)time * this.influence.temperature() < 160.0 * (magma ? 2500 : 1000))) {
                this.heated.remove(pos);
                level.setBlockAndUpdate(pos, magma ? Blocks.MAGMA_BLOCK.defaultBlockState() : result.get().withPropertiesOf(state));
                level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.0);
                sound(level, pos, SoundEvents.LAVA_POP);
            }
        }
    }

    private static Optional<Block> smeltedBlock(ServerLevel level, BlockState state) {
        if (!state.hasBlockEntity() && state.getBlock().asItem() != Items.AIR) {
            ItemStack result = transformed(level, RecipeType.SMELTING, new ItemStack(state.getBlock()));
            return result.getItem() instanceof BlockItem item && item.getBlock() != state.getBlock() && !item.getBlock().defaultBlockState().hasBlockEntity()
                ? Optional.of(item.getBlock())
                : Optional.empty();
        } else {
            return Optional.empty();
        }
    }

    private static <T extends SingleItemRecipe> ItemStack transformed(ServerLevel level, RecipeType<T> type, ItemStack stack) {
        SingleRecipeInput input = new SingleRecipeInput(stack);
        return level.recipeAccess().getRecipeFor(type, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    void cook(ServerLevel level, ItemEntity item, int ticks) {
        if (this.influence.isHot(150)) {
            ItemStack stack = item.getItem();
            int time = this.cooking.merge(item.getUUID(), ticks, Integer::sum);
            double speed = Math.clamp(this.influence.temperature() / 700.0, 0.5, 8.0);
            if (!(time * speed < 100 + 10 * stack.getCount())) {
                this.cooking.remove(item.getUUID());
                ItemStack cooked = this.cooked(level, stack);
                if (!cooked.isEmpty()) {
                    item.setItem(cooked.copyWithCount(Math.min(cooked.getMaxStackSize(), cooked.getCount() * stack.getCount())));
                    sound(level, item.blockPosition(), SoundEvents.FIRE_EXTINGUISH);
                }
            }
        }
    }

    private ItemStack cooked(ServerLevel level, ItemStack stack) {
        ItemStack cooked = this.influence.isHot(150) ? transformed(level, RecipeType.CAMPFIRE_COOKING, stack) : ItemStack.EMPTY;
        return cooked.isEmpty() && this.influence.isHot(1000) ? transformed(level, RecipeType.SMELTING, stack) : cooked;
    }

    void cookIn(ServerLevel level, Container container, Vec3 at, int ticks) {
        this.stored += ticks;

        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            ItemStack made = stack.isEmpty() ? ItemStack.EMPTY : this.cooked(level, stack);
            made = made.isEmpty() && this.influence.purity() > 0.0 ? purified(stack) : made;
            if (made.isEmpty() && stack.getItem() instanceof BlockItem item) {
                BlockState loose = item.getBlock().defaultBlockState();
                BlockState set = this.influence.hardness() > 0.0
                    ? hardened(loose)
                    : (this.influence.isWet() && loose.getBlock() instanceof ConcretePowderBlock ? concrete(loose) : null);
                made = set == null ? ItemStack.EMPTY : new ItemStack(set.getBlock());
            }

            int count = made.getCount() * stack.getCount();
            if (!made.isEmpty() && count <= made.getMaxStackSize() && container.canPlaceItem(slot, made)) {
                double speed = Math.clamp(this.influence.temperature() / 700.0, 0.5, 8.0);
                if (this.stored * speed >= 100 + 10 * stack.getCount()) {
                    this.stored = 0;
                    container.setItem(slot, made.copyWithCount(count));
                    container.setChanged();
                    level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.01);
                    sound(level, BlockPos.containing(at), SoundEvents.FIRE_EXTINGUISH);
                }

                return;
            }
        }

        this.stored = 0;
    }

    static void pack(ServerLevel level, ItemEntity item) {
        ItemStack stack = item.getItem();

        for (int side = 3; side >= 2; side--) {
            int needed = side * side;
            if (stack.getCount() >= needed && (side != 2 || !(stack.getItem() instanceof BlockItem))) {
                CraftingInput input = CraftingInput.of(side, side, Collections.nCopies(needed, stack.copyWithCount(1)));
                CraftingRecipe recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(RecipeHolder::value).orElse(null);
                ItemStack packed = recipe == null ? ItemStack.EMPTY : recipe.assemble(input);
                if (packed.getCount() == 1 && recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty)) {
                    int made = stack.getCount() / needed;
                    int left = stack.getCount() % needed;
                    item.setItem(packed.copyWithCount(made));
                    if (left > 0) {
                        ItemEntity rest = new ItemEntity(level, item.getX(), item.getY(), item.getZ(), stack.copyWithCount(left));
                        rest.setDefaultPickUpDelay();
                        level.addFreshEntity(rest);
                    }

                    sound(level, item.blockPosition(), SoundEvents.SMITHING_TABLE_USE);
                    return;
                }
            }
        }
    }

    void meltArmor(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            int meltingPoint = slot.isArmor() ? meltingPoint(entity.getItemBySlot(slot)) : 0;
            if (meltingPoint != 0) {
                ItemStack armor = entity.getItemBySlot(slot);
                double share = this.influence.melting(meltingPoint);
                if (share > 0.0 && armor.isDamageableItem()) {
                    armor.hurtAndBreak((int)Math.ceil(share * armor.getMaxDamage()), entity, slot);
                }
            }
        }
    }

    boolean goesThroughArmor() {
        return this.influence.pierces() || this.influence.temperature() >= Influence.meltingPoint("iron");
    }

    private static int meltingPoint(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && !equippable.assetId().isEmpty() ? Influence.meltingPoint(equippable.assetId().get().identifier().getPath()) : 0;
    }

    static boolean wearsMetal(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.isArmor() && meltingPoint(entity.getItemBySlot(slot)) >= Influence.meltingPoint("gold")) {
                return true;
            }
        }

        return false;
    }

    private void wet(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.LAVA)) {
            level.setBlockAndUpdate(pos, (state.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState());
            sound(level, pos, SoundEvents.LAVA_EXTINGUISH);
        } else if (this.influence.isFreezing()) {
            if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
                level.setBlockAndUpdate(pos, Blocks.ICE.defaultBlockState());
            }
        } else if (state.is(Blocks.FARMLAND)) {
            if (state.getValue(FarmlandBlock.MOISTURE) < 7) {
                level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, 7), 2);
            }
        } else if (state.is(Blocks.CAULDRON)) {
            level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState());
        } else if (state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) < 3) {
            level.setBlockAndUpdate(pos, state.cycle(LayeredCauldronBlock.LEVEL));
        } else if (state.getBlock() instanceof ConcretePowderBlock) {
            BlockState concrete = concrete(state);
            if (concrete != null) {
                level.setBlockAndUpdate(pos, concrete);
            }
        }
    }

    private static void putOut(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(BlockTags.FIRE)) {
            level.removeBlock(pos, false);
        } else if (CampfireBlock.isLitCampfire(state)) {
            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, false));
        } else {
            if (!CandleBlock.isLit(state)) {
                return;
            }

            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, false));
        }

        sound(level, pos, SoundEvents.FIRE_EXTINGUISH);
    }

    private static void strike(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof LightningRodBlock rod) {
            if (!state.getValue(LightningRodBlock.POWERED)) {
                rod.onLightningStrike(state, level, pos);
            }
        } else {
            light(level, pos, state);
            if (level.getRandom().nextInt(8) == 0) {
                WeatheringCopper.getPrevious(state).ifPresent(clean -> level.setBlockAndUpdate(pos, clean));
            }
        }
    }

    private boolean cut(ServerLevel level, BlockPos pos, BlockState state) {
        boolean soft = state.is(BlockTags.LEAVES)
            || state.is(BlockTags.REPLACEABLE_BY_TREES)
            || state.is(Blocks.COBWEB)
            || state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
        if (soft && state.getFluidState().isEmpty() && !this.isSeal.test(pos) && mayBreak(level, pos, state, this.caster)) {
            level.destroyBlock(pos, true, this.caster);
            SealManager.eraseInk(level, pos);
            return true;
        } else {
            return false;
        }
    }

    static boolean mayBreak(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer caster) {
        return !caster.hasDisconnected() && !((BreakBlockEvent)NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, caster))).isCanceled();
    }

    private boolean harden(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState hard = hardened(state);
        if (hard != null && !this.isSeal.test(pos) && (!state.is(Blocks.WATER) || this.influence.temperature() <= 20)) {
            level.setBlockAndUpdate(pos, hard);
            level.levelEvent(2014, pos, Block.getId(hard));
            return true;
        } else {
            return false;
        }
    }

    private static @Nullable BlockState hardened(BlockState loose) {
        if (loose.is(Blocks.WATER)) {
            return loose.getFluidState().isSource() ? Blocks.ICE.defaultBlockState() : null;
        } else if (loose.is(Blocks.LAVA)) {
            return loose.getFluidState().isSource() ? Blocks.OBSIDIAN.defaultBlockState() : null;
        } else if (loose.is(Blocks.POWDER_SNOW)) {
            return Blocks.SNOW_BLOCK.defaultBlockState();
        } else if (loose.is(Blocks.MUD)) {
            return Blocks.PACKED_MUD.defaultBlockState();
        } else {
            return loose.is(Blocks.COBBLESTONE) ? null : (loose.getBlock() instanceof ConcretePowderBlock ? concrete(loose) : packed(loose));
        }
    }

    static @Nullable BlockState packed(BlockState loose) {
        if (loose.is(Blocks.SAND)) {
            return Blocks.SANDSTONE.defaultBlockState();
        } else if (loose.is(Blocks.RED_SAND)) {
            return Blocks.RED_SANDSTONE.defaultBlockState();
        } else if (loose.is(Blocks.GRAVEL)) {
            return Blocks.COBBLESTONE.defaultBlockState();
        } else {
            return loose.is(Blocks.COBBLESTONE) ? Blocks.STONE.defaultBlockState() : null;
        }
    }

    private static @Nullable BlockState concrete(BlockState powder) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(powder.getBlock());
        return BuiltInRegistries.BLOCK.getOptional(id.withPath(path -> path.replace("_powder", ""))).map(Block::defaultBlockState).orElse(null);
    }

    private static boolean isExposed(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && !level.getBlockState(next).isSolidRender()) {
                return true;
            }
        }

        return false;
    }

    private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.4F, 1.4F);
    }
}
