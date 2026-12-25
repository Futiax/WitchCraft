package com.witchatelier.mc.compat.diorama;

import net.minecraft.core.Direction;
import com.witchatelier.mc.block.SilverwoodBranchBlock;
import com.diorama.api.DioramaRegistry;
import com.diorama.api.DioramaScene;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class WitchAtelierDioramaScenes {
    private static final int ACCENT_SILVER = 0xFF7DD3FC;
    private static final int ACCENT_HEAT = 0xFFFB923C;
    private static final int ACCENT_GREEN = 0xFF4ADE80;
    private static final int ACCENT_INK = 0xFFA78BFA;

    private WitchAtelierDioramaScenes() {
    }

    public static void registerAll() {
        registerSilverwoodScene();
        registerEvaporationFlaskScene();
        registerInkwellScene();
    }

    private static void registerSilverwoodScene() {
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
        BlockState log = ModBlocks.SILVERWOOD_LOG.get().defaultBlockState();
        BlockState leaves = ModBlocks.SILVERWOOD_LEAVES.get().defaultBlockState();
        BlockState sapling = ModBlocks.SILVERWOOD_SAPLING.get().defaultBlockState();
        BlockState youngBranch = ModBlocks.SILVERWOOD_BRANCH_YOUNG.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.SOUTH);
        BlockState matureBranch = ModBlocks.SILVERWOOD_BRANCH_MATURE.get().defaultBlockState().setValue(SilverwoodBranchBlock.FACING, Direction.SOUTH);

        DioramaScene scene = DioramaScene.builder(id("silverwood_harvest"))
                .title(Component.translatable("diorama.witch_atelier.silverwood.title"))
                .icon(ModItems.SILVERWOOD_KNIFE.get())
                .size(5, 7, 5)
                .camera(-40.0F, 24.0F, 1.0F)
                .basePlate(5, 5, grass, moss)

                // Step 1: Plant & grow Silverwood
                .step(Component.translatable("diorama.witch_atelier.silverwood.step1"))
                .setBlock(2, 1, 2, sapling, true)
                .highlight(2, 1, 2, ACCENT_SILVER, 45)
                .overlay(Component.translatable("diorama.witch_atelier.silverwood.text1"), 2.5, 1.6, 2.5, ACCENT_SILVER, 50)
                .idle(55)

                // Grow miniature tree (tall clear trunk so the front branch at y=2 is 100% unobstructed!)
                .setBlock(2, 1, 2, log, true)
                .setBlock(2, 2, 2, log, true)
                .setBlock(2, 3, 2, log, true)
                .setBlock(2, 4, 2, log, true)
                .fill(1, 4, 1, 3, 5, 3, leaves, true)
                .setBlock(2, 4, 2, log, false)
                .setBlock(2, 6, 2, leaves, true)
                .idle(25)

                // Step 2: Young branch matures in daylight (front-facing side of trunk at (2, 2, 3)!)
                .step(Component.translatable("diorama.witch_atelier.silverwood.step2"))
                .setBlock(2, 2, 3, youngBranch, true)
                .highlight(2, 2, 3, ACCENT_GREEN, 55)
                .overlay(Component.translatable("diorama.witch_atelier.silverwood.text2"), 2.5, 2.5, 3.5, ACCENT_GREEN, 55)
                .idle(60)
                .setBlock(2, 2, 3, matureBranch, true)
                .highlight(2, 2, 3, ACCENT_SILVER, 45)
                .overlay(Component.translatable("diorama.witch_atelier.silverwood.text3"), 2.5, 2.5, 3.5, ACCENT_SILVER, 50)
                .idle(55)

                // Step 3: Harvest with Pruning Knife
                .step(Component.translatable("diorama.witch_atelier.silverwood.step3"))
                .floatingItem("knife", 1.7, 2.6, 3.7, ModItems.SILVERWOOD_KNIFE.get())
                .overlay(Component.translatable("diorama.witch_atelier.silverwood.text4"), 2.3, 2.7, 3.5, ACCENT_SILVER, 60)
                .idle(35)
                .removeBlock(2, 2, 3)
                .floatingItem("fiber", 2.5, 2.3, 3.5, ModItems.SILVERWOOD_FIBER.get())
                .idle(35)
                .removeFloatingItem("knife")
                .removeFloatingItem("fiber")

                // Step 4: Silverwood Seed warning
                .step(Component.translatable("diorama.witch_atelier.silverwood.step4"))
                .floatingItem("seed", 3.5, 1.5, 3.5, ModItems.SILVERWOOD_SEED.get())
                .highlight(3, 1, 3, ACCENT_HEAT, 60)
                .overlay(Component.translatable("diorama.witch_atelier.silverwood.text5"), 3.5, 1.8, 3.5, ACCENT_HEAT, 60)
                .idle(65)
                .build();

        DioramaRegistry.register(
                scene,
                ModBlocks.SILVERWOOD_LOG.get(),
                ModBlocks.SILVERWOOD_WOOD.get(),
                ModBlocks.SILVERWOOD_LEAVES.get(),
                ModBlocks.SILVERWOOD_SAPLING.get(),
                ModBlocks.SILVERWOOD_BRANCH_YOUNG.get(),
                ModBlocks.SILVERWOOD_BRANCH_MATURE.get(),
                ModItems.SILVERWOOD_KNIFE.get(),
                ModItems.SILVERWOOD_SEED.get(),
                ModItems.SILVERWOOD_FIBER.get(),
                ModItems.SILVERWOOD_TWIG.get(),
                ModItems.SILVERWOOD_STICK.get()
        );
    }

    private static void registerEvaporationFlaskScene() {
        BlockState campfire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
        BlockState flaskBase = ModBlocks.EVAPORATION_FLASK.get().defaultBlockState();
        BlockState flaskHot = flaskBase
                .setValue(EvaporationFlaskBlock.BOILING, true)
                .setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true);

        DioramaScene scene = DioramaScene.builder(id("evaporation_flask"))
                .title(Component.translatable("diorama.witch_atelier.flask.title"))
                .icon(ModItems.EVAPORATION_FLASK.get())
                .size(5, 4, 5)
                .camera(-36.0F, 25.0F, 1.15F)
                .basePlate(5, 5)

                // Step 1: Heat source + Flask
                .step(Component.translatable("diorama.witch_atelier.flask.step1"))
                .setBlock(2, 1, 2, campfire, true)
                .highlight(2, 1, 2, ACCENT_HEAT, 45)
                .overlay(Component.translatable("diorama.witch_atelier.flask.text1"), 2.5, 1.5, 2.5, ACCENT_HEAT, 50)
                .idle(30)
                .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 0), true)
                .idle(30)

                // Step 2: Add Water Bottle + Silverwood Fiber
                .step(Component.translatable("diorama.witch_atelier.flask.step2"))
                .floatingItem("water", 1.3, 2.7, 2.5, () -> PotionContents.createItemStack(Items.POTION, Potions.WATER))
                .overlay(Component.translatable("diorama.witch_atelier.flask.text2"), 2.5, 2.8, 2.5, ACCENT_SILVER, 65)
                .idle(25)
                .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 1), false)
                .removeFloatingItem("water")
                .floatingItem("fiber", 3.7, 2.7, 2.5, ModItems.SILVERWOOD_FIBER.get())
                .idle(25)
                .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 3), false)
                .removeFloatingItem("fiber")
                .idle(25)

                // Step 3: Cook, remove twig, evaporate
                .step(Component.translatable("diorama.witch_atelier.flask.step3"))
                .highlight(2, 2, 2, ACCENT_HEAT, 65)
                .overlay(Component.translatable("diorama.witch_atelier.flask.text3"), 2.5, 2.7, 2.5, ACCENT_HEAT, 65)
                .idle(30)
                .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 4), false)
                .idle(20)
                .floatingItem("twig", 2.5, 3.3, 2.5, ModItems.SILVERWOOD_TWIG.get())
                .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 5), false)
                .idle(25)
                .removeFloatingItem("twig")
                .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 6), false)
                .idle(20)

                // Step 4: Collect Magic Ink or Woodcruor Stick
                .step(Component.translatable("diorama.witch_atelier.flask.step4"))
                .highlight(2, 2, 2, ACCENT_INK, 65)
                .floatingItem("bottle", 1.4, 2.7, 2.5, Items.GLASS_BOTTLE)
                .floatingItem("leather", 3.6, 2.7, 2.5, Items.LEATHER)
                .overlay(Component.translatable("diorama.witch_atelier.flask.text4"), 2.5, 2.8, 2.5, ACCENT_INK, 65)
                .idle(35)
                .removeFloatingItem("bottle")
                .removeFloatingItem("leather")
                .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 0), false)
                .floatingItem("ink", 1.4, 2.8, 2.5, ModItems.MAGIC_INK.get(), 0.85F)
                .floatingItem("stick", 3.6, 2.8, 2.5, ModItems.WOOD_BLOOD_STICK.get(), 0.85F)
                .idle(45)
                .build();

        DioramaRegistry.register(
                scene,
                ModBlocks.EVAPORATION_FLASK.get(),
                ModItems.MAGIC_INK.get(),
                ModItems.WOOD_BLOOD_STICK.get(),
                ModItems.SILVERWOOD_FIBER.get()
        );
    }

    private static void registerInkwellScene() {
        BlockState planks = ModBlocks.SILVERWOOD_PLANKS.get().defaultBlockState();
        BlockState inkwell = ModBlocks.INKWELL.get().defaultBlockState();

        DioramaScene scene = DioramaScene.builder(id("inkwell"))
                .title(Component.translatable("diorama.witch_atelier.inkwell.title"))
                .icon(ModItems.INKWELL.get())
                .size(5, 4, 5)
                .camera(-35.0F, 28.0F, 1.2F)
                .basePlate(5, 5)
                .fill(1, 1, 1, 3, 1, 3, planks, false)

                // Step 1: Place Inkwell
                .step(Component.translatable("diorama.witch_atelier.inkwell.step1"))
                .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 0), true)
                .highlight(2, 2, 2, ACCENT_SILVER, 45)
                .overlay(Component.translatable("diorama.witch_atelier.inkwell.text1"), 2.5, 2.5, 2.5, ACCENT_SILVER, 50)
                .idle(55)

                // Step 2: Fill with Magic Ink bottles
                .step(Component.translatable("diorama.witch_atelier.inkwell.step2"))
                .floatingItem("ink", 2.5, 3.1, 2.5, ModItems.MAGIC_INK.get())
                .overlay(Component.translatable("diorama.witch_atelier.inkwell.text2"), 2.5, 2.7, 2.5, ACCENT_INK, 65)
                .idle(20)
                .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 1), false)
                .idle(15)
                .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 2), false)
                .idle(15)
                .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 4), false)
                .removeFloatingItem("ink")
                .idle(25)

                // Step 3: Draw or refill bottles
                .step(Component.translatable("diorama.witch_atelier.inkwell.step3"))
                .floatingItem("glass", 1.5, 2.7, 2.5, Items.GLASS_BOTTLE)
                .overlay(Component.translatable("diorama.witch_atelier.inkwell.text3"), 2.5, 2.6, 2.5, ACCENT_SILVER, 65)
                .idle(35)
                .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 3), false)
                .removeFloatingItem("glass")
                .floatingItem("filled", 1.5, 2.8, 2.5, ModItems.MAGIC_INK.get())
                .idle(35)
                .removeFloatingItem("filled")

                // Step 4: Comparator signal
                .step(Component.translatable("diorama.witch_atelier.inkwell.step4"))
                .setBlock(3, 2, 2, Blocks.COMPARATOR.defaultBlockState(), true)
                .highlight(3, 2, 2, ACCENT_HEAT, 55)
                .overlay(Component.translatable("diorama.witch_atelier.inkwell.text4"), 3.5, 2.5, 2.5, ACCENT_HEAT, 60)
                .idle(65)
                .build();

        DioramaRegistry.register(
                scene,
                ModBlocks.INKWELL.get(),
                ModItems.MAGIC_INK.get(),
                ModItems.CREATIVE_INK.get(),
                ModItems.MAGIC_PEN.get()
        );
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, path);
    }
}
