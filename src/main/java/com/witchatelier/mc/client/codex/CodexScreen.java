package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolCatalog.Entry;
import com.witchatelier.core.magic.SymbolShapes.Pixels;
import com.witchatelier.mc.client.FeetClientEvents;
import com.witchatelier.mc.client.magic.FocusModeController;
import com.witchatelier.mc.client.magic.SymbolIcon;
import com.witchatelier.mc.client.magic.WheelSteps;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.registry.ModAttachments;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

public final class CodexScreen extends Screen {
    private static final int BOOK_W = 304;
    private static final int BOOK_H = 208;
    private static final int PAGE_W = 152;
    private static final int MARGIN = 10;
    private static final int TEXT_W = 132;
    private static final int LINE = 9;
    private static final int TOP = 10;
    private static final int TITLE_GAP = 6;
    private static final int FOOTER = 191;
    private static final int COVER_W = 5;
    private static final int TAB_W = 26;
    private static final int TAB_H = 10;
    private static final int CONTENTS_Y = 78;
    private static final int CONTENTS_STEP = 18;
    private static final int CELL = 18;
    private static final int COLUMNS = 7;
    private static final int GRID_Y = 26;
    private static final int TEXT_SCENE_Y = 98;
    private static final int TEXT_SCENE_H = 70;
    private static final int EXAMPLE_SCENE_H = 98;
    private static final int CHOICE_Y = 112;
    private static final int EXAMPLE_TEXT_Y = 125;
    private static final int FIGURES_Y = 169;
    private static final int RECIPE_STEP = 13;
    private static final int RECIPE_DRAWING = 80;
    private static final int DRAWING = 48;
    private static final int DRAWING_VERSION = 1;
    private static final long PAGE_SPACING = 180L;
    private static final int RECENT = 7;
    private static final int COVER = -11915750;
    private static final int PAPER = -990010;
    private static final int GOLD = -4680134;
    private static final int INK = -12965352;
    private static final int FADED_INK = -7706070;
    private static final int MASTERED_INK = -5737464;
    private static final int NIGHT = -14867661;
    private static String openAt = "contents";
    private static final Set<String> NEW_PAGES = new LinkedHashSet<>();
    private final @Nullable CodexSpread leaf;
    private final boolean alreadyKnown;
    private final WheelSteps wheel = new WheelSteps();
    private List<CodexSpread> spreads = List.of();
    private int current = 0;
    private int example = 0;
    private @Nullable CodexInset inset;
    private @Nullable Demonstration exampleShown;
    private int recentY = 0;
    private PageButton previousButton;
    private PageButton nextButton;
    private boolean draggingScene = false;

    private CodexScreen(@Nullable CodexSpread leaf, boolean alreadyKnown) {
        super(Component.translatable("item.witch_atelier.codex"));
        this.leaf = leaf;
        this.alreadyKnown = alreadyKnown;
    }

    public static void open() {
        Minecraft.getInstance().gui.setScreen(new CodexScreen(null, true));
    }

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
        int buttonY = this.top() + 208 - 21;
        this.previousButton = this.addRenderableWidget(new PageButton(this.left() + 10, buttonY, false, button -> this.turn(-1), true));
        this.nextButton = this.addRenderableWidget(new PageButton(this.left() + 304 - 10 - 23, buttonY, true, button -> this.turn(1), true));
        this.spreads = this.leaf != null ? List.of(this.leaf) : CodexSpread.book(FocusModeController.knownSymbols());
        this.show(Math.max(0, this.indexOf(openAt)));
    }

    private int left() {
        return (this.width - 304) / 2;
    }

    private int top() {
        return (this.height - 208) / 2;
    }

    private int rightPage() {
        return this.left() + 152 + 10;
    }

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
            this.example = 0;
        }

        this.current = index;
        this.inset = this.spread().right() instanceof CodexSpread.Text text && text.scene() != null ? CodexInset.registered(text.scene()) : null;
        this.previousButton.setVisible(index > 0);
        this.nextButton.setVisible(index < this.spreads.size() - 1);
        if (this.leaf == null) {
            openAt = this.spread().key();
            if (this.spread().left() instanceof CodexSpread.Symbol symbol) {
                NEW_PAGES.remove(symbol.entry().id());
            }
        }
    }

    private boolean turn(int step) {
        int index = this.current + step;
        if (index >= 0 && index < this.spreads.size()) {
            this.show(index);
            return true;
        } else {
            return false;
        }
    }

    private void goTo(int index) {
        if (index >= 0 && index != this.current) {
            this.show(index);
            this.playPageSound();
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
        return this.spread().right() instanceof CodexSpread.Examples examples ? examples.demonstrations() : List.of();
    }

    private void chooseExample(int step) {
        int count = this.examples().size();
        if (count > 1) {
            this.example = Math.floorMod(this.example + step, count);
            this.exampleShown = null;
        }
    }

    private @Nullable SealStudy studied() {
        List<Demonstration> examples = this.examples();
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
    public void tick() {
        super.tick();
        if (this.inset != null) {
            this.inset.tick();
        }
    }

    private boolean isOverScene(double mx, double my) {
        if (this.inset == null) {
            return false;
        }

        boolean example = !this.examples().isEmpty();
        int y = this.top() + (example ? 10 : 98);
        return mx >= this.rightPage() && mx < this.rightPage() + 132 && my >= y && my < y + (example ? 98 : 70);
    }

    private int choiceAt(double mx, double my) {
        int y = this.top() + 112;
        if (this.examples().size() >= 2 && !(my < y - 2) && !(my >= y + 9 + 2) && !(mx < this.rightPage()) && !(mx >= this.rightPage() + 132)) {
            return mx < this.rightPage() + 66.0 ? -1 : 1;
        } else {
            return 0;
        }
    }

    private @Nullable CodexChapter tabAt(double mx, double my) {
        if (this.leaf == null && !(my >= this.top() - 5) && !(my < this.top() - 5 - 10)) {
            int index = Math.floorDiv((int)mx - this.left() - 10, 30);
            boolean between = Math.floorMod((int)mx - this.left() - 10, 30) >= 26;
            return !between && index >= 0 && index < CodexChapter.values().length ? CodexChapter.values()[index] : null;
        } else {
            return null;
        }
    }

    private @Nullable CodexChapter lineAt(double mx, double my) {
        if (this.spread().left() instanceof CodexSpread.Contents && !(mx < this.left() + 10) && !(mx >= this.left() + 10 + 132)) {
            int line = Math.floorDiv((int)my - this.top() - 78, 18);
            return line >= 0 && line < CodexChapter.values().length - 1 ? CodexChapter.values()[line + 1] : null;
        } else {
            return null;
        }
    }

    private @Nullable Entry symbolAt(double mx, double my) {
        List<Entry> symbols;
        int x;
        int y;
        if (this.spread().left() instanceof CodexSpread.Index index) {
            symbols = symbolsOf(index.chapter());
            x = this.left() + 10;
            y = this.top() + 26;
        } else {
            if (!(this.spread().right() instanceof CodexSpread.Progress)) {
                if (!(this.spread().left() instanceof CodexSpread.RecipeText text)) {
                    return null;
                }

                int i = Math.floorDiv((int)my - this.ingredientsY(text.recipe()), 18);
                symbols = List.copyOf(text.recipe().symbols().keySet());
                boolean over = mx >= this.ingredientsX() && mx < this.ingredientsX() + 18 && i >= 0 && i < symbols.size();
                return over ? symbols.get(i) : null;
            }

            symbols = recent();
            x = this.rightPage();
            y = this.top() + this.recentY;
        }

        int column = Math.floorDiv((int)mx - x, 18);
        int row = Math.floorDiv((int)my - y, 18);
        int i = row * 7 + column;
        return column >= 0 && column < 7 && row >= 0 && i < symbols.size() ? symbols.get(i) : null;
    }

    private int ingredientsX() {
        return this.left() + 10 + 80 + 10;
    }

    private int ingredientsY(Recipe recipe) {
        return this.top() + 26 + (80 - recipe.symbols().size() * 18) / 2;
    }

    private @Nullable Recipe recipeAt(double mx, double my) {
        if (this.spread().left() instanceof CodexSpread.RecipeList && !(mx < this.left() + 10) && !(mx >= this.left() + 10 + 132)) {
            int line = Math.floorDiv((int)my - this.top() - 26, 13);
            return line >= 0 && line < Recipe.ALL.size() ? Recipe.ALL.get(line) : null;
        } else {
            return null;
        }
    }

    private static List<Entry> symbolsOf(CodexChapter chapter) {
        return CodexSpread.of(FocusModeController.knownSymbols(), chapter);
    }

    private static List<Entry> recent() {
        List<Entry> known = FocusModeController.knownSymbols();
        return new ArrayList<>(NEW_PAGES).reversed().stream().map(SymbolCatalog::find).flatMap(Optional::stream).filter(known::contains).limit(7L).toList();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) {
            CodexChapter chapter = this.tabAt(event.x(), event.y());
            chapter = chapter == null ? this.lineAt(event.x(), event.y()) : chapter;
            Entry symbol = this.symbolAt(event.x(), event.y());
            int choice = this.choiceAt(event.x(), event.y());
            Recipe recipe = this.recipeAt(event.x(), event.y());
            if (recipe != null) {
                this.goTo(this.indexOf(recipe.key()));
                return true;
            }

            if (chapter != null) {
                this.goTo(this.startOf(chapter));
                return true;
            }

            if (symbol != null) {
                this.goTo(this.indexOf(CodexSpread.symbolKey(symbol.id())));
                return true;
            }

            if (choice != 0) {
                this.chooseExample(choice);
                return true;
            }

            if (this.isOverScene(event.x(), event.y())) {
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
        } else {
            return super.mouseDragged(event, dx, dy);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.draggingScene = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.isOverScene(mouseX, mouseY)) {
            this.inset.zoom(scrollY);
            return true;
        }

        int step = this.wheel.move("page", scrollY, 180L, Util.getMillis());
        if (step != 0 && this.turn(-step)) {
            this.playPageSound();
        }

        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case 79:
                this.goTo(Math.min(this.current + 1, this.spreads.size() - 1));
                break;
            case 80:
                this.goTo(this.current - 1);
                break;
            case 81:
                this.chooseExample(1);
                break;
            case 82:
                this.chooseExample(-1);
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
        if (this.leaf != null) {
            for (int row = 0; row < 208; row += 2) {
                int hash = row * -1640531535;
                graphics.fill(x - (hash >>> 29) / 2, y + row, x + 304 + (hash >>> 26 & 7) / 2, y + row + 2, -990010);
            }

            graphics.fill(x + 152, y, x + 152 + 1, y + 208, 811219482);
        } else {
            CodexChapter hovered = this.tabAt(graphics.mouseX(), graphics.mouseY());

            for (CodexChapter chapter : CodexChapter.values()) {
                int tabX = x + 10 + chapter.ordinal() * 30;
                boolean raised = chapter == this.spread().chapter() || chapter == hovered;
                graphics.fill(tabX, y - 5 - (raised ? 10 : 8), tabX + 26, y - 5, chapter.color);
                graphics.text(this.font, chapter.number, tabX + (26 - this.font.width(chapter.number)) / 2, y - 5 - 10 + (raised ? 1 : 2), -990010, false);
            }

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
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (this.minecraft.player != null && !this.spreads.isEmpty()) {
            this.extractPage(graphics, this.spread().left(), this.left() + 10);
            this.extractPage(graphics, this.spread().right(), this.rightPage());
            if (this.leaf == null) {
                this.extractPageNumber(graphics, 2 * this.current + 1, this.left() + 76);
                this.extractPageNumber(graphics, 2 * this.current + 2, this.left() + 152 + 76);
                CodexChapter tab = this.tabAt(graphics.mouseX(), graphics.mouseY());
                if (tab != null) {
                    graphics.setTooltipForNextFrame(tab.title(), graphics.mouseX(), graphics.mouseY());
                }
            } else {
                graphics.centeredText(
                    this.font,
                    Component.translatable(this.alreadyKnown ? "screen.witch_atelier.codex.pages_known" : "screen.witch_atelier.codex.pages_added"),
                    this.width / 2,
                    this.top() + 208 + 5,
                    -5712
                );
            }

            super.extractRenderState(graphics);
        }
    }

    private void extractPageNumber(GuiGraphicsExtractor graphics, int number, int middle) {
        String text = Integer.toString(number);
        graphics.text(this.font, text, middle - this.font.width(text) / 2, this.top() + 191, -7706070, false);
    }

    private void extractPage(GuiGraphicsExtractor graphics, CodexSpread.Page page, int x) {
        switch (page) {
            case CodexSpread.Contents contents:
                this.extractContents(graphics, x);
                break;
            case CodexSpread.Progress progress:
                this.extractProgress(graphics, x);
                break;
            case CodexSpread.Text text:
                this.extractText(graphics, text, x);
                break;
            case CodexSpread.Index index:
                this.extractIndex(graphics, index.chapter(), x);
                break;
            case CodexSpread.Introduction introduction:
                this.extractIntroduction(graphics, introduction.chapter(), x);
                break;
            case CodexSpread.Symbol symbol:
                this.extractSymbol(graphics, symbol.entry(), x);
                break;
            case CodexSpread.RecipeList recipes:
                this.extractRecipes(graphics, x);
                break;
            case CodexSpread.RecipeText text:
                this.extractRecipe(graphics, text.recipe(), x);
                break;
            case CodexSpread.Examples examples:
                this.extractExamples(graphics, examples.demonstrations(), x);
                break;
            case CodexSpread.Untested untested:
                this.extractUntested(graphics, untested.entry(), x);
                break;
            default:
                throw new MatchException(null, null);
        }
    }

    private int write(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        return graphics.textWithWordWrap(this.font, text, x, y, 132, color, false);
    }

    private int writeTitle(GuiGraphicsExtractor graphics, Component title, int x) {
        int y = this.write(graphics, title, x, this.top() + 10, -7706070);
        graphics.fill(x, y + 1, x + 132, y + 2, -4680134);
        return y + 6;
    }

    private MasteryProgress mastery() {
        return ((PlayerMasteryData)Objects.requireNonNull(this.minecraft.player).getData(ModAttachments.PLAYER_MASTERY)).progress();
    }

    private void extractContents(GuiGraphicsExtractor graphics, int x) {
        int y = this.writeTitle(graphics, this.title, x);
        this.write(graphics, Component.translatable("codex.witch_atelier.preface"), x, y, -12965352);
        CodexChapter hovered = this.lineAt(graphics.mouseX(), graphics.mouseY());

        for (CodexChapter chapter : CodexChapter.values()) {
            if (chapter != CodexChapter.CONTENTS) {
                int lineY = this.top() + 78 + (chapter.ordinal() - 1) * 18;
                if (chapter == hovered) {
                    graphics.fill(x - 2, lineY, x + 132 + 2, lineY + 18 - 3, 947935776);
                }

                graphics.fill(x, lineY + 2, x + 20, lineY + 14, chapter.color);
                graphics.text(this.font, chapter.number, x + (20 - this.font.width(chapter.number)) / 2, lineY + 4, -990010, false);
                graphics.textWithWordWrap(this.font, chapter.title(), x + 26, lineY + 4, 82, -12965352, false);
                String number = Integer.toString(2 * this.startOf(chapter) + 1);
                graphics.text(this.font, number, x + 132 - this.font.width(number), lineY + 4, -7706070, false);
            }
        }
    }

    private void extractProgress(GuiGraphicsExtractor graphics, int x) {
        int known = FocusModeController.knownSymbols().size();
        int y = this.writeTitle(graphics, Component.translatable("screen.witch_atelier.codex.progress"), x);
        y = this.write(graphics, Component.translatable("screen.witch_atelier.codex.known", known, SymbolCatalog.size()), x, y, -12965352) + 4;
        graphics.outline(x, y, 132, 7, -4680134);
        graphics.fill(x + 1, y + 1, x + 1 + 130 * known / SymbolCatalog.size(), y + 6, -5737464);
        y += 12;
        if (known < SymbolCatalog.size()) {
            y = this.write(graphics, Component.translatable("screen.witch_atelier.codex.missing", 2 * (SymbolCatalog.size() - known)), x, y, -12965352) + 6;
        }

        List<Entry> recent = recent();
        if (!recent.isEmpty()) {
            y = this.write(graphics, Component.translatable("screen.witch_atelier.codex.new_pages"), x, y, -7706070) + 3;
        }

        this.recentY = y - this.top();
        this.extractGrid(graphics, recent, x, y);
    }

    private void extractText(GuiGraphicsExtractor graphics, CodexSpread.Text text, int x) {
        String key = "codex.witch_atelier." + text.key();
        int y = this.top() + 10;
        if (Language.getInstance().has(key + ".title")) {
            y = this.writeTitle(graphics, Component.translatable(key + ".title"), x);
        }

        this.write(
            graphics,
            Component.translatable(
                key,
                Component.keybind("key.attack"),
                Component.keybind("key.use"),
                Component.keybind("key.sneak"),
                FeetClientEvents.JOIN_FEET.getTranslatedKeyMessage()
            ),
            x,
            y,
            -12965352
        );
        if (text.scene() != null) {
            int sceneY = this.top() + 98;
            this.extractScene(graphics, x, sceneY, 70);
            Component caption = this.inset == null ? null : this.inset.caption();
            if (caption != null) {
                this.writeCentered(graphics, caption, x, sceneY + 70 + 3, -7706070);
            }
        }
    }

    private void writeCentered(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        for (FormattedCharSequence line : this.font.split(text, 132)) {
            graphics.text(this.font, line, x + (132 - this.font.width(line)) / 2, y, color, false);
            y += 9;
        }
    }

    private void extractScene(GuiGraphicsExtractor graphics, int x, int y, int height) {
        graphics.fill(x, y, x + 132, y + height, -14867661);
        if (this.inset != null) {
            this.inset.extractRenderState(graphics, x + 1, y + 1, x + 132 - 1, y + height - 1, graphics.partialTicks());
        } else {
            Component why = Component.translatable(CodexInset.available() ? "screen.witch_atelier.codex.drawing" : "screen.witch_atelier.codex.no_diorama");
            this.writeCentered(graphics, why, x, y + height / 2 - 9, -990010);
        }

        graphics.outline(x, y, 132, height, -4680134);
    }

    private void extractIndex(GuiGraphicsExtractor graphics, CodexChapter chapter, int x) {
        this.writeTitle(graphics, chapter.title(), x);
        this.extractGrid(graphics, symbolsOf(chapter), x, this.top() + 26);
    }

    private void extractGrid(GuiGraphicsExtractor graphics, List<Entry> symbols, int x, int y) {
        MasteryProgress progress = this.mastery();
        Entry hovered = this.symbolAt(graphics.mouseX(), graphics.mouseY());

        for (int i = 0; i < symbols.size(); i++) {
            Entry entry = symbols.get(i);
            int cellX = x + i % 7 * 18;
            int cellY = y + i / 7 * 18;
            if (entry == hovered) {
                graphics.fill(cellX, cellY, cellX + 18 - 1, cellY + 18 - 1, 947935776);
            } else if (NEW_PAGES.contains(entry.id())) {
                graphics.fill(cellX, cellY, cellX + 18 - 1, cellY + 18 - 1, 1893312302);
            }

            SymbolIcon.draw(
                graphics, SymbolShapes.versions(entry.id()).getFirst(), cellX + 1, cellY + 1, 15, progress.isMastered(entry.id()) ? -5737464 : -12965352
            );
        }

        if (hovered != null && symbols.contains(hovered)) {
            graphics.setTooltipForNextFrame(Component.literal(hovered.displayName()), graphics.mouseX(), graphics.mouseY());
        }
    }

    private void extractIntroduction(GuiGraphicsExtractor graphics, CodexChapter chapter, int x) {
        int y = this.write(graphics, chapter.introduction(), x, this.top() + 10, -12965352) + 6;
        if (chapter == CodexChapter.RECIPES) {
            long ready = Recipe.ALL.stream().filter(recipe -> recipe.missing(FocusModeController.knownSymbols()) == 0).count();
            this.write(graphics, Component.translatable("codex.witch_atelier.recipes.ready", ready, Recipe.ALL.size()), x, y, -7706070);
        } else {
            int total = CodexSpread.of(SymbolCatalog.all(), chapter).size();
            int known = symbolsOf(chapter).size();
            this.write(graphics, Component.translatable("screen.witch_atelier.codex.known", known, total), x, y, -7706070);
        }
    }

    private void extractRecipes(GuiGraphicsExtractor graphics, int x) {
        this.writeTitle(graphics, CodexChapter.RECIPES.title(), x);
        List<Entry> known = FocusModeController.knownSymbols();
        Recipe hovered = this.recipeAt(graphics.mouseX(), graphics.mouseY());

        for (int i = 0; i < Recipe.ALL.size(); i++) {
            Recipe recipe = Recipe.ALL.get(i);
            int y = this.top() + 26 + i * 13;
            int missing = recipe.missing(known);
            if (recipe == hovered) {
                if (missing == 0) {
                    graphics.fill(x - 2, y, x + 132 + 2, y + 13 - 1, 947935776);
                } else {
                    graphics.setTooltipForNextFrame(
                        Component.translatable("codex.witch_atelier.recipes.missing", missing), graphics.mouseX(), graphics.mouseY()
                    );
                }
            }

            graphics.text(this.font, recipe.title(), x, y + 2, missing == 0 ? -12965352 : -4610950, false);
            if (missing == 0) {
                String number = Integer.toString(2 * this.indexOf(recipe.key()) + 1);
                graphics.text(this.font, number, x + 132 - this.font.width(number), y + 2, -7706070, false);
            }
        }
    }

    private void extractRecipe(GuiGraphicsExtractor graphics, Recipe recipe, int x) {
        this.writeTitle(graphics, recipe.title(), x);
        SymbolIcon.draw(graphics, recipe.drawing(), x, this.top() + 26, 80, -12965352);
        Entry hovered = this.symbolAt(graphics.mouseX(), graphics.mouseY());
        int y = this.ingredientsY(recipe);

        for (java.util.Map.Entry<Entry, Integer> symbol : recipe.symbols().entrySet()) {
            boolean over = symbol.getKey() == hovered;
            if (over) {
                graphics.fill(this.ingredientsX(), y, this.ingredientsX() + 18 - 1, y + 18 - 1, 947935776);
                graphics.setTooltipForNextFrame(Component.literal(hovered.displayName()), graphics.mouseX(), graphics.mouseY());
            }

            SymbolIcon.draw(graphics, SymbolShapes.versions(symbol.getKey().id()).getFirst(), this.ingredientsX() + 1, y + 1, 15, -12965352);
            graphics.text(this.font, "x" + symbol.getValue(), this.ingredientsX() + 18 + 3, y + 5, -7706070, false);
            y += 18;
        }

        this.write(graphics, recipe.text(), x, this.top() + 26 + 80 + 5, -12965352);
    }

    private void extractSymbol(GuiGraphicsExtractor graphics, Entry entry, int x) {
        MasteryProgress progress = this.mastery();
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
        textY = this.write(
                graphics, Component.translatable("codex.witch_atelier.category." + entry.category().name().toLowerCase(Locale.ROOT)), x, textY, -7706070
            )
            + 3;
        textY = this.write(graphics, Component.translatable("codex.witch_atelier.symbol." + entry.id()), x, textY, -12965352) + 4;
        String effect = "codex.witch_atelier.effect." + entry.id();
        boolean works = Language.getInstance().has(effect);
        graphics.fill(x, textY, x + 132, textY + 1, -4680134);
        this.write(graphics, Component.translatable(works ? effect : "codex.witch_atelier.no_effect"), x, textY + 5, works ? -12965352 : -7706070);
    }

    private void extractExamples(GuiGraphicsExtractor graphics, List<Demonstration> examples, int x) {
        SealStudy study = this.studied();
        Demonstration shown = examples.get(this.example);
        this.extractScene(graphics, x, this.top() + 10, 98);
        int y = this.top() + 112;
        if (examples.size() > 1) {
            int hovered = this.choiceAt(graphics.mouseX(), graphics.mouseY());
            graphics.text(this.font, "<", x + 3, y, hovered < 0 ? -5737464 : -12965352, false);
            graphics.text(this.font, ">", x + 132 - 8, y, hovered > 0 ? -5737464 : -12965352, false);
        }

        this.writeCentered(graphics, shown.label(), x, y, -7706070);
        this.write(graphics, shown.text(), x, this.top() + 125, -12965352);
        if (study != null) {
            int figuresY = this.top() + 169;
            graphics.fill(x, figuresY - 3, x + 132, figuresY - 2, -4680134);

            for (Component line : study.figures()) {
                graphics.text(this.font, line, x, figuresY, -7706070, false);
                figuresY += 9;
            }
        }
    }

    private void extractUntested(GuiGraphicsExtractor graphics, Entry entry, int x) {
        List<Pixels> versions = SymbolShapes.versions(entry.id());
        int y = this.writeTitle(graphics, Component.translatable("codex.witch_atelier.untested.title"), x);
        int[] sizes = new int[]{16, 32, 64};
        int at = x;

        for (int i = 0; i < Math.min(sizes.length, versions.size()); i++) {
            SymbolIcon.draw(graphics, versions.get(i), at, y + 64 - sizes[i], sizes[i], -12965352);
            at += sizes[i] + 8;
        }

        this.write(graphics, Component.translatable("codex.witch_atelier.untested"), x, y + 72, -7706070);
    }
}
