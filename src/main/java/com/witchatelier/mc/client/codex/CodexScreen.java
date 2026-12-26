package com.witchatelier.mc.client.codex;

import com.mojang.blaze3d.platform.InputConstants;
import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.spell.SealPattern;
import com.witchatelier.mc.client.FeetClientEvents;
import com.witchatelier.mc.client.magic.FocusModeController;
import com.witchatelier.mc.client.magic.SymbolIcon;
import com.witchatelier.mc.client.magic.WheelSteps;
import com.witchatelier.mc.magic.InkNetwork.SealPagePayload;
import com.witchatelier.mc.magic.OwnSeal;
import com.witchatelier.mc.magic.SealBook;
import com.witchatelier.mc.magic.SealPage;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The codex, open: notes and lessons first, then two pages for each symbol its reader knows. Pages found in the world
 * are read in the same screen, before they join the book.
 */
public final class CodexScreen extends Screen {
    private static final int BOOK_W = 304;
    private static final int BOOK_H = 208;
    private static final int PAGE_W = BOOK_W / 2;
    private static final int MARGIN = 10;
    private static final int TEXT_W = PAGE_W - 2 * MARGIN;
    private static final int LINE = 9;
    /** From the top of the book. */
    private static final int TOP = 10;
    private static final int TITLE_GAP = 6;
    private static final int FOOTER = 191;

    private static final int COVER_W = 5;
    private static final int TAB_W = 26;
    private static final int TAB_H = 10;

    private static final int CONTENTS_Y = 78;
    private static final int CONTENTS_STEP = 16;

    private static final int CELL = 18;
    private static final int COLUMNS = 7;
    private static final int GRID_Y = 26;

    /** Scene of a text page, at its bottom, then its caption. */
    private static final int TEXT_SCENE_Y = 98;
    private static final int TEXT_SCENE_H = 70;
    /** Page of examples: the scene, the choice, the explanation, the figures. */
    private static final int EXAMPLE_SCENE_H = 98;
    private static final int CHOICE_Y = TOP + EXAMPLE_SCENE_H + 4;
    private static final int EXAMPLE_TEXT_Y = CHOICE_Y + 13;
    private static final int FIGURES_Y = 169;

    private static final int RECIPE_STEP = 13;
    private static final int RECIPE_DRAWING = 80;

    private static final int OWN_PICTURE = 110;
    private static final int OWN_NAME_Y = 21;
    private static final int OWN_BUTTONS_Y = 41;

    private static final int DRAWING = 48;
    /** Index in {@link SymbolShapes#SCALES} of the version shown next to the name. */
    private static final int DRAWING_VERSION = 1;
    private static final long PAGE_SPACING = 180;
    private static final int RECENT = 7;

    private static final int COVER = 0xFF4A2E1A;
    private static final int PAPER = 0xFFF0E4C6;
    private static final int GOLD = 0xFFB8963A;
    private static final int INK = 0xFF3A2A18;
    private static final int FADED_INK = 0xFF8A6A2A;
    private static final int MASTERED_INK = 0xFFA87408;
    /** Spells are mostly light: they need a dark background. */
    private static final int NIGHT = 0xFF1D2333;

    /** Where the book was left open. */
    private static String openAt = "contents";
    /** Symbols whose pages were added since the game started and not opened yet, latest first. */
    private static final Set<String> NEW_PAGES = new LinkedHashSet<>();

    /** Each world has a codex of its own. */
    public static void forgetReading() {
        openAt = "contents";
        NEW_PAGES.clear();
    }

    /** The found pages being read, or null for the whole book. */
    private final @Nullable CodexSpread leaf;
    private final boolean alreadyKnown;
    private final WheelSteps wheel = new WheelSteps();
    private List<CodexSpread> spreads = List.of();
    private int current = 0;
    private int example = 0;
    private @Nullable CodexInset inset;
    /** The example the inset was made for. */
    private @Nullable Demonstration exampleShown;
    /** Where the recent pages are listed, under a text of any length. */
    private int recentY = 0;
    private PageButton previousButton;
    private PageButton nextButton;
    private boolean draggingScene = false;
    /** The seals the pages were made for. */
    private List<OwnSeal> ownSeals = List.of();
    private EditBox nameBox;
    private Button copyButton;
    private Button tearButton;

    private CodexScreen(@Nullable CodexSpread leaf, boolean alreadyKnown) {
        super(Component.translatable("item.witch_atelier.codex"));
        this.leaf = leaf;
        this.alreadyKnown = alreadyKnown;
    }

    public static void open() {
        Minecraft.getInstance().gui.setScreen(new CodexScreen(null, true));
    }

    /** Reads the loose pages about a symbol. The codex will then open at them. */
    public static void openPages(String symbolId) {
        SymbolCatalog.find(symbolId).ifPresent(entry -> {
            boolean known = FocusModeController.knownSymbols().contains(entry);
            if (!known) {
                NEW_PAGES.add(symbolId);
            }
            openAt = CodexSpread.symbolKey(symbolId);
            Minecraft.getInstance().gui.setScreen(new CodexScreen(CodexSpread.symbol(entry), known));
        });
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        int buttonY = top() + BOOK_H - 21;
        this.previousButton = this.addRenderableWidget(new PageButton(left() + MARGIN, buttonY, false, button -> turn(-1), true));
        this.nextButton = this.addRenderableWidget(new PageButton(left() + BOOK_W - MARGIN - 23, buttonY, true, button -> turn(1), true));
        this.nameBox = this.addRenderableWidget(new EditBox(this.font, rightPage(), top() + OWN_NAME_Y, TEXT_W, 14, Component.translatable("screen.witch_atelier.codex.seal_name")));
        this.nameBox.setMaxLength(SealPage.MAX_NAME);
        this.copyButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.codex.copy"), button -> send(SealPagePayload.Action.COPY, ""))
                .bounds(rightPage(), top() + OWN_BUTTONS_Y, TEXT_W, 14).build());
        this.tearButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.witch_atelier.codex.tear"), button -> {
            saveName();
            send(SealPagePayload.Action.TEAR, "");
        }).bounds(rightPage(), top() + OWN_BUTTONS_Y + 17, TEXT_W, 14).build());
        makeSpreads();
        show(Math.max(0, indexOf(openAt)));
    }

    private void makeSpreads() {
        this.ownSeals = Objects.requireNonNull(this.minecraft.player).getData(ModAttachments.PLAYER_MASTERY).seals();
        this.spreads = this.leaf != null ? List.of(this.leaf) : CodexSpread.book(FocusModeController.knownSymbols(), this.ownSeals.size());
    }

    // ------------------------------------------------------------------ the reader's own seals

    /** The seal on the open pages, or -1. */
    private int ownIndex() {
        return !this.spreads.isEmpty() && spread().left() instanceof CodexSpread.OwnDrawing drawing && drawing.index() < this.ownSeals.size() ? drawing.index() : -1;
    }

    private void send(SealPagePayload.Action action, String text) {
        // The world may just have been left with the book open
        if (ownIndex() >= 0 && this.minecraft.getConnection() != null) {
            ClientPacketDistributor.sendToServer(new SealPagePayload(action, ownIndex(), text));
        }
    }

    private void saveName() {
        String name = this.nameBox.getValue().strip();
        if (ownIndex() >= 0 && !name.equals(this.ownSeals.get(ownIndex()).page().name())) {
            send(SealPagePayload.Action.RENAME, name);
        }
    }

    private void refreshOwnSeals() {
        if (this.minecraft.player == null) {
            return;
        }
        List<OwnSeal> seals = this.minecraft.player.getData(ModAttachments.PLAYER_MASTERY).seals();
        if (this.leaf != null || seals.equals(this.ownSeals)) {
            return;
        }
        boolean torn = seals.size() < this.ownSeals.size();
        int index = this.current;
        makeSpreads();
        if (torn && index >= startOf(CodexChapter.OWN)) {
            this.current = startOf(CodexChapter.OWN);
            show(this.current);
        } else {
            this.current = Math.min(index, this.spreads.size() - 1);
            this.nextButton.setVisible(this.current < this.spreads.size() - 1);
        }
    }

    private int ownLineAt(double mx, double my) {
        if (!(spread().left() instanceof CodexSpread.OwnList) || mx < left() + MARGIN || mx >= left() + MARGIN + TEXT_W) {
            return -1;
        }
        int line = Math.floorDiv((int) my - top() - GRID_Y, RECIPE_STEP);
        return line < this.ownSeals.size() ? line : -1;
    }

    private int left() {
        return (this.width - BOOK_W) / 2;
    }

    private int top() {
        return (this.height - BOOK_H) / 2;
    }

    private int rightPage() {
        return left() + PAGE_W + MARGIN;
    }

    // ------------------------------------------------------------------ turning pages

    private CodexSpread spread() {
        return this.spreads.get(this.current);
    }

    private int indexOf(String key) {
        for (int i = 0; i < this.spreads.size(); i++) {
            if (this.spreads.get(i).key().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    private void show(int index) {
        if (index != this.current) {
            saveName();
            clearFocus();
            this.example = 0;
        }
        this.current = index;
        this.inset = spread().right() instanceof CodexSpread.Text text && text.scene() != null ? CodexInset.registered(text.scene()) : null;
        int own = ownIndex();
        this.nameBox.setVisible(own >= 0);
        this.nameBox.setFocused(false);
        this.copyButton.setVisible(own >= 0);
        this.tearButton.setVisible(own >= 0);
        if (own >= 0) {
            this.nameBox.setValue(this.ownSeals.get(own).page().name());
            this.nameBox.setHint(this.ownSeals.get(own).page().named("").title());
        }
        this.previousButton.setVisible(index > 0);
        this.nextButton.setVisible(index < this.spreads.size() - 1);
        if (this.leaf == null) {
            openAt = spread().key();
            if (spread().left() instanceof CodexSpread.Symbol symbol) {
                NEW_PAGES.remove(symbol.entry().id());
            }
        }
    }

    /** @return whether there was a page to turn */
    private boolean turn(int step) {
        int index = this.current + step;
        if (index < 0 || index >= this.spreads.size()) {
            return false;
        }
        show(index);
        return true;
    }

    private void goTo(int index) {
        if (index >= 0 && index != this.current) {
            show(index);
            playPageSound();
        }
    }

    private void playPageSound() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN));
    }

    private int startOf(CodexChapter chapter) {
        for (int i = 0; i < this.spreads.size(); i++) {
            if (this.spreads.get(i).chapter() == chapter) {
                return i;
            }
        }
        return -1;
    }

    private List<Demonstration> examples() {
        return spread().right() instanceof CodexSpread.Examples examples ? examples.demonstrations() : List.of();
    }

    private void chooseExample(int step) {
        int count = examples().size();
        if (count > 1) {
            this.example = Math.floorMod(this.example + step, count);
            this.exampleShown = null;
        }
    }

    /** Every example has to be read before any is shown, since they may share the same scale. */
    private @Nullable SealStudy studied() {
        List<Demonstration> examples = examples();
        List<SealStudy> studies = new ArrayList<>();
        for (Demonstration demonstration : examples) {
            SealStudy study = SealStudy.of(demonstration);
            if (study != null) {
                studies.add(study);
            }
        }
        if (studies.size() < examples.size()) {
            return null;
        }
        Demonstration shown = examples.get(this.example);
        if (this.inset == null || this.exampleShown != shown) {
            this.inset = CodexInset.of(shown, studies.get(this.example), studies, this.inset);
            this.exampleShown = shown;
        }
        return studies.get(this.example);
    }

    @Override
    public void removed() {
        saveName();
        super.removed();
    }

    @Override
    public void tick() {
        super.tick();
        refreshOwnSeals();
        if (this.inset != null) {
            this.inset.tick();
        }
    }

    // ------------------------------------------------------------------ input

    private boolean isOverScene(double mx, double my) {
        if (this.inset == null) {
            return false;
        }
        boolean example = !examples().isEmpty();
        int y = top() + (example ? TOP : TEXT_SCENE_Y);
        return mx >= rightPage() && mx < rightPage() + TEXT_W && my >= y && my < y + (example ? EXAMPLE_SCENE_H : TEXT_SCENE_H);
    }

    private int choiceAt(double mx, double my) {
        int y = top() + CHOICE_Y;
        if (examples().size() < 2 || my < y - 2 || my >= y + LINE + 2 || mx < rightPage() || mx >= rightPage() + TEXT_W) {
            return 0;
        }
        return mx < rightPage() + TEXT_W / 2.0 ? -1 : 1;
    }

    private @Nullable CodexChapter tabAt(double mx, double my) {
        if (this.leaf != null || my >= top() - COVER_W || my < top() - COVER_W - TAB_H) {
            return null;
        }
        int index = Math.floorDiv((int) mx - left() - MARGIN, TAB_W + 4);
        boolean between = Math.floorMod((int) mx - left() - MARGIN, TAB_W + 4) >= TAB_W;
        return between || index < 0 || index >= CodexChapter.values().length ? null : CodexChapter.values()[index];
    }

    private @Nullable CodexChapter lineAt(double mx, double my) {
        if (!(spread().left() instanceof CodexSpread.Contents) || mx < left() + MARGIN || mx >= left() + MARGIN + TEXT_W) {
            return null;
        }
        int line = Math.floorDiv((int) my - top() - CONTENTS_Y, CONTENTS_STEP);
        return line < 0 || line >= CodexChapter.values().length - 1 ? null : CodexChapter.values()[line + 1];
    }

    /** The symbol of an index, or a recent one, under the mouse. */
    private SymbolCatalog.@Nullable Entry symbolAt(double mx, double my) {
        List<SymbolCatalog.Entry> symbols;
        int x;
        int y;
        if (spread().left() instanceof CodexSpread.Index index) {
            symbols = symbolsOf(index.chapter());
            x = left() + MARGIN;
            y = top() + GRID_Y;
        } else if (spread().right() instanceof CodexSpread.Progress) {
            symbols = recent();
            x = rightPage();
            y = top() + this.recentY;
        } else if (spread().left() instanceof CodexSpread.RecipeText text) {
            int i = Math.floorDiv((int) my - ingredientsY(text.recipe()), CELL);
            symbols = List.copyOf(text.recipe().symbols().keySet());
            boolean over = mx >= ingredientsX() && mx < ingredientsX() + CELL && i >= 0 && i < symbols.size();
            return over ? symbols.get(i) : null;
        } else {
            return null;
        }
        int column = Math.floorDiv((int) mx - x, CELL);
        int row = Math.floorDiv((int) my - y, CELL);
        int i = row * COLUMNS + column;
        return column < 0 || column >= COLUMNS || row < 0 || i >= symbols.size() ? null : symbols.get(i);
    }

    private int ingredientsX() {
        return left() + MARGIN + RECIPE_DRAWING + 10;
    }

    /** They stand in the middle of the drawing's height. */
    private int ingredientsY(Recipe recipe) {
        return top() + GRID_Y + (RECIPE_DRAWING - recipe.symbols().size() * CELL) / 2;
    }

    private @Nullable Recipe recipeAt(double mx, double my) {
        if (!(spread().left() instanceof CodexSpread.RecipeList) || mx < left() + MARGIN || mx >= left() + MARGIN + TEXT_W) {
            return null;
        }
        int line = Math.floorDiv((int) my - top() - GRID_Y, RECIPE_STEP);
        return line < 0 || line >= Recipe.ALL.size() ? null : Recipe.ALL.get(line);
    }

    private static List<SymbolCatalog.Entry> symbolsOf(CodexChapter chapter) {
        return CodexSpread.of(FocusModeController.knownSymbols(), chapter);
    }

    private static List<SymbolCatalog.Entry> recent() {
        List<SymbolCatalog.Entry> known = FocusModeController.knownSymbols();
        return new ArrayList<>(NEW_PAGES).reversed().stream().map(SymbolCatalog::find).flatMap(Optional::stream).filter(known::contains).limit(RECENT).toList();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) {
            CodexChapter chapter = tabAt(event.x(), event.y());
            chapter = chapter == null ? lineAt(event.x(), event.y()) : chapter;
            SymbolCatalog.Entry symbol = symbolAt(event.x(), event.y());
            int choice = choiceAt(event.x(), event.y());
            Recipe recipe = recipeAt(event.x(), event.y());
            int own = ownLineAt(event.x(), event.y());
            if (own >= 0) {
                goTo(indexOf(CodexSpread.ownKey(own)));
                return true;
            }
            if (recipe != null) {
                goTo(indexOf(recipe.key()));
                return true;
            }
            if (chapter != null) {
                goTo(startOf(chapter));
                return true;
            }
            if (symbol != null) {
                goTo(indexOf(CodexSpread.symbolKey(symbol.id())));
                return true;
            }
            if (choice != 0) {
                chooseExample(choice);
                return true;
            }
            if (isOverScene(event.x(), event.y())) {
                this.draggingScene = true;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.draggingScene && this.inset != null) {
            this.inset.rotate(dx, dy);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.draggingScene = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isOverScene(mouseX, mouseY)) {
            this.inset.zoom(scrollY);
            return true;
        }
        int step = this.wheel.move("page", scrollY, PAGE_SPACING, Util.getMillis());
        if (step != 0 && turn(-step)) {
            playPageSound();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.nameBox.isFocused()) {
            if (event.key() == InputConstants.KEY_RETURN) {
                saveName();
                clearFocus();
                return true;
            }
            // The letters are for the name, not for the book
            return super.keyPressed(event);
        }
        switch (event.key()) {
            case InputConstants.KEY_LEFT -> goTo(this.current - 1);
            case InputConstants.KEY_RIGHT -> goTo(Math.min(this.current + 1, this.spreads.size() - 1));
            case InputConstants.KEY_UP -> chooseExample(-1);
            case InputConstants.KEY_DOWN -> chooseExample(1);
            default -> {
                if (this.minecraft.options.keyInventory.matches(event)) {
                    onClose();
                    return true;
                }
                return super.keyPressed(event);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = left();
        int y = top();
        if (this.leaf != null) {
            // Torn out of some other book
            for (int row = 0; row < BOOK_H; row += 2) {
                int hash = row * 0x9E3779B1;
                graphics.fill(x - (hash >>> 29) / 2, y + row, x + BOOK_W + (hash >>> 26 & 7) / 2, y + row + 2, PAPER);
            }
            graphics.fill(x + PAGE_W, y, x + PAGE_W + 1, y + BOOK_H, 0x305A3A1A);
            return;
        }
        CodexChapter hovered = tabAt(graphics.mouseX(), graphics.mouseY());
        for (CodexChapter chapter : CodexChapter.values()) {
            int tabX = x + MARGIN + chapter.ordinal() * (TAB_W + 4);
            boolean raised = chapter == spread().chapter() || chapter == hovered;
            graphics.fill(tabX, y - COVER_W - (raised ? TAB_H : TAB_H - 2), tabX + TAB_W, y - COVER_W, chapter.color);
            graphics.text(this.font, chapter.number, tabX + (TAB_W - this.font.width(chapter.number)) / 2, y - COVER_W - TAB_H + (raised ? 1 : 2), PAPER, false);
        }
        graphics.fill(x - COVER_W, y - COVER_W, x + BOOK_W + COVER_W, y + BOOK_H + COVER_W, COVER);
        graphics.outline(x - COVER_W, y - COVER_W, BOOK_W + 2 * COVER_W, BOOK_H + 2 * COVER_W, GOLD);
        graphics.fill(x, y, x + BOOK_W, y + BOOK_H, PAPER);
        // The pages sink towards the binding
        int middle = x + PAGE_W;
        for (int i = 0; i < 8; i++) {
            int shade = 0x40 - i * 7 << 24 | 0x5A3A1A;
            graphics.fill(middle - i - 1, y, middle - i, y + BOOK_H, shade);
            graphics.fill(middle + i, y, middle + i + 1, y + BOOK_H, shade);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (this.minecraft.player == null || this.spreads.isEmpty()) {
            return;
        }
        extractPage(graphics, spread().left(), left() + MARGIN);
        extractPage(graphics, spread().right(), rightPage());
        if (this.leaf == null) {
            extractPageNumber(graphics, 2 * this.current + 1, left() + PAGE_W / 2);
            extractPageNumber(graphics, 2 * this.current + 2, left() + PAGE_W + PAGE_W / 2);
            CodexChapter tab = tabAt(graphics.mouseX(), graphics.mouseY());
            if (tab != null) {
                graphics.setTooltipForNextFrame(tab.title(), graphics.mouseX(), graphics.mouseY());
            }
        } else {
            graphics.centeredText(this.font, Component.translatable(this.alreadyKnown ? "screen.witch_atelier.codex.pages_known" : "screen.witch_atelier.codex.pages_added"),
                    this.width / 2, top() + BOOK_H + 5, 0xFFFFE9B0);
        }
        super.extractRenderState(graphics);
    }

    private void extractPageNumber(GuiGraphicsExtractor graphics, int number, int middle) {
        String text = Integer.toString(number);
        graphics.text(this.font, text, middle - this.font.width(text) / 2, top() + FOOTER, FADED_INK, false);
    }

    private void extractPage(GuiGraphicsExtractor graphics, CodexSpread.Page page, int x) {
        switch (page) {
            case CodexSpread.Contents contents -> extractContents(graphics, x);
            case CodexSpread.Progress progress -> extractProgress(graphics, x);
            case CodexSpread.Text text -> extractText(graphics, text, x);
            case CodexSpread.Index index -> extractIndex(graphics, index.chapter(), x);
            case CodexSpread.Introduction introduction -> extractIntroduction(graphics, introduction.chapter(), x);
            case CodexSpread.Symbol symbol -> extractSymbol(graphics, symbol.entry(), x);
            case CodexSpread.RecipeList recipes -> extractRecipes(graphics, x);
            case CodexSpread.RecipeText text -> extractRecipe(graphics, text.recipe(), x);
            case CodexSpread.OwnList list -> extractOwnList(graphics, x);
            case CodexSpread.OwnDrawing drawing -> extractOwnDrawing(graphics, drawing.index(), x);
            case CodexSpread.OwnActions actions -> extractOwnActions(graphics, actions.index(), x);
            case CodexSpread.Examples examples -> extractExamples(graphics, examples.demonstrations(), x);
            case CodexSpread.Untested untested -> extractUntested(graphics, untested.entry(), x);
        }
    }

    /** @return the height of the next line */
    private int write(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        return graphics.textWithWordWrap(this.font, text, x, y, TEXT_W, color, false);
    }

    private int writeTitle(GuiGraphicsExtractor graphics, Component title, int x) {
        int y = write(graphics, title, x, top() + TOP, FADED_INK);
        graphics.fill(x, y + 1, x + TEXT_W, y + 2, GOLD);
        return y + TITLE_GAP;
    }

    private MasteryProgress mastery() {
        return Objects.requireNonNull(this.minecraft.player).getData(ModAttachments.PLAYER_MASTERY).progress();
    }

    private void extractContents(GuiGraphicsExtractor graphics, int x) {
        int y = writeTitle(graphics, this.title, x);
        write(graphics, Component.translatable("codex.witch_atelier.preface"), x, y, INK);
        CodexChapter hovered = lineAt(graphics.mouseX(), graphics.mouseY());
        for (CodexChapter chapter : CodexChapter.values()) {
            if (chapter == CodexChapter.CONTENTS) {
                continue;
            }
            int lineY = top() + CONTENTS_Y + (chapter.ordinal() - 1) * CONTENTS_STEP;
            if (chapter == hovered) {
                graphics.fill(x - 2, lineY, x + TEXT_W + 2, lineY + CONTENTS_STEP, 0x38805A20);
            }
            graphics.fill(x, lineY + 2, x + 20, lineY + 14, chapter.color);
            graphics.text(this.font, chapter.number, x + (20 - this.font.width(chapter.number)) / 2, lineY + 4, PAPER, false);
            graphics.textWithWordWrap(this.font, chapter.title(), x + 26, lineY + 4, TEXT_W - 50, INK, false);
            String number = Integer.toString(2 * startOf(chapter) + 1);
            graphics.text(this.font, number, x + TEXT_W - this.font.width(number), lineY + 4, FADED_INK, false);
        }
    }

    private void extractProgress(GuiGraphicsExtractor graphics, int x) {
        int known = FocusModeController.knownSymbols().size();
        int y = writeTitle(graphics, Component.translatable("screen.witch_atelier.codex.progress"), x);
        y = write(graphics, Component.translatable("screen.witch_atelier.codex.known", known, SymbolCatalog.size()), x, y, INK) + 4;
        graphics.outline(x, y, TEXT_W, 7, GOLD);
        graphics.fill(x + 1, y + 1, x + 1 + (TEXT_W - 2) * known / SymbolCatalog.size(), y + 6, MASTERED_INK);
        y += 12;
        if (known < SymbolCatalog.size()) {
            y = write(graphics, Component.translatable("screen.witch_atelier.codex.missing", 2 * (SymbolCatalog.size() - known)), x, y, INK) + 6;
        }
        List<SymbolCatalog.Entry> recent = recent();
        if (!recent.isEmpty()) {
            y = write(graphics, Component.translatable("screen.witch_atelier.codex.new_pages"), x, y, FADED_INK) + 3;
        }
        this.recentY = y - top();
        extractGrid(graphics, recent, x, y);
    }

    private void extractText(GuiGraphicsExtractor graphics, CodexSpread.Text text, int x) {
        String key = "codex.witch_atelier." + text.key();
        int y = top() + TOP;
        if (Language.getInstance().has(key + ".title")) {
            y = writeTitle(graphics, Component.translatable(key + ".title"), x);
        }
        write(graphics, Component.translatable(key, Component.keybind("key.attack"), Component.keybind("key.use"), Component.keybind("key.sneak"),
                FeetClientEvents.JOIN_FEET.getTranslatedKeyMessage()), x, y, INK);
        if (text.scene() == null) {
            return;
        }
        int sceneY = top() + TEXT_SCENE_Y;
        extractScene(graphics, x, sceneY, TEXT_SCENE_H);
        Component caption = this.inset == null ? null : this.inset.caption();
        if (caption != null) {
            writeCentered(graphics, caption, x, sceneY + TEXT_SCENE_H + 3, FADED_INK);
        }
    }

    private void writeCentered(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        for (FormattedCharSequence line : this.font.split(text, TEXT_W)) {
            graphics.text(this.font, line, x + (TEXT_W - this.font.width(line)) / 2, y, color, false);
            y += LINE;
        }
    }

    private void extractScene(GuiGraphicsExtractor graphics, int x, int y, int height) {
        graphics.fill(x, y, x + TEXT_W, y + height, NIGHT);
        if (this.inset != null) {
            this.inset.extractRenderState(graphics, x + 1, y + 1, x + TEXT_W - 1, y + height - 1, graphics.partialTicks());
        } else {
            Component why = Component.translatable(CodexInset.available() ? "screen.witch_atelier.codex.drawing" : "screen.witch_atelier.codex.no_diorama");
            writeCentered(graphics, why, x, y + height / 2 - LINE, PAPER);
        }
        graphics.outline(x, y, TEXT_W, height, GOLD);
    }

    private void extractIndex(GuiGraphicsExtractor graphics, CodexChapter chapter, int x) {
        writeTitle(graphics, chapter.title(), x);
        extractGrid(graphics, symbolsOf(chapter), x, top() + GRID_Y);
    }

    private void extractGrid(GuiGraphicsExtractor graphics, List<SymbolCatalog.Entry> symbols, int x, int y) {
        MasteryProgress progress = mastery();
        SymbolCatalog.Entry hovered = symbolAt(graphics.mouseX(), graphics.mouseY());
        for (int i = 0; i < symbols.size(); i++) {
            SymbolCatalog.Entry entry = symbols.get(i);
            int cellX = x + i % COLUMNS * CELL;
            int cellY = y + i / COLUMNS * CELL;
            if (entry == hovered) {
                graphics.fill(cellX, cellY, cellX + CELL - 1, cellY + CELL - 1, 0x38805A20);
            } else if (NEW_PAGES.contains(entry.id())) {
                graphics.fill(cellX, cellY, cellX + CELL - 1, cellY + CELL - 1, 0x70D9A72E);
            }
            SymbolIcon.draw(graphics, SymbolShapes.versions(entry.id()).getFirst(), cellX + 1, cellY + 1, CELL - 3,
                    progress.isMastered(entry.id()) ? MASTERED_INK : INK);
        }
        if (hovered != null && symbols.contains(hovered)) {
            graphics.setTooltipForNextFrame(Component.literal(hovered.displayName()), graphics.mouseX(), graphics.mouseY());
        }
    }

    private void extractIntroduction(GuiGraphicsExtractor graphics, CodexChapter chapter, int x) {
        int y = write(graphics, chapter.introduction(), x, top() + TOP, INK) + 6;
        if (chapter == CodexChapter.RECIPES) {
            long ready = Recipe.ALL.stream().filter(recipe -> recipe.missing(FocusModeController.knownSymbols()) == 0).count();
            write(graphics, Component.translatable("codex.witch_atelier.recipes.ready", ready, Recipe.ALL.size()), x, y, FADED_INK);
            return;
        }
        if (chapter == CodexChapter.OWN) {
            write(graphics, Component.translatable("codex.witch_atelier.own.count", this.ownSeals.size(), OwnSeal.MAX), x, y, FADED_INK);
            return;
        }
        int total = CodexSpread.of(SymbolCatalog.all(), chapter).size();
        int known = symbolsOf(chapter).size();
        write(graphics, Component.translatable("screen.witch_atelier.codex.known", known, total), x, y, FADED_INK);
    }

    private void extractRecipes(GuiGraphicsExtractor graphics, int x) {
        writeTitle(graphics, CodexChapter.RECIPES.title(), x);
        List<SymbolCatalog.Entry> known = FocusModeController.knownSymbols();
        Recipe hovered = recipeAt(graphics.mouseX(), graphics.mouseY());
        for (int i = 0; i < Recipe.ALL.size(); i++) {
            Recipe recipe = Recipe.ALL.get(i);
            int y = top() + GRID_Y + i * RECIPE_STEP;
            int missing = recipe.missing(known);
            if (recipe == hovered) {
                if (missing == 0) {
                    graphics.fill(x - 2, y, x + TEXT_W + 2, y + RECIPE_STEP - 1, 0x38805A20);
                } else {
                    graphics.setTooltipForNextFrame(Component.translatable("codex.witch_atelier.recipes.missing", missing), graphics.mouseX(), graphics.mouseY());
                }
            }
            graphics.text(this.font, recipe.title(), x, y + 2, missing == 0 ? INK : 0xFFB9A47A, false);
            if (missing == 0) {
                String number = Integer.toString(2 * indexOf(recipe.key()) + 1);
                graphics.text(this.font, number, x + TEXT_W - this.font.width(number), y + 2, FADED_INK, false);
            }
        }
    }

    private void extractRecipe(GuiGraphicsExtractor graphics, Recipe recipe, int x) {
        writeTitle(graphics, recipe.title(), x);
        SymbolIcon.draw(graphics, recipe.drawing(), x, top() + GRID_Y, RECIPE_DRAWING, INK);
        SymbolCatalog.Entry hovered = symbolAt(graphics.mouseX(), graphics.mouseY());
        int y = ingredientsY(recipe);
        for (Map.Entry<SymbolCatalog.Entry, Integer> symbol : recipe.symbols().entrySet()) {
            boolean over = symbol.getKey() == hovered;
            if (over) {
                graphics.fill(ingredientsX(), y, ingredientsX() + CELL - 1, y + CELL - 1, 0x38805A20);
                graphics.setTooltipForNextFrame(Component.literal(hovered.displayName()), graphics.mouseX(), graphics.mouseY());
            }
            SymbolIcon.draw(graphics, SymbolShapes.versions(symbol.getKey().id()).getFirst(), ingredientsX() + 1, y + 1, CELL - 3, INK);
            graphics.text(this.font, "x" + symbol.getValue(), ingredientsX() + CELL + 3, y + 5, FADED_INK, false);
            y += CELL;
        }
        write(graphics, recipe.text(), x, top() + GRID_Y + RECIPE_DRAWING + 5, INK);
    }

    private void extractOwnList(GuiGraphicsExtractor graphics, int x) {
        writeTitle(graphics, CodexChapter.OWN.title(), x);
        int hovered = ownLineAt(graphics.mouseX(), graphics.mouseY());
        for (int i = 0; i < this.ownSeals.size(); i++) {
            int y = top() + GRID_Y + i * RECIPE_STEP;
            if (i == hovered) {
                graphics.fill(x - 2, y, x + TEXT_W + 2, y + RECIPE_STEP - 1, 0x38805A20);
            }
            String number = Integer.toString(2 * indexOf(CodexSpread.ownKey(i)) + 1);
            String title = this.font.plainSubstrByWidth(this.ownSeals.get(i).page().title().getString(), TEXT_W - 24);
            graphics.text(this.font, title, x, y + 2, INK, false);
            graphics.text(this.font, number, x + TEXT_W - this.font.width(number), y + 2, FADED_INK, false);
        }
    }

    private void extractOwnDrawing(GuiGraphicsExtractor graphics, int index, int x) {
        if (index >= this.ownSeals.size()) {
            return;
        }
        OwnSeal seal = this.ownSeals.get(index);
        SealPattern pattern = seal.page().pattern();
        writeTitle(graphics, Component.literal(this.font.plainSubstrByWidth(seal.page().title().getString(), TEXT_W)), x);
        int guiScale = Math.max(1, this.minecraft.getWindow().getGuiScale());
        SymbolIcon.draw(graphics, pattern.picture(OWN_PICTURE * guiScale), x + (TEXT_W - OWN_PICTURE) / 2, top() + GRID_Y, OWN_PICTURE, INK);
        int y = top() + GRID_Y + OWN_PICTURE + 5;
        y = write(graphics, Component.translatable("codex.witch_atelier.own.size", String.format(Locale.ROOT, "%.1f", pattern.side() / (double) InkFaceGrid.RESOLUTION)), x, y, INK);
        y = write(graphics, Component.translatable("codex.witch_atelier.own.drawings", seal.drawings()), x, y, INK);
        write(graphics, seal.drawings() == 0 ? Component.translatable("codex.witch_atelier.own.unknown")
                : Component.translatable("codex.witch_atelier.own.hand", Math.round(seal.traceCompleteness() * 100.0),
                String.format(Locale.ROOT, "%.1f", seal.tracedPixels() / seal.traceSpeed())), x, y, FADED_INK);
    }

    private void extractOwnActions(GuiGraphicsExtractor graphics, int index, int x) {
        if (index >= this.ownSeals.size()) {
            return;
        }
        write(graphics, Component.translatable("screen.witch_atelier.codex.seal_name"), x, top() + TOP, FADED_INK);
        write(graphics, Component.translatable("codex.witch_atelier.own.actions", SealBook.inkFor(this.ownSeals.get(index).page())), x, top() + OWN_BUTTONS_Y + 38, INK);
    }

    private void extractSymbol(GuiGraphicsExtractor graphics, SymbolCatalog.Entry entry, int x) {
        MasteryProgress progress = mastery();
        int y = top() + TOP;
        graphics.outline(x, y, DRAWING + 4, DRAWING + 4, GOLD);
        SymbolIcon.draw(graphics, SymbolShapes.versions(entry.id()).get(DRAWING_VERSION), x + 2, y + 2, DRAWING, INK);

        int sideX = x + DRAWING + 10;
        int sideW = TEXT_W - DRAWING - 10;
        int sideY = graphics.textWithWordWrap(this.font, Component.literal(entry.displayName()), sideX, y, sideW, INK, false) + 3;
        graphics.textWithWordWrap(this.font, Component.translatable("screen.witch_atelier.codex.stage",
                progress.getStage(entry.id()), MasteryProgress.MAX_STAGE), sideX, sideY, sideW, FADED_INK, false);

        int textY = y + DRAWING + LINE;
        textY = write(graphics, Component.translatable("codex.witch_atelier.category." + entry.category().name().toLowerCase(Locale.ROOT)), x, textY, FADED_INK) + 3;
        textY = write(graphics, Component.translatable("codex.witch_atelier.symbol." + entry.id()), x, textY, INK) + 4;

        // Only what spells really do in the game is described as an effect
        String effect = "codex.witch_atelier.effect." + entry.id();
        boolean works = Language.getInstance().has(effect);
        graphics.fill(x, textY, x + TEXT_W, textY + 1, GOLD);
        write(graphics, Component.translatable(works ? effect : "codex.witch_atelier.no_effect"), x, textY + 5, works ? INK : FADED_INK);
    }

    private void extractExamples(GuiGraphicsExtractor graphics, List<Demonstration> examples, int x) {
        SealStudy study = studied();
        Demonstration shown = examples.get(this.example);
        extractScene(graphics, x, top() + TOP, EXAMPLE_SCENE_H);

        int y = top() + CHOICE_Y;
        if (examples.size() > 1) {
            int hovered = choiceAt(graphics.mouseX(), graphics.mouseY());
            graphics.text(this.font, "<", x + 3, y, hovered < 0 ? MASTERED_INK : INK, false);
            graphics.text(this.font, ">", x + TEXT_W - 8, y, hovered > 0 ? MASTERED_INK : INK, false);
        }
        writeCentered(graphics, shown.label(), x, y, FADED_INK);
        write(graphics, shown.text(), x, top() + EXAMPLE_TEXT_Y, INK);
        if (study != null) {
            int figuresY = top() + FIGURES_Y;
            graphics.fill(x, figuresY - 3, x + TEXT_W, figuresY - 2, GOLD);
            for (Component line : study.figures()) {
                graphics.text(this.font, line, x, figuresY, FADED_INK, false);
                figuresY += LINE;
            }
        }
    }

    private void extractUntested(GuiGraphicsExtractor graphics, SymbolCatalog.Entry entry, int x) {
        // Its three sizes, as large as they are next to each other
        List<SymbolShapes.Pixels> versions = SymbolShapes.versions(entry.id());
        int y = writeTitle(graphics, Component.translatable("codex.witch_atelier.untested.title"), x);
        int[] sizes = {16, 32, 64};
        int at = x;
        for (int i = 0; i < Math.min(sizes.length, versions.size()); i++) {
            SymbolIcon.draw(graphics, versions.get(i), at, y + 64 - sizes[i], sizes[i], INK);
            at += sizes[i] + 8;
        }
        write(graphics, Component.translatable("codex.witch_atelier.untested"), x, y + 72, FADED_INK);
    }
}
