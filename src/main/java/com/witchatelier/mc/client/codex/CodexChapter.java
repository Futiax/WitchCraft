package com.witchatelier.mc.client.codex;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** The bookmarks of the codex. */
enum CodexChapter {
    CONTENTS("*", 0xFF8C6B3A),
    NOTES("I", 0xFF7A4E6B),
    LESSONS("II", 0xFF3F6E8C),
    SIGILS("III", 0xFFA8552E),
    SIGNS("IV", 0xFF4F7A45),
    RECIPES("V", 0xFF9A7B1F),
    ADVANCED("VI", 0xFF5A5496),
    /** The reader's own seals. */
    OWN("VII", 0xFF2F7F78);

    final String number;
    final int color;

    CodexChapter(String number, int color) {
        this.number = number;
        this.color = color;
    }

    Component title() {
        return Component.translatable("codex.witch_atelier.chapter." + name().toLowerCase(Locale.ROOT));
    }

    Component introduction() {
        return Component.translatable("codex.witch_atelier.chapter." + name().toLowerCase(Locale.ROOT) + ".text");
    }
}
