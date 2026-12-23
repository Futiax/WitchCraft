package com.witchatelier.mc.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "witch_atelier");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> WITCH_ATELIER_TAB = CREATIVE_TABS.register(
        "witch_atelier",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.witch_atelier"))
            .icon(() -> new ItemStack((ItemLike)ModItems.MAGIC_PEN.get()))
            .displayItems((parameters, output) -> {
                output.accept((ItemLike)ModItems.MAGIC_PEN.get());
                output.accept((ItemLike)ModItems.MAGIC_INK.get());
                output.accept((ItemLike)ModItems.CREATIVE_INK.get());
                output.accept((ItemLike)ModItems.INKWELL.get());
                output.accept((ItemLike)ModItems.EVAPORATION_FLASK.get());
                output.accept((ItemLike)ModItems.WOOD_BLOOD_STICK.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_KNIFE.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_SEED.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_FIBER.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_TWIG.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_STICK.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_SAPLING.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_LOG.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_PLANKS.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_LEAVES.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_BRANCH_YOUNG.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_BRANCH_MATURE.get());
            })
            .build()
    );

    private ModCreativeTabs() {
    }
}
