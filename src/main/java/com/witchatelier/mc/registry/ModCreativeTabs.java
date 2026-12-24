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
                output.accept((ItemLike)ModItems.INKWELL.get());
                output.accept((ItemLike)ModItems.EVAPORATION_FLASK.get());
                output.accept((ItemLike)ModItems.WOOD_BLOOD_STICK.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_KNIFE.get());
                output.accept((ItemLike)ModItems.MAGIC_INK.get());
                output.accept((ItemLike)ModItems.AZUREMOON_INK.get());
                output.accept((ItemLike)ModItems.WATERPROOF_INK.get());
                output.accept((ItemLike)ModItems.LUMINOUS_INK.get());
                output.accept((ItemLike)ModItems.INVISIBLE_INK.get());
                output.accept((ItemLike)ModItems.CRIMSON_INK.get());
                output.accept((ItemLike)ModItems.VERDANT_INK.get());
                output.accept((ItemLike)ModItems.SOMNUS_INK.get());
                output.accept((ItemLike)ModItems.GILDED_INK.get());
                output.accept((ItemLike)ModItems.AMETHYST_INK.get());
                output.accept((ItemLike)ModItems.AMBER_HONEY_INK.get());
                output.accept((ItemLike)ModItems.CREATIVE_INK.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_SEED.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_FIBER.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_TWIG.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_STICK.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_SAPLING.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_LOG.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_WOOD.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_PLANKS.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_LEAVES.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_BRANCH_YOUNG.get());
                output.accept((ItemLike)ModItems.SILVERWOOD_BRANCH_MATURE.get());
                output.accept((ItemLike)ModItems.AZUREMOON_FLOWER.get());
                output.accept((ItemLike)ModItems.DIADEM_HERB.get());
                output.accept((ItemLike)ModItems.GUARD_BRIAR.get());
                output.accept((ItemLike)ModItems.MILLFLOWER.get());
                output.accept((ItemLike)ModItems.SEABRIAR.get());
                output.accept((ItemLike)ModItems.SLEEPING_WILLOW.get());
                output.accept((ItemLike)ModItems.THORNBARK.get());
                output.accept((ItemLike)ModItems.TRANQUILEAF.get());
                output.accept((ItemLike)ModItems.HORNCAPS.get());
                output.accept((ItemLike)ModItems.BLAZE_BEAN.get());
                output.accept((ItemLike)ModItems.CARAPACE_YAM.get());
                output.accept((ItemLike)ModItems.CLIMBING_DEWBERRY.get());
                output.accept((ItemLike)ModItems.WILLOWGRAPE.get());
                output.accept((ItemLike)ModItems.MOUNTAIN_APPLE.get());
                output.accept((ItemLike)ModItems.HONEYTREE_BULB.get());
            })
            .build()
    );

    private ModCreativeTabs() {
    }
}
