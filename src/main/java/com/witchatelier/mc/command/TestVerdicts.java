package com.witchatelier.mc.command;

import com.witchatelier.mc.WitchAtelierMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.TestBlockEntity;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.block.state.properties.TestBlockMode;
import org.jspecify.annotations.Nullable;

/**
 * Verdicts on the stands of the test map. The game only listens to the accept and fail blocks of tests that run, and starting
 * a test stops all the others, as does closing the world. A stand stays there to be looked at, so its buttons work at any time
 * once it was run, even to change one's mind.
 */
public final class TestVerdicts {
    /** Time for the game to take the verdict by itself, in ticks. */
    private static final int WAIT = 3;
    /** From a test instance block to its test blocks, at most. */
    private static final int WIDE = 16;
    private static final int HIGH = 4;
    private static final int DEEP = 3;

    /** @param ran whether the stand was still waiting for a verdict */
    private record Press(ServerLevel level, BlockPos stand, boolean right, String message, boolean ran, long due) {
    }

    private static final List<Press> PRESSES = new ArrayList<>();

    private TestVerdicts() {
    }

    public static void onTriggered(ServerLevel level, TestBlockEntity button) {
        boolean right = button.getMode() == TestBlockMode.ACCEPT;
        if (!right && button.getMode() != TestBlockMode.FAIL) {
            return;
        }
        TestInstanceBlockEntity stand = standOf(level, button.getBlockPos());
        if (stand == null) {
            return;
        }
        TestInstanceBlockEntity.Status status = status(level, stand);
        if (status == TestInstanceBlockEntity.Status.CLEARED) {
            tell(level, Component.translatable("testmap.witch_atelier.verdict.not_run", name(stand)).withStyle(ChatFormatting.YELLOW));
        } else {
            PRESSES.add(new Press(level, stand.getBlockPos(), right, button.getMessage(), status == TestInstanceBlockEntity.Status.RUNNING, level.getGameTime() + WAIT));
        }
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
        if (!(press.level().getBlockEntity(press.stand()) instanceof TestInstanceBlockEntity stand)
                || press.ran() && status(press.level(), stand) != TestInstanceBlockEntity.Status.RUNNING) {
            return; // the game did it
        }
        if (press.right()) {
            stand.setSuccess();
            tell(press.level(), Component.translatable("testmap.witch_atelier.verdict.right", name(stand)).withStyle(ChatFormatting.GREEN));
        } else {
            stand.setErrorMessage(Component.literal(press.message()));
            tell(press.level(), Component.translatable("testmap.witch_atelier.verdict.wrong", name(stand), press.message()).withStyle(ChatFormatting.RED));
        }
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
