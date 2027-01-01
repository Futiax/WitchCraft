package com.witchatelier.mc.registry;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.mc.item.SymbolTomeItem;
import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WitchAtelierMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> WITCH_ATELIER_TAB =
            CREATIVE_TABS.register("witch_atelier", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.witch_atelier"))
                    .icon(() -> new ItemStack(ModItems.MAGIC_PEN.get()))
                    .displayItems((parameters, output) -> {
                        // Atelier Tools & Equipment
                        output.accept(ModItems.MAGIC_PEN.get());
                        output.accept(ModItems.CODEX.get());
                        output.accept(ModItems.INKWELL.get());
                        output.accept(ModItems.EVAPORATION_FLASK.get());
                        output.accept(ModItems.APOTHECARY_VIAL_RACK.get());
                        output.accept(ModItems.ATELIER_LATTICE_GLASS.get());
                        output.accept(ModItems.PEN_DISPLAY_RACK.get());
                        output.accept(ModItems.ATELIER_PENDANT_LAMP.get());
                        output.accept(ModItems.GLOWSTONE_PATH.get());
                        output.accept(ModItems.FLOATGLOW_LAMP.get());
                        output.accept(ModItems.BEASTWARD_TABLET.get());
                        output.accept(ModItems.MARKET_SPICE_CRATE.get());
                        output.accept(ModItems.DRIED_HERB_BUNDLE.get());
                        output.accept(ModItems.SILVERWOOD_SPIRAL_STAIR.get());
                        output.accept(ModItems.SILVERWOOD_RAILING.get());
                        output.accept(ModItems.MAGE_HAT.get());
                        output.accept(ModItems.MAGE_ROBE.get());
                        output.accept(ModItems.MAGE_LEGGINGS.get());
                        output.accept(ModItems.MAGE_BOOTS.get());
                        output.accept(ModItems.WOOD_BLOOD_STICK.get());
                        output.accept(ModItems.SILVERWOOD_KNIFE.get());

                        // Conjuring Ink & All Magical Dye Ink Variants
                        output.accept(ModItems.MAGIC_INK.get());
                        output.accept(ModItems.AZUREMOON_INK.get());
                        output.accept(ModItems.WATERPROOF_INK.get());
                        output.accept(ModItems.LUMINOUS_INK.get());
                        output.accept(ModItems.INVISIBLE_INK.get());
                        output.accept(ModItems.CRIMSON_INK.get());
                        output.accept(ModItems.VERDANT_INK.get());
                        output.accept(ModItems.SOMNUS_INK.get());
                        output.accept(ModItems.GILDED_INK.get());
                        output.accept(ModItems.AMETHYST_INK.get());
                        output.accept(ModItems.AMBER_HONEY_INK.get());
                        output.accept(ModItems.CREATIVE_INK.get());
                        output.accept(ModItems.MAGE_SPAWN_EGG.get());
                        output.accept(ModItems.SPELL_DETECTOR.get());

                        // Silverwood Materials & Tree Blocks
                        output.accept(ModItems.SILVERWOOD_SEED.get());
                        output.accept(ModItems.SILVERWOOD_FIBER.get());
                        output.accept(ModItems.SILVERWOOD_TWIG.get());
                        output.accept(ModItems.SILVERWOOD_STICK.get());
                        output.accept(ModItems.SILVERWOOD_SAPLING.get());
                        output.accept(ModItems.SILVERWOOD_LOG.get());
                        output.accept(ModItems.SILVERWOOD_WOOD.get());
                        output.accept(ModItems.SILVERWOOD_PLANKS.get());
                        output.accept(ModItems.SILVERWOOD_LEAVES.get());
                        output.accept(ModItems.SILVERWOOD_BRANCH_YOUNG.get());
                        output.accept(ModItems.SILVERWOOD_BRANCH_MATURE.get());

                        // Rare Canon Botanical Flora
                        output.accept(ModItems.AZUREMOON_FLOWER.get());
                        output.accept(ModItems.DIADEM_HERB.get());
                        output.accept(ModItems.GUARD_BRIAR.get());
                        output.accept(ModItems.MILLFLOWER.get());
                        output.accept(ModItems.SEABRIAR.get());
                        output.accept(ModItems.SLEEPING_WILLOW.get());
                        output.accept(ModItems.THORNBARK.get());
                        output.accept(ModItems.TRANQUILEAF.get());
                        output.accept(ModItems.HORNCAPS.get());
                        output.accept(ModItems.BLAZE_BEAN.get());
                        output.accept(ModItems.CARAPACE_YAM.get());
                        output.accept(ModItems.CLIMBING_DEWBERRY.get());
                        output.accept(ModItems.WILLOWGRAPE.get());
                        output.accept(ModItems.MOUNTAIN_APPLE.get());
                        output.accept(ModItems.HONEYTREE_BULB.get());

                        // One tome per symbol to discover
                        SymbolCatalog.discoverableIds().forEach(id -> output.accept(SymbolTomeItem.of(id)));
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
