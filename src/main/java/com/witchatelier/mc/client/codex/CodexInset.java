package com.witchatelier.mc.client.codex;

import com.witchatelier.mc.compat.diorama.DioramaCodexInset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** A small scene living in a page of the codex. */
public interface CodexInset {
    void tick();

    void extractRenderState(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float partialTicks);

    void rotate(double dragX, double dragY);

    void zoom(double scroll);

    /** What is going on right now, if the scene says so. */
    @Nullable Component caption();

    /** The scenes are Diorama's, which may be missing. */
    static boolean available() {
        return ModList.get().isLoaded("diorama");
    }

    /** @return null if there is no such scene */
    static @Nullable CodexInset registered(String scene) {
        return available() ? DioramaCodexInset.registered(scene) : null;
    }

    /**
     * @param all      every example of the page: those alike are shown at the same scale, so that they can be compared
     * @param previous what the page showed until now, to keep looking from the same side
     */
    static @Nullable CodexInset of(Demonstration demonstration, SealStudy study, List<SealStudy> all, @Nullable CodexInset previous) {
        return available() ? DioramaCodexInset.of(demonstration, study, all, previous) : null;
    }
}
