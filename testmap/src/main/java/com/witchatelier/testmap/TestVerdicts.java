package com.witchatelier.testmap;

import com.mojang.logging.LogUtils;
import com.witchatelier.mc.WitchAtelierMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.TestBlockEntity;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.block.state.properties.TestBlockMode;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Verdicts on the stands of the test map. The game only listens to the accept and fail blocks of tests that run, and starting
 * a test stops all the others, as does closing the world. A stand stays there to be looked at, so its buttons work at any time
 * once it was run, even to change one's mind.
 */
public final class TestVerdicts {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Time for the game to take the verdict by itself, in ticks. */
    private static final int WAIT = 3;
    /** From a test instance block to its test blocks, at most. */
    private static final int WIDE = 16;
    private static final int HIGH = 4;
    private static final int DEEP = 3;

    /** Where every verdict is kept, in the folder of the world. */
    private static final String FILE = "witch_atelier_verdicts.tsv";

    /** How the messages of the blocks that a stand sets off by itself begin. */
    private static final String MEASURED = "Measured";

    /** To improve: it works, so it counts as right, but someone has an idea. */
    enum Verdict {
        RIGHT, WRONG, IMPROVE;

        private String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param ran whether the stand was still waiting for a verdict
     * @param by  who typed it, or null for a button
     */
    private record Press(ServerLevel level, BlockPos stand, Verdict verdict, String message, @Nullable String by, boolean ran, long due) {
    }

    private static final List<Press> PRESSES = new ArrayList<>();
    /** While a command does what a button would. */
    private static boolean typed;

    private TestVerdicts() {
    }

    public static void onTriggered(ServerLevel level, TestBlockEntity button) {
        boolean right = button.getMode() == TestBlockMode.ACCEPT;
        if (typed || !right && button.getMode() != TestBlockMode.FAIL) {
            return;
        }
        TestInstanceBlockEntity stand = standOf(level, button.getBlockPos());
        if (stand == null) {
            return;
        }
        TestInstanceBlockEntity.Status status = status(level, stand);
        // Command blocks may insist, but one measure is one verdict
        if (button.getMessage().startsWith(MEASURED) && (status == TestInstanceBlockEntity.Status.FINISHED || PRESSES.stream().anyMatch(press -> press.stand().equals(stand.getBlockPos())))) {
            return;
        }
        if (status == TestInstanceBlockEntity.Status.CLEARED) {
            tell(level, TestMapMod.text("testmap.witch_atelier.verdict.not_run", name(stand)).withStyle(ChatFormatting.YELLOW));
        } else {
            PRESSES.add(new Press(level, stand.getBlockPos(), right ? Verdict.RIGHT : Verdict.WRONG, button.getMessage(), null, status == TestInstanceBlockEntity.Status.RUNNING, level.getGameTime() + WAIT));
        }
    }

    /** @return false if nobody ran the stand yet */
    static boolean say(ServerLevel level, TestInstanceBlockEntity stand, Verdict verdict, ServerPlayer player, String comment) {
        TestInstanceBlockEntity.Status status = status(level, stand);
        if (status == TestInstanceBlockEntity.Status.CLEARED) {
            player.sendSystemMessage(TestMapMod.text("testmap.witch_atelier.verdict.not_run", name(stand)).withStyle(ChatFormatting.YELLOW));
            return false;
        }
        if (status == TestInstanceBlockEntity.Status.RUNNING) {
            // The game must stop waiting, or it would give its own verdict later
            TestBlockMode mode = verdict == Verdict.WRONG ? TestBlockMode.FAIL : TestBlockMode.ACCEPT;
            typed = true;
            try {
                BlockPos.betweenClosedStream(stand.getStructureBoundingBox()).map(level::getBlockEntity)
                        .filter(block -> block instanceof TestBlockEntity test && test.getMode() == mode).findFirst().ifPresent(block -> ((TestBlockEntity) block).trigger());
            } finally {
                typed = false;
            }
        }
        PRESSES.add(new Press(level, stand.getBlockPos(), verdict, comment.strip(), player.getGameProfile().name(), false, level.getGameTime() + WAIT));
        return true;
    }

    static void tick() {
        PRESSES.removeIf(press -> {
            if (press.level().getGameTime() < press.due()) {
                return false;
            }
            judge(press);
            return true;
        });
    }

    static void clear() {
        PRESSES.clear();
    }

    private static void judge(Press press) {
        if (!(press.level().getBlockEntity(press.stand()) instanceof TestInstanceBlockEntity stand)) {
            return;
        }
        write(press, stand);
        boolean wrong = press.verdict() == Verdict.WRONG;
        if (!press.ran() || status(press.level(), stand) == TestInstanceBlockEntity.Status.RUNNING) {
            if (wrong) {
                stand.setErrorMessage(Component.literal(press.by() == null ? press.message() : press.message() + " (" + press.by() + ")"));
            } else {
                stand.setSuccess();
            }
            String key = "testmap.witch_atelier.verdict." + press.verdict().key();
            tell(press.level(), (press.by() == null ? TestMapMod.text(key, name(stand), press.message())
                    : TestMapMod.text(key + ".by", name(stand), press.by(), press.message()))
                    .withStyle(wrong ? ChatFormatting.RED : press.verdict() == Verdict.IMPROVE ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        }
        if (wrong && press.by() == null && !isMeasured(press)) {
            Component link = TestMapMod.text("testmap.witch_atelier.verdict.why").withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                    .withClickEvent(new ClickEvent.SuggestCommand("/atelier wrong ")));
            near(press.level(), stand).forEach(player -> player.sendSystemMessage(link));
        }
    }

    private static boolean isMeasured(Press press) {
        return press.by() == null && press.message().startsWith(MEASURED);
    }

    /** One line for each verdict: when, who, which stand, what, and why. */
    private static void write(Press press, TestInstanceBlockEntity stand) {
        String test = stand.test().map(key -> key.identifier().getPath()).orElse("");
        String line = String.join("\t", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(), press.by() != null ? press.by() : isMeasured(press) ? "(measured)" : "(button)", test, press.verdict().key(),
                press.message().replaceAll("\\s+", " ")) + "\n";
        try {
            Files.writeString(press.level().getServer().getWorldPath(LevelResource.ROOT).resolve(FILE), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("Verdict not written: {}", line.strip(), e);
        }
    }

    private static List<ServerPlayer> near(ServerLevel level, TestInstanceBlockEntity stand) {
        return level.getPlayers(player -> stand.getStructureBoundingBox().inflatedBy(4).isInside(player.blockPosition()));
    }

    /** The game keeps it to itself, but saves it. */
    private static TestInstanceBlockEntity.Status status(ServerLevel level, TestInstanceBlockEntity stand) {
        return stand.saveCustomOnly(level.registryAccess()).read("data", TestInstanceBlockEntity.Data.CODEC).map(TestInstanceBlockEntity.Data::status)
                .orElse(TestInstanceBlockEntity.Status.CLEARED);
    }

    private static @Nullable TestInstanceBlockEntity standOf(ServerLevel level, BlockPos button) {
        for (BlockPos pos : BlockPos.betweenClosed(button.offset(-WIDE, -HIGH, -DEEP), button.offset(0, -1, -1))) {
            if (level.getBlockEntity(pos) instanceof TestInstanceBlockEntity instance && instance.getStructureBoundingBox().isInside(button)
                    && isStand(instance)) {
                return instance;
            }
        }
        return null;
    }

    static boolean isStand(TestInstanceBlockEntity instance) {
        return instance.test().map(ResourceKey::identifier)
                .filter(test -> test.getNamespace().equals(WitchAtelierMod.MOD_ID) && test.getPath().startsWith(TestMapCommand.STAND)).isPresent();
    }

    static boolean isJudged(ServerLevel level, TestInstanceBlockEntity stand) {
        return status(level, stand) == TestInstanceBlockEntity.Status.FINISHED;
    }

    static Component name(TestInstanceBlockEntity stand) {
        return stand.test().map(test -> TestMapCommand.title(test.identifier().getPath())).orElseGet(stand::getTestName);
    }

    private static void tell(ServerLevel level, Component text) {
        level.getServer().getPlayerList().getPlayers().forEach(player -> player.sendSystemMessage(text));
    }
}
