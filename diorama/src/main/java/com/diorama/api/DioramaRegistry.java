package com.diorama.api;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DioramaRegistry {
    private static final Map<Item, List<DioramaScene>> SCENES_BY_ITEM = new LinkedHashMap<>();
    private static final Map<Identifier, DioramaScene> SCENES_BY_ID = new LinkedHashMap<>();

    private DioramaRegistry() {
    }

    public static synchronized void register(DioramaScene scene, ItemLike... targets) {
        SCENES_BY_ID.put(scene.id(), scene);
        for (ItemLike target : targets) {
            if (target == null) {
                continue;
            }
            Item item = target.asItem();
            List<DioramaScene> list = SCENES_BY_ITEM.computeIfAbsent(item, ignored -> new ArrayList<>());
            boolean alreadyRegistered = list.stream().anyMatch(existing -> existing.id().equals(scene.id()));
            if (!alreadyRegistered) {
                list.add(scene);
            }
        }
    }

    public static synchronized void register(DioramaScene scene, Collection<? extends ItemLike> targets) {
        register(scene, targets.toArray(ItemLike[]::new));
    }

    public static synchronized boolean hasScenes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        List<DioramaScene> list = SCENES_BY_ITEM.get(stack.getItem());
        return list != null && !list.isEmpty();
    }

    public static synchronized List<DioramaScene> getScenes(ItemStack stack) {
        if (stack.isEmpty()) {
            return List.of();
        }
        List<DioramaScene> list = SCENES_BY_ITEM.get(stack.getItem());
        return list == null ? List.of() : List.copyOf(list);
    }

    public static synchronized Collection<DioramaScene> getAllScenes() {
        return Collections.unmodifiableCollection(new ArrayList<>(SCENES_BY_ID.values()));
    }
}
