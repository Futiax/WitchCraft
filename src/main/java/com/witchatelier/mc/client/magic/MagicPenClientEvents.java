package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.StrokePrecisionEvaluator;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.item.SilverwoodKnifeItem;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkInventoryHelper;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import com.witchatelier.mc.magic.SoleInk;
import java.util.LinkedHashSet;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Set;

/**
 * Client event hub for the Silverwood Brush ({@link MagicPenItem}), Focus Calligraphy Mode,
 * freehand surface tracing, knife scraping, Vulkan 3D ink rendering, and the brush tooltip.
 * Uses Minecraft's configurable Attack / Use key mappings rather than hardcoded mouse buttons.
 */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID, value = Dist.CLIENT)
public final class MagicPenClientEvents {
    private static boolean freehandStroking = false;
    private static boolean freehandErasing = false;
    private static BlockPos freehandPos = null;
    private static Direction freehandFace = null;
    private static int freehandLastU = -1;
    private static int freehandLastV = -1;
    private static final List<StrokePrecisionEvaluator.Sample> freehandSamples = new ArrayList<>();
    /** In ink pixels, around the one under the knife. */
    private static final int SCRAPE_RADIUS = 2;
    private static final Set<Integer> freehandPending = new LinkedHashSet<>();

    private MagicPenClientEvents() {
    }

    @SubscribeEvent
    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        TraceRenderer.onExtract(event);
        InkWorldRenderer.onExtractLevelRenderState(event);
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        TraceRenderer.onSubmit(event);
        InkWorldRenderer.onSubmitCustomGeometry(event);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        FocusModeController.onComputeFov(event);
    }

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        FocusModeController.onMovementInputUpdate(event);
    }

    @SubscribeEvent
    public static void onInteractionKeyTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        if (FocusModeController.isActive()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        // 1. Silverwood Knife scrapes ink off inked block faces without breaking the block
        if (event.isAttack() && player.getItemInHand(event.getHand()).getItem() instanceof SilverwoodKnifeItem) {
            if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = bhr.getBlockPos();
                Direction face = bhr.getDirection();
                ChunkInkData data = mc.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK);
                if (data.getFace(pos, face) != null) {
                    event.setCanceled(true);
                    event.setSwingHand(true);
                    if (player.isShiftKeyDown()) {
                        data.removeFace(pos, face);
                        ClientPacketDistributor.sendToServer(new InkNetwork.ClearFaceInkPayload(pos, face));
                    } else {
                        FaceProjection.PlaneHit hit = FaceProjection.projectHit(pos, face, bhr.getLocation());
                        scrapeRadius(mc, pos, face, hit.pixelU(), hit.pixelV());
                    }
                    return;
                }
            }
        }

        // 2. Brush in one hand and boots in the other, or worn ones when sneaking with nothing in reach
        if (event.isUseItem()) {
            ItemStack boots = SoleInk.drawnBy(player);
            boolean worn = boots == player.getItemBySlot(EquipmentSlot.FEET);
            boolean onNothing = mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS;
            if (boots != null && (!worn || player.isShiftKeyDown() && onNothing)) {
                event.setCanceled(true);
                event.setSwingHand(false);
                endFreehandStroke();
                mc.gui.setScreen(new SoleDrawingScreen());
                return;
            }
        }

        // 3. Silverwood Brush interactions
        if (!(player.getItemInHand(event.getHand()).getItem() instanceof MagicPenItem)) {
            return;
        }
        if (!(mc.hitResult instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = bhr.getBlockPos();
        Direction face = bhr.getDirection();
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }

        if (event.isAttack()) {
            // Attack key = Freehand tracing (or erasing while sneaking)
            event.setCanceled(true);
            event.setSwingHand(false);
            // The game asks again every tick while the key is down
            if (!freehandStroking) {
                beginFreehandStroke(mc, player, bhr);
            }
        } else if (event.isUseItem()) {
            // Don't hijack right-click on an Inkwell so players can still inspect it if desired
            if (state.getBlock() instanceof InkwellBlock && !player.isShiftKeyDown()) {
                return;
            }
            // Use key = Enter Focus Calligraphy Mode locked perpendicularly to this block face
            event.setCanceled(true);
            event.setSwingHand(false);
            endFreehandStroke();
            FocusModeController.enter(pos, face, player);
            mc.gui.setScreen(new FocusCalligraphyScreen());
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            FocusModeController.exit();
            resetFreehandState();
            return;
        }

        // Keep Focus Mode synced with player state
        if (FocusModeController.isActive()) {
            boolean outOfRange = player.distanceToSqr(
                    FocusModeController.anchorPos().getX() + 0.5,
                    FocusModeController.anchorPos().getY() + 0.5,
                    FocusModeController.anchorPos().getZ() + 0.5
            ) > 81.0;
            if (!InkWorldRenderer.isHoldingPen(player) || !player.isAlive() || outOfRange
                    || !(mc.gui.screen() instanceof FocusCalligraphyScreen)) {
                FocusModeController.exit();
            }
            return;
        }

        // Continue or finish freehand stroke outside Focus Mode
        if (freehandStroking) {
            boolean stillHoldingKey = mc.options.keyAttack.isDown();
            if (!stillHoldingKey || !InkWorldRenderer.isHoldingPen(player) || mc.gui.screen() != null) {
                endFreehandStroke();
                return;
            }
            if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                continueFreehandStroke(mc, player, bhr);
            }
            if (!freehandPending.isEmpty()) {
                flushFreehandPending(100);
            }
        }
    }

    /** Ink supply, practice progress and controls, shown on the brush's tooltip. */
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof MagicPenItem) || !(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        List<Component> tooltip = event.getToolTip();
        List<Component> lines = new ArrayList<>();

        InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(player);
        if (supply.hasInk()) {
            String amount = supply.infinite() ? "\u221E" : Integer.toString(supply.remainingInk());
            lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.ink",
                    Component.translatable("item.witch_atelier." + supply.inkType().itemPath()), amount)
                    .withStyle(ChatFormatting.AQUA));
        } else {
            lines.add(Component.translatable("hud.witch_atelier.no_ink").withStyle(ChatFormatting.RED));
        }

        SymbolCatalog.Entry practice = FocusModeController.getSelectedSymbol();
        if (practice != null) {
            int stage = player.getData(ModAttachments.PLAYER_MASTERY).progress().getStage(practice.id());
            lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.symbol", practice.displayName(), stage, MasteryProgress.MAX_STAGE)
                    .withStyle(ChatFormatting.GOLD));
        }

        lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.draw", Component.keybind("key.attack"))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.erase",
                Component.keybind("key.sneak"), Component.keybind("key.attack")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.focus", Component.keybind("key.use"))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.soles", Component.keybind("key.use"))
                .withStyle(ChatFormatting.GRAY));

        // Right under the name, above attributes and advanced info
        tooltip.addAll(Math.min(1, tooltip.size()), lines);
    }

    private static void beginFreehandStroke(Minecraft mc, LocalPlayer player, BlockHitResult bhr) {
        freehandStroking = true;
        freehandErasing = player.isShiftKeyDown();
        freehandPos = bhr.getBlockPos().immutable();
        freehandFace = bhr.getDirection();
        freehandLastU = -1;
        freehandLastV = -1;
        freehandSamples.clear();
        freehandPending.clear();
        if (!freehandErasing && !InkInventoryHelper.findActiveInk(player).hasInk()) {
            player.sendOverlayMessage(Component.translatable("hud.witch_atelier.no_ink"));
        }
        continueFreehandStroke(mc, player, bhr);
    }

    private static void continueFreehandStroke(Minecraft mc, LocalPlayer player, BlockHitResult bhr) {
        BlockPos hitPos = bhr.getBlockPos();
        Direction hitFace = bhr.getDirection();

        // If cursor moved onto a different block or face, flush old face and restart seamlessly
        if (!hitPos.equals(freehandPos) || hitFace != freehandFace) {
            if (!freehandPending.isEmpty()) {
                flushFreehandPending(100);
            }
            freehandPos = hitPos.immutable();
            freehandFace = hitFace;
            freehandLastU = -1;
            freehandLastV = -1;
        }

        InkType inkToPaint = InkType.EMPTY;
        if (!freehandErasing) {
            InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (!supply.hasInk()) {
                return;
            }
            inkToPaint = supply.inkType();
        }

        FaceProjection.PlaneHit hit = FaceProjection.projectHit(hitPos, hitFace, bhr.getLocation());
        freehandSamples.add(new StrokePrecisionEvaluator.Sample(hit.localU(), hit.localV()));

        if (freehandLastU < 0) {
            paintFreehandPixel(mc, hitPos, hitFace, hit.pixelU(), hit.pixelV(), inkToPaint);
        } else {
            paintFreehandLine(mc, hitPos, hitFace, freehandLastU, freehandLastV, hit.pixelU(), hit.pixelV(), inkToPaint);
        }
        freehandLastU = hit.pixelU();
        freehandLastV = hit.pixelV();
    }

    private static void paintFreehandLine(Minecraft mc, BlockPos pos, Direction face, int x0, int y0, int x1, int y1, InkType ink) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int steps = 0;
        while (steps++ < 64) {
            paintFreehandPixel(mc, pos, face, x0, y0, ink);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    private static void paintFreehandPixel(Minecraft mc, BlockPos pos, Direction face, int pu, int pv, InkType ink) {
        if (mc.level == null) {
            return;
        }
        LevelChunk chunk = mc.level.getChunkAt(pos);
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        InkFaceGrid grid = freehandErasing ? data.getFace(pos, face) : data.getOrCreateFace(pos, face);
        if (grid != null) {
            grid.setPixel(pu, pv, freehandErasing ? InkType.EMPTY : ink);
            if (grid.isEmpty()) {
                data.removeFace(pos, face);
            }
        }
        freehandPending.add(InkFaceGrid.index(pu, pv));
    }

    private static void endFreehandStroke() {
        if (!freehandStroking) {
            return;
        }
        int precision = StrokePrecisionEvaluator.evaluate(freehandSamples);
        if (!freehandErasing && freehandSamples.size() >= 2) {
            FocusModeController.setLastPrecisionScore(precision);
        }
        flushFreehandPending(precision);
        resetFreehandState();
    }

    private static void flushFreehandPending(int precision) {
        if (freehandPos == null || freehandFace == null) {
            return;
        }
        if (freehandPending.isEmpty()) {
            return;
        }
        ClientPacketDistributor.sendToServer(new InkNetwork.InkStrokePayload(
                freehandPos,
                freehandFace,
                freehandPending.stream().mapToInt(Integer::intValue).toArray(),
                freehandErasing,
                precision
        ));
        freehandPending.clear();
    }

    private static void resetFreehandState() {
        freehandStroking = false;
        freehandErasing = false;
        freehandPos = null;
        freehandFace = null;
        freehandLastU = -1;
        freehandLastV = -1;
        freehandSamples.clear();
        freehandPending.clear();
    }

    private static void scrapeRadius(Minecraft mc, BlockPos pos, Direction face, int cu, int cv) {
        if (mc.level == null) {
            return;
        }
        ChunkInkData data = mc.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK);
        InkFaceGrid grid = data.getFace(pos, face);
        if (grid == null) {
            return;
        }
        List<Integer> erased = new ArrayList<>();
        for (int du = -SCRAPE_RADIUS; du <= SCRAPE_RADIUS; du++) {
            for (int dv = -SCRAPE_RADIUS; dv <= SCRAPE_RADIUS; dv++) {
                int u = cu + du;
                int v = cv + dv;
                if (u >= 0 && u < InkFaceGrid.RESOLUTION && v >= 0 && v < InkFaceGrid.RESOLUTION) {
                    if (grid.setPixel(u, v, InkType.EMPTY)) {
                        erased.add(InkFaceGrid.index(u, v));
                    }
                }
            }
        }
        if (grid.isEmpty()) {
            data.removeFace(pos, face);
        }
        if (!erased.isEmpty()) {
            ClientPacketDistributor.sendToServer(new InkNetwork.InkStrokePayload(
                    pos.immutable(), face, erased.stream().mapToInt(Integer::intValue).toArray(), true, 100
            ));
        }
    }
}
