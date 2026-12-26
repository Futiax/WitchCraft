package com.witchatelier.mc.magic.spell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jspecify.annotations.Nullable;

/** What things were crafted from. Never gives more than what was put in. */
final class Uncrafting {
    /** A crafting recipe read backwards: so many of the item give these back. */
    private record Undone(int made, List<Item> parts) {
        private double cost() {
            return (double) this.parts.size() / this.made;
        }
    }

    private record Crafted(Item item, int made, List<Ingredient> ingredients) {
        private boolean takes(Item other) {
            return this.ingredients.stream().anyMatch(i -> i.items().anyMatch(h -> h.value() == other));
        }

        private boolean isAllOf(Item other) {
            return this.ingredients.stream().allMatch(i -> i.items().anyMatch(h -> h.value() == other));
        }
    }

    /** Crafted as well, but found in the wild: the spell must not eat the landscape. */
    private static final TagKey<Block> NATURAL = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("witch_atelier", "natural"));

    private static @Nullable RecipeMap recipes;
    private static Map<Item, Undone> undone = Map.of();

    private Uncrafting() {
    }

    /**
     * The parts of as much of a stack as can be taken apart, or an empty list. The stack loses what was taken apart.
     * A worn tool only gives back part of its matter.
     */
    static List<ItemStack> takeApart(ServerLevel level, ItemStack stack) {
        // What is enchanted, named, dyed or filled would lose it
        boolean plain = stack.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE).isEmpty();
        Undone recipe = plain ? recipes(level).get(stack.getItem()) : null;
        int times = recipe == null ? 0 : stack.getCount() / recipe.made();
        if (times == 0) {
            return List.of();
        }
        double left = stack.isDamaged() ? 1.0 - (double) stack.getDamageValue() / stack.getMaxDamage() : 1.0;
        RandomSource random = level.getRandom();
        Map<Item, Integer> parts = new HashMap<>();
        for (Item part : recipe.parts()) {
            for (int i = 0; i < times; i++) {
                if (left >= 1.0 || random.nextDouble() < left) {
                    parts.merge(part, 1, Integer::sum);
                }
            }
        }
        stack.shrink(times * recipe.made());
        return parts.entrySet().stream().flatMap(part -> {
            ItemStack all = new ItemStack(part.getKey(), part.getValue());
            List<ItemStack> stacks = new ArrayList<>();
            while (!all.isEmpty()) {
                stacks.add(all.split(all.getMaxStackSize()));
            }
            return stacks.stream();
        }).toList();
    }

    /** The item that a block in the world was placed from, or empty for what grows, is part of the ground, or is no longer whole. */
    static ItemStack placed(ServerLevel level, BlockPos pos, BlockState state) {
        Item item = state.getBlock().asItem();
        boolean whole = item instanceof BlockItem block && block.getBlock() == state.getBlock() && !state.is(NATURAL)
                // Both halves are one item: only count the one that drops it
                && state.getValueOrElse(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER) == DoubleBlockHalf.LOWER
                && state.getValueOrElse(BlockStateProperties.BED_PART, BedPart.HEAD) == BedPart.HEAD
                && state.getValueOrElse(BlockStateProperties.BITES, 0) == 0
                && !state.getValueOrElse(BlockStateProperties.EXTENDED, false);
        if (!whole || !recipes(level).containsKey(item)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = state.getCloneItemStack(level, pos, true);
        if (!stack.is(item)) {
            return ItemStack.EMPTY;
        }
        if (!(state.getBlock() instanceof ShulkerBoxBlock)) {
            // It spills on the ground
            stack.set(DataComponents.CONTAINER, stack.getPrototype().get(DataComponents.CONTAINER));
        }
        return stack.copyWithCount(state.getValueOrElse(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM) == SlabType.DOUBLE ? 2
                : state.getValueOrElse(BlockStateProperties.CANDLES, 1));
    }

    /** How many of that item it takes to get something back. */
    static int batch(ServerLevel level, ItemStack stack) {
        Undone recipe = recipes(level).get(stack.getItem());
        return recipe == null ? Integer.MAX_VALUE : recipe.made();
    }

    /** Read once, and again when the data packs change. */
    private static Map<Item, Undone> recipes(ServerLevel level) {
        RecipeMap current = level.recipeAccess().recipeMap();
        if (current != recipes) {
            undone = read(current);
            recipes = current;
        }
        return undone;
    }

    private static Map<Item, Undone> read(RecipeMap recipes) {
        Map<Item, List<Crafted>> crafted = new HashMap<>();
        for (RecipeHolder<CraftingRecipe> holder : recipes.byType(RecipeType.CRAFTING)) {
            Crafted recipe = crafted(holder.value());
            if (recipe != null) {
                crafted.computeIfAbsent(recipe.item(), k -> new ArrayList<>()).add(recipe);
            }
        }
        // A stonecutter wastes less than a crafting table: taking its work apart would make matter out of nothing
        Set<Item> cut = new HashSet<>();
        recipes.byType(RecipeType.STONECUTTING).forEach(holder -> cut.add(holder.value().assemble(new SingleRecipeInput(ItemStack.EMPTY)).getItem()));
        Map<Item, Undone> undone = new HashMap<>();
        crafted.forEach((item, all) -> {
            // A split log or a ground flower was not put together. Otherwise, dyes mixed from others would turn into rare flowers
            if (cut.contains(item) || all.stream().anyMatch(recipe -> recipe.ingredients().size() < 2 && !goesBothWays(recipe, crafted))) {
                return;
            }
            for (Crafted recipe : all) {
                Undone parts = undo(recipe, crafted);
                // Of several ways to make it, the one that takes the least
                if (parts != null && (!undone.containsKey(item) || parts.cost() < undone.get(item).cost())) {
                    undone.put(item, parts);
                }
            }
        });
        return undone;
    }

    private static @Nullable Crafted crafted(CraftingRecipe recipe) {
        List<Ingredient> ingredients;
        if (recipe instanceof ShapedRecipe shaped) {
            ingredients = shaped.getIngredients().stream().flatMap(Optional::stream).toList();
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            ingredients = shapeless.placementInfo().ingredients();
        } else {
            return null;
        }
        ItemStack made = recipe.assemble(CraftingInput.EMPTY);
        return made.isEmpty() || !made.isComponentsPatchEmpty() || ingredients.isEmpty() || ingredients.stream().anyMatch(Ingredient::isCustom) ? null
                : new Crafted(made.getItem(), made.getCount(), ingredients);
    }

    private static boolean goesBothWays(Crafted recipe, Map<Item, List<Crafted>> crafted) {
        Item part = recipe.ingredients().getFirst().items().findFirst().orElseThrow().value();
        return recipe.isAllOf(part) && crafted.getOrDefault(part, List.of()).stream().anyMatch(back -> back.isAllOf(recipe.item()));
    }

    private static @Nullable Undone undo(Crafted recipe, Map<Item, List<Crafted>> crafted) {
        // Copied, or a bed of another color dyed again: it was there before
        if (recipe.ingredients().stream().anyMatch(i -> i.items().anyMatch(h -> h.value() == recipe.item()
                || crafted.getOrDefault(h.value(), List.of()).stream().anyMatch(back -> back.takes(recipe.item()))))) {
            return null;
        }
        List<Item> parts = recipe.ingredients().stream().map(i -> i.items().findFirst().orElseThrow().value()).toList();
        // Ingots, nuggets and blocks: a crafting table already goes both ways, and an ingot is what one wants back
        if (goesBothWays(recipe, crafted)) {
            return null;
        }
        // The crafter already got the bucket or the bottle back
        List<Item> spent = parts.stream().filter(part -> new ItemStack(part).getCraftingRemainder() == null).toList();
        return spent.isEmpty() ? null : new Undone(recipe.made(), spent);
    }
}
