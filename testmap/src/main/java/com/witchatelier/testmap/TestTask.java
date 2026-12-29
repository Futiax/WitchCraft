package com.witchatelier.testmap;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * What to look for on a stand, above the hotbar of whoever is on its plot: it stays in sight in the middle of the spell.
 * That line does not wrap, so a long text is shown one part after the other.
 */
final class TestTask {
    /** Of a part, in characters: fits a screen of 480 GUI pixels. */
    private static final int LONGEST = 70;
    /** No part is cut shorter than this for the sake of a comma. */
    private static final int SHORTEST = 30;
    /** Between two looks at where players are, in ticks. */
    private static final int LOOK = 10;
    /** The game shows such a line for 60 ticks and fades it over the last 20. What others write there has that long to be read. */
    private static final int AGAIN = 40;
    /** For each part, in ticks. */
    private static final int READ = 2 * AGAIN;

    private record Shown(BlockPos place, int since) {
    }

    private static final Map<UUID, Shown> SHOWN = new HashMap<>();
    private static final JsonObject FRENCH = french();

    private TestTask() {
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (now % LOOK != 0) {
            return;
        }
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getUUID());
            TestMapCommand.Task task = TestMapCommand.taskOf(player);
            if (task == null) {
                SHOWN.remove(player.getUUID());
                continue;
            }
            Shown shown = SHOWN.get(player.getUUID());
            if (shown == null || !shown.place().equals(task.place())) {
                shown = new Shown(task.place(), now);
                SHOWN.put(player.getUUID(), shown);
            }
            int time = now - shown.since();
            if (time % AGAIN == 0) {
                player.sendOverlayMessage(line(task.look(), player.clientInformation().language(), time / READ));
            }
        }
        SHOWN.keySet().retainAll(online);
    }

    static void clear() {
        SHOWN.clear();
    }

    private static Component line(String key, String language, int turn) {
        List<String> parts = parts(inTheirWords(key, language));
        int part = turn % parts.size();
        MutableComponent line = Component.literal(parts.get(part)).withStyle(ChatFormatting.YELLOW);
        return parts.size() == 1 ? line : line.append(Component.literal("  " + (part + 1) + "/" + parts.size()).withStyle(ChatFormatting.GRAY));
    }

    /** Only the server knows where to cut, so the language is chosen here and not by the game of the player. */
    private static String inTheirWords(String key, String language) {
        return language.startsWith("fr_") && FRENCH.has(key) ? FRENCH.get(key).getAsString() : TestMapMod.english(key);
    }

    /** Cuts after a sentence if possible, else after a comma, else between two words. */
    private static List<String> parts(String text) {
        List<String> parts = new ArrayList<>();
        String rest = text.strip();
        while (rest.length() > LONGEST) {
            int sentence = -1;
            int comma = -1;
            int word = -1;
            int middle = -1;
            for (int i = 1; i <= LONGEST && i + 1 < rest.length(); i++) {
                // French has a space before some signs: they stay with their word
                if (rest.charAt(i) != ' ' || ":;!?".indexOf(rest.charAt(i + 1)) >= 0) {
                    continue;
                }
                char before = rest.charAt(i - 1);
                word = i;
                if (i <= rest.length() / 2 + 5) {
                    middle = i;
                }
                if (i >= SHORTEST && ".!?".indexOf(before) >= 0) {
                    sentence = i;
                } else if (i >= SHORTEST && ",;:".indexOf(before) >= 0) {
                    comma = i;
                }
            }
            // Rather two halves than one word left alone
            if (rest.length() - word < SHORTEST && middle > 0) {
                word = middle;
            }
            int cut = sentence > 0 ? sentence : comma > 0 ? comma : word > 0 ? word : LONGEST;
            parts.add(rest.substring(0, cut).strip());
            rest = rest.substring(cut).strip();
        }
        parts.add(rest);
        return parts;
    }

    private static JsonObject french() {
        try (InputStream in = TestTask.class.getResourceAsStream("/assets/" + TestMapMod.MOD_ID + "/lang/fr_fr.json")) {
            return in == null ? new JsonObject() : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            return new JsonObject();
        }
    }
}
