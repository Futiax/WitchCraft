package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.StrokePrecisionEvaluator;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.StrokePrecisionEvaluator.Sample;
import com.witchatelier.mc.block.InkwellBlock;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.item.SilverwoodKnifeItem;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.InkInventoryHelper;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.magic.InkInventoryHelper.InkSupply;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "witch_atelier", value = Dist.CLIENT)
public final class MagicPenClientEvents {
    private static boolean freehandStroking = false;
    private static boolean freehandErasing = false;
    private static BlockPos freehandPos = null;
    private static Direction freehandFace = null;
    private static int freehandLastU = -1;
    private static int freehandLastV = -1;
    private static final List<Sample> freehandSamples = new ArrayList<>();
    private static final int SCRAPE_RADIUS = 2;
    private static final Set<Integer> freehandPending = new LinkedHashSet<>();

    private MagicPenClientEvents() {
    }

    @SubscribeEvent
    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        InkWorldRenderer.onExtractLevelRenderState(event);
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        InkWorldRenderer.onSubmitCustomGeometry(event);
    }

    @SubscribeEvent
    public static void onComputeFov(ComputeFov event) {
        FocusModeController.onComputeFov(event);
    }

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        FocusModeController.onMovementInputUpdate(event);
    }

    @SubscribeEvent
    public static void onInteractionKeyTriggered(InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null && mc.level != null) {
            if (FocusModeController.isActive()) {
                event.setCanceled(true);
                event.setSwingHand(false);
            } else {
                if (event.isAttack()
                    && player.getItemInHand(event.getHand()).getItem() instanceof SilverwoodKnifeItem
                    && mc.hitResult instanceof BlockHitResult bhr
                    && bhr.getType() == Type.BLOCK) {
                    BlockPos pos = bhr.getBlockPos();
                    Direction face = bhr.getDirection();
                    ChunkInkData data = (ChunkInkData)mc.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK);
                    if (data.getFace(pos, face) != null) {
                        event.setCanceled(true);
                        event.setSwingHand(true);
                        if (player.isShiftKeyDown()) {
                            data.removeFace(pos, face);
                            ClientPacketDistributor.sendToServer(new InkNetwork.ClearFaceInkPayload(pos, face), new CustomPacketPayload[0]);
                        } else {
                            FaceProjection.PlaneHit hit = FaceProjection.projectHit(pos, face, bhr.getLocation());
                            scrapeRadius(mc, pos, face, hit.pixelU(), hit.pixelV());
                        }

                        return;
                    }
                }

                if (player.getItemInHand(event.getHand()).getItem() instanceof MagicPenItem) {
                    if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == Type.BLOCK) {
                        BlockPos pos = bhr.getBlockPos();
                        Direction face = bhr.getDirection();
                        BlockState state = mc.level.getBlockState(pos);
                        if (!state.isAir()) {
                            if (event.isAttack()) {
                                event.setCanceled(true);
                                event.setSwingHand(false);
                                beginFreehandStroke(mc, player, bhr);
                            } else if (event.isUseItem()) {
                                if (state.getBlock() instanceof InkwellBlock && !player.isShiftKeyDown()) {
                                    return;
                                }

                                event.setCanceled(true);
                                event.setSwingHand(false);
                                endFreehandStroke();
                                FocusModeController.enter(pos, face, player);
                                mc.gui.setScreen(new FocusCalligraphyScreen());
                            }
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            FocusModeController.exit();
            resetFreehandState();
        } else if (FocusModeController.isActive()) {
            boolean outOfRange = player.distanceToSqr(
                    FocusModeController.anchorPos().getX() + 0.5, FocusModeController.anchorPos().getY() + 0.5, FocusModeController.anchorPos().getZ() + 0.5
                )
                > 81.0;
            if (!InkWorldRenderer.isHoldingPen(player) || !player.isAlive() || outOfRange || !(mc.gui.screen() instanceof FocusCalligraphyScreen)) {
                FocusModeController.exit();
            }
        } else {
            if (freehandStroking) {
                boolean stillHoldingKey = mc.options.keyAttack.isDown();
                if (!stillHoldingKey || !InkWorldRenderer.isHoldingPen(player) || mc.gui.screen() != null) {
                    endFreehandStroke();
                    return;
                }

                if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == Type.BLOCK) {
                    continueFreehandStroke(mc, player, bhr);
                }

                if (!freehandPending.isEmpty()) {
                    flushFreehandPending(100);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof MagicPenItem && event.getEntity() instanceof LocalPlayer player) {
            List var7 = event.getToolTip();
            ArrayList lines = new ArrayList();
            InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (supply.hasInk()) {
                String amount = supply.infinite() ? "∞" : Integer.toString(supply.remainingInk());
                lines.add(
                    Component.translatable(
                            "item.witch_atelier.magic_pen.tooltip.ink", Component.translatable("item.witch_atelier." + supply.inkType().itemPath()), amount
                        )
                        .withStyle(ChatFormatting.AQUA)
                );
            } else {
                lines.add(Component.translatable("hud.witch_atelier.no_ink").withStyle(ChatFormatting.RED));
            }

            SymbolCatalog.Entry practice = FocusModeController.getSelectedSymbol();
            if (practice != null) {
                int stage = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).progress().getStage(practice.id());
                lines.add(
                    Component.translatable("item.witch_atelier.magic_pen.tooltip.symbol", practice.displayName(), stage, MasteryProgress.MAX_STAGE)
                        .withStyle(ChatFormatting.GOLD)
                );
            }

            lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.draw", Component.keybind("key.attack")).withStyle(ChatFormatting.GRAY));
            lines.add(
                Component.translatable("item.witch_atelier.magic_pen.tooltip.erase", Component.keybind("key.sneak"), Component.keybind("key.attack"))
                    .withStyle(ChatFormatting.GRAY)
            );
            lines.add(Component.translatable("item.witch_atelier.magic_pen.tooltip.focus", Component.keybind("key.use")).withStyle(ChatFormatting.GRAY));
            var7.addAll(Math.min(1, var7.size()), lines);
        }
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
            InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (!supply.hasInk()) {
                return;
            }

            inkToPaint = supply.inkType();
        }

        FaceProjection.PlaneHit hit = FaceProjection.projectHit(hitPos, hitFace, bhr.getLocation());
        freehandSamples.add(new Sample(hit.localU(), hit.localV()));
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
        if (mc.level != null) {
            LevelChunk chunk = mc.level.getChunkAt(pos);
            ChunkInkData data = (ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK);
            InkFaceGrid grid = freehandErasing ? data.getFace(pos, face) : data.getOrCreateFace(pos, face);
            if (grid != null) {
                grid.setPixel(pu, pv, freehandErasing ? InkType.EMPTY : ink);
                if (grid.isEmpty()) {
                    data.removeFace(pos, face);
                }
            }

            freehandPending.add(InkFaceGrid.index(pu, pv));
        }
    }

    private static void endFreehandStroke() {
        if (freehandStroking) {
            int precision = StrokePrecisionEvaluator.evaluate(freehandSamples);
            if (!freehandErasing && freehandSamples.size() >= 2) {
                FocusModeController.setLastPrecisionScore(precision);
            }

            flushFreehandPending(precision);
            resetFreehandState();
        }
    }

    private static void flushFreehandPending(int precision) {
        if (freehandPos != null && freehandFace != null) {
            if (!freehandPending.isEmpty()) {
                ClientPacketDistributor.sendToServer(
                    new InkNetwork.InkStrokePayload(
                        freehandPos, freehandFace, freehandPending.stream().mapToInt(Integer::intValue).toArray(), freehandErasing, precision
                    ),
                    new CustomPacketPayload[0]
                );
                freehandPending.clear();
            }
        }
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
        if (mc.level != null) {
            ChunkInkData data = (ChunkInkData)mc.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK);
            InkFaceGrid grid = data.getFace(pos, face);
            if (grid != null) {
                List<Integer> erased = new ArrayList<>();

                for (int du = -2; du <= 2; du++) {
                    for (int dv = -2; dv <= 2; dv++) {
                        int u = cu + du;
                        int v = cv + dv;
                        if (u >= 0 && u < 32 && v >= 0 && v < 32 && grid.setPixel(u, v, InkType.EMPTY)) {
                            erased.add(InkFaceGrid.index(u, v));
                        }
                    }
                }

                if (grid.isEmpty()) {
                    data.removeFace(pos, face);
                }

                if (!erased.isEmpty()) {
                    ClientPacketDistributor.sendToServer(
                        new InkNetwork.InkStrokePayload(pos.immutable(), face, erased.stream().mapToInt(Integer::intValue).toArray(), true, 100),
                        new CustomPacketPayload[0]
                    );
                }
            }
        }
    }
}
