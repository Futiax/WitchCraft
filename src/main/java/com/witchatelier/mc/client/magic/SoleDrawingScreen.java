package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.core.magic.InkFaceGrid.InkRun;
import com.witchatelier.core.magic.SymbolCatalog.Category;
import com.witchatelier.core.magic.SymbolCatalog.Entry;
import com.witchatelier.core.magic.SymbolShapes.Pixels;
import com.witchatelier.core.magic.SymbolTrace.Pixel;
import com.witchatelier.mc.client.FeetClientEvents;
import com.witchatelier.mc.magic.InkInventoryHelper;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.magic.SoleInk;
import com.witchatelier.mc.magic.InkInventoryHelper.InkSupply;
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
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class SoleDrawingScreen extends Screen {
    private static final int RESOLUTION = 32;
    private static final int SIDE = 96;
    private static final Entry CIRCLE = new Entry("circle", "", Category.SIGN_UNCLASSIFIED, false);
    private static final Pixels CIRCLE_ICON = circleIcon(10);
    private static final int LARGEST_RADIUS = 47;
    private static final int INK_BROWN = -12965352;
    private static final int LEATHER = -2508406;
    private static final int LEATHER_EDGE = -9745877;
    private static final int LIST_W = 122;
    private static final int CELL = 22;
    private static final int COLUMNS = 5;
    private static final int TOP = 34;
    private static final int BOTTOM = 46;
    private static final double DRAG_THRESHOLD = 4.0;
    private static final long STEP_SPACING = 180L;
    private static final long RADIUS_SPACING = 30L;
    private static final long TRUST = 1500L;
    private static final int PIXELS_PER_PACKET = 256;
    private static int page = 0;
    private static int version = 0;
    private static int angle = 0;
    private static int turnParts = 4;
    private static int radius = 47;
    private final WheelSteps wheel = new WheelSteps();
    private final Map<Integer, SoleDrawingScreen.Guess> guesses = new HashMap<>();
    private final Set<Integer> pending = new LinkedHashSet<>();
    private boolean erasing = false;
    private boolean stroking = false;
    private boolean strokeErases = false;
    private int lastU;
    private int lastV;
    private Entry pressed = null;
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

    private int scale() {
        return Math.max(1, Math.min((this.height - 34 - 46) / 96, (this.width - 122 - 24) / 96));
    }

    private int left() {
        return (this.width - 122 - 8 - 96 * this.scale()) / 2;
    }

    private int top() {
        return 34 + (this.height - 34 - 46 - 96 * this.scale()) / 2;
    }

    private int listX() {
        return this.width - 122 - 4;
    }

    private int pageSize() {
        return 5 * Math.max(1, (this.height - 46 - 34 - 20) / 22);
    }

    private int pages() {
        return Math.max(1, Math.ceilDiv(entries().size(), this.pageSize()));
    }

    private int uAt(double x) {
        return Math.floorDiv((int)Math.floor(x) - this.left(), this.scale());
    }

    private int vAt(double y) {
        return Math.floorDiv((int)Math.floor(y) - this.top(), this.scale());
    }

    private static boolean isInside(int u, int v) {
        return u >= 0 && u < 96 && v >= 0 && v < 96;
    }

    @Override
    protected void init() {
        int middle = this.left() + 96 * this.scale() / 2;
        int y = this.height - 24;
        this.modeButton = this.addRenderableWidget(Button.builder(this.modeLabel(), button -> this.toggleEraser()).bounds(middle - 98, y, 64, 20).build());
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.witch_atelier.focus_mode.clear"), button -> this.clearSoles()).bounds(middle - 32, y, 64, 20).build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("screen.witch_atelier.focus_mode.exit"), button -> this.onClose()).bounds(middle + 34, y, 64, 20).build()
        );
        page = Math.clamp(page, 0, this.pages() - 1);
        this.addRenderableWidget(
            Button.builder(Component.literal("<"), button -> this.turnPage(-1)).bounds(this.listX() + 5, this.height - 46 - 15, 16, 12).build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal(">"), button -> this.turnPage(1)).bounds(this.listX() + 122 - 21, this.height - 46 - 15, 16, 12).build()
        );
    }

    private Component modeLabel() {
        return Component.translatable("screen.witch_atelier.focus_mode." + (this.erasing ? "eraser" : "brush"));
    }

    private void toggleEraser() {
        this.erasing = !this.erasing;
        this.modeButton.setMessage(this.modeLabel());
    }

    private void turnPage(int step) {
        page = Math.clamp(page + step, 0, this.pages() - 1);
    }

    private static Pixels circleIcon(int radius) {
        int size = 2 * radius + 1;
        BitSet ink = new BitSet(size * size);

        for (Pixel pixel : SymbolTrace.of("circle", radius, 0)) {
            ink.set((pixel.v() + radius) * size + pixel.u() + radius);
        }

        return new Pixels(size, size, ink);
    }

    private static List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        entries.add(CIRCLE);
        entries.addAll(FocusModeController.knownSymbols());
        return entries;
    }

    private Entry entryAt(double x, double y) {
        int column = Math.floorDiv((int)x - this.listX() - 6, 22);
        int row = Math.floorDiv((int)y - 34 - 2, 22);
        int slot = row * 5 + column;
        if (column >= 0 && column < 5 && row >= 0 && slot < this.pageSize()) {
            List<Entry> entries = entries();
            int index = page * this.pageSize() + slot;
            return index < entries.size() ? entries.get(index) : null;
        } else {
            return null;
        }
    }

    @Override
    public void tick() {
        ItemStack boots = this.minecraft.player == null ? null : SoleInk.drawnBy(this.minecraft.player);
        if (boots != null && this.minecraft.player.isAlive()) {
            this.flush();
        } else {
            this.onClose();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        ItemStack boots = this.minecraft.player == null ? null : SoleInk.drawnBy(this.minecraft.player);
        if (boots != null) {
            int mx = graphics.mouseX();
            int my = graphics.mouseY();
            this.extractSoles(graphics, boots);
            this.extractList(graphics, mx, my);
            InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
            Component ink = supply.hasInk()
                ? Component.translatable(
                    "item.witch_atelier.magic_pen.tooltip.ink",
                    Component.translatable("item.witch_atelier." + supply.inkType().itemPath()),
                    supply.infinite() ? "∞" : Integer.toString(supply.remainingInk())
                )
                : Component.translatable("hud.witch_atelier.no_ink");
            int middle = this.left() + 96 * this.scale() / 2;
            int[] origin = this.dragging ? this.origin(mx, my) : null;
            if (origin != null && isInside(origin[0], origin[1])) {
                graphics.centeredText(
                    this.font, Component.translatable("screen.witch_atelier.trace.offset", origin[0] - 48, origin[1] - 48), middle, 6, -791336
                );
            } else {
                graphics.centeredText(
                    this.font, Component.empty().append(boots.getHoverName()).append("  •  ").append(ink), middle, 6, supply.hasInk() ? -791336 : -38037
                );
            }

            super.extractRenderState(graphics);
            if (this.dragging) {
                this.extractDragged(graphics, mx, my);
            } else {
                graphics.centeredText(
                    this.font,
                    Component.translatable("screen.witch_atelier.soles.help", FeetClientEvents.JOIN_FEET.getTranslatedKeyMessage()),
                    middle,
                    19,
                    -6641990
                );
            }
        }
    }

    private void extractSoles(GuiGraphicsExtractor graphics, ItemStack boots) {
        int scale = this.scale();
        int left = this.left();
        int top = this.top();
        int size = 96 * scale;
        graphics.fill(left - 2, top - 2, left + size + 2, top + size + 2, -9745877);
        graphics.fill(left, top, left + size, top + size, -2508406);
        long now = Util.getMillis();
        Map<BlockPos, InkFaceGrid> grids = SoleInk.under(boots).grids();
        this.guesses
            .entrySet()
            .removeIf(
                entryx -> ((SoleDrawingScreen.Guess)entryx.getValue()).until() < now
                    || !this.pending.contains(entryx.getKey())
                        && grids.get(cell((Integer)entryx.getKey())).pixelAt((Integer)entryx.getKey() % 96 % 32, (Integer)entryx.getKey() / 96 % 32)
                            == ((SoleDrawingScreen.Guess)entryx.getValue()).ink()
            );

        for (java.util.Map.Entry<Integer, SoleDrawingScreen.Guess> entry : this.guesses.entrySet()) {
            grids.get(cell(entry.getKey())).setPixel(entry.getKey() % 96 % 32, entry.getKey() / 96 % 32, entry.getValue().ink());
        }

        grids.forEach(
            (pos, grid) -> {
                int x = left + pos.getX() * 32 * scale;
                int y = top + pos.getZ() * 32 * scale;

                for (InkRun run : grid.mergeRuns()) {
                    graphics.fill(
                        x + run.u0() * scale, y + run.v0() * scale, x + run.u1() * scale, y + run.v1() * scale, run.ink().renderArgb(true, run.wear() / 15.0)
                    );
                }
            }
        );
        graphics.fill(left + size / 2, top - 2, left + size / 2 + 1, top + size + 2, -1603581397);
    }

    private void extractList(GuiGraphicsExtractor graphics, int mx, int my) {
        int x = this.listX();
        int bottom = this.height - 46;
        graphics.fill(x, 32, x + 122, bottom, -252648250);
        graphics.outline(x, 32, 122, bottom - 34 + 2, -4680134);
        List<Entry> entries = entries();
        Entry hovered = this.dragging ? this.pressed : this.entryAt(mx, my);
        int first = page * this.pageSize();

        for (int i = first; i < Math.min(entries.size(), first + this.pageSize()); i++) {
            int cellX = x + 6 + (i - first) % 5 * 22;
            int cellY = 36 + (i - first) / 5 * 22;
            if (entries.get(i) == hovered) {
                graphics.fill(cellX, cellY, cellX + 22 - 1, cellY + 22 - 1, 947935776);
            }

            SymbolIcon.draw(graphics, icon(entries.get(i)), cellX, cellY, 21, -12965352);
        }

        String count = page + 1 + " / " + this.pages();
        graphics.text(this.font, count, x + (122 - this.font.width(count)) / 2, bottom - 13, -12965352, false);
        Component name = hovered == null
            ? Component.translatable("screen.witch_atelier.soles.drag")
            : (hovered == CIRCLE ? Component.translatable("screen.witch_atelier.codex.circle") : Component.literal(hovered.displayName()));
        graphics.textWithWordWrap(this.font, name, x + 2, bottom + 4, 118, -791336, false);
    }

    private static Pixels icon(Entry entry) {
        return entry == CIRCLE ? CIRCLE_ICON : SymbolShapes.versions(entry.id()).getFirst();
    }

    private MasteryProgress progress() {
        return ((PlayerMasteryData)this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY)).progress();
    }

    private List<Pixel> path() {
        return this.pressed == CIRCLE ? SymbolTrace.of("circle", radius, 0) : SymbolTrace.at(this.pressed.id(), version, angle);
    }

    private int drawn(int total) {
        return this.pressed == CIRCLE ? total : this.progress().tracedPixels(this.pressed.id(), total);
    }

    private int[] origin(double x, double y) {
        int u = this.uAt(x);
        int v = this.vAt(y);
        if (this.pressed == CIRCLE && isInside(u, v)) {
            u = Math.clamp(u, radius, 95 - radius);
            v = Math.clamp(v, radius, 95 - radius);
        }

        return new int[]{u, v};
    }

    private void extractDragged(GuiGraphicsExtractor graphics, int mx, int my) {
        int[] origin = this.origin(mx, my);
        List<Pixel> path = this.path();
        int drawn = this.drawn(path.size());
        int scale = this.scale();
        if (isInside(origin[0], origin[1])) {
            for (int i = 0; i < path.size(); i++) {
                int u = origin[0] + path.get(i).u();
                int v = origin[1] + path.get(i).v();
                if (isInside(u, v)) {
                    int x = this.left() + u * scale;
                    int y = this.top() + v * scale;
                    graphics.fill(x, y, x + scale, y + scale, i < drawn ? -1339396133 : 1352675376);
                }
            }
        } else {
            SymbolIcon.draw(graphics, icon(this.pressed), mx - 11, my - 11, 22, -791336);
        }

        Component status = this.pressed == CIRCLE
            ? Component.translatable("screen.witch_atelier.soles.radius", radius)
            : (
                drawn == 0
                    ? Component.translatable("screen.witch_atelier.trace.unknown")
                    : Component.translatable(
                        "screen.witch_atelier.soles.symbol",
                        "×" + SymbolShapes.SCALES.get(version),
                        turnParts,
                        String.format(Locale.ROOT, "%.0f", Turn.degrees(angle))
                    )
            );
        graphics.centeredText(this.font, status, this.left() + 96 * scale / 2, 19, drawn == 0 ? -30086 : -1510913);
    }

    private void drop(double x, double y) {
        int[] origin = this.origin(x, y);
        if (isInside(origin[0], origin[1]) && this.drawn(this.path().size()) > 0) {
            this.flush();
            boolean circle = this.pressed == CIRCLE;
            ClientPacketDistributor.sendToServer(
                new InkNetwork.TraceSymbolPayload(
                    SoleInk.ANCHOR, Direction.UP, this.pressed.id(), circle ? radius : version, circle ? 0 : angle, origin[0], origin[1]
                ),
                new CustomPacketPayload[0]
            );
        }

        this.stopDragging();
    }

    private void stopDragging() {
        this.pressed = null;
        this.dragging = false;
    }

    private static BlockPos cell(int pixel) {
        return SoleInk.ANCHOR.offset(pixel % 96 / 32, 0, pixel / 96 / 32);
    }

    private void strokeTo(double x, double y) {
        int u = this.uAt(x);
        int v = this.vAt(y);
        int steps = Math.max(1, Math.max(Math.abs(u - this.lastU), Math.abs(v - this.lastV)));

        for (int i = 0; i <= steps; i++) {
            this.paint(Math.round(this.lastU + (float)(u - this.lastU) * i / steps), Math.round(this.lastV + (float)(v - this.lastV) * i / steps));
        }

        this.lastU = u;
        this.lastV = v;
    }

    private void paint(int u, int v) {
        InkSupply supply = InkInventoryHelper.findActiveInk(this.minecraft.player);
        if (isInside(u, v) && (this.strokeErases || supply.hasInk())) {
            int pixel = v * 96 + u;
            this.pending.add(pixel);
            this.guesses.put(pixel, new SoleDrawingScreen.Guess(this.strokeErases ? InkType.EMPTY : supply.inkType(), Util.getMillis() + 1500L));
            if (this.pending.size() >= 256) {
                this.flush();
            }
        }
    }

    private void flush() {
        Map<BlockPos, List<Integer>> cells = new HashMap<>();

        for (int pixel : this.pending) {
            cells.computeIfAbsent(cell(pixel), k -> new ArrayList<>()).add(InkFaceGrid.index(pixel % 96 % 32, pixel / 96 % 32));
        }

        cells.forEach(
            (pos, pixels) -> ClientPacketDistributor.sendToServer(
                new InkNetwork.InkStrokePayload(pos, Direction.UP, pixels.stream().mapToInt(Integer::intValue).toArray(), this.strokeErases, 100),
                new CustomPacketPayload[0]
            )
        );
        this.pending.clear();
    }

    private void clearSoles() {
        this.pending.clear();
        this.guesses.clear();

        for (int cell = 0; cell < 9; cell++) {
            ClientPacketDistributor.sendToServer(
                new InkNetwork.ClearFaceInkPayload(SoleInk.ANCHOR.offset(cell % 3, 0, cell / 3), Direction.UP), new CustomPacketPayload[0]
            );
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.dragging) {
            if (event.isRightMouse()) {
                this.stopDragging();
            }

            return true;
        } else {
            if (super.mouseClicked(event, doubleClick)) {
                return true;
            }

            if (!event.isLeftMouse()) {
                return false;
            }

            Entry entry = this.entryAt(event.x(), event.y());
            if (entry != null) {
                this.pressed = entry;
                this.pressX = event.x();
                this.pressY = event.y();
                return true;
            }

            if (!isInside(this.uAt(event.x()), this.vAt(event.y()))) {
                return false;
            }

            this.flush();
            this.stroking = true;
            this.strokeErases = this.erasing || event.hasShiftDown();
            this.lastU = this.uAt(event.x());
            this.lastV = this.vAt(event.y());
            this.strokeTo(event.x(), event.y());
            return true;
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.pressed != null) {
            this.dragging = this.dragging | Math.hypot(event.x() - this.pressX, event.y() - this.pressY) >= 4.0;
            return true;
        } else if (this.stroking) {
            this.strokeTo(event.x(), event.y());
            return true;
        } else {
            return super.mouseDragged(event, dx, dy);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.pressed != null && event.isLeftMouse()) {
            if (this.dragging) {
                this.drop(event.x(), event.y());
            } else {
                this.stopDragging();
            }

            return true;
        } else if (this.stroking && event.isLeftMouse()) {
            this.stroking = false;
            this.flush();
            return true;
        } else {
            return super.mouseReleased(event);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double amount = scrollY != 0.0 ? scrollY : scrollX;
        if (!this.dragging) {
            this.turnPage(-this.step("page", amount, 180L));
        } else if (this.pressed == CIRCLE) {
            radius = Math.clamp(radius + this.step("radius", amount, 30L), 8, 47);
        } else if (this.minecraft.hasShiftDown()) {
            turnParts = Math.clamp(turnParts + this.step("parts", amount, 180L), 3, 12);
            angle = Turn.snap(angle, turnParts);
        } else if (this.minecraft.hasControlDown()) {
            angle = Turn.wrap(angle - Turn.of(this.step("turn", amount, 180L), turnParts));
        } else {
            version = Math.floorMod(version + this.step("size", amount, 180L), SymbolShapes.SCALES.size());
        }

        return true;
    }

    private int step(String target, double amount, long spacing) {
        return this.wheel.move(target, amount, spacing, Util.getMillis());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 41 && this.dragging) {
            this.stopDragging();
            return true;
        }

        if (event.key() != 8 && event.key() != 27) {
            return super.keyPressed(event);
        }

        this.toggleEraser();
        return true;
    }

    @Override
    public void onClose() {
        this.flush();
        super.onClose();
    }

    private record Guess(InkType ink, long until) {
    }
}
