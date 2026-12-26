package com.witchatelier.mc.world.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Notices what players take from the mages' houses: items out of any container, books and potted plants taken
 * by hand, and the house's own blocks. Putting something in and taking it back is not theft.
 */
public final class TheftEvents {
    /** Farthest a mage may be from the house and still learn about the theft. */
    private static final double SEARCH_RANGE = 48.0;

    /** An open container, with what it and the player held when it was opened. */
    private record OpenContainer(AbstractContainerMenu menu, BlockPos pos, Map<Item, Integer> contents, Map<Item, Integer> held) {
    }

    /** A block that was just clicked and gives its content away without opening a screen. */
    private record Touched(BlockPos pos, Map<Item, Integer> contents, boolean pottedPlant, int tick) {
    }

    private static final Map<UUID, BlockPos> LAST_CLICKED = new HashMap<>();
    private static final Map<UUID, OpenContainer> OPEN = new HashMap<>();
    private static final Map<UUID, Touched> TOUCHED = new HashMap<>();

    private TheftEvents() {
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = event.getPos().immutable();
        LAST_CLICKED.put(player.getUUID(), pos);
        ServerLevel level = player.level();
        boolean potted = level.getBlockState(pos).getBlock() instanceof FlowerPotBlock && !level.getBlockState(pos).is(Blocks.FLOWER_POT);
        if ((potted || level.getBlockEntity(pos) instanceof Container) && !residents(level, pos).isEmpty()) {
            Map<Item, Integer> contents = level.getBlockEntity(pos) instanceof Container container ? count(container) : Map.of();
            TOUCHED.put(player.getUUID(), new Touched(pos, contents, potted, player.tickCount));
        }
    }

    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        ServerPlayer player = event.getEntity();
        // Consumed: what opens later without a click on a block is none of the mages' business
        BlockPos pos = LAST_CLICKED.remove(player.getUUID());
        TOUCHED.remove(player.getUUID());
        // Furnaces and brewing stands use up their content by themselves
        boolean storage = !(event.getContainer() instanceof AbstractFurnaceMenu) && !(event.getContainer() instanceof BrewingStandMenu);
        if (storage && pos != null && player.level().getBlockEntity(pos) != null && !residents(player.level(), pos).isEmpty()) {
            OPEN.put(player.getUUID(), new OpenContainer(event.getContainer(), pos, count(event.getContainer()), held(player, event.getContainer())));
        }
    }

    public static void onContainerClose(PlayerContainerEvent.Close event) {
        checkOpenContainer(event.getEntity());
        OPEN.remove(event.getEntity().getUUID());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        checkOpenContainer(player);
        Touched touched = TOUCHED.get(player.getUUID());
        if (touched != null) {
            ServerLevel level = player.level();
            boolean taken = touched.pottedPlant()
                    ? level.getBlockState(touched.pos()).is(Blocks.FLOWER_POT)
                    : level.getBlockEntity(touched.pos()) instanceof Container container && isMissingSomething(count(container), touched.contents());
            if (taken) {
                report(player, touched.pos());
            }
            if (taken || player.tickCount - touched.tick() > 2) {
                TOUCHED.remove(player.getUUID());
            }
        }
    }

    public static void onBlockBreak(BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !event.isCanceled()) {
            report(player, event.getPos());
        }
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST_CLICKED.remove(id);
        OPEN.remove(id);
        TOUCHED.remove(id);
    }

    private static void checkOpenContainer(ServerPlayer player) {
        OpenContainer open = OPEN.get(player.getUUID());
        if (open == null) {
            return;
        }
        Map<Item, Integer> now = count(open.menu());
        if (isMissingSomething(now, open.contents())) {
            Map<Item, Integer> held = held(player, open.menu());
            if (isAlone(player, open) || hasTaken(now, open, held)) {
                report(player, open.pos());
            }
            // What is left is the new reference, so that each further theft renews the chase
            OPEN.put(player.getUUID(), new OpenContainer(open.menu(), open.pos(), now, held));
        }
    }

    private static boolean isAlone(ServerPlayer player, OpenContainer open) {
        return OPEN.entrySet().stream().noneMatch(other -> !other.getKey().equals(player.getUUID()) && other.getValue().pos().equals(open.pos()));
    }

    /** Whether something that is missing went to that player, rather than to someone else at the same chest. */
    private static boolean hasTaken(Map<Item, Integer> now, OpenContainer open, Map<Item, Integer> held) {
        return open.contents().entrySet().stream().anyMatch(entry -> now.getOrDefault(entry.getKey(), 0) < entry.getValue()
                && held.getOrDefault(entry.getKey(), 0) > open.held().getOrDefault(entry.getKey(), 0));
    }

    private static Map<Item, Integer> held(ServerPlayer player, AbstractContainerMenu menu) {
        List<ItemStack> stacks = new ArrayList<>(List.of(menu.getCarried()));
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            stacks.add(player.getInventory().getItem(i));
        }
        return count(stacks);
    }

    private static void report(ServerPlayer player, BlockPos pos) {
        for (AtelierMage mage : residents(player.level(), pos)) {
            mage.catchThief(player);
        }
    }

    private static List<AtelierMage> residents(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(AtelierMage.class, new AABB(pos).inflate(SEARCH_RANGE), mage -> mage.owns(pos));
    }

    private static Map<Item, Integer> count(AbstractContainerMenu menu) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (!(slot.container instanceof Inventory)) {
                stacks.add(slot.getItem());
            }
        }
        return count(stacks);
    }

    private static Map<Item, Integer> count(Container container) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            stacks.add(container.getItem(i));
        }
        return count(stacks);
    }

    private static Map<Item, Integer> count(List<ItemStack> stacks) {
        Map<Item, Integer> counts = new HashMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    private static boolean isMissingSomething(Map<Item, Integer> now, Map<Item, Integer> before) {
        for (Map.Entry<Item, Integer> entry : before.entrySet()) {
            if (now.getOrDefault(entry.getKey(), 0) < entry.getValue()) {
                return true;
            }
        }
        return false;
    }
}
