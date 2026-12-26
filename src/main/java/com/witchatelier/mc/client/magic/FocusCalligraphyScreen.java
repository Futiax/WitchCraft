package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.StrokePrecisionEvaluator;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.core.magic.StrokePrecisionEvaluator.Sample;
import com.witchatelier.core.magic.SymbolCatalog.Category;
import com.witchatelier.core.magic.SymbolCatalog.Entry;
import com.witchatelier.core.magic.SymbolShapes.Pixels;
import com.witchatelier.mc.client.magic.FocusModeController.TracePreview;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.FocusDrawing;
import com.witchatelier.mc.magic.InkInventoryHelper;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.OwnSeal;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.magic.FaceProjection.PlaneHit;
import com.witchatelier.mc.magic.InkInventoryHelper.InkSupply;
import com.witchatelier.mc.magic.InkNetwork.ClearFaceInkPayload;
import com.witchatelier.mc.magic.InkNetwork.InkStrokePayload;
import com.witchatelier.mc.magic.InkNetwork.SealPagePayload;
import com.witchatelier.mc.magic.InkNetwork.SubmitDrawingPayload;
import com.witchatelier.mc.magic.InkNetwork.TraceSymbolPayload;
import com.witchatelier.mc.magic.InkNetwork.SealPagePayload.Action;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Util;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class FocusCalligraphyScreen extends Screen {
    private static final long STEP_SPACING = 180L;
    private static final long RADIUS_SPACING = 30L;
    private final WheelSteps wheel = new WheelSteps();
    private static final int TOP_BAR_Y = 8;
    private static final int TOP_BAR_H = 26;
    private static final int BOTTOM_BAR_H = 38;
    private static final int CODEX_Y = 40;
    private static final int INK_BROWN = -12965352;
    private Button modeButton;
    private Button gridButton;
    private Button submitButton;
    private Button previousPageButton;
    private Button nextPageButton;
    private static final int CODEX_W = 122;
    private static final int CODEX_PREVIEW = 44;
    private static final int CODEX_CELL = 22;
    private static final int CODEX_COLUMNS = 5;
    private static final int CODEX_LIST_Y = 84;
    private static final int KEEP_H = 16;
    private static final int SCORE_INTERVAL_TICKS = 5;
    private static final int CODEX_LARGE_VIEW = 170;
    private static int codexPage = 0;
    private static int codexVersion = 0;
    private double liveScore = 0.0;
    private int ticks = 0;
    private static final double DRAG_THRESHOLD = 4.0;
    private Button versionButton;
    private Entry pressedSymbol = null;
    private boolean dragging = false;
    private double pressX;
    private double pressY;
    private static int dragAngle = 0;
    private static int turnParts = 4;
    private static final Entry CIRCLE = new Entry("circle", "", Category.SIGN_UNCLASSIFIED, false);
    private static final Pixels CIRCLE_ICON = circleIcon(10);
    private static final double PLANE_REACH = 4.0;
    private static int circleRadius = 15;
    private boolean stroking = false;
    private boolean strokeErasing = false;
    private int lastGlobalPx = Integer.MIN_VALUE;
    private int lastGlobalPy = Integer.MIN_VALUE;
    private final List<Sample> strokeSamples = new ArrayList<>();
    private final Map<BlockPos, Set<Integer>> pendingPixels = new LinkedHashMap<>();
    private int totalPendingCount = 0;

    public FocusCalligraphyScreen() {
        super(Component.translatable("screen.witch_atelier.focus_mode.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
    }

    @Override
    protected void init() {
        super.init();
        int centerX = this.width / 2;
        int btnY = 11;
        int btnH = 20;
        int startX = centerX - 38;
        this.modeButton = this.addRenderableWidget(Button.builder(this.modeLabel(), btn -> {
            FocusModeController.toggleEraserMode();
            this.refreshButtonLabels();
        }).bounds(startX, btnY, 64, btnH).build());
        this.gridButton = this.addRenderableWidget(Button.builder(this.gridLabel(), btn -> {
            FocusModeController.cycleGridSize();
            this.refreshButtonLabels();
        }).bounds(startX + 68, btnY, 74, btnH).build());
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.witch_atelier.focus_mode.clear"), btn -> this.clearDrawing())
                .bounds(startX + 146, btnY, 56, btnH)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.witch_atelier.focus_mode.exit"), btn -> this.onClose()).bounds(startX + 206, btnY, 46, btnH).build()
        );
        int bottomY = this.height - 38 - 6;
        this.addRenderableWidget(
            Button.builder(Component.literal("<"), btn -> FocusModeController.cycleSelectedSymbol(-1)).bounds(centerX - 160, bottomY + 3, 20, 20).build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal(">"), btn -> FocusModeController.cycleSelectedSymbol(1)).bounds(centerX + 140, bottomY + 3, 20, 20).build()
        );
        this.submitButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.witch_atelier.focus_mode.submit"), btn -> this.submitDrawing())
                .bounds(this.codexX() + 5, 105, 112, 15)
                .build()
        );
        this.versionButton = this.addRenderableWidget(
            Button.builder(versionLabel(), btn -> this.cycleVersion(1)).bounds(this.codexX() + 122 - 27, 43, 22, 12).build()
        );
        int pagerY = this.codexBottom() - 15;
        this.addRenderableWidget(
            Button.builder(
                    Component.translatable("screen.witch_atelier.codex.keep"),
                    btn -> ClientPacketDistributor.sendToServer(new SealPagePayload(Action.KEEP, 0, ""), new CustomPacketPayload[0])
                )
                .bounds(this.codexX() + 5, pagerY - 16, 112, 14)
                .tooltip(Tooltip.create(Component.translatable("screen.witch_atelier.codex.keep.tooltip")))
                .build()
        );
        this.previousPageButton = this.addRenderableWidget(
            Button.builder(Component.literal("<"), btn -> codexPage--).bounds(this.codexX() + 5, pagerY, 16, 12).build()
        );
        this.nextPageButton = this.addRenderableWidget(
            Button.builder(Component.literal(">"), btn -> codexPage++).bounds(this.codexX() + 122 - 21, pagerY, 16, 12).build()
        );
        this.refreshCodexButtons();
    }

    private void cycleVersion(int step) {
        codexVersion = Math.floorMod(codexVersion + step, SymbolShapes.SCALES.size());
        this.versionButton.setMessage(versionLabel());
    }

    private static Component versionLabel() {
        return Component.literal("×" + SymbolShapes.SCALES.get(codexVersion));
    }

    private static Pixels circleIcon(int radius) {
        int size = 2 * radius + 1;
        BitSet ink = new BitSet(size * size);

        for (SymbolTrace.Pixel pixel : SymbolTrace.of("circle", radius, 0)) {
            ink.set((pixel.v() + radius) * size + pixel.u() + radius);
        }

        return new Pixels(size, size, ink);
    }

    private static Pixels art(Entry entry, int version) {
        OwnSeal own = ownSeal(entry);
        if (own != null) {
            return own.page().pattern().picture(version == 0 ? 22 : 44);
        } else {
            return entry == CIRCLE ? CIRCLE_ICON : SymbolShapes.versions(entry.id()).get(version);
        }
    }

    private static List<OwnSeal> ownSeals() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? List.of() : ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).seals();
    }

    private static OwnSeal ownSeal(Entry entry) {
        int index = OwnSeal.index(entry.id());
        List<OwnSeal> seals = index < 0 ? List.of() : ownSeals();
        return index < seals.size() && index >= 0 ? seals.get(index) : null;
    }

    private static List<Entry> codexEntries() {
        List<Entry> entries = new ArrayList<>();
        entries.add(CIRCLE);
        List<OwnSeal> seals = ownSeals();

        for (int i = 0; i < seals.size(); i++) {
            entries.add(new Entry(OwnSeal.id(i), seals.get(i).page().title().getString(), Category.SIGN_UNCLASSIFIED, false));
        }

        entries.addAll(FocusModeController.knownSymbols());
        return entries;
    }

    private static void changeRadius(int step) {
        circleRadius = Math.clamp(circleRadius + step * Math.max(1, circleRadius / 16), 8, 143);
    }

    private int codexX() {
        return this.width - 122 - 4;
    }

    private int codexBottom() {
        return this.height - 38 - 12;
    }

    private int codexPageSize() {
        return 5 * Math.max(1, (this.codexBottom() - 17 - 16 - 40 - 84) / 22);
    }

    private int codexPageCount() {
        return Math.max(1, Math.ceilDiv(codexEntries().size(), this.codexPageSize()));
    }

    private void refreshCodexButtons() {
        int pages = this.codexPageCount();
        codexPage = Math.clamp(codexPage, 0, pages - 1);
        this.previousPageButton.active = codexPage > 0;
        this.nextPageButton.active = codexPage < pages - 1;
        this.submitButton.active = FocusModeController.getSelectedSymbol() != null && this.liveScore > 0.0;
    }

    private boolean isInsideCodex(double mx, double my) {
        return mx >= this.codexX() && mx < this.codexX() + 122 && my >= 40.0 && my < this.codexBottom();
    }

    private Entry codexSymbolAt(double mx, double my) {
        int column = Math.floorDiv((int)mx - this.codexX() - 6, 22);
        int row = Math.floorDiv((int)my - 40 - 84, 22);
        int slot = row * 5 + column;
        if (column >= 0 && column < 5 && row >= 0 && slot < this.codexPageSize()) {
            List<Entry> entries = codexEntries();
            int index = codexPage * this.codexPageSize() + slot;
            return index < entries.size() ? entries.get(index) : null;
        } else {
            return null;
        }
    }

    private void extractCodex(GuiGraphicsExtractor graphics, MasteryProgress progress, int mx, int my) {
        int x = this.codexX();
        int bottom = this.codexBottom();
        graphics.fill(x, 40, x + 122, bottom, -655301434);
        graphics.outline(x, 40, 122, bottom - 40, -4680134);
        List<Entry> entries = codexEntries();
        Component title = Component.translatable("screen.witch_atelier.codex.title", FocusModeController.knownSymbols().size(), SymbolCatalog.size());
        graphics.text(this.font, title, x + 6, 45, -12965352, false);
        Entry hovered = this.dragging ? this.pressedSymbol : this.codexSymbolAt(mx, my);
        Entry selected = FocusModeController.getSelectedSymbol();
        Entry shown = hovered != null ? hovered : selected;
        int textX = x + 44 + 11;
        if (shown != null) {
            OwnSeal own = ownSeal(shown);
            Pixels art = art(shown, own != null ? 1 : codexVersion);
            SymbolIcon.draw(graphics, art, x + 6, 57, 44, -12965352);
            if (shown != CIRCLE && own == null && mx >= x + 6 && mx < x + 6 + 44 && my >= 57 && my < 101) {
                this.extractLargeView(graphics, art);
            }

            graphics.textWithWordWrap(
                this.font,
                shown == CIRCLE ? Component.translatable("screen.witch_atelier.codex.circle") : Component.literal(shown.displayName()),
                textX,
                58,
                64,
                -12965352,
                false
            );
            graphics.text(
                this.font,
                shown == CIRCLE
                    ? Component.translatable("screen.witch_atelier.codex.radius", circleRadius)
                    : (
                        own != null
                            ? Component.translatable("screen.witch_atelier.codex.drawings", own.drawings())
                            : Component.translatable("screen.witch_atelier.codex.stage", progress.getStage(shown.id()), MasteryProgress.MAX_STAGE)
                    ),
                textX,
                92,
                -7706070,
                false
            );
        } else {
            graphics.textWithWordWrap(this.font, Component.translatable("screen.witch_atelier.codex.hint"), x + 6, 60, 110, -7706070, false);
        }

        int first = codexPage * this.codexPageSize();

        for (int i = first; i < Math.min(entries.size(), first + this.codexPageSize()); i++) {
            Entry entry = entries.get(i);
            int cellX = x + 6 + (i - first) % 5 * 22;
            int cellY = 124 + (i - first) / 5 * 22;
            if (entry == selected) {
                graphics.fill(cellX, cellY, cellX + 22 - 1, cellY + 22 - 1, 1893312302);
            } else if (entry.equals(hovered)) {
                graphics.fill(cellX, cellY, cellX + 22 - 1, cellY + 22 - 1, 947935776);
            }

            boolean mastered = progress.isMastered(entry.id());
            SymbolIcon.draw(graphics, art(entry, 0), cellX, cellY, 21, mastered ? -5737464 : -12965352);
        }

        String page = codexPage + 1 + " / " + this.codexPageCount();
        graphics.text(this.font, page, x + (122 - this.font.width(page)) / 2, bottom - 13, -12965352, false);
    }

    private void extractLargeView(GuiGraphicsExtractor graphics, Pixels art) {
        int size = Math.min(170, this.codexBottom() - 40 - 20);
        int left = this.codexX() - size - 14;
        graphics.fill(left, 40, left + size + 10, 40 + size + 20, -219093818);
        graphics.outline(left, 40, size + 10, size + 20, -4680134);
        SymbolIcon.draw(graphics, art, left + 5, 45, size, -12965352, 813718048);
        Component caption = Component.translatable("screen.witch_atelier.codex.pixels", art.width(), art.height());
        graphics.text(this.font, caption, left + 5 + (size - this.font.width(caption)) / 2, 40 + size + 8, -12965352, false);
    }

    private void submitDrawing() {
        Entry selected = FocusModeController.getSelectedSymbol();
        if (selected != null) {
            this.finishStroke();
            ClientPacketDistributor.sendToServer(
                new SubmitDrawingPayload(FocusModeController.anchorPos(), FocusModeController.anchorFace(), FocusModeController.drawingSize(), selected.id()),
                new CustomPacketPayload[0]
            );
        }
    }

    private void updateLiveScore() {
        Entry selected = FocusModeController.getSelectedSymbol();
        this.liveScore = selected != null && this.minecraft.level != null
            ? FocusDrawing.score(
                this.minecraft.level, FocusModeController.anchorPos(), FocusModeController.anchorFace(), FocusModeController.drawingSize(), selected.id()
            )
            : 0.0;
    }

    private void refreshButtonLabels() {
        if (this.modeButton != null) {
            this.modeButton.setMessage(this.modeLabel());
        }

        if (this.gridButton != null) {
            this.gridButton.setMessage(this.gridLabel());
        }
    }

    private Component modeLabel() {
        return FocusModeController.isEraserMode()
            ? Component.translatable("screen.witch_atelier.focus_mode.eraser")
            : Component.translatable("screen.witch_atelier.focus_mode.brush");
    }

    private Component gridLabel() {
        int g = FocusModeController.getGridSize();
        return g == 0
            ? Component.translatable("screen.witch_atelier.focus_mode.grid_off")
            : Component.translatable("screen.witch_atelier.focus_mode.grid_size", g, g);
    }

    private void clearDrawing() {
        Direction face = FocusModeController.anchorFace();

        for (BlockPos pos : FocusDrawing.positions(FocusModeController.anchorPos(), face, FocusModeController.drawingSize())) {
            if (this.minecraft.level != null && ((ChunkInkData)this.minecraft.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK)).removeFace(pos, face)) {
                ClientPacketDistributor.sendToServer(new ClearFaceInkPayload(pos, face), new CustomPacketPayload[0]);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!FocusModeController.isActive()) {
            this.onClose();
        } else {
            if (this.totalPendingCount > 0) {
                this.flushPending(100);
            }

            if (++this.ticks % 5 == 0) {
                this.updateLiveScore();
            }

            this.refreshCodexButtons();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (this.minecraft != null && this.minecraft.player != null) {
            int mx = graphics.mouseX();
            int my = graphics.mouseY();
            if (this.isInsideHudBars(mx, my)) {
                FocusModeController.setHoverHit(null);
            } else {
                FocusModeController.setHoverHit(
                    FocusModeController.screenToPlaneHit(
                        this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow()),
                        this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow()),
                        this.width,
                        this.height
                    )
                );
            }

            this.updateTracePreview();
            int centerX = this.width / 2;
            int topLeft = centerX - 254;
            int topRight = centerX + 256;
            graphics.fill(topLeft, 8, topRight, 34, -1206840032);
            graphics.outline(topLeft, 8, topRight - topLeft, 26, -860318150);
            InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
            int swatchColor = supply.hasInk() ? supply.inkType().renderArgb(true) : -11184811;
            int swatchX = topLeft + 7;
            int swatchY = 14;
            graphics.fill(swatchX, swatchY, swatchX + 14, swatchY + 14, swatchColor);
            graphics.outline(swatchX, swatchY, 14, 14, -1713997);
            String inkText;
            int inkTextColor;
            if (!supply.hasInk()) {
                inkText = Component.translatable("hud.witch_atelier.no_ink").getString();
                inkTextColor = -38037;
            } else {
                String amountStr = supply.infinite() ? "∞" : Integer.toString(supply.remainingInk());
                String inkName = Component.translatable("item.witch_atelier." + supply.inkType().itemPath()).getString();
                inkText = inkName + " (" + amountStr + ")";
                inkTextColor = -791336;
            }

            graphics.text(this.font, inkText, swatchX + 19, 17, inkTextColor);
            int bottomY = this.height - 38 - 6;
            int botLeft = centerX - 166;
            int botRight = centerX + 166;
            graphics.fill(botLeft, bottomY, botRight, bottomY + 38, -1206840032);
            graphics.outline(botLeft, bottomY, botRight - botLeft, 38, -860318150);
            Entry selected = FocusModeController.getSelectedSymbol();
            if (selected == null) {
                Component freehand = Component.translatable("screen.witch_atelier.focus_mode.freehand");
                graphics.centeredText(this.font, freehand, centerX, bottomY + 6, -791336);
                Component prec = Component.translatable("hud.witch_atelier.precision", FocusModeController.getLastPrecisionScore());
                graphics.centeredText(this.font, prec, centerX, bottomY + 22, -6634008);
            } else {
                MasteryProgress progress = ((PlayerMasteryData)this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY)).progress();
                int stage = progress.getStage(selected.id());
                boolean mastered = stage >= MasteryProgress.MAX_STAGE;
                double required = MasteryProgress.requiredPrecision(stage);
                Component label = Component.literal(selected.displayName() + "  •  ")
                    .append(Component.translatable("screen.witch_atelier.codex.stage", stage, MasteryProgress.MAX_STAGE))
                    .append("  •  ")
                    .append(Component.translatable("screen.witch_atelier.codex.drawings", progress.handDrawings(selected.id())));
                int titleColor = mastered ? -10133 : -1510913;
                graphics.centeredText(this.font, label, centerX, bottomY + 5, titleColor);
                int barLeft = centerX - 126;
                int barRight = centerX + 126;
                int barTop = bottomY + 17;
                int barBottom = bottomY + 22;
                graphics.fill(barLeft, barTop, barRight, barBottom, -14472904);
                int fillW = (int)Math.round((barRight - barLeft) * (this.liveScore / 100.0));
                int fillColor = this.liveScore >= required ? -9449622 : -11159832;
                if (fillW > 0) {
                    graphics.fill(barLeft, barTop, barLeft + fillW, barBottom, fillColor);
                }

                String score = InkNetwork.formatPercent(Math.floor(this.liveScore * 10.0) / 10.0);
                Component sub;
                if (mastered) {
                    sub = Component.translatable("hud.witch_atelier.score", score);
                } else {
                    int markX = barLeft + (int)Math.round((barRight - barLeft) * (required / 100.0));
                    graphics.fill(markX, barTop - 2, markX + 1, barBottom + 2, -10133);
                    sub = Component.translatable("hud.witch_atelier.score_required", score, InkNetwork.formatPercent(required));
                }

                graphics.centeredText(this.font, sub, centerX, bottomY + 26, -4668200);
            }

            this.extractCodex(graphics, ((PlayerMasteryData)this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY)).progress(), mx, my);
            super.extractRenderState(graphics);
            if (this.dragging) {
                this.extractDraggedSymbol(graphics, mx, my);
            }
        }
    }

    private MasteryProgress progress() {
        return ((PlayerMasteryData)this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY)).progress();
    }

    private static int planeAngle() {
        return Turn.wrap(FocusModeController.uprightTurns() * 27720 + dragAngle);
    }

    private int tracedPixels(int total) {
        OwnSeal own = ownSeal(this.pressedSymbol);
        if (own != null) {
            return own.tracedPixels();
        } else {
            return this.pressedSymbol == CIRCLE ? total : this.progress().tracedPixels(this.pressedSymbol.id(), total);
        }
    }

    private static int fittingRadius(int originU, int originV) {
        int first = -128;
        int last = 159;
        int room = Math.min(Math.min(originU - first, last - originU), Math.min(originV - first, last - originV));
        return Math.min(circleRadius, room);
    }

    private void updateTracePreview() {
        PlaneHit hit = this.dragging ? FocusModeController.getHoverHit() : null;
        if (hit == null) {
            FocusModeController.setTracePreview(null);
        } else {
            int originU = pixelOf(hit.planeU());
            int originV = pixelOf(hit.planeV());
            int size = this.pressedSymbol == CIRCLE ? fittingRadius(originU, originV) : codexVersion;
            OwnSeal own = ownSeal(this.pressedSymbol);
            List<SymbolTrace.Pixel> path = own != null
                ? own.page().pattern().turned(planeAngle() / 27720).path()
                : SymbolTrace.at(this.pressedSymbol.id(), size, planeAngle());
            FocusModeController.setTracePreview(new TracePreview(path, this.tracedPixels(path.size()), size, originU, originV));
        }
    }

    private static int pixelOf(double plane) {
        return (int)Math.floor(plane * 32.0);
    }

    private void extractDraggedSymbol(GuiGraphicsExtractor graphics, int mx, int my) {
        boolean circle = this.pressedSymbol == CIRCLE;
        TracePreview preview = FocusModeController.getTracePreview();
        if (preview == null) {
            SymbolIcon.draw(graphics, art(this.pressedSymbol, 0), mx - 11, my - 11, 22, -12965352);
        }

        int radius = circle && preview != null ? preview.size() : circleRadius;
        OwnSeal own = ownSeal(this.pressedSymbol);
        int total = own != null
            ? own.page().pattern().path().size()
            : (circle ? SymbolTrace.of("circle", radius, 0).size() : art(this.pressedSymbol, codexVersion).ink().cardinality());
        int drawn = this.tracedPixels(total);
        Component status;
        if (circle) {
            status = Component.translatable(
                "screen.witch_atelier.trace.circle",
                radius,
                String.format(Locale.ROOT, "%.1f", (2 * radius + 1) / 32.0),
                String.format(Locale.ROOT, "%.1f", drawn / 120.0)
            );
        } else if (drawn == 0) {
            status = Component.translatable(own != null ? "screen.witch_atelier.trace.unknown_seal" : "screen.witch_atelier.trace.unknown");
        } else {
            status = Component.translatable(
                "screen.witch_atelier.trace.status",
                drawn * 100 / total,
                String.format(Locale.ROOT, "%.1f", drawn / (own != null ? own.traceSpeed() : this.progress().traceSpeed(this.pressedSymbol.id())))
            );
        }

        Component angle = Component.translatable(
            "screen.witch_atelier.trace.angle",
            own != null ? 4 : turnParts,
            String.format(Locale.ROOT, "%.0f", Turn.degrees(own != null ? dragAngle / 27720 * 27720 : dragAngle))
        );
        if (!circle) {
            status = Component.empty().append(status).append("  •  ").append(angle);
        }

        if (preview != null) {
            int middle = 16;
            status = Component.empty()
                .append(status)
                .append("  •  ")
                .append(Component.translatable("screen.witch_atelier.trace.offset", preview.originU() - middle, preview.originV() - middle));
        }

        int color = drawn == 0 ? -30086 : -1510913;
        Component help = Component.translatable(
            circle ? "screen.witch_atelier.trace.help_circle" : (own != null ? "screen.witch_atelier.trace.help_seal" : "screen.witch_atelier.trace.help")
        );
        int width = Math.max(this.font.width(status), this.font.width(help)) + 10;
        int left = Math.clamp(mx - width / 2, 4, Math.max(4, this.width - width - 4));
        int top = 40;
        graphics.fill(left, top, left + width, top + 26, -804186848);
        graphics.outline(left, top, width, 26, -860318150);
        graphics.centeredText(this.font, status, left + width / 2, top + 4, color);
        graphics.centeredText(this.font, help, left + width / 2, top + 14, -6641990);
    }

    private void stopDragging() {
        this.pressedSymbol = null;
        this.dragging = false;
        FocusModeController.setTracePreview(null);
    }

    private void dropSymbol() {
        this.updateTracePreview();
        TracePreview preview = FocusModeController.getTracePreview();
        if (preview != null && preview.drawn() > 0) {
            ClientPacketDistributor.sendToServer(
                new TraceSymbolPayload(
                    FocusModeController.anchorPos(),
                    FocusModeController.anchorFace(),
                    this.pressedSymbol.id(),
                    preview.size(),
                    planeAngle(),
                    preview.originU(),
                    preview.originV()
                ),
                new CustomPacketPayload[0]
            );
        }

        this.stopDragging();
    }

    private boolean isInsideHudBars(double mx, double my) {
        int centerX = this.width / 2;
        boolean inTop = my >= 6.0 && my <= 38.0 && mx >= centerX - 258 && mx <= centerX + 260;
        int bottomY = this.height - 38 - 6;
        boolean inBottom = my >= bottomY - 2 && my <= bottomY + 38 + 4 && mx >= centerX - 170 && mx <= centerX + 170;
        return inTop || inBottom || this.isInsideCodex(mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.dragging) {
            if (event.isRightMouse()) {
                this.stopDragging();
            }

            return true;
        } else if (super.mouseClicked(event, doubleClick)) {
            return true;
        } else if (event.isRightMouse()) {
            this.finishStroke();
            this.onClose();
            return true;
        } else {
            Entry clicked = event.isLeftMouse() ? this.codexSymbolAt(event.x(), event.y()) : null;
            if (clicked != null) {
                this.pressedSymbol = clicked;
                this.pressX = event.x();
                this.pressY = event.y();
                return true;
            } else if (event.isLeftMouse() && !this.isInsideHudBars(event.x(), event.y())) {
                this.stroking = true;
                this.strokeErasing = FocusModeController.isEraserMode() || event.hasShiftDown();
                this.lastGlobalPx = Integer.MIN_VALUE;
                this.lastGlobalPy = Integer.MIN_VALUE;
                this.strokeSamples.clear();
                this.sampleStrokeAt(event.x(), event.y());
                return true;
            } else {
                return false;
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.pressedSymbol != null && event.isLeftMouse()) {
            this.dragging = this.dragging | Math.hypot(event.x() - this.pressX, event.y() - this.pressY) >= 4.0;
            return true;
        } else if (this.stroking && event.isLeftMouse()) {
            this.sampleStrokeAt(event.x(), event.y());
            return true;
        } else {
            return super.mouseDragged(event, dx, dy);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.pressedSymbol != null && event.isLeftMouse()) {
            if (this.dragging) {
                this.dropSymbol();
            } else if (this.pressedSymbol != CIRCLE && OwnSeal.index(this.pressedSymbol.id()) < 0) {
                FocusModeController.toggleSelectedSymbol(this.pressedSymbol.id());
                this.pressedSymbol = null;
                this.updateLiveScore();
                this.refreshCodexButtons();
            } else {
                this.pressedSymbol = null;
            }

            return true;
        } else if (this.stroking && event.isLeftMouse()) {
            this.finishStroke();
            return true;
        } else {
            return super.mouseReleased(event);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.dragging) {
            double amount = scrollY != 0.0 ? scrollY : scrollX;
            boolean resize = this.minecraft.hasAltDown();
            boolean turn = this.minecraft.hasControlDown();
            boolean cut = this.minecraft.hasShiftDown();
            if (!resize && !turn && !cut) {
                FocusModeController.adjustZoom(scrollY);
            } else if (this.pressedSymbol == CIRCLE) {
                changeRadius(this.wheelStep("radius", amount, 30L));
            } else if (OwnSeal.index(this.pressedSymbol.id()) >= 0) {
                dragAngle = Turn.wrap((dragAngle / 27720 - this.wheelStep("turn", amount, 180L)) * 27720);
            } else if (resize) {
                this.cycleVersion(this.wheelStep("size", amount, 180L));
            } else if (cut) {
                int parts = Math.clamp(turnParts + this.wheelStep("parts", amount, 180L), 3, 12);
                if (parts != turnParts) {
                    turnParts = parts;
                    dragAngle = Turn.snap(dragAngle, parts);
                }
            } else {
                dragAngle = Turn.wrap(dragAngle - Turn.of(this.wheelStep("turn", amount, 180L), turnParts));
            }
        } else if (this.isInsideCodex(mouseX, mouseY)) {
            int step = this.wheelStep("page", scrollY, 180L);
            if (step != 0) {
                codexPage -= step;
                this.refreshCodexButtons();
            }
        } else {
            FocusModeController.adjustZoom(scrollY);
        }

        return true;
    }

    private int wheelStep(String target, double amount, long spacing) {
        return this.wheel.move(target, amount, spacing, Util.getMillis());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == 41 && this.dragging) {
            this.stopDragging();
            return true;
        }

        if (key == 41) {
            this.finishStroke();
            this.onClose();
            return true;
        }

        if (key == 40) {
            this.submitDrawing();
            return true;
        }

        if (key == 8 || key == 27) {
            FocusModeController.toggleEraserMode();
            this.refreshButtonLabels();
            return true;
        }

        if (key == 10) {
            FocusModeController.cycleGridSize();
            this.refreshButtonLabels();
            return true;
        }

        if (key == 80 || key == 47) {
            FocusModeController.cycleSelectedSymbol(-1);
            return true;
        }

        if (key != 79 && key != 48) {
            return super.keyPressed(event);
        }

        FocusModeController.cycleSelectedSymbol(1);
        return true;
    }

    @Override
    public void onClose() {
        this.finishStroke();
        FocusModeController.exit();
        super.onClose();
    }

    private void sampleStrokeAt(double mouseX, double mouseY) {
        if (this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null) {
            PlaneHit hit = FocusModeController.screenToPlaneHit(mouseX, mouseY, this.width, this.height);
            if (hit != null) {
                FocusModeController.setHoverHit(hit);
                InkType inkToPaint = InkType.EMPTY;
                if (!this.strokeErasing) {
                    InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
                    if (!supply.hasInk()) {
                        return;
                    }

                    inkToPaint = supply.inkType();
                }

                this.strokeSamples.add(new Sample(hit.planeU(), hit.planeV()));
                int gx = (int)Math.floor(hit.planeU() * 32.0);
                int gy = (int)Math.floor(hit.planeV() * 32.0);
                if (this.lastGlobalPx == Integer.MIN_VALUE) {
                    this.paintGlobalPixel(gx, gy, inkToPaint);
                } else {
                    this.paintGlobalLine(this.lastGlobalPx, this.lastGlobalPy, gx, gy, inkToPaint);
                }

                this.lastGlobalPx = gx;
                this.lastGlobalPy = gy;
                if (this.totalPendingCount >= 24) {
                    this.flushPending(100);
                }
            }
        }
    }

    private void paintGlobalLine(int x0, int y0, int x1, int y1, InkType ink) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int steps = 0;

        while (steps++ < 512) {
            this.paintGlobalPixel(x0, y0, ink);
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

    private void paintGlobalPixel(int gx, int gy, InkType ink) {
        if (this.minecraft != null && this.minecraft.level != null) {
            int cellU = Math.floorDiv(gx, 32);
            int cellV = Math.floorDiv(gy, 32);
            int pu = Math.floorMod(gx, 32);
            int pv = Math.floorMod(gy, 32);
            BlockPos anchor = FocusModeController.anchorPos();
            Direction face = FocusModeController.anchorFace();
            BlockPos targetPos = FaceProjection.cell(anchor, face, cellU, cellV);
            if (Math.abs(targetPos.getX() - anchor.getX()) <= 4
                && Math.abs(targetPos.getY() - anchor.getY()) <= 4
                && Math.abs(targetPos.getZ() - anchor.getZ()) <= 4) {
                if (!this.minecraft.level.getBlockState(targetPos).isAir()) {
                    LevelChunk chunk = this.minecraft.level.getChunkAt(targetPos);
                    ChunkInkData chunkData = (ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK);
                    InkFaceGrid grid = this.strokeErasing ? chunkData.getFace(targetPos, face) : chunkData.getOrCreateFace(targetPos, face);
                    if (grid != null) {
                        grid.setPixel(pu, pv, this.strokeErasing ? InkType.EMPTY : ink);
                        if (grid.isEmpty()) {
                            chunkData.removeFace(targetPos, face);
                        }
                    }

                    int packed = InkFaceGrid.index(pu, pv);
                    if (this.pendingPixels.computeIfAbsent(targetPos.immutable(), k -> new LinkedHashSet<>()).add(packed)) {
                        this.totalPendingCount++;
                    }
                }
            }
        }
    }

    private void finishStroke() {
        if (this.stroking) {
            this.stroking = false;
            int precision = StrokePrecisionEvaluator.evaluate(this.strokeSamples);
            if (!this.strokeErasing && this.strokeSamples.size() >= 2) {
                FocusModeController.setLastPrecisionScore(precision);
            }

            this.flushPending(precision);
            this.strokeSamples.clear();
            this.lastGlobalPx = Integer.MIN_VALUE;
            this.lastGlobalPy = Integer.MIN_VALUE;
        }
    }

    private void flushPending(int precision) {
        for (java.util.Map.Entry<BlockPos, Set<Integer>> entry : this.pendingPixels.entrySet()) {
            int[] pixels = entry.getValue().stream().mapToInt(Integer::intValue).toArray();
            ClientPacketDistributor.sendToServer(
                new InkStrokePayload(entry.getKey(), FocusModeController.anchorFace(), pixels, this.strokeErasing, precision), new CustomPacketPayload[0]
            );
        }

        this.pendingPixels.clear();
        this.totalPendingCount = 0;
    }
}
