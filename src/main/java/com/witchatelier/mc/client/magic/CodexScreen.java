package com.witchatelier.mc.client.magic;

import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

public final class CodexScreen extends Screen {
    private static final int BOOK_W = 304;
    private static final int BOOK_H = 208;
    private static final int PAGE_W = 152;
    private static final int MARGIN = 10;
    private static final int TEXT_W = 132;
    private static final int CELL = 22;
    private static final int COLUMNS = 6;
    private static final int ROWS = 6;
    private static final int LIST_Y = 24;
    private static final int DRAWING = 48;
    private static final int DRAWING_VERSION = 1;
    private static final long PAGE_SPACING = 180L;
    private static final int COVER = -11915750;
    private static final int PAPER = -990010;
    private static final int GOLD = -4680134;
    private static final int INK = -12965352;
    private static final int FADED_INK = -7706070;
    private static final int MASTERED_INK = -5737464;
    private static String selectedId = "";
    private static int page = 0;
    private final WheelSteps wheel = new WheelSteps();
    private PageButton previousButton;
    private PageButton nextButton;

    private CodexScreen() {
        super(Component.translatable("item.witch_atelier.codex"));
    }

    public static void open() {
        Minecraft.getInstance().gui.setScreen(new CodexScreen());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        int buttonY = this.top() + 208 - 21;
        this.previousButton = this.addRenderableWidget(new PageButton(this.left() + 10, buttonY, false, button -> this.turnPage(-1), true));
        this.nextButton = this.addRenderableWidget(new PageButton(this.left() + 152 - 10 - 23, buttonY, true, button -> this.turnPage(1), true));
        this.turnPage(0);
    }

    private int left() {
        return (this.width - 304) / 2;
    }

    private int top() {
        return (this.height - 208) / 2;
    }

    private static List<SymbolCatalog.Entry> symbols() {
        return FocusModeController.knownSymbols();
    }

    private static int pageCount() {
        return Math.max(1, Math.ceilDiv(symbols().size(), 36));
    }

    private boolean turnPage(int step) {
        int before = page;
        page = Math.clamp(page + step, 0, pageCount() - 1);
        this.previousButton.setVisible(page > 0);
        this.nextButton.setVisible(page < pageCount() - 1);
        return page != before;
    }

    private static SymbolCatalog.Entry selected() {
        List<SymbolCatalog.Entry> symbols = symbols();
        return symbols.stream().filter(entry -> entry.id().equals(selectedId)).findFirst().orElse(symbols.isEmpty() ? null : symbols.getFirst());
    }

    private void select(SymbolCatalog.Entry entry) {
        if (entry != selected()) {
            this.playPageSound();
        }

        selectedId = entry.id();
    }

    private void step(int step) {
        List<SymbolCatalog.Entry> symbols = symbols();
        int index = symbols.indexOf(selected()) + step;
        if (index >= 0 && index < symbols.size()) {
            this.select(symbols.get(index));
            page = index / 36;
            this.turnPage(0);
        }
    }

    private void playPageSound() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN));
    }

    private SymbolCatalog.Entry symbolAt(double mx, double my) {
        int column = Math.floorDiv((int)mx - this.left() - 10, 22);
        int row = Math.floorDiv((int)my - this.top() - 24, 22);
        if (column >= 0 && column < 6 && row >= 0 && row < 6) {
            List<SymbolCatalog.Entry> symbols = symbols();
            int index = (page * 6 + row) * 6 + column;
            return index < symbols.size() ? symbols.get(index) : null;
        } else {
            return null;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        SymbolCatalog.Entry entry = event.isLeftMouse() ? this.symbolAt(event.x(), event.y()) : null;
        if (entry != null) {
            this.select(entry);
            return true;
        } else {
            return super.mouseClicked(event, doubleClick);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = this.wheel.move("page", scrollY, 180L, Util.getMillis());
        if (step != 0 && this.turnPage(-step)) {
            this.playPageSound();
        }

        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case 79:
                this.step(1);
                break;
            case 80:
                this.step(-1);
                break;
            case 81:
                this.step(6);
                break;
            case 82:
                this.step(-6);
                break;
            default:
                if (this.minecraft.options.keyInventory.matches(event)) {
                    this.onClose();
                    return true;
                }

                return super.keyPressed(event);
        }

        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = this.left();
        int y = this.top();
        graphics.fill(x - 5, y - 5, x + 304 + 5, y + 208 + 5, -11915750);
        graphics.outline(x - 5, y - 5, 314, 218, -4680134);
        graphics.fill(x, y, x + 304, y + 208, -990010);
        int middle = x + 152;

        for (int i = 0; i < 8; i++) {
            int shade = 64 - i * 7 << 24 | 5913114;
            graphics.fill(middle - i - 1, y, middle - i, y + 208, shade);
            graphics.fill(middle + i, y, middle + i + 1, y + 208, shade);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (this.minecraft.player != null) {
            MasteryProgress progress = ((PlayerMasteryData)this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY)).progress();
            this.extractList(graphics, progress);
            SymbolCatalog.Entry selected = selected();
            if (selected != null) {
                this.extractExplanation(graphics, selected, progress);
            }

            super.extractRenderState(graphics);
        }
    }

    private void extractList(GuiGraphicsExtractor graphics, MasteryProgress progress) {
        int x = this.left() + 10;
        int y = this.top();
        List<SymbolCatalog.Entry> symbols = symbols();
        graphics.text(this.font, Component.translatable("screen.witch_atelier.codex.title", symbols.size(), SymbolCatalog.size()), x, y + 10, -12965352, false);
        SymbolCatalog.Entry selected = selected();
        SymbolCatalog.Entry hovered = this.symbolAt(graphics.mouseX(), graphics.mouseY());
        int first = page * 6 * 6;

        for (int i = first; i < Math.min(symbols.size(), first + 36); i++) {
            SymbolCatalog.Entry entry = symbols.get(i);
            int cellX = x + (i - first) % 6 * 22;
            int cellY = y + 24 + (i - first) / 6 * 22;
            if (entry == selected) {
                graphics.fill(cellX, cellY, cellX + 22 - 1, cellY + 22 - 1, 1893312302);
            } else if (entry == hovered) {
                graphics.fill(cellX, cellY, cellX + 22 - 1, cellY + 22 - 1, 947935776);
            }

            SymbolIcon.draw(
                graphics, SymbolShapes.versions(entry.id()).getFirst(), cellX + 1, cellY + 1, 19, progress.isMastered(entry.id()) ? -5737464 : -12965352
            );
        }

        if (hovered != null) {
            graphics.setTooltipForNextFrame(Component.literal(hovered.displayName()), graphics.mouseX(), graphics.mouseY());
        }

        int missing = SymbolCatalog.size() - symbols.size();
        if (missing > 0) {
            graphics.textWithWordWrap(
                this.font, Component.translatable("screen.witch_atelier.codex.missing", missing), x, y + 24 + 132 + 5, 132, -7706070, false
            );
        }

        String number = page + 1 + " / " + pageCount();
        graphics.text(this.font, number, this.left() + (152 - this.font.width(number)) / 2, y + 208 - 17, -12965352, false);
    }

    private void extractExplanation(GuiGraphicsExtractor graphics, SymbolCatalog.Entry entry, MasteryProgress progress) {
        int x = this.left() + 152 + 10;
        int y = this.top() + 10;
        graphics.outline(x, y, 52, 52, -4680134);
        SymbolIcon.draw(graphics, SymbolShapes.versions(entry.id()).get(1), x + 2, y + 2, 48, -12965352);
        int sideX = x + 48 + 10;
        int sideW = 74;
        int sideY = graphics.textWithWordWrap(this.font, Component.literal(entry.displayName()), sideX, y, sideW, -12965352, false) + 3;
        graphics.textWithWordWrap(
            this.font,
            Component.translatable("screen.witch_atelier.codex.stage", progress.getStage(entry.id()), MasteryProgress.MAX_STAGE),
            sideX,
            sideY,
            sideW,
            -7706070,
            false
        );
        int textY = y + 48 + 9;
        textY = graphics.textWithWordWrap(
                this.font,
                Component.translatable("codex.witch_atelier.category." + entry.category().name().toLowerCase(Locale.ROOT)),
                x,
                textY,
                132,
                -7706070,
                false
            )
            + 3;
        textY = graphics.textWithWordWrap(this.font, Component.translatable("codex.witch_atelier.symbol." + entry.id()), x, textY, 132, -12965352, false) + 4;
        String effect = "codex.witch_atelier.effect." + entry.id();
        boolean works = Language.getInstance().has(effect);
        graphics.fill(x, textY, x + 132, textY + 1, -4680134);
        graphics.textWithWordWrap(
            this.font, Component.translatable(works ? effect : "codex.witch_atelier.no_effect"), x, textY + 5, 132, works ? -12965352 : -7706070, false
        );
    }
}
