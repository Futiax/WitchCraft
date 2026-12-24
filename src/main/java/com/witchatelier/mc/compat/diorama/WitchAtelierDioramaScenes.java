package com.witchatelier.mc.compat.diorama;

import com.diorama.api.DioramaRegistry;
import com.diorama.api.DioramaScene;
import com.witchatelier.mc.block.EvaporationFlaskBlock;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.block.SilverwoodBranchMatureBlock;
import com.witchatelier.mc.block.SilverwoodBranchYoungBlock;
import com.witchatelier.mc.block.SilverwoodLeavesBlock;
import com.witchatelier.mc.block.SilverwoodLogBlock;
import com.witchatelier.mc.block.SilverwoodSaplingBlock;
import com.witchatelier.mc.registry.ModBlocks;
import com.witchatelier.mc.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class WitchAtelierDioramaScenes {
    private static final int ACCENT_SILVER = -8530948;
    private static final int ACCENT_HEAT = -290244;
    private static final int ACCENT_GREEN = -11870592;
    private static final int ACCENT_INK = -5796870;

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
        BlockState log = ((SilverwoodLogBlock)ModBlocks.SILVERWOOD_LOG.get()).defaultBlockState();
        BlockState leaves = ((SilverwoodLeavesBlock)ModBlocks.SILVERWOOD_LEAVES.get()).defaultBlockState();
        BlockState sapling = ((SilverwoodSaplingBlock)ModBlocks.SILVERWOOD_SAPLING.get()).defaultBlockState();
        BlockState youngBranch = ((SilverwoodBranchYoungBlock)ModBlocks.SILVERWOOD_BRANCH_YOUNG.get()).defaultBlockState();
        BlockState matureBranch = ((SilverwoodBranchMatureBlock)ModBlocks.SILVERWOOD_BRANCH_MATURE.get()).defaultBlockState();
        DioramaScene scene = DioramaScene.builder(id("silverwood_harvest"))
            .title(Component.translatable("diorama.witch_atelier.silverwood.title"))
            .icon((ItemLike)ModItems.SILVERWOOD_KNIFE.get())
            .size(5, 7, 5)
            .camera(-40.0F, 24.0F, 1.0F)
            .basePlate(5, 5, grass, moss)
            .step(Component.translatable("diorama.witch_atelier.silverwood.step1"))
            .setBlock(2, 1, 2, sapling, true)
            .highlight(2, 1, 2, -8530948, 45)
            .overlay(Component.translatable("diorama.witch_atelier.silverwood.text1"), 2.5, 1.6, 2.5, -8530948, 50)
            .idle(55)
            .setBlock(2, 1, 2, log, true)
            .setBlock(2, 2, 2, log, true)
            .setBlock(2, 3, 2, log, true)
            .setBlock(2, 4, 2, log, true)
            .fill(1, 4, 1, 3, 5, 3, leaves, true)
            .setBlock(2, 4, 2, log, false)
            .setBlock(2, 6, 2, leaves, true)
            .idle(25)
            .step(Component.translatable("diorama.witch_atelier.silverwood.step2"))
            .setBlock(2, 2, 3, youngBranch, true)
            .highlight(2, 2, 3, -11870592, 55)
            .overlay(Component.translatable("diorama.witch_atelier.silverwood.text2"), 2.5, 2.5, 3.5, -11870592, 55)
            .idle(60)
            .setBlock(2, 2, 3, matureBranch, true)
            .highlight(2, 2, 3, -8530948, 45)
            .overlay(Component.translatable("diorama.witch_atelier.silverwood.text3"), 2.5, 2.5, 3.5, -8530948, 50)
            .idle(55)
            .step(Component.translatable("diorama.witch_atelier.silverwood.step3"))
            .floatingItem("knife", 1.7, 2.6, 3.7, (ItemLike)ModItems.SILVERWOOD_KNIFE.get())
            .overlay(Component.translatable("diorama.witch_atelier.silverwood.text4"), 2.3, 2.7, 3.5, -8530948, 60)
            .idle(35)
            .removeBlock(2, 2, 3)
            .floatingItem("fiber", 2.5, 2.3, 3.5, (ItemLike)ModItems.SILVERWOOD_FIBER.get())
            .idle(35)
            .removeFloatingItem("knife")
            .removeFloatingItem("fiber")
            .step(Component.translatable("diorama.witch_atelier.silverwood.step4"))
            .floatingItem("seed", 3.5, 1.5, 3.5, (ItemLike)ModItems.SILVERWOOD_SEED.get())
            .highlight(3, 1, 3, -290244, 60)
            .overlay(Component.translatable("diorama.witch_atelier.silverwood.text5"), 3.5, 1.8, 3.5, -290244, 60)
            .idle(65)
            .build();
        DioramaRegistry.register(
            scene,
            new ItemLike[]{
                (ItemLike)ModBlocks.SILVERWOOD_LOG.get(),
                (ItemLike)ModBlocks.SILVERWOOD_WOOD.get(),
                (ItemLike)ModBlocks.SILVERWOOD_LEAVES.get(),
                (ItemLike)ModBlocks.SILVERWOOD_SAPLING.get(),
                (ItemLike)ModBlocks.SILVERWOOD_BRANCH_YOUNG.get(),
                (ItemLike)ModBlocks.SILVERWOOD_BRANCH_MATURE.get(),
                (ItemLike)ModItems.SILVERWOOD_KNIFE.get(),
                (ItemLike)ModItems.SILVERWOOD_SEED.get(),
                (ItemLike)ModItems.SILVERWOOD_FIBER.get(),
                (ItemLike)ModItems.SILVERWOOD_TWIG.get(),
                (ItemLike)ModItems.SILVERWOOD_STICK.get()
            }
        );
    }

    private static void registerEvaporationFlaskScene() {
        BlockState campfire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
        BlockState flaskBase = ((EvaporationFlaskBlock)ModBlocks.EVAPORATION_FLASK.get()).defaultBlockState();
        BlockState flaskHot = flaskBase.setValue(EvaporationFlaskBlock.BOILING, true).setValue(EvaporationFlaskBlock.ON_CAMPFIRE, true);
        DioramaScene scene = DioramaScene.builder(id("evaporation_flask"))
            .title(Component.translatable("diorama.witch_atelier.flask.title"))
            .icon((ItemLike)ModItems.EVAPORATION_FLASK.get())
            .size(5, 4, 5)
            .camera(-36.0F, 25.0F, 1.15F)
            .basePlate(5, 5)
            .step(Component.translatable("diorama.witch_atelier.flask.step1"))
            .setBlock(2, 1, 2, campfire, true)
            .highlight(2, 1, 2, -290244, 45)
            .overlay(Component.translatable("diorama.witch_atelier.flask.text1"), 2.5, 1.5, 2.5, -290244, 50)
            .idle(30)
            .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 0), true)
            .idle(30)
            .step(Component.translatable("diorama.witch_atelier.flask.step2"))
            .floatingItem("water", 1.3, 2.7, 2.5, () -> PotionContents.createItemStack(Items.POTION, Potions.WATER))
            .overlay(Component.translatable("diorama.witch_atelier.flask.text2"), 2.5, 2.8, 2.5, -8530948, 65)
            .idle(25)
            .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 1), false)
            .removeFloatingItem("water")
            .floatingItem("fiber", 3.7, 2.7, 2.5, (ItemLike)ModItems.SILVERWOOD_FIBER.get())
            .idle(25)
            .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 3), false)
            .removeFloatingItem("fiber")
            .idle(25)
            .step(Component.translatable("diorama.witch_atelier.flask.step3"))
            .highlight(2, 2, 2, -290244, 65)
            .overlay(Component.translatable("diorama.witch_atelier.flask.text3"), 2.5, 2.7, 2.5, -290244, 65)
            .idle(30)
            .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 4), false)
            .idle(20)
            .floatingItem("twig", 2.5, 3.3, 2.5, (ItemLike)ModItems.SILVERWOOD_TWIG.get())
            .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 5), false)
            .idle(25)
            .removeFloatingItem("twig")
            .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 6), false)
            .idle(20)
            .step(Component.translatable("diorama.witch_atelier.flask.step4"))
            .highlight(2, 2, 2, -5796870, 65)
            .floatingItem("bottle", 1.4, 2.7, 2.5, Items.GLASS_BOTTLE)
            .floatingItem("leather", 3.6, 2.7, 2.5, Items.LEATHER)
            .overlay(Component.translatable("diorama.witch_atelier.flask.text4"), 2.5, 2.8, 2.5, -5796870, 65)
            .idle(35)
            .removeFloatingItem("bottle")
            .removeFloatingItem("leather")
            .setBlock(2, 2, 2, flaskHot.setValue(EvaporationFlaskBlock.STAGE, 0), false)
            .floatingItem("ink", 1.4, 2.8, 2.5, (ItemLike)ModItems.MAGIC_INK.get(), 0.85F)
            .floatingItem("stick", 3.6, 2.8, 2.5, (ItemLike)ModItems.WOOD_BLOOD_STICK.get(), 0.85F)
            .idle(45)
            .build();
        DioramaRegistry.register(
            scene,
            new ItemLike[]{
                (ItemLike)ModBlocks.EVAPORATION_FLASK.get(),
                (ItemLike)ModItems.MAGIC_INK.get(),
                (ItemLike)ModItems.WOOD_BLOOD_STICK.get(),
                (ItemLike)ModItems.SILVERWOOD_FIBER.get()
            }
        );
    }

    private static void registerInkwellScene() {
        BlockState planks = ((Block)ModBlocks.SILVERWOOD_PLANKS.get()).defaultBlockState();
        BlockState inkwell = ((InkwellBlock)ModBlocks.INKWELL.get()).defaultBlockState();
        DioramaScene scene = DioramaScene.builder(id("inkwell"))
            .title(Component.translatable("diorama.witch_atelier.inkwell.title"))
            .icon((ItemLike)ModItems.INKWELL.get())
            .size(5, 4, 5)
            .camera(-35.0F, 28.0F, 1.2F)
            .basePlate(5, 5)
            .fill(1, 1, 1, 3, 1, 3, planks, false)
            .step(Component.translatable("diorama.witch_atelier.inkwell.step1"))
            .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 0), true)
            .highlight(2, 2, 2, -8530948, 45)
            .overlay(Component.translatable("diorama.witch_atelier.inkwell.text1"), 2.5, 2.5, 2.5, -8530948, 50)
            .idle(55)
            .step(Component.translatable("diorama.witch_atelier.inkwell.step2"))
            .floatingItem("ink", 2.5, 3.1, 2.5, (ItemLike)ModItems.MAGIC_INK.get())
            .overlay(Component.translatable("diorama.witch_atelier.inkwell.text2"), 2.5, 2.7, 2.5, -5796870, 65)
            .idle(20)
            .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 1), false)
            .idle(15)
            .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 2), false)
            .idle(15)
            .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 4), false)
            .removeFloatingItem("ink")
            .idle(25)
            .step(Component.translatable("diorama.witch_atelier.inkwell.step3"))
            .floatingItem("glass", 1.5, 2.7, 2.5, Items.GLASS_BOTTLE)
            .overlay(Component.translatable("diorama.witch_atelier.inkwell.text3"), 2.5, 2.6, 2.5, -8530948, 65)
            .idle(35)
            .setBlock(2, 2, 2, inkwell.setValue(InkwellBlock.LEVEL, 3), false)
            .removeFloatingItem("glass")
            .floatingItem("filled", 1.5, 2.8, 2.5, (ItemLike)ModItems.MAGIC_INK.get())
            .idle(35)
            .removeFloatingItem("filled")
            .step(Component.translatable("diorama.witch_atelier.inkwell.step4"))
            .setBlock(3, 2, 2, Blocks.COMPARATOR.defaultBlockState(), true)
            .highlight(3, 2, 2, -290244, 55)
            .overlay(Component.translatable("diorama.witch_atelier.inkwell.text4"), 3.5, 2.5, 2.5, -290244, 60)
            .idle(65)
            .build();
        DioramaRegistry.register(
            scene,
            new ItemLike[]{
                (ItemLike)ModBlocks.INKWELL.get(),
                (ItemLike)ModItems.MAGIC_INK.get(),
                (ItemLike)ModItems.CREATIVE_INK.get(),
                (ItemLike)ModItems.MAGIC_PEN.get()
            }
        );
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("witch_atelier", path);
    }
}
