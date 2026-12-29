package com.witchatelier.mc;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Local (global) configuration for Witch Atelier world generation and soft-compatibility with building mods.
 * Stored in {@code config/witch_atelier-local.toml}.
 */
public final class AtelierConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENLARGED_MAGE_ISLAND;
    public static final ModConfigSpec.BooleanValue USE_MOD_COMPAT_BLOCKS;

    public static final ModConfigSpec.BooleanValue COMPAT_BUILDERS_DELIGHT;
    public static final ModConfigSpec.BooleanValue COMPAT_SUPPLEMENTARIES;
    public static final ModConfigSpec.BooleanValue COMPAT_QUARK;
    public static final ModConfigSpec.BooleanValue COMPAT_CHIPPED;
    public static final ModConfigSpec.BooleanValue COMPAT_CREATE;
    public static final ModConfigSpec.BooleanValue COMPAT_MACAWS;
    public static final ModConfigSpec.BooleanValue COMPAT_DECORATIVE_BLOCKS;
    public static final ModConfigSpec.BooleanValue COMPAT_HANDCRAFTED;
    public static final ModConfigSpec.BooleanValue COMPAT_ANOTHER_FURNITURE;
    public static final ModConfigSpec.BooleanValue COMPAT_FARMERS_DELIGHT;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Mage Island (Carn / Kalhn) generation settings").push("worldgen").push("mage_island");

        ENLARGED_MAGE_ISLAND = b
                .comment(
                        "When true (default), generates the grand Carn-scale Mage Island (~200 blocks wide, ~2.2x surface area)",
                        "with wider 7-block stepped avenues, 4 circular ring boulevards, 4 sunlit plazas and richer street furniture.",
                        "When false, generates the more compact classic island (~134 blocks wide)."
                )
                .define("enlargedIsland", true);

        USE_MOD_COMPAT_BLOCKS = b
                .comment(
                        "When true, automatically detects compatible building/decoration mods at runtime and blends their",
                        "masonry, shutters, lanterns, benches, crates and jars into Mage Island worldgen."
                )
                .define("useModCompatBlocks", true);

        b.comment("Per-mod soft-compatibility toggles (only active when the corresponding mod is installed)").push("mod_compat");

        COMPAT_BUILDERS_DELIGHT = b
                .comment("Enable Builder's Delight (buildersdelight) masonry, lanterns, framed glass & wood trims.")
                .define("buildersDelight", true);
        COMPAT_SUPPLEMENTARIES = b
                .comment("Enable Supplementaries (supplementaries) shutters, sconces, flower boxes, jars, urns & timber frames.")
                .define("supplementaries", true);
        COMPAT_QUARK = b
                .comment("Enable Quark (quark) limestone/shale masonry, hedges & paper/iron decorative accents.")
                .define("quark", true);
        COMPAT_CHIPPED = b
                .comment("Enable Chipped (chipped) weathered calcite, diorite, stone brick & deepslate roof variants.")
                .define("chipped", true);
        COMPAT_CREATE = b
                .comment("Enable Create / Create Deco (create, createdeco) cut limestone, copper shingles & framed glass.")
                .define("create", true);
        COMPAT_MACAWS = b
                .comment("Enable Macaw's Mods (mcwwindows, mcwlights, mcwroofs, mcwdoors, mcwfences) shutters, street lamps & trim.")
                .define("macaws", true);
        COMPAT_DECORATIVE_BLOCKS = b
                .comment("Enable Decorative Blocks (decorative_blocks) chandeliers, braziers, lattices & beams.")
                .define("decorativeBlocks", true);
        COMPAT_HANDCRAFTED = b
                .comment("Enable Handcrafted (handcrafted) wooden benches, counters & crockery.")
                .define("handcrafted", true);
        COMPAT_ANOTHER_FURNITURE = b
                .comment("Enable Another Furniture (another_furniture) wooden shutters, flower boxes & benches.")
                .define("anotherFurniture", true);
        COMPAT_FARMERS_DELIGHT = b
                .comment("Enable Farmer's Delight (farmersdelight) produce crates, baskets & hanging ropes in market stalls.")
                .define("farmersDelight", true);

        b.pop(3);
        SPEC = b.build();
    }

    private AtelierConfig() {
    }

    public static boolean isEnlargedIsland() {
        return SPEC.isLoaded() ? ENLARGED_MAGE_ISLAND.get() : true;
    }

    public static boolean isModCompatEnabled() {
        return SPEC.isLoaded() ? USE_MOD_COMPAT_BLOCKS.get() : true;
    }

    public static boolean allow(ModConfigSpec.BooleanValue toggle) {
        return isModCompatEnabled() && (!SPEC.isLoaded() || toggle.get());
    }
}
