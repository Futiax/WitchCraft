package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.SymbolCatalog;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Two facing pages of the codex.
 *
 * @param key stays the same when pages are added before it
 */
record CodexSpread(String key, CodexChapter chapter, Page left, Page right) {
    sealed interface Page {
    }

    record Contents() implements Page {
    }

    /** How far the reader is, and the pages added lately. */
    record Progress() implements Page {
    }

    /** @param scene id of a registered scene to show under the text, if any */
    record Text(String key, @Nullable String scene) implements Page {
    }

    /** The symbols of a chapter. */
    record Index(CodexChapter chapter) implements Page {
    }

    record Introduction(CodexChapter chapter) implements Page {
    }

    record Symbol(SymbolCatalog.Entry entry) implements Page {
    }

    /** All recipes, including those that the reader cannot draw yet. */
    record RecipeList() implements Page {
    }

    record RecipeText(Recipe recipe) implements Page {
    }

    /** The seals the reader keeps. */
    record OwnList() implements Page {
    }

    record OwnDrawing(int index) implements Page {
    }

    /** What can be done with one of them. */
    record OwnActions(int index) implements Page {
    }

    /** Never empty. */
    record Examples(List<Demonstration> demonstrations) implements Page {
    }

    /** A symbol nobody has seen at work yet. */
    record Untested(SymbolCatalog.Entry entry) implements Page {
    }

    /** Pages of the first chapter, with the scene of the right one. */
    static final Map<String, String> NOTES = notes();
    static final List<String> LESSONS = List.of("ring", "sigil", "signs", "facing", "size", "precision", "lasting", "quantities", "learning");
    /** Subjects of the chapter on advanced magic. */
    static final List<String> ADVANCED = List.of("nested", "linked", "split", "boots", "soles", "opposites", "weather", "walls", "answers", "mixtures", "conduction", "traces", "sculk");

    /** Examples are compared by identity: they have to stay the same. */
    private static final Map<String, List<Demonstration>> EXAMPLES = new HashMap<>();

    private static Map<String, String> notes() {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("tree", "silverwood_harvest");
        notes.put("knife", "");
        notes.put("flask", "evaporation_flask");
        notes.put("brush", "inkwell");
        notes.put("books", "");
        return notes;
    }

    /** @param own how many seals the reader keeps */
    static List<CodexSpread> book(List<SymbolCatalog.Entry> known, int own) {
        List<CodexSpread> spreads = new ArrayList<>();
        spreads.add(new CodexSpread("contents", CodexChapter.CONTENTS, new Contents(), new Progress()));
        NOTES.forEach((note, scene) -> spreads.add(new CodexSpread("notes." + note, CodexChapter.NOTES,
                new Text("notes." + note + ".left", null), new Text("notes." + note + ".right", scene.isEmpty() ? null : scene))));
        for (String lesson : LESSONS) {
            List<Demonstration> examples = EXAMPLES.computeIfAbsent("lesson." + lesson, k -> Demonstrations.ofLesson(lesson));
            spreads.add(new CodexSpread("lessons." + lesson, CodexChapter.LESSONS, new Text("lessons." + lesson + ".left", null),
                    examples.isEmpty() ? new Text("lessons." + lesson + ".right", null) : new Examples(examples)));
        }
        for (CodexChapter chapter : List.of(CodexChapter.SIGILS, CodexChapter.SIGNS)) {
            spreads.add(new CodexSpread(chapter.name(), chapter, new Index(chapter), new Introduction(chapter)));
            of(known, chapter).forEach(entry -> spreads.add(symbol(entry)));
        }
        spreads.add(new CodexSpread(CodexChapter.RECIPES.name(), CodexChapter.RECIPES, new RecipeList(), new Introduction(CodexChapter.RECIPES)));
        for (Recipe recipe : Recipe.ALL) {
            if (recipe.missing(known) == 0) {
                spreads.add(new CodexSpread(recipe.key(), CodexChapter.RECIPES, new RecipeText(recipe),
                        new Examples(EXAMPLES.computeIfAbsent(recipe.key(), k -> Demonstrations.ofRecipe(recipe)))));
            }
        }
        for (String subject : ADVANCED) {
            List<Demonstration> examples = EXAMPLES.computeIfAbsent("advanced." + subject, k -> Demonstrations.ofAdvanced(subject));
            spreads.add(new CodexSpread("advanced." + subject, CodexChapter.ADVANCED, new Text("advanced." + subject, null),
                    examples.isEmpty() ? new Text("advanced." + subject + ".right", null) : new Examples(examples)));
        }
        spreads.add(new CodexSpread(CodexChapter.OWN.name(), CodexChapter.OWN, new OwnList(), new Introduction(CodexChapter.OWN)));
        for (int i = 0; i < own; i++) {
            spreads.add(new CodexSpread(ownKey(i), CodexChapter.OWN, new OwnDrawing(i), new OwnActions(i)));
        }
        return spreads;
    }

    /** The two pages about a symbol: what is known of it, and what it does. */
    static CodexSpread symbol(SymbolCatalog.Entry entry) {
        List<Demonstration> examples = EXAMPLES.computeIfAbsent(entry.id(), Demonstrations::of);
        return new CodexSpread(symbolKey(entry.id()), chapterOf(entry), new Symbol(entry), examples.isEmpty() ? new Untested(entry) : new Examples(examples));
    }

    static String ownKey(int index) {
        return "own." + index;
    }

    static String symbolKey(String symbolId) {
        return "symbol." + symbolId;
    }

    static CodexChapter chapterOf(SymbolCatalog.Entry entry) {
        return entry.category().name().startsWith("SIGIL") ? CodexChapter.SIGILS : CodexChapter.SIGNS;
    }

    static List<SymbolCatalog.Entry> of(List<SymbolCatalog.Entry> symbols, CodexChapter chapter) {
        return symbols.stream().filter(entry -> chapterOf(entry) == chapter).toList();
    }
}
