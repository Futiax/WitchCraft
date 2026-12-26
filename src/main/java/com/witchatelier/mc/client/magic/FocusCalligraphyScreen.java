package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.StrokePrecisionEvaluator;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.FocusDrawing;
import com.witchatelier.mc.magic.InkInventoryHelper;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.OwnSeal;
import com.witchatelier.mc.registry.ModAttachments;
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
import net.minecraft.util.Util;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Transparent, non-pausing calligraphy overlay for Focus Mode.
 * Allows direct 2D mouse drawing projected onto the locked 3D block face (and its adjacent plane blocks),
 * with live brush/eraser toggle, square guide grids, zoom, precision scoring, and symbol practice progression.
 */
public final class FocusCalligraphyScreen extends Screen {
    /** Least time between two steps of the wheel, in milliseconds: pages, turns and sizes, then the circle's radius. */
    private static final long STEP_SPACING = 180;
    private static final long RADIUS_SPACING = 30;
    private final WheelSteps wheel = new WheelSteps();

    private static final int TOP_BAR_Y = 8;
    private static final int TOP_BAR_H = 26;
    private static final int BOTTOM_BAR_H = 38;
    private static final int CODEX_Y = TOP_BAR_Y + TOP_BAR_H + 6;
    private static final int INK_BROWN = 0xFF3A2A18;

    private Button modeButton;
    private Button gridButton;
    private Button submitButton;
    private Button previousPageButton;
    private Button nextPageButton;

    // Codex: known symbols, on the right
    private static final int CODEX_W = 122;
    private static final int CODEX_PREVIEW = 44;
    private static final int CODEX_CELL = 22;
    private static final int CODEX_COLUMNS = 5;
    private static final int CODEX_LIST_Y = 84;
    /** Row of the button that keeps a whole seal, under the list. */
    private static final int KEEP_H = 16;
    private static final int SCORE_INTERVAL_TICKS = 5;
    private static final int CODEX_LARGE_VIEW = 170;
    private static int codexPage = 0;
    /** Index in {@link SymbolShapes#SCALES} of the size shown in the codex preview. */
    private static int codexVersion = 0;
    private double liveScore = 0.0;
    private int ticks = 0;

    // Drag and drop from the codex
    private static final double DRAG_THRESHOLD = 4.0;
    private Button versionButton;
    /** Symbol under the pressed left button, or null. It is only dragged once the cursor has moved away. */
    private SymbolCatalog.Entry pressedSymbol = null;
    private boolean dragging = false;
    private double pressX;
    private double pressY;
    /** See {@link Turn}, as seen on screen. Kept from one drop to the next, as is the number of steps in a whole turn. */
    private static int dragAngle = 0;
    private static int turnParts = 4;

    /** First in the codex. It is only dragged, never practised. */
    private static final SymbolCatalog.Entry CIRCLE = new SymbolCatalog.Entry(SymbolTrace.CIRCLE, "", SymbolCatalog.Category.SIGN_UNCLASSIFIED, false);
    private static final SymbolShapes.Pixels CIRCLE_ICON = circleIcon(10);
    private static final double PLANE_REACH = 4.0;
    /** In ink pixels; the first one just fits in a block. Kept from one drop to the next. */
    private static int circleRadius = 15;

    private boolean stroking = false;
    private boolean strokeErasing = false;
    private int lastGlobalPx = Integer.MIN_VALUE;
    private int lastGlobalPy = Integer.MIN_VALUE;
    private final List<StrokePrecisionEvaluator.Sample> strokeSamples = new ArrayList<>();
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
        // Intentionally empty: keep the 3D world completely clear without blur or dark scrim!
    }

    @Override
    protected void init() {
        super.init();
        int centerX = this.width / 2;

        // Top action buttons (positioned right of the ink badge)
        int btnY = TOP_BAR_Y + 3;
        int btnH = 20;
        int startX = centerX - 38;

        this.modeButton = this.addRenderableWidget(Button.builder(modeLabel(), btn -> {
            FocusModeController.toggleEraserMode();
            refreshButtonLabels();
        }).bounds(startX, btnY, 64, btnH).build());

        this.gridButton = this.addRenderableWidget(Button.builder(gridLabel(), btn -> {
            FocusModeController.cycleGridSize();
            refreshButtonLabels();
        }).bounds(startX + 68, btnY, 74, btnH).build());

        this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.focus_mode.clear"), btn -> clearDrawing())
                .bounds(startX + 146, btnY, 56, btnH)
                .build());

        this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.focus_mode.exit"), btn -> onClose())
                .bounds(startX + 206, btnY, 46, btnH)
                .build());

        // Bottom symbol selector arrows
        int bottomY = this.height - BOTTOM_BAR_H - 6;
        this.addRenderableWidget(Button.builder(Component.literal("<"), btn -> FocusModeController.cycleSelectedSymbol(-1))
                .bounds(centerX - 160, bottomY + 3, 20, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.literal(">"), btn -> FocusModeController.cycleSelectedSymbol(1))
                .bounds(centerX + 140, bottomY + 3, 20, 20)
                .build());

        // Codex
        this.submitButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.focus_mode.submit"), btn -> submitDrawing())
                .bounds(codexX() + 5, CODEX_Y + 65, CODEX_W - 10, 15)
                .build());
        this.versionButton = this.addRenderableWidget(Button.builder(versionLabel(), btn -> cycleVersion(1)).bounds(codexX() + CODEX_W - 27, CODEX_Y + 3, 22, 12).build());
        int pagerY = codexBottom() - 15;
        this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.codex.keep"),
                        btn -> ClientPacketDistributor.sendToServer(new InkNetwork.SealPagePayload(InkNetwork.SealPagePayload.Action.KEEP, 0, "")))
                .bounds(codexX() + 5, pagerY - KEEP_H, CODEX_W - 10, 14)
                .tooltip(Tooltip.create(Component.translatable("screen.witch_atelier.codex.keep.tooltip")))
                .build());
        this.previousPageButton = this.addRenderableWidget(Button.builder(Component.literal("<"), btn -> codexPage--)
                .bounds(codexX() + 5, pagerY, 16, 12)
                .build());
        this.nextPageButton = this.addRenderableWidget(Button.builder(Component.literal(">"), btn -> codexPage++)
                .bounds(codexX() + CODEX_W - 21, pagerY, 16, 12)
                .build());
        refreshCodexButtons();
    }

    private void cycleVersion(int step) {
        codexVersion = Math.floorMod(codexVersion + step, SymbolShapes.SCALES.size());
        this.versionButton.setMessage(versionLabel());
    }

    private static Component versionLabel() {
        return Component.literal("\u00D7" + SymbolShapes.SCALES.get(codexVersion));
    }

    private static SymbolShapes.Pixels circleIcon(int radius) {
        int size = 2 * radius + 1;
        BitSet ink = new BitSet(size * size);
        for (SymbolTrace.Pixel pixel : SymbolTrace.of(SymbolTrace.CIRCLE, radius, 0)) {
            ink.set((pixel.v() + radius) * size + pixel.u() + radius);
        }
        return new SymbolShapes.Pixels(size, size, ink);
    }

    private static SymbolShapes.Pixels art(SymbolCatalog.Entry entry, int version) {
        OwnSeal own = ownSeal(entry);
        if (own != null) {
            return own.page().pattern().picture(version == 0 ? CODEX_CELL : CODEX_PREVIEW);
        }
        return entry == CIRCLE ? CIRCLE_ICON : SymbolShapes.versions(entry.id()).get(version);
    }

    private static List<OwnSeal> ownSeals() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? List.of() : player.getData(ModAttachments.PLAYER_MASTERY).seals();
    }

    /** The whole seal an entry stands for, or null if it is a symbol or the circle. */
    private static OwnSeal ownSeal(SymbolCatalog.Entry entry) {
        int index = OwnSeal.index(entry.id());
        List<OwnSeal> seals = index < 0 ? List.of() : ownSeals();
        return index < seals.size() && index >= 0 ? seals.get(index) : null;
    }

    /** What can be dragged from the codex: the circle, the player's own seals, then the known symbols. */
    private static List<SymbolCatalog.Entry> codexEntries() {
        List<SymbolCatalog.Entry> entries = new ArrayList<>();
        entries.add(CIRCLE);
        List<OwnSeal> seals = ownSeals();
        for (int i = 0; i < seals.size(); i++) {
            entries.add(new SymbolCatalog.Entry(OwnSeal.id(i), seals.get(i).page().title().getString(), SymbolCatalog.Category.SIGN_UNCLASSIFIED, false));
        }
        entries.addAll(FocusModeController.knownSymbols());
        return entries;
    }

    private static void changeRadius(int step) {
        // Larger steps for larger circles
        circleRadius = Math.clamp(circleRadius + step * Math.max(1, circleRadius / 16), SymbolTrace.MIN_RADIUS, SymbolTrace.MAX_RADIUS);
    }

    private int codexX() {
        return this.width - CODEX_W - 4;
    }

    private int codexBottom() {
        return this.height - BOTTOM_BAR_H - 12;
    }

    private int codexPageSize() {
        return CODEX_COLUMNS * Math.max(1, (codexBottom() - 17 - KEEP_H - CODEX_Y - CODEX_LIST_Y) / CODEX_CELL);
    }

    private int codexPageCount() {
        return Math.max(1, Math.ceilDiv(codexEntries().size(), codexPageSize()));
    }

    private void refreshCodexButtons() {
        int pages = codexPageCount();
        codexPage = Math.clamp(codexPage, 0, pages - 1);
        this.previousPageButton.active = codexPage > 0;
        this.nextPageButton.active = codexPage < pages - 1;
        this.submitButton.active = FocusModeController.getSelectedSymbol() != null && this.liveScore > 0.0;
    }

    private boolean isInsideCodex(double mx, double my) {
        return mx >= codexX() && mx < codexX() + CODEX_W && my >= CODEX_Y && my < codexBottom();
    }

    /** Entry under the cursor in the codex list, or null. */
    private SymbolCatalog.Entry codexSymbolAt(double mx, double my) {
        int column = Math.floorDiv((int) mx - codexX() - 6, CODEX_CELL);
        int row = Math.floorDiv((int) my - CODEX_Y - CODEX_LIST_Y, CODEX_CELL);
        int slot = row * CODEX_COLUMNS + column;
        if (column < 0 || column >= CODEX_COLUMNS || row < 0 || slot >= codexPageSize()) {
            return null;
        }
        List<SymbolCatalog.Entry> entries = codexEntries();
        int index = codexPage * codexPageSize() + slot;
        return index < entries.size() ? entries.get(index) : null;
    }

    private void extractCodex(GuiGraphicsExtractor graphics, MasteryProgress progress, int mx, int my) {
        int x = codexX();
        int bottom = codexBottom();
        graphics.fill(x, CODEX_Y, x + CODEX_W, bottom, 0xD8F0E4C6);
        graphics.outline(x, CODEX_Y, CODEX_W, bottom - CODEX_Y, 0xFFB8963A);

        List<SymbolCatalog.Entry> entries = codexEntries();
        Component title = Component.translatable("screen.witch_atelier.codex.title", FocusModeController.knownSymbols().size(), SymbolCatalog.size());
        graphics.text(this.font, title, x + 6, CODEX_Y + 5, INK_BROWN, false);

        // Large view of the hovered symbol, else of the selected one
        SymbolCatalog.Entry hovered = this.dragging ? this.pressedSymbol : codexSymbolAt(mx, my);
        SymbolCatalog.Entry selected = FocusModeController.getSelectedSymbol();
        SymbolCatalog.Entry shown = hovered != null ? hovered : selected;
        int textX = x + CODEX_PREVIEW + 11;
        if (shown != null) {
            OwnSeal own = ownSeal(shown);
            SymbolShapes.Pixels art = art(shown, own != null ? 1 : codexVersion);
            SymbolIcon.draw(graphics, art, x + 6, CODEX_Y + 17, CODEX_PREVIEW, INK_BROWN);
            if (shown != CIRCLE && own == null && mx >= x + 6 && mx < x + 6 + CODEX_PREVIEW && my >= CODEX_Y + 17 && my < CODEX_Y + 17 + CODEX_PREVIEW) {
                extractLargeView(graphics, art);
            }
            graphics.textWithWordWrap(this.font, shown == CIRCLE ? Component.translatable("screen.witch_atelier.codex.circle") : Component.literal(shown.displayName()), textX, CODEX_Y + 18, CODEX_W - CODEX_PREVIEW - 14, INK_BROWN, false);
            graphics.text(this.font, shown == CIRCLE
                            ? Component.translatable("screen.witch_atelier.codex.radius", circleRadius)
                            : own != null ? Component.translatable("screen.witch_atelier.codex.drawings", own.drawings())
                            : Component.translatable("screen.witch_atelier.codex.stage", progress.getStage(shown.id()), MasteryProgress.MAX_STAGE),
                    textX, CODEX_Y + 52, 0xFF8A6A2A, false);
        } else {
            graphics.textWithWordWrap(this.font, Component.translatable("screen.witch_atelier.codex.hint"), x + 6, CODEX_Y + 20, CODEX_W - 12, 0xFF8A6A2A, false);
        }

        int first = codexPage * codexPageSize();
        for (int i = first; i < Math.min(entries.size(), first + codexPageSize()); i++) {
            SymbolCatalog.Entry entry = entries.get(i);
            int cellX = x + 6 + (i - first) % CODEX_COLUMNS * CODEX_CELL;
            int cellY = CODEX_Y + CODEX_LIST_Y + (i - first) / CODEX_COLUMNS * CODEX_CELL;
            if (entry == selected) {
                graphics.fill(cellX, cellY, cellX + CODEX_CELL - 1, cellY + CODEX_CELL - 1, 0x70D9A72E);
            } else if (entry.equals(hovered)) {
                graphics.fill(cellX, cellY, cellX + CODEX_CELL - 1, cellY + CODEX_CELL - 1, 0x38805A20);
            }
            boolean mastered = progress.isMastered(entry.id());
            SymbolIcon.draw(graphics, art(entry, 0), cellX, cellY, CODEX_CELL - 1, mastered ? 0xFFA87408 : INK_BROWN);
        }

        String page = (codexPage + 1) + " / " + codexPageCount();
        graphics.text(this.font, page, x + (CODEX_W - this.font.width(page)) / 2, bottom - 13, INK_BROWN, false);
    }

    /** Enlarged preview with its pixel grid, left of the codex, to copy the symbol from. */
    private void extractLargeView(GuiGraphicsExtractor graphics, SymbolShapes.Pixels art) {
        int size = Math.min(CODEX_LARGE_VIEW, codexBottom() - CODEX_Y - 20);
        int left = codexX() - size - 14;
        graphics.fill(left, CODEX_Y, left + size + 10, CODEX_Y + size + 20, 0xF2F0E4C6);
        graphics.outline(left, CODEX_Y, size + 10, size + 20, 0xFFB8963A);
        SymbolIcon.draw(graphics, art, left + 5, CODEX_Y + 5, size, INK_BROWN, 0x30805A20);
        Component caption = Component.translatable("screen.witch_atelier.codex.pixels", art.width(), art.height());
        graphics.text(this.font, caption, left + 5 + (size - this.font.width(caption)) / 2, CODEX_Y + size + 8, INK_BROWN, false);
    }

    private void submitDrawing() {
        SymbolCatalog.Entry selected = FocusModeController.getSelectedSymbol();
        if (selected == null) {
            return;
        }
        finishStroke();
        ClientPacketDistributor.sendToServer(new InkNetwork.SubmitDrawingPayload(
                FocusModeController.anchorPos(), FocusModeController.anchorFace(), FocusModeController.drawingSize(), selected.id()));
    }

    private void updateLiveScore() {
        SymbolCatalog.Entry selected = FocusModeController.getSelectedSymbol();
        this.liveScore = selected == null || this.minecraft.level == null ? 0.0 : FocusDrawing.score(this.minecraft.level,
                FocusModeController.anchorPos(), FocusModeController.anchorFace(), FocusModeController.drawingSize(), selected.id());
    }

    private void refreshButtonLabels() {
        if (this.modeButton != null) {
            this.modeButton.setMessage(modeLabel());
        }
        if (this.gridButton != null) {
            this.gridButton.setMessage(gridLabel());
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

    /** Clears the whole framed drawing. */
    private void clearDrawing() {
        Direction face = FocusModeController.anchorFace();
        for (BlockPos pos : FocusDrawing.positions(FocusModeController.anchorPos(), face, FocusModeController.drawingSize())) {
            if (this.minecraft.level != null
                    && this.minecraft.level.getChunkAt(pos).getData(ModAttachments.CHUNK_INK).removeFace(pos, face)) {
                ClientPacketDistributor.sendToServer(new InkNetwork.ClearFaceInkPayload(pos, face));
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!FocusModeController.isActive()) {
            onClose();
            return;
        }
        if (this.totalPendingCount > 0) {
            flushPending(100);
        }
        if (++this.ticks % SCORE_INTERVAL_TICKS == 0) {
            updateLiveScore();
        }
        refreshCodexButtons();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        // Update live 3D hover reticle from current cursor position
        int mx = graphics.mouseX();
        int my = graphics.mouseY();
        if (isInsideHudBars(mx, my)) {
            FocusModeController.setHoverHit(null);
        } else {
            FocusModeController.setHoverHit(FocusModeController.screenToPlaneHit(
                    // Finer than the whole pixels of the interface, which may be larger than those of the ink
                    this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow()),
                    this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow()), this.width, this.height));
        }

        updateTracePreview();
        int centerX = this.width / 2;

        // Top translucent bar
        int topLeft = centerX - 254;
        int topRight = centerX + 256;
        graphics.fill(topLeft, TOP_BAR_Y, topRight, TOP_BAR_Y + TOP_BAR_H, 0xB8111520);
        graphics.outline(topLeft, TOP_BAR_Y, topRight - topLeft, TOP_BAR_H, 0xCCB8963A);

        // Active ink indicator on the left side of the top bar
        InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
        int swatchColor = supply.hasInk() ? supply.inkType().renderArgb(true) : 0xFF555555;
        int swatchX = topLeft + 7;
        int swatchY = TOP_BAR_Y + 6;
        graphics.fill(swatchX, swatchY, swatchX + 14, swatchY + 14, swatchColor);
        graphics.outline(swatchX, swatchY, 14, 14, 0xFFE5D8B3);

        String inkText;
        int inkTextColor;
        if (!supply.hasInk()) {
            inkText = Component.translatable("hud.witch_atelier.no_ink").getString();
            inkTextColor = 0xFFFF6B6B;
        } else {
            String amountStr = supply.infinite() ? "\u221E" : Integer.toString(supply.remainingInk());
            String inkName = Component.translatable("item.witch_atelier." + supply.inkType().itemPath()).getString();
            inkText = inkName + " (" + amountStr + ")";
            inkTextColor = 0xFFF3ECD8;
        }
        graphics.text(this.font, inkText, swatchX + 19, TOP_BAR_Y + 9, inkTextColor);

        // Bottom practice & precision bar
        int bottomY = this.height - BOTTOM_BAR_H - 6;
        int botLeft = centerX - 166;
        int botRight = centerX + 166;
        graphics.fill(botLeft, bottomY, botRight, bottomY + BOTTOM_BAR_H, 0xB8111520);
        graphics.outline(botLeft, bottomY, botRight - botLeft, BOTTOM_BAR_H, 0xCCB8963A);

        SymbolCatalog.Entry selected = FocusModeController.getSelectedSymbol();
        if (selected == null) {
            Component freehand = Component.translatable("screen.witch_atelier.focus_mode.freehand");
            graphics.centeredText(this.font, freehand, centerX, bottomY + 6, 0xFFF3ECD8);
            Component prec = Component.translatable("hud.witch_atelier.precision", FocusModeController.getLastPrecisionScore());
            graphics.centeredText(this.font, prec, centerX, bottomY + 22, 0xFF9AC5E8);
        } else {
            MasteryProgress progress = this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY).progress();
            int stage = progress.getStage(selected.id());
            boolean mastered = stage >= MasteryProgress.MAX_STAGE;
            double required = MasteryProgress.requiredPrecision(stage);
            Component label = Component.literal(selected.displayName() + "  \u2022  ")
                    .append(Component.translatable("screen.witch_atelier.codex.stage", stage, MasteryProgress.MAX_STAGE))
                    .append("  \u2022  ")
                    .append(Component.translatable("screen.witch_atelier.codex.drawings", progress.handDrawings(selected.id())));
            int titleColor = mastered ? 0xFFFFD86B : 0xFFE8F1FF;
            graphics.centeredText(this.font, label, centerX, bottomY + 5, titleColor);

            // Current drawing's precision, with a mark at the one needed for the next stage
            int barLeft = centerX - 126;
            int barRight = centerX + 126;
            int barTop = bottomY + 17;
            int barBottom = bottomY + 22;
            graphics.fill(barLeft, barTop, barRight, barBottom, 0xFF232938);
            int fillW = (int) Math.round((barRight - barLeft) * (this.liveScore / 100.0));
            int fillColor = this.liveScore >= required ? 0xFF6FCF6A : 0xFF55B6E8;
            if (fillW > 0) {
                graphics.fill(barLeft, barTop, barLeft + fillW, barBottom, fillColor);
            }

            String score = InkNetwork.formatPercent(Math.floor(this.liveScore * 10.0) / 10.0);
            Component sub;
            if (mastered) {
                sub = Component.translatable("hud.witch_atelier.score", score);
            } else {
                int markX = barLeft + (int) Math.round((barRight - barLeft) * (required / 100.0));
                graphics.fill(markX, barTop - 2, markX + 1, barBottom + 2, 0xFFFFD86B);
                sub = Component.translatable("hud.witch_atelier.score_required", score, InkNetwork.formatPercent(required));
            }
            graphics.centeredText(this.font, sub, centerX, bottomY + 26, 0xFFB8C4D8);
        }

        extractCodex(graphics, this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY).progress(), mx, my);

        // Render buttons on top
        super.extractRenderState(graphics);
        if (this.dragging) {
            extractDraggedSymbol(graphics, mx, my);
        }
    }

    private MasteryProgress progress() {
        return this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY).progress();
    }

    private static int planeAngle() {
        return Turn.wrap(FocusModeController.uprightTurns() * Turn.QUARTER + dragAngle);
    }

    private int tracedPixels(int total) {
        OwnSeal own = ownSeal(this.pressedSymbol);
        if (own != null) {
            return own.tracedPixels();
        }
        return this.pressedSymbol == CIRCLE ? total : progress().tracedPixels(this.pressedSymbol.id(), total);
    }

    /** The chosen radius, or less near the edge of the reachable plane, where the circle would stay open. */
    private static int fittingRadius(int originU, int originV) {
        int first = (int) (-PLANE_REACH * InkFaceGrid.RESOLUTION);
        int last = (int) ((PLANE_REACH + 1.0) * InkFaceGrid.RESOLUTION) - 1;
        int room = Math.min(Math.min(originU - first, last - originU), Math.min(originV - first, last - originV));
        return Math.min(circleRadius, room);
    }

    /** Shows the dragged symbol on the plane, centered on the cursor. */
    private void updateTracePreview() {
        FaceProjection.PlaneHit hit = this.dragging ? FocusModeController.getHoverHit() : null;
        if (hit == null) {
            FocusModeController.setTracePreview(null);
            return;
        }
        int originU = pixelOf(hit.planeU());
        int originV = pixelOf(hit.planeV());
        int size = this.pressedSymbol == CIRCLE ? fittingRadius(originU, originV) : codexVersion;
        OwnSeal own = ownSeal(this.pressedSymbol);
        List<SymbolTrace.Pixel> path = own != null ? own.page().pattern().turned(planeAngle() / Turn.QUARTER).path()
                : SymbolTrace.chosen(this.pressedSymbol.id(), size, planeAngle());
        FocusModeController.setTracePreview(new FocusModeController.TracePreview(path, tracedPixels(path.size()), size, originU, originV));
    }

    /** Ink pixel of a plane coordinate. Nothing attracts it: every pixel has to be within reach. */
    private static int pixelOf(double plane) {
        return (int) Math.floor(plane * InkFaceGrid.RESOLUTION);
    }

    private void extractDraggedSymbol(GuiGraphicsExtractor graphics, int mx, int my) {
        boolean circle = this.pressedSymbol == CIRCLE;
        FocusModeController.TracePreview preview = FocusModeController.getTracePreview();
        if (preview == null) {
            SymbolIcon.draw(graphics, art(this.pressedSymbol, 0), mx - CODEX_CELL / 2, my - CODEX_CELL / 2, CODEX_CELL, INK_BROWN);
        }
        int radius = circle && preview != null ? preview.size() : circleRadius;
        OwnSeal own = ownSeal(this.pressedSymbol);
        int total = own != null ? own.page().pattern().path().size() : circle ? SymbolTrace.of(SymbolTrace.CIRCLE, radius, 0).size() : art(this.pressedSymbol, codexVersion).ink().cardinality();
        int drawn = tracedPixels(total);
        Component status;
        if (circle) {
            status = Component.translatable("screen.witch_atelier.trace.circle", radius,
                    String.format(Locale.ROOT, "%.1f", (2 * radius + 1) / (double) InkFaceGrid.RESOLUTION),
                    String.format(Locale.ROOT, "%.1f", drawn / MasteryProgress.MAX_TRACE_SPEED));
        } else if (drawn == 0) {
            status = Component.translatable(own != null ? "screen.witch_atelier.trace.unknown_seal" : "screen.witch_atelier.trace.unknown");
        } else {
            status = Component.translatable("screen.witch_atelier.trace.status", drawn * 100 / total,
                    String.format(Locale.ROOT, "%.1f", drawn / (own != null ? own.traceSpeed() : progress().traceSpeed(this.pressedSymbol.id()))));
        }
        Component angle = Component.translatable("screen.witch_atelier.trace.angle", own != null ? 4 : turnParts,
                String.format(Locale.ROOT, "%.0f", Turn.degrees(own != null ? dragAngle / Turn.QUARTER * Turn.QUARTER : dragAngle)));
        if (!circle) {
            status = Component.empty().append(status).append("  \u2022  ").append(angle);
        }
        if (preview != null) {
            int middle = InkFaceGrid.RESOLUTION / 2;
            status = Component.empty().append(status).append("  \u2022  ")
                    .append(Component.translatable("screen.witch_atelier.trace.offset", preview.originU() - middle, preview.originV() - middle));
        }
        int color = drawn == 0 ? 0xFFFF8A7A : 0xFFE8F1FF;
        Component help = Component.translatable(circle ? "screen.witch_atelier.trace.help_circle" : own != null ? "screen.witch_atelier.trace.help_seal" : "screen.witch_atelier.trace.help");
        int width = Math.max(this.font.width(status), this.font.width(help)) + 10;
        int left = Math.clamp(mx - width / 2, 4, Math.max(4, this.width - width - 4));
        int top = TOP_BAR_Y + TOP_BAR_H + 6;
        graphics.fill(left, top, left + width, top + 26, 0xD0111520);
        graphics.outline(left, top, width, 26, 0xCCB8963A);
        graphics.centeredText(this.font, status, left + width / 2, top + 4, color);
        graphics.centeredText(this.font, help, left + width / 2, top + 14, 0xFF9AA6BA);
    }

    private void stopDragging() {
        this.pressedSymbol = null;
        this.dragging = false;
        FocusModeController.setTracePreview(null);
    }

    private void dropSymbol() {
        updateTracePreview();
        FocusModeController.TracePreview preview = FocusModeController.getTracePreview();
        if (preview != null && preview.drawn() > 0) {
            ClientPacketDistributor.sendToServer(new InkNetwork.TraceSymbolPayload(
                    FocusModeController.anchorPos(), FocusModeController.anchorFace(), this.pressedSymbol.id(),
                    preview.size(), planeAngle(), preview.originU(), preview.originV()));
        }
        stopDragging();
    }

    private boolean isInsideHudBars(double mx, double my) {
        int centerX = this.width / 2;
        boolean inTop = my >= TOP_BAR_Y - 2 && my <= TOP_BAR_Y + TOP_BAR_H + 4
                && mx >= centerX - 258 && mx <= centerX + 260;
        int bottomY = this.height - BOTTOM_BAR_H - 6;
        boolean inBottom = my >= bottomY - 2 && my <= bottomY + BOTTOM_BAR_H + 4
                && mx >= centerX - 170 && mx <= centerX + 170;
        return inTop || inBottom || isInsideCodex(mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.dragging) {
            if (event.isRightMouse()) {
                stopDragging();
            }
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.isRightMouse()) {
            finishStroke();
            onClose();
            return true;
        }
        SymbolCatalog.Entry clicked = event.isLeftMouse() ? codexSymbolAt(event.x(), event.y()) : null;
        if (clicked != null) {
            this.pressedSymbol = clicked;
            this.pressX = event.x();
            this.pressY = event.y();
            return true;
        }
        if (event.isLeftMouse() && !isInsideHudBars(event.x(), event.y())) {
            this.stroking = true;
            this.strokeErasing = FocusModeController.isEraserMode() || event.hasShiftDown();
            this.lastGlobalPx = Integer.MIN_VALUE;
            this.lastGlobalPy = Integer.MIN_VALUE;
            this.strokeSamples.clear();
            sampleStrokeAt(event.x(), event.y());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.pressedSymbol != null && event.isLeftMouse()) {
            this.dragging |= Math.hypot(event.x() - this.pressX, event.y() - this.pressY) >= DRAG_THRESHOLD;
            return true;
        }
        if (this.stroking && event.isLeftMouse()) {
            sampleStrokeAt(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.pressedSymbol != null && event.isLeftMouse()) {
            if (this.dragging) {
                dropSymbol();
            } else if (this.pressedSymbol == CIRCLE || OwnSeal.index(this.pressedSymbol.id()) >= 0) {
                this.pressedSymbol = null;
            } else {
                // A plain click picks the symbol to practise
                FocusModeController.toggleSelectedSymbol(this.pressedSymbol.id());
                this.pressedSymbol = null;
                updateLiveScore();
                refreshCodexButtons();
            }
            return true;
        }
        if (this.stroking && event.isLeftMouse()) {
            finishStroke();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.dragging) {
            // Some systems turn the wheel sideways while a modifier is held
            double amount = scrollY != 0.0 ? scrollY : scrollX;
            boolean resize = this.minecraft.hasAltDown();
            boolean turn = this.minecraft.hasControlDown();
            boolean cut = this.minecraft.hasShiftDown();
            if (!resize && !turn && !cut) {
                FocusModeController.adjustZoom(scrollY);
            } else if (this.pressedSymbol == CIRCLE) {
                // Turning a circle changes nothing: all keys set its radius
                changeRadius(wheelStep("radius", amount, RADIUS_SPACING));
            } else if (OwnSeal.index(this.pressedSymbol.id()) >= 0) {
                // Kept at its size, and only ever turned by quarters
                dragAngle = Turn.wrap((dragAngle / Turn.QUARTER - wheelStep("turn", amount, STEP_SPACING)) * Turn.QUARTER);
            } else if (resize) {
                cycleVersion(wheelStep("size", amount, STEP_SPACING));
            } else if (cut) {
                int parts = Math.clamp(turnParts + wheelStep("parts", amount, STEP_SPACING), Turn.MIN_PARTS, Turn.MAX_PARTS);
                if (parts != turnParts) {
                    turnParts = parts;
                    dragAngle = Turn.snap(dragAngle, parts);
                }
            } else {
                dragAngle = Turn.wrap(dragAngle - Turn.of(wheelStep("turn", amount, STEP_SPACING), turnParts));
            }
        } else if (isInsideCodex(mouseX, mouseY)) {
            int step = wheelStep("page", scrollY, STEP_SPACING);
            if (step != 0) {
                codexPage -= step;
                refreshCodexButtons();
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
        if (key == InputConstants.KEY_ESCAPE && this.dragging) {
            stopDragging();
            return true;
        }
        if (key == InputConstants.KEY_ESCAPE) {
            finishStroke();
            onClose();
            return true;
        }
        if (key == InputConstants.KEY_RETURN) {
            submitDrawing();
            return true;
        }
        if (key == InputConstants.KEY_E || key == InputConstants.KEY_X) {
            FocusModeController.toggleEraserMode();
            refreshButtonLabels();
            return true;
        }
        if (key == InputConstants.KEY_G) {
            FocusModeController.cycleGridSize();
            refreshButtonLabels();
            return true;
        }
        if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_LBRACKET) {
            FocusModeController.cycleSelectedSymbol(-1);
            return true;
        }
        if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_RBRACKET) {
            FocusModeController.cycleSelectedSymbol(1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        finishStroke();
        FocusModeController.exit();
        super.onClose();
    }

    private void sampleStrokeAt(double mouseX, double mouseY) {
        if (this.minecraft == null || this.minecraft.level == null || this.minecraft.player == null) {
            return;
        }
        FaceProjection.PlaneHit hit = FocusModeController.screenToPlaneHit(mouseX, mouseY, this.width, this.height);
        if (hit == null) {
            return;
        }
        FocusModeController.setHoverHit(hit);

        InkType inkToPaint = InkType.EMPTY;
        if (!this.strokeErasing) {
            InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
            if (!supply.hasInk()) {
                return;
            }
            inkToPaint = supply.inkType();
        }

        this.strokeSamples.add(new StrokePrecisionEvaluator.Sample(hit.planeU(), hit.planeV()));
        int gx = (int) Math.floor(hit.planeU() * InkFaceGrid.RESOLUTION);
        int gy = (int) Math.floor(hit.planeV() * InkFaceGrid.RESOLUTION);

        if (this.lastGlobalPx == Integer.MIN_VALUE) {
            paintGlobalPixel(gx, gy, inkToPaint);
        } else {
            paintGlobalLine(this.lastGlobalPx, this.lastGlobalPy, gx, gy, inkToPaint);
        }
        this.lastGlobalPx = gx;
        this.lastGlobalPy = gy;

        if (this.totalPendingCount >= 24) {
            flushPending(100);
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
            paintGlobalPixel(x0, y0, ink);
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
        if (this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        int cellU = Math.floorDiv(gx, InkFaceGrid.RESOLUTION);
        int cellV = Math.floorDiv(gy, InkFaceGrid.RESOLUTION);
        int pu = Math.floorMod(gx, InkFaceGrid.RESOLUTION);
        int pv = Math.floorMod(gy, InkFaceGrid.RESOLUTION);

        BlockPos anchor = FocusModeController.anchorPos();
        Direction face = FocusModeController.anchorFace();
        BlockPos targetPos = FaceProjection.cell(anchor, face, cellU, cellV);
        if (Math.abs(targetPos.getX() - anchor.getX()) > 4
                || Math.abs(targetPos.getY() - anchor.getY()) > 4
                || Math.abs(targetPos.getZ() - anchor.getZ()) > 4) {
            return;
        }
        if (this.minecraft.level.getBlockState(targetPos).isAir()) {
            return;
        }

        // Immediate client-side preview for zero-latency drawing feel
        LevelChunk chunk = this.minecraft.level.getChunkAt(targetPos);
        ChunkInkData chunkData = chunk.getData(ModAttachments.CHUNK_INK);
        InkFaceGrid grid = this.strokeErasing
                ? chunkData.getFace(targetPos, face)
                : chunkData.getOrCreateFace(targetPos, face);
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

    private void finishStroke() {
        if (!this.stroking) {
            return;
        }
        this.stroking = false;
        int precision = StrokePrecisionEvaluator.evaluate(this.strokeSamples);
        if (!this.strokeErasing && this.strokeSamples.size() >= 2) {
            FocusModeController.setLastPrecisionScore(precision);
        }
        flushPending(precision);
        this.strokeSamples.clear();
        this.lastGlobalPx = Integer.MIN_VALUE;
        this.lastGlobalPy = Integer.MIN_VALUE;
    }

    private void flushPending(int precision) {
        for (Map.Entry<BlockPos, Set<Integer>> entry : this.pendingPixels.entrySet()) {
            int[] pixels = entry.getValue().stream().mapToInt(Integer::intValue).toArray();
            ClientPacketDistributor.sendToServer(new InkNetwork.InkStrokePayload(
                    entry.getKey(), FocusModeController.anchorFace(), pixels, this.strokeErasing, precision));
        }
        this.pendingPixels.clear();
        this.totalPendingCount = 0;
    }
}
