package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.SymbolCatalog.Entry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

record CodexSpread(String key, CodexChapter chapter, CodexSpread.Page left, CodexSpread.Page right) {
    static final Map<String, String> NOTES = notes();
    static final List<String> LESSONS = List.of("ring", "sigil", "signs", "facing", "size", "precision", "lasting", "quantities", "learning");
    static final List<String> ADVANCED = List.of("nested", "linked", "split", "boots", "soles", "opposites");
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

    static List<CodexSpread> book(List<Entry> known) {
        List<CodexSpread> spreads = new ArrayList<>();
        spreads.add(new CodexSpread("contents", CodexChapter.CONTENTS, new CodexSpread.Contents(), new CodexSpread.Progress()));
        NOTES.forEach(
            (note, scene) -> spreads.add(
                new CodexSpread(
                    "notes." + note,
                    CodexChapter.NOTES,
                    new CodexSpread.Text("notes." + note + ".left", null),
                    new CodexSpread.Text("notes." + note + ".right", scene.isEmpty() ? null : scene)
                )
            )
        );

        for (String lesson : LESSONS) {
            List<Demonstration> examples = EXAMPLES.computeIfAbsent("lesson." + lesson, k -> Demonstrations.ofLesson(lesson));
            spreads.add(
                new CodexSpread(
                    "lessons." + lesson,
                    CodexChapter.LESSONS,
                    new CodexSpread.Text("lessons." + lesson + ".left", null),
                    examples.isEmpty() ? new CodexSpread.Text("lessons." + lesson + ".right", null) : new CodexSpread.Examples(examples)
                )
            );
        }

        for (CodexChapter chapter : List.of(CodexChapter.SIGILS, CodexChapter.SIGNS)) {
            spreads.add(new CodexSpread(chapter.name(), chapter, new CodexSpread.Index(chapter), new CodexSpread.Introduction(chapter)));
            of(known, chapter).forEach(entry -> spreads.add(symbol(entry)));
        }

        spreads.add(
            new CodexSpread(CodexChapter.RECIPES.name(), CodexChapter.RECIPES, new CodexSpread.RecipeList(), new CodexSpread.Introduction(CodexChapter.RECIPES))
        );

        for (Recipe recipe : Recipe.ALL) {
            if (recipe.missing(known) == 0) {
                spreads.add(
                    new CodexSpread(
                        recipe.key(),
                        CodexChapter.RECIPES,
                        new CodexSpread.RecipeText(recipe),
                        new CodexSpread.Examples(EXAMPLES.computeIfAbsent(recipe.key(), k -> Demonstrations.ofRecipe(recipe)))
                    )
                );
            }
        }

        for (String subject : ADVANCED) {
            List<Demonstration> examples = EXAMPLES.computeIfAbsent("advanced." + subject, k -> Demonstrations.ofAdvanced(subject));
            spreads.add(
                new CodexSpread(
                    "advanced." + subject,
                    CodexChapter.ADVANCED,
                    new CodexSpread.Text("advanced." + subject, null),
                    examples.isEmpty() ? new CodexSpread.Text("advanced." + subject + ".right", null) : new CodexSpread.Examples(examples)
                )
            );
        }

        return spreads;
    }

    static CodexSpread symbol(Entry entry) {
        List<Demonstration> examples = EXAMPLES.computeIfAbsent(entry.id(), Demonstrations::of);
        return new CodexSpread(
            symbolKey(entry.id()),
            chapterOf(entry),
            new CodexSpread.Symbol(entry),
            examples.isEmpty() ? new CodexSpread.Untested(entry) : new CodexSpread.Examples(examples)
        );
    }

    static String symbolKey(String symbolId) {
        return "symbol." + symbolId;
    }

    static CodexChapter chapterOf(Entry entry) {
        return entry.category().name().startsWith("SIGIL") ? CodexChapter.SIGILS : CodexChapter.SIGNS;
    }

    static List<Entry> of(List<Entry> symbols, CodexChapter chapter) {
        return symbols.stream().filter(entry -> chapterOf(entry) == chapter).toList();
    }

    record Contents() implements CodexSpread.Page {
    }

    record Examples(List<Demonstration> demonstrations) implements CodexSpread.Page {
    }

    record Index(CodexChapter chapter) implements CodexSpread.Page {
    }

    record Introduction(CodexChapter chapter) implements CodexSpread.Page {
    }

    sealed interface Page
        permits CodexSpread.Contents,
        CodexSpread.Progress,
        CodexSpread.Text,
        CodexSpread.Index,
        CodexSpread.Introduction,
        CodexSpread.Symbol,
        CodexSpread.RecipeList,
        CodexSpread.RecipeText,
        CodexSpread.Examples,
        CodexSpread.Untested {
    }

    record Progress() implements CodexSpread.Page {
    }

    record RecipeList() implements CodexSpread.Page {
    }

    record RecipeText(Recipe recipe) implements CodexSpread.Page {
    }

    record Symbol(Entry entry) implements CodexSpread.Page {
    }

    record Text(String key, @Nullable String scene) implements CodexSpread.Page {
    }

    record Untested(Entry entry) implements CodexSpread.Page {
    }
}
