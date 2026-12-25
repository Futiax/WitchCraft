package com.witchatelier.mc.client.codex;

import java.util.Locale;
import net.minecraft.network.chat.Component;

enum CodexChapter {
    CONTENTS("*", -7574726),
    NOTES("I", -8761749),
    LESSONS("II", -12620148),
    SIGILS("III", -5745362),
    SIGNS("IV", -11568571),
    RECIPES("V", -6653153),
    ADVANCED("VI", -10857322);

    final String number;
    final int color;

    CodexChapter(String number, int color) {
        this.number = number;
        this.color = color;
    }

    Component title() {
        return Component.translatable("codex.witch_atelier.chapter." + this.name().toLowerCase(Locale.ROOT));
    }

    Component introduction() {
        return Component.translatable("codex.witch_atelier.chapter." + this.name().toLowerCase(Locale.ROOT) + ".text");
    }
}
