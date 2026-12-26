package com.witchatelier.mc.client.magic;

import com.mojang.blaze3d.platform.InputConstants;
import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.mc.client.FeetClientEvents;
import com.witchatelier.mc.magic.InkInventoryHelper;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.SoleInk;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Both soles of a pair of boots side by side, as they are with the feet together, to draw a seal across them.
 * By hand, or by dropping symbols from the list on the right, as in {@link FocusCalligraphyScreen}.
 */
public final class SoleDrawingScreen extends Screen {
    private static final int RESOLUTION = InkFaceGrid.RESOLUTION;
    private static final int SIDE = SoleInk.SIDE;
    private static final SymbolCatalog.Entry CIRCLE = new SymbolCatalog.Entry(SymbolTrace.CIRCLE, "", SymbolCatalog.Category.SIGN_UNCLASSIFIED, false);
    private static final SymbolShapes.Pixels CIRCLE_ICON = circleIcon(10);
    /** The largest circle that stays closed on the soles. */
    private static final int LARGEST_RADIUS = SIDE / 2 - 1;

    private static final int INK_BROWN = 0xFF3A2A18;
    private static final int LEATHER = 0xFFD9B98A;
    private static final int LEATHER_EDGE = 0xFF6B4A2B;
    private static final int LIST_W = 122;
    private static final int CELL = 22;
    private static final int COLUMNS = 5;
    private static final int TOP = 34;
    private static final int BOTTOM = 46;
    private static final double DRAG_THRESHOLD = 4.0;
    private static final long STEP_SPACING = 180;
    private static final long RADIUS_SPACING = 30;
    /** How long a stroke shows before the server has answered, in milliseconds. */
    private static final long TRUST = 1500;
    private static final int PIXELS_PER_PACKET = 256;

    private static int page = 0;
    private static int version = 0;
    private static int angle = 0;
    private static int turnParts = 4;
    private static int radius = LARGEST_RADIUS;

    private record Guess(InkType ink, long until) {
    }

    private final WheelSteps wheel = new WheelSteps();
    /** Drawn here, and not seen in the boots yet. */
    private final Map<Integer, Guess> guesses = new HashMap<>();
    private final Set<Integer> pending = new LinkedHashSet<>();
    private boolean erasing = false;
    private boolean stroking = false;
    private boolean strokeErases = false;
    private int lastU;
    private int lastV;
    private SymbolCatalog.Entry pressed = null;
    private boolean dragging = false;
    private double pressX;
    private double pressY;
    private Button modeButton;

    public SoleDrawingScreen() {
        super(Component.translatable("screen.witch_atelier.soles.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ layout

    /** Screen pixels for one of ink. */
    private int scale() {
        return Math.max(1, Math.min((this.height - TOP - BOTTOM) / SIDE, (this.width - LIST_W - 24) / SIDE));
    }

    private int left() {
        return (this.width - LIST_W - 8 - SIDE * scale()) / 2;
    }

    private int top() {
        return TOP + (this.height - TOP - BOTTOM - SIDE * scale()) / 2;
    }

    private int listX() {
        return this.width - LIST_W - 4;
    }

    private int pageSize() {
        return COLUMNS * Math.max(1, (this.height - BOTTOM - TOP - 20) / CELL);
    }

    private int pages() {
        return Math.max(1, Math.ceilDiv(entries().size(), pageSize()));
    }

    private int uAt(double x) {
        return Math.floorDiv((int) Math.floor(x) - left(), scale());
    }

    private int vAt(double y) {
        return Math.floorDiv((int) Math.floor(y) - top(), scale());
    }

    private static boolean isInside(int u, int v) {
        return u >= 0 && u < SIDE && v >= 0 && v < SIDE;
    }

    @Override
    protected void init() {
        int middle = left() + SIDE * scale() / 2;
        int y = this.height - 24;
        this.modeButton = this.addRenderableWidget(Button.builder(modeLabel(), button -> toggleEraser()).bounds(middle - 98, y, 64, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.focus_mode.clear"), button -> clearSoles())
                .bounds(middle - 32, y, 64, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.focus_mode.exit"), button -> onClose())
                .bounds(middle + 34, y, 64, 20).build());
        page = Math.clamp(page, 0, pages() - 1);
        this.addRenderableWidget(Button.builder(Component.literal("<"), button -> turnPage(-1)).bounds(listX() + 5, this.height - BOTTOM - 15, 16, 12).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), button -> turnPage(1)).bounds(listX() + LIST_W - 21, this.height - BOTTOM - 15, 16, 12).build());
    }

    private Component modeLabel() {
        return Component.translatable("screen.witch_atelier.focus_mode." + (this.erasing ? "eraser" : "brush"));
    }

    private void toggleEraser() {
        this.erasing = !this.erasing;
        this.modeButton.setMessage(modeLabel());
    }

    private void turnPage(int step) {
        page = Math.clamp(page + step, 0, pages() - 1);
    }

    private static SymbolShapes.Pixels circleIcon(int radius) {
        int size = 2 * radius + 1;
        BitSet ink = new BitSet(size * size);
        for (SymbolTrace.Pixel pixel : SymbolTrace.of(SymbolTrace.CIRCLE, radius, 0)) {
            ink.set((pixel.v() + radius) * size + pixel.u() + radius);
        }
        return new SymbolShapes.Pixels(size, size, ink);
    }

    private static List<SymbolCatalog.Entry> entries() {
        List<SymbolCatalog.Entry> entries = new ArrayList<>();
        entries.add(CIRCLE);
        entries.addAll(FocusModeController.knownSymbols());
        return entries;
    }

    private SymbolCatalog.Entry entryAt(double x, double y) {
        int column = Math.floorDiv((int) x - listX() - 6, CELL);
        int row = Math.floorDiv((int) y - TOP - 2, CELL);
        int slot = row * COLUMNS + column;
        if (column < 0 || column >= COLUMNS || row < 0 || slot >= pageSize()) {
            return null;
        }
        List<SymbolCatalog.Entry> entries = entries();
        int index = page * pageSize() + slot;
        return index < entries.size() ? entries.get(index) : null;
    }

    // ------------------------------------------------------------------ what is drawn

    @Override
    public void tick() {
        ItemStack boots = this.minecraft.player == null ? null : SoleInk.drawnBy(this.minecraft.player);
        if (boots == null || !this.minecraft.player.isAlive()) {
            onClose();
            return;
        }
        flush();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        ItemStack boots = this.minecraft.player == null ? null : SoleInk.drawnBy(this.minecraft.player);
        if (boots == null) {
            return;
        }
        int mx = graphics.mouseX();
        int my = graphics.mouseY();
        extractSoles(graphics, boots);
        extractList(graphics, mx, my);
        InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
        Component ink = supply.hasInk()
                ? Component.translatable("item.witch_atelier.magic_pen.tooltip.ink", Component.translatable("item.witch_atelier." + supply.inkType().itemPath()),
                        supply.infinite() ? "\u221E" : Integer.toString(supply.remainingInk()))
                : Component.translatable("hud.witch_atelier.no_ink");
        int middle = left() + SIDE * scale() / 2;
        int[] origin = this.dragging ? origin(mx, my) : null;
        if (origin != null && isInside(origin[0], origin[1])) {
            graphics.centeredText(this.font, Component.translatable("screen.witch_atelier.trace.offset", origin[0] - SIDE / 2, origin[1] - SIDE / 2), middle, 6, 0xFFF3ECD8);
        } else {
            graphics.centeredText(this.font, Component.empty().append(boots.getHoverName()).append("  \u2022  ").append(ink), middle, 6, supply.hasInk() ? 0xFFF3ECD8 : 0xFFFF6B6B);
        }
        super.extractRenderState(graphics);
        if (this.dragging) {
            extractDragged(graphics, mx, my);
        } else {
            graphics.centeredText(this.font, Component.translatable("screen.witch_atelier.soles.help", FeetClientEvents.JOIN_FEET.getTranslatedKeyMessage()), middle, 19, 0xFF9AA6BA);
        }
    }

    private void extractSoles(GuiGraphicsExtractor graphics, ItemStack boots) {
        int scale = scale();
        int left = left();
        int top = top();
        int size = SIDE * scale;
        graphics.fill(left - 2, top - 2, left + size + 2, top + size + 2, LEATHER_EDGE);
        graphics.fill(left, top, left + size, top + size, LEATHER);

        long now = Util.getMillis();
        Map<BlockPos, InkFaceGrid> grids = SoleInk.under(boots).grids();
        this.guesses.entrySet().removeIf(entry -> entry.getValue().until() < now || !this.pending.contains(entry.getKey())
                && grids.get(cell(entry.getKey())).pixelAt(entry.getKey() % SIDE % RESOLUTION, entry.getKey() / SIDE % RESOLUTION) == entry.getValue().ink());
        for (Map.Entry<Integer, Guess> entry : this.guesses.entrySet()) {
            grids.get(cell(entry.getKey())).setPixel(entry.getKey() % SIDE % RESOLUTION, entry.getKey() / SIDE % RESOLUTION, entry.getValue().ink());
        }
        grids.forEach((pos, grid) -> {
            int x = left + pos.getX() * RESOLUTION * scale;
            int y = top + pos.getZ() * RESOLUTION * scale;
            for (InkFaceGrid.InkRun run : grid.mergeRuns()) {
                graphics.fill(x + run.u0() * scale, y + run.v0() * scale, x + run.u1() * scale, y + run.v1() * scale,
                        run.ink().renderArgb(true));
            }
        });
        // Where one foot ends and the other begins
        graphics.fill(left + size / 2, top - 2, left + size / 2 + 1, top + size + 2, 0xA06B4A2B);
    }

    private void extractList(GuiGraphicsExtractor graphics, int mx, int my) {
        int x = listX();
        int bottom = this.height - BOTTOM;
        graphics.fill(x, TOP - 2, x + LIST_W, bottom, 0xF0F0E4C6);
        graphics.outline(x, TOP - 2, LIST_W, bottom - TOP + 2, 0xFFB8963A);
        List<SymbolCatalog.Entry> entries = entries();
        SymbolCatalog.Entry hovered = this.dragging ? this.pressed : entryAt(mx, my);
        int first = page * pageSize();
        for (int i = first; i < Math.min(entries.size(), first + pageSize()); i++) {
            int cellX = x + 6 + (i - first) % COLUMNS * CELL;
            int cellY = TOP + 2 + (i - first) / COLUMNS * CELL;
            if (entries.get(i) == hovered) {
                graphics.fill(cellX, cellY, cellX + CELL - 1, cellY + CELL - 1, 0x38805A20);
            }
            SymbolIcon.draw(graphics, icon(entries.get(i)), cellX, cellY, CELL - 1, INK_BROWN);
        }
        String count = (page + 1) + " / " + pages();
        graphics.text(this.font, count, x + (LIST_W - this.font.width(count)) / 2, bottom - 13, INK_BROWN, false);
        Component name = hovered == null ? Component.translatable("screen.witch_atelier.soles.drag") : hovered == CIRCLE
                ? Component.translatable("screen.witch_atelier.codex.circle") : Component.literal(hovered.displayName());
        graphics.textWithWordWrap(this.font, name, x + 2, bottom + 4, LIST_W - 4, 0xFFF3ECD8, false);
    }

    private static SymbolShapes.Pixels icon(SymbolCatalog.Entry entry) {
        return entry == CIRCLE ? CIRCLE_ICON : SymbolShapes.versions(entry.id()).getFirst();
    }

    private MasteryProgress progress() {
        return this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY).progress();
    }

    // ------------------------------------------------------------------ dragged symbols

    private List<SymbolTrace.Pixel> path() {
        return this.pressed == CIRCLE ? SymbolTrace.of(SymbolTrace.CIRCLE, radius, 0) : SymbolTrace.chosen(this.pressed.id(), version, angle);
    }

    private int drawn(int total) {
        return this.pressed == CIRCLE ? total : progress().tracedPixels(this.pressed.id(), total);
    }

    /** Where the middle of the dragged symbol goes. A large circle only fits around the middle of the soles. */
    private int[] origin(double x, double y) {
        int u = uAt(x);
        int v = vAt(y);
        if (this.pressed == CIRCLE && isInside(u, v)) {
            u = Math.clamp(u, radius, SIDE - 1 - radius);
            v = Math.clamp(v, radius, SIDE - 1 - radius);
        }
        return new int[]{u, v};
    }

    private void extractDragged(GuiGraphicsExtractor graphics, int mx, int my) {
        int[] origin = origin(mx, my);
        List<SymbolTrace.Pixel> path = path();
        int drawn = drawn(path.size());
        int scale = scale();
        if (isInside(origin[0], origin[1])) {
            for (int i = 0; i < path.size(); i++) {
                int u = origin[0] + path.get(i).u();
                int v = origin[1] + path.get(i).v();
                if (isInside(u, v)) {
                    int x = left() + u * scale;
                    int y = top() + v * scale;
                    graphics.fill(x, y, x + scale, y + scale, i < drawn ? 0xB02A6FDB : 0x50A03030);
                }
            }
        } else {
            SymbolIcon.draw(graphics, icon(this.pressed), mx - CELL / 2, my - CELL / 2, CELL, 0xFFF3ECD8);
        }
        Component status = this.pressed == CIRCLE
                ? Component.translatable("screen.witch_atelier.soles.radius", radius)
                : drawn == 0 ? Component.translatable("screen.witch_atelier.trace.unknown")
                : Component.translatable("screen.witch_atelier.soles.symbol", "\u00D7" + SymbolShapes.SCALES.get(version), turnParts,
                        String.format(Locale.ROOT, "%.0f", Turn.degrees(angle)));
        graphics.centeredText(this.font, status, left() + SIDE * scale / 2, 19, drawn == 0 ? 0xFFFF8A7A : 0xFFE8F1FF);
    }

    private void drop(double x, double y) {
        int[] origin = origin(x, y);
        if (isInside(origin[0], origin[1]) && drawn(path().size()) > 0) {
            flush();
            boolean circle = this.pressed == CIRCLE;
            ClientPacketDistributor.sendToServer(new InkNetwork.TraceSymbolPayload(SoleInk.ANCHOR, Direction.UP, this.pressed.id(),
                    circle ? radius : version, circle ? 0 : angle, origin[0], origin[1]));
        }
        stopDragging();
    }

    private void stopDragging() {
        this.pressed = null;
        this.dragging = false;
    }

    // ------------------------------------------------------------------ strokes

    private static BlockPos cell(int pixel) {
        return SoleInk.ANCHOR.offset(pixel % SIDE / RESOLUTION, 0, pixel / SIDE / RESOLUTION);
    }

    private void strokeTo(double x, double y) {
        int u = uAt(x);
        int v = vAt(y);
        int steps = Math.max(1, Math.max(Math.abs(u - this.lastU), Math.abs(v - this.lastV)));
        for (int i = 0; i <= steps; i++) {
            paint(Math.round(this.lastU + (u - this.lastU) * (float) i / steps), Math.round(this.lastV + (v - this.lastV) * (float) i / steps));
        }
        this.lastU = u;
        this.lastV = v;
    }

    private void paint(int u, int v) {
        InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
        if (!isInside(u, v) || !this.strokeErases && !supply.hasInk()) {
            return;
        }
        int pixel = v * SIDE + u;
        this.pending.add(pixel);
        this.guesses.put(pixel, new Guess(this.strokeErases ? InkType.EMPTY : supply.inkType(), Util.getMillis() + TRUST));
        if (this.pending.size() >= PIXELS_PER_PACKET) {
            flush();
        }
    }

    private void flush() {
        Map<BlockPos, List<Integer>> cells = new HashMap<>();
        for (int pixel : this.pending) {
            cells.computeIfAbsent(cell(pixel), k -> new ArrayList<>()).add(InkFaceGrid.index(pixel % SIDE % RESOLUTION, pixel / SIDE % RESOLUTION));
        }
        cells.forEach((pos, pixels) -> ClientPacketDistributor.sendToServer(new InkNetwork.InkStrokePayload(pos, Direction.UP,
                pixels.stream().mapToInt(Integer::intValue).toArray(), this.strokeErases, 100)));
        this.pending.clear();
    }

    private void clearSoles() {
        this.pending.clear();
        this.guesses.clear();
        for (int cell = 0; cell < SoleInk.CELLS * SoleInk.CELLS; cell++) {
            ClientPacketDistributor.sendToServer(new InkNetwork.ClearFaceInkPayload(
                    SoleInk.ANCHOR.offset(cell % SoleInk.CELLS, 0, cell / SoleInk.CELLS), Direction.UP));
        }
    }

    // ------------------------------------------------------------------ input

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
        if (!event.isLeftMouse()) {
            return false;
        }
        SymbolCatalog.Entry entry = entryAt(event.x(), event.y());
        if (entry != null) {
            this.pressed = entry;
            this.pressX = event.x();
            this.pressY = event.y();
            return true;
        }
        if (isInside(uAt(event.x()), vAt(event.y()))) {
            flush();
            this.stroking = true;
            this.strokeErases = this.erasing || event.hasShiftDown();
            this.lastU = uAt(event.x());
            this.lastV = vAt(event.y());
            strokeTo(event.x(), event.y());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.pressed != null) {
            this.dragging |= Math.hypot(event.x() - this.pressX, event.y() - this.pressY) >= DRAG_THRESHOLD;
            return true;
        }
        if (this.stroking) {
            strokeTo(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.pressed != null && event.isLeftMouse()) {
            if (this.dragging) {
                drop(event.x(), event.y());
            } else {
                stopDragging();
            }
            return true;
        }
        if (this.stroking && event.isLeftMouse()) {
            this.stroking = false;
            flush();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double amount = scrollY != 0.0 ? scrollY : scrollX;
        if (!this.dragging) {
            turnPage(-step("page", amount, STEP_SPACING));
        } else if (this.pressed == CIRCLE) {
            radius = Math.clamp(radius + step("radius", amount, RADIUS_SPACING), SymbolTrace.MIN_RADIUS, LARGEST_RADIUS);
        } else if (this.minecraft.hasShiftDown()) {
            turnParts = Math.clamp(turnParts + step("parts", amount, STEP_SPACING), Turn.MIN_PARTS, Turn.MAX_PARTS);
            angle = Turn.snap(angle, turnParts);
        } else if (this.minecraft.hasControlDown()) {
            angle = Turn.wrap(angle - Turn.of(step("turn", amount, STEP_SPACING), turnParts));
        } else {
            // There is nothing to zoom on: the plain wheel sets the size, as Alt does in Focus Mode
            version = Math.floorMod(version + step("size", amount, STEP_SPACING), SymbolShapes.SCALES.size());
        }
        return true;
    }

    private int step(String target, double amount, long spacing) {
        return this.wheel.move(target, amount, spacing, Util.getMillis());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE && this.dragging) {
            stopDragging();
            return true;
        }
        if (event.key() == InputConstants.KEY_E || event.key() == InputConstants.KEY_X) {
            toggleEraser();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        flush();
        super.onClose();
    }
}
