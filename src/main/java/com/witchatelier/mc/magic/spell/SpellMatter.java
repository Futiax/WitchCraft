package com.witchatelier.mc.magic.spell;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.item.HeatTransfer;
import com.witchatelier.mc.item.MagicInkItem;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SpellElement;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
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
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

/**
 * What a spell does to the matter it reaches: blocks, items and armor. These changes are real and stay
 * after the spell. {@link Influence} decides how far they go.
 */
final class SpellMatter {
    /** Armor that conducts electricity, by the name of its equipment asset. */
    private static final Set<String> METALS = Set.of("copper", "gold", "iron", "chainmail", "netherite");
    private static final TagKey<Item> WASTE = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "waste"));
    /** Time for one item to cook, or a block to melt, at the lowest temperature that does it. */
    private static final int COOKING_TICKS = 100;
    private static final int BLOCK_TICKS = 160;
    /** One in so many chances, each time flames lick a block, that it catches fire or that lightning cleans it. */
    private static final int RARELY = 8;
    /** Same for a plant that grows a little. */
    private static final int GROWTH = 24;

    /** Of what heat does not change. */
    static final int NEVER = Integer.MIN_VALUE;
    /** Ice and snow need this much from the metal they lie on. */
    private static final int THAWS = 40;

    private Influence influence;
    /** They may come back as another entity. */
    private final Supplier<ServerPlayer> caster;
    private final Predicate<BlockPos> isSeal;
    private final SpellElement element;
    private final BlockReactions reactions;
    /** Whether the ice it makes on water melts by itself: whoever wears the spell does not freeze a lake for good. */
    private boolean passing;
    private final Map<UUID, Integer> cooking = new HashMap<>();
    private final Map<BlockPos, Integer> heated = new HashMap<>();
    /** Time spent on the next stack of a container. */
    private int stored;
    private final Map<Block, Optional<Block>> smelted = new HashMap<>();

    /** @param isSeal the blocks the seal is drawn on, which its own flames spare */
    SpellMatter(SpellElement element, Influence influence, Supplier<ServerPlayer> caster, Predicate<BlockPos> isSeal) {
        this.element = element;
        this.reactions = new BlockReactions(isSeal);
        this.influence = influence;
        this.caster = caster;
        this.isSeal = isSeal;
    }

    void setInfluence(Influence influence) {
        this.influence = influence;
    }

    void setPassing(boolean passing) {
        this.passing = passing;
    }

    /** Whether blocks can feel it at all. */
    boolean changesBlocks() {
        return this.influence.changesBlocks() || BlockReactions.concerns(this.element, this.influence);
    }

    /** @param ticks how long the spell has been on that block since the last call */
    void soak(ServerLevel level, BlockPos pos, int ticks) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !level.mayInteract(this.caster.get(), pos)) {
            return;
        }
        if (this.influence.edge() > 0.0 && cut(level, pos, state)) {
            return;
        }
        if (this.influence.hardness() > 0.0 && harden(level, pos, state)) {
            return;
        }
        if (this.influence.purity() > 0.0 && clean(level, pos, state)) {
            return;
        }
        if (this.influence.growth() > 0.0 && level.getRandom().nextInt(GROWTH) == 0) {
            grow(level, pos, state);
        }
        if (this.influence.temperature() > Influence.AMBIENT) {
            heat(level, pos.immutable(), state, ticks, this.influence.temperature());
        }
        if (this.influence.smothersFire() || this.influence.isGale() && !CampfireBlock.isLitCampfire(state)) {
            // Wind only makes embers glow brighter
            putOut(level, pos, state);
        }
        if (this.influence.isWet() || this.influence.isFreezing()) {
            wet(level, pos, state);
        }
        if (this.influence.charge() > 0.0) {
            strike(level, pos, state);
        }
        BlockState now = level.getBlockState(pos);
        if (!now.isAir()) {
            this.reactions.soak(level, pos, now, this.element, this.influence, ticks);
        }
    }

    /** Moss and vermin leave the stone they were in. */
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

    /** Spoiled or useless things, that a spell can sort out. */
    static boolean isWaste(ItemStack stack) {
        return stack.is(WASTE) || !purified(stack).isEmpty();
    }

    /** What is left of tainted food once it is pure, or nothing if there is nothing to take away. */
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

    /** Crops, saplings and the like. Grass and moss are left alone: they would overrun everything. */
    private static void grow(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof VegetationBlock && !state.is(BlockTags.REPLACEABLE) && state.getBlock() instanceof BonemealableBlock plant
                && plant.isValidBonemealTarget(level, pos, state, BonemealSource.MOB)) {
            if (plant.isBonemealSuccess(level, level.getRandom(), pos, state, BonemealSource.MOB)) {
                plant.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.MOB);
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.0);
        }
    }

    // ------------------------------------------------------------------ fire

    private void heat(ServerLevel level, BlockPos pos, BlockState state, int ticks, int temperature) {
        if (state.is(Blocks.SNOW)) {
            level.removeBlock(pos, false);
        } else if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }
        if (temperature >= Influence.LIGHTS_FIRES) {
            light(level, pos, state);
        }
        if (this.isSeal.test(pos) || !isExposed(level, pos)) {
            return;
        }
        if (temperature >= Influence.COOKS_FOOD && (state.is(BlockTags.ICE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW))) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            return;
        }
        if (temperature >= Influence.SETS_ABLAZE && level.canSpreadFireAround(pos) && level.getRandom().nextInt(RARELY) == 0) {
            setAblaze(level, pos, state);
        }
        if (temperature >= Influence.SMELTS) {
            melt(level, pos, state, ticks, temperature);
        }
    }

    private static void light(ServerLevel level, BlockPos pos, BlockState state) {
        if (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
            sound(level, pos, SoundEvents.FLINTANDSTEEL_USE);
        }
    }

    private void setAblaze(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.TNT)) {
            if (state.onCaughtFire(level, pos, null, this.caster.get(), ItemStack.EMPTY)) {
                level.removeBlock(pos, false);
            }
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (state.isFlammable(level, pos, side) && level.isEmptyBlock(next) && !this.isSeal.test(next.below())) {
                level.setBlockAndUpdate(next, BaseFireBlock.getState(level, next));
                return;
            }
        }
    }

    /** Turns a block into what a furnace would make of it, then into magma if that is not hot enough. */
    private void melt(ServerLevel level, BlockPos pos, BlockState state, int ticks, int temperature) {
        Optional<Block> result = this.smelted.computeIfAbsent(state.getBlock(), block -> smeltedBlock(level, state));
        boolean magma = result.isEmpty() && temperature >= Influence.MELTS_STONE && isStone(state);
        if (result.isEmpty() && !magma) {
            return;
        }
        int time = this.heated.merge(pos, ticks, Integer::sum);
        if (time * (double) temperature < BLOCK_TICKS * (double) (magma ? Influence.MELTS_STONE : Influence.SMELTS)) {
            return;
        }
        this.heated.remove(pos);
        level.setBlockAndUpdate(pos, magma ? Blocks.MAGMA_BLOCK.defaultBlockState() : result.get().withPropertiesOf(state));
        level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.0);
        sound(level, pos, SoundEvents.LAVA_POP);
    }

    private static boolean isStone(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(Blocks.SMOOTH_STONE);
    }

    private static Optional<Block> smeltedBlock(ServerLevel level, BlockState state) {
        if (state.hasBlockEntity() || state.getBlock().asItem() == Items.AIR) {
            return Optional.empty();
        }
        ItemStack result = transformed(level, RecipeType.SMELTING, new ItemStack(state.getBlock()));
        return result.getItem() instanceof BlockItem item && item.getBlock() != state.getBlock() && !item.getBlock().defaultBlockState().hasBlockEntity()
                ? Optional.of(item.getBlock()) : Optional.empty();
    }

    private static <T extends SingleItemRecipe> ItemStack transformed(ServerLevel level, RecipeType<T> type, ItemStack stack) {
        SingleRecipeInput input = new SingleRecipeInput(stack);
        return level.recipeAccess().getRecipeFor(type, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    /** Items lying or hanging in the flames: food cooks over any fire, the rest needs the heat of a furnace. The whole stack is done at once. */
    void cook(ServerLevel level, ItemEntity item, int ticks) {
        if (!this.influence.isHot(Influence.COOKS_FOOD)) {
            return;
        }
        ItemStack stack = item.getItem();
        int time = this.cooking.merge(item.getUUID(), ticks, Integer::sum);
        double speed = Math.clamp(this.influence.temperature() / 700.0, 0.5, 8.0);
        if (time * speed < COOKING_TICKS + 10 * stack.getCount()) {
            return;
        }
        this.cooking.remove(item.getUUID());
        ItemStack cooked = cooked(level, stack);
        if (cooked.isEmpty()) {
            return;
        }
        item.setItem(cooked.copyWithCount(Math.min(cooked.getMaxStackSize(), cooked.getCount() * stack.getCount())));
        sound(level, item.blockPosition(), SoundEvents.FIRE_EXTINGUISH);
    }

    /** Food keeps better, and tastes better, for hanging in smoke. It takes twice as long as over a fire. */
    void smoke(ServerLevel level, ItemEntity item, int ticks) {
        if (this.element != SpellElement.SMOKE) {
            return;
        }
        ItemStack stack = item.getItem();
        if (this.cooking.merge(item.getUUID(), ticks, Integer::sum) < 2 * COOKING_TICKS + 10 * stack.getCount()) {
            return;
        }
        this.cooking.remove(item.getUUID());
        ItemStack smoked = transformed(level, RecipeType.SMOKING, stack);
        if (!smoked.isEmpty()) {
            item.setItem(smoked.copyWithCount(Math.min(smoked.getMaxStackSize(), smoked.getCount() * stack.getCount())));
            sound(level, item.blockPosition(), SoundEvents.FIRE_EXTINGUISH);
        }
    }

    private ItemStack cooked(ServerLevel level, ItemStack stack) {
        ItemStack cooked = this.influence.isHot(Influence.COOKS_FOOD) ? transformed(level, RecipeType.CAMPFIRE_COOKING, stack) : ItemStack.EMPTY;
        return cooked.isEmpty() && this.influence.isHot(Influence.SMELTS) ? transformed(level, RecipeType.SMELTING, stack) : cooked;
    }

    /** Works on what is put away, one stack after the other. */
    void cookIn(ServerLevel level, Container container, Vec3 at, int ticks) {
        this.stored += ticks;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            ItemStack made = stack.isEmpty() ? ItemStack.EMPTY : cooked(level, stack);
            made = made.isEmpty() && this.influence.purity() > 0.0 ? purified(stack) : made;
            if (made.isEmpty() && stack.getItem() instanceof BlockItem item) {
                BlockState loose = item.getBlock().defaultBlockState();
                BlockState set = this.influence.hardness() > 0.0 ? hardened(loose)
                        : this.influence.isWet() && loose.getBlock() instanceof ConcretePowderBlock ? concrete(loose) : null;
                made = set == null ? ItemStack.EMPTY : new ItemStack(set.getBlock());
            }
            int count = made.getCount() * stack.getCount();
            if (made.isEmpty() || count > made.getMaxStackSize() || !container.canPlaceItem(slot, made)) {
                continue;
            }
            double speed = Math.clamp(this.influence.temperature() / 700.0, 0.5, 8.0);
            if (this.stored * speed >= COOKING_TICKS + 10 * stack.getCount()) {
                this.stored = 0;
                container.setItem(slot, made.copyWithCount(count));
                container.setChanged();
                level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.01);
                sound(level, BlockPos.containing(at), SoundEvents.FIRE_EXTINGUISH);
            }
            return;
        }
        this.stored = 0;
    }

    /** What is in a container goes back to what it was: tools mend, and what had gone bad is good again. */
    static void renewIn(ServerLevel level, Container container, Vec3 at) {
        boolean changed = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            ItemStack fresh = purified(stack);
            if (!fresh.isEmpty()) {
                container.setItem(slot, fresh.copyWithCount(stack.getCount()));
                changed = true;
            } else if (stack.isDamaged() && !(stack.getItem() instanceof MagicInkItem)) {
                stack.setDamageValue(stack.getDamageValue() - Math.max(1, stack.getMaxDamage() / 100));
                changed = true;
            }
        }
        if (changed) {
            container.setChanged();
            level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 0.4, at.z, 4, 0.2, 0.2, 0.2, 0.0);
        }
    }

    /** Packs items of one kind as a crafting table would: by nine, or by four for what is not a block. */
    static void pack(ServerLevel level, ItemEntity item) {
        ItemStack stack = item.getItem();
        for (int side = 3; side >= 2; side--) {
            int needed = side * side;
            if (stack.getCount() < needed || side == 2 && stack.getItem() instanceof BlockItem) {
                continue;
            }
            CraftingInput input = CraftingInput.of(side, side, Collections.nCopies(needed, stack.copyWithCount(1)));
            CraftingRecipe recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(RecipeHolder::value).orElse(null);
            ItemStack packed = recipe == null ? ItemStack.EMPTY : recipe.assemble(input);
            if (packed.getCount() != 1 || !recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty)) {
                continue;
            }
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

    /** Armor does not stop heat: it burns or melts on its wearer. */
    void meltArmor(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            int meltingPoint = slot.isArmor() ? meltingPoint(entity.getItemBySlot(slot)) : 0;
            if (meltingPoint == 0) {
                continue;
            }
            ItemStack armor = entity.getItemBySlot(slot);
            double share = this.influence.melting(meltingPoint);
            if (share > 0.0 && armor.isDamageableItem()) {
                armor.hurtAndBreak((int) Math.ceil(share * armor.getMaxDamage()), entity, slot);
            }
        }
    }

    /** Hot or sharp enough for armor to be of no use, whatever it is made of. */
    boolean goesThroughArmor() {
        return this.influence.temperature() >= Influence.meltingPoint("iron");
    }

    /** 0 for what is not armor. */
    private static int meltingPoint(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable == null || equippable.assetId().isEmpty() ? 0 : Influence.meltingPoint(equippable.assetId().get().identifier().getPath());
    }

    static boolean wearsMetal(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.isArmor() && isMetal(entity.getItemBySlot(slot))) {
                return true;
            }
        }
        return false;
    }

    /** In metal from head to toe: electricity goes around, as in a Faraday cage. */
    static boolean isCaged(LivingEntity entity) {
        return Stream.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET).allMatch(slot -> isMetal(entity.getItemBySlot(slot)));
    }

    private static boolean isMetal(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.assetId().isPresent() && METALS.contains(equippable.assetId().get().identifier().getPath());
    }

    // ------------------------------------------------------------------ water and frost

    private void wet(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.LAVA)) {
            level.setBlockAndUpdate(pos, (state.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState());
            sound(level, pos, SoundEvents.LAVA_EXTINGUISH);
        } else if (this.influence.isFreezing()) {
            freeze(level, pos, state);
        } else if (state.is(Blocks.FARMLAND)) {
            if (state.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
                level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
            }
        } else if (state.is(Blocks.CAULDRON)) {
            level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState());
        } else if (state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL) {
            level.setBlockAndUpdate(pos, state.cycle(LayeredCauldronBlock.LEVEL));
        } else if (state.getBlock() instanceof ConcretePowderBlock) {
            BlockState concrete = concrete(state);
            if (concrete != null) {
                level.setBlockAndUpdate(pos, concrete);
            }
        }
    }

    private void freeze(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
            level.setBlockAndUpdate(pos, (this.passing ? Blocks.FROSTED_ICE : Blocks.ICE).defaultBlockState());
            if (this.passing) {
                level.scheduleTick(pos, Blocks.FROSTED_ICE, 60 + level.getRandom().nextInt(60));
            }
        }
    }

    private static void putOut(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(BlockTags.FIRE)) {
            level.removeBlock(pos, false);
        } else if (CampfireBlock.isLitCampfire(state)) {
            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, false));
        } else if (CandleBlock.isLit(state)) {
            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, false));
        } else {
            return;
        }
        sound(level, pos, SoundEvents.FIRE_EXTINGUISH);
    }

    // ------------------------------------------------------------------ lightning

    private static void strike(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof LightningRodBlock rod) {
            if (!state.getValue(LightningRodBlock.POWERED)) {
                rod.onLightningStrike(state, level, pos);
            }
            return;
        }
        light(level, pos, state);
        if (level.getRandom().nextInt(RARELY) == 0) {
            // As real lightning does, it takes the patina off copper
            WeatheringCopper.getPrevious(state).ifPresent(clean -> level.setBlockAndUpdate(pos, clean));
        }
    }

    // ------------------------------------------------------------------ through what conducts

    /** What a block needs for {@link #conducted} to change it, or {@link #NEVER}. */
    static int changesAt(ServerLevel level, BlockPos pos, BlockState state, boolean hot) {
        if (!hot) {
            return state.is(Blocks.WATER) && state.getFluidState().isSource() ? Influence.FREEZES : NEVER;
        }
        if (state.is(Blocks.SNOW) || state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
            return THAWS;
        }
        if (state.is(BlockTags.ICE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) {
            return Influence.COOKS_FOOD;
        }
        if (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)) {
            return Influence.LIGHTS_FIRES;
        }
        if (state.is(Blocks.TNT) || Stream.of(Direction.values()).anyMatch(side -> state.isFlammable(level, pos, side))) {
            return Influence.SETS_ABLAZE;
        }
        if (Matter.of(state).conductsHeat()) {
            return NEVER;
        }
        return smeltedBlock(level, state).isPresent() ? Influence.SMELTS : isStone(state) ? Influence.MELTS_STONE : NEVER;
    }

    /** How long a block must stay that hot, in ticks. */
    static int takes(int temperature) {
        return temperature >= Influence.SMELTS ? BLOCK_TICKS : 0;
    }

    /** Heat or cold that came through the blocks next to it, and that was there for long enough. */
    void conducted(ServerLevel level, BlockPos pos, BlockState state, int temperature) {
        if (this.isSeal.test(pos) || !level.mayInteract(this.caster.get(), pos)) {
            return;
        }
        if (temperature <= Influence.FREEZES) {
            freeze(level, pos, state);
        } else {
            heat(level, pos, state, BLOCK_TICKS, temperature);
        }
    }

    /**
     * Whoever touches a block that hot, or that cold.
     *
     * @param underfoot whether that is what is left of it through their boots
     */
    static void touch(ServerLevel level, LivingEntity living, int temperature, boolean underfoot) {
        if (temperature >= Influence.COOKS_FOOD) {
            DamageSource floor = level.damageSources().hotFloor();
            living.hurtServer(level, floor, (float) (Influence.burn(temperature) * (underfoot ? HeatTransfer.uncounted(level, living, floor) : 1.0)));
        } else if (temperature <= Influence.FREEZES && living.canFreeze()) {
            living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze() + 40, living.getTicksFrozen() + 45));
            if (living.isFullyFrozen()) {
                living.hurtServer(level, level.damageSources().freeze(), (float) Influence.frostbite(temperature));
            }
        }
    }

    // ------------------------------------------------------------------ blades and hardening

    /** Leaves, grass and cobwebs fall, as well as crops once they are ripe. */
    private boolean cut(ServerLevel level, BlockPos pos, BlockState state) {
        boolean soft = state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE_BY_TREES) || state.is(Blocks.COBWEB)
                || state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
        if (!soft || !state.getFluidState().isEmpty() || this.isSeal.test(pos) || !mayBreak(level, pos, state, this.caster.get())) {
            return false;
        }
        level.destroyBlock(pos, true, this.caster.get());
        SealManager.eraseInk(level, pos);
        return true;
    }

    /** Same rules as breaking the block by hand, so that protections and angry owners notice. */
    static boolean mayBreak(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer caster) {
        return !caster.hasDisconnected() && !NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, caster)).isCanceled();
    }

    private boolean harden(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState hard = hardened(state);
        if (hard == null || this.isSeal.test(pos) || state.is(Blocks.WATER) && this.influence.temperature() > Influence.AMBIENT) {
            return false;
        }
        level.setBlockAndUpdate(pos, hard);
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(hard));
        return true;
    }

    private static @Nullable BlockState hardened(BlockState loose) {
        if (loose.is(Blocks.WATER)) {
            return loose.getFluidState().isSource() ? Blocks.ICE.defaultBlockState() : null;
        }
        if (loose.is(Blocks.LAVA)) {
            return loose.getFluidState().isSource() ? Blocks.OBSIDIAN.defaultBlockState() : null;
        }
        if (loose.is(Blocks.POWDER_SNOW)) {
            return Blocks.SNOW_BLOCK.defaultBlockState();
        }
        if (loose.is(Blocks.MUD)) {
            return Blocks.PACKED_MUD.defaultBlockState();
        }
        return loose.is(Blocks.COBBLESTONE) ? null : loose.getBlock() instanceof ConcretePowderBlock ? concrete(loose) : EarthMatter.packed(loose);
    }

    private static @Nullable BlockState concrete(BlockState powder) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(powder.getBlock());
        return BuiltInRegistries.BLOCK.getOptional(id.withPath(path -> path.replace("_powder", ""))).map(Block::defaultBlockState).orElse(null);
    }

    // ------------------------------------------------------------------ helpers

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
