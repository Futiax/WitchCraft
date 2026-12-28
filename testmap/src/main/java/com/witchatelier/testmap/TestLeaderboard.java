package com.witchatelier.testmap;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import com.witchatelier.mc.WitchAtelierMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Who helped the most to test, shown at the side of the screen. A stand counts once for each player and version of the mod:
 * one point for a verdict, three if it says why. Changing one's mind gives nothing more.
 */
public final class TestLeaderboard {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Every point that was given, in the folder of the world. It outlives the map: copy it to the next one. */
    private static final String FILE = "witch_atelier_testers.tsv";
    private static final String OBJECTIVE = "witch_craft_testers";
    private static final int JUDGED = 1;
    private static final int EXPLAINED = 3;
    /** Letters from which on a comment says something. */
    private static final int TELLING = 8;
    private static final int SHOWN = 10;
    /** A button powers the block behind it at once; one more tick, to be safe. */
    private static final int FRESH = 1;

    record Tester(UUID id, String name) {
        static Tester of(ServerPlayer player) {
            return new Tester(player.getUUID(), player.getGameProfile().name());
        }
    }

    private record Judged(UUID tester, String stand, String version) {
    }

    private record Touch(Tester tester, long time) {
    }

    private static final Map<Judged, Integer> EARNED = new HashMap<>();
    private static final Map<UUID, String> NAMES = new HashMap<>();
    private static final Map<GlobalPos, Touch> TOUCHED = new HashMap<>();

    private TestLeaderboard() {
    }

    // ------------------------------------------------------------------ who pressed

    static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().getBlockState(event.getPos()).getBlock() instanceof ButtonBlock) {
            long now = player.level().getGameTime();
            TOUCHED.values().removeIf(touch -> now - touch.time() > FRESH);
            TOUCHED.put(GlobalPos.of(player.level().dimension(), event.getPos().immutable()), new Touch(Tester.of(player), now));
        }
    }

    /** Who has just pressed the button on the north side of a test block, or null if nobody did. */
    static @Nullable Tester whoPressed(ServerLevel level, BlockPos testBlock) {
        Touch touch = TOUCHED.get(GlobalPos.of(level.dimension(), testBlock.north()));
        return touch == null || level.getGameTime() - touch.time() > FRESH ? null : touch.tester();
    }

    // ------------------------------------------------------------------ points

    static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        clear();
        Path file = file(server);
        if (Files.exists(file)) {
            try {
                for (String line : Files.readAllLines(file)) {
                    read(line);
                }
            } catch (IOException e) {
                LOGGER.warn("Points of the testers not read", e);
            }
        }
        show(server);
    }

    static void clear() {
        EARNED.clear();
        NAMES.clear();
        TOUCHED.clear();
    }

    private static void read(String line) {
        String[] parts = line.split("\t");
        try {
            UUID id = UUID.fromString(parts[1]);
            EARNED.merge(new Judged(id, parts[3], parts[4]), Integer.parseInt(parts[5]), Integer::sum);
            NAMES.put(id, parts[2]);
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            LOGGER.warn("Not a line of points: {}", line);
        }
    }

    static void reward(MinecraftServer server, Tester tester, String stand, String comment) {
        String version = ModList.get().getModContainerById(WitchAtelierMod.MOD_ID).map(mod -> mod.getModInfo().getVersion().toString()).orElse("");
        Judged judged = new Judged(tester.id(), stand, version);
        int worth = comment.codePoints().filter(Character::isLetter).count() >= TELLING ? EXPLAINED : JUDGED;
        int gain = worth - EARNED.getOrDefault(judged, 0);
        if (stand.isEmpty() || gain <= 0) {
            return;
        }
        EARNED.merge(judged, gain, Integer::sum);
        NAMES.put(tester.id(), tester.name());
        String line = String.join("\t", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(), tester.id().toString(), tester.name(), stand, version, String.valueOf(gain)) + "\n";
        try {
            Files.writeString(file(server), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("Points not written: {}", line.strip(), e);
        }
        show(server);
        ServerPlayer player = server.getPlayerList().getPlayer(tester.id());
        if (player != null) {
            player.sendOverlayMessage(TestMapMod.text("testmap.witch_atelier.testers.gain", gain, totals().get(tester.id())).withStyle(ChatFormatting.GOLD));
        }
    }

    private static Map<UUID, Integer> totals() {
        Map<UUID, Integer> totals = new HashMap<>();
        EARNED.forEach((judged, points) -> totals.merge(judged.tester(), points, Integer::sum));
        return totals;
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(FILE);
    }

    // ------------------------------------------------------------------ on screen

    private static void show(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        Objective old = board.getObjective(OBJECTIVE);
        Map<UUID, Integer> totals = totals();
        if (totals.isEmpty()) {
            if (old != null) {
                board.removeObjective(old);
            }
            return;
        }
        Objective objective = old != null ? old : board.addObjective(OBJECTIVE, ObjectiveCriteria.DUMMY,
                TestMapMod.text("testmap.witch_atelier.testers").withStyle(ChatFormatting.GOLD), ObjectiveCriteria.RenderType.INTEGER, false, null);
        totals.forEach((id, points) -> board.getOrCreatePlayerScore(ScoreHolder.forNameOnly(NAMES.get(id)), objective).set(points));
        if (board.getDisplayObjective(DisplaySlot.SIDEBAR) == null) {
            board.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
        }
    }

    /** The best ones, and how points are given. */
    static int list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        List<Map.Entry<UUID, Integer>> best = totals().entrySet().stream()
                .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed().thenComparing(entry -> NAMES.get(entry.getKey()), Comparator.naturalOrder())).toList();
        source.sendSuccess(() -> TestMapMod.text(best.isEmpty() ? "testmap.witch_atelier.testers.none" : "testmap.witch_atelier.testers").withStyle(ChatFormatting.GOLD), false);
        for (int i = 0; i < Math.min(SHOWN, best.size()); i++) {
            Component line = Component.literal(i + 1 + ". " + NAMES.get(best.get(i).getKey()) + ": " + best.get(i).getValue());
            source.sendSuccess(() -> line, false);
        }
        source.sendSuccess(() -> TestMapMod.text("testmap.witch_atelier.testers.rules", JUDGED, EXPLAINED).withStyle(ChatFormatting.GRAY), false);
        return best.size();
    }
}
