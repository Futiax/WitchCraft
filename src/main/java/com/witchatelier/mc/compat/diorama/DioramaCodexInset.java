package com.witchatelier.mc.compat.diorama;

import com.diorama.api.DioramaRegistry;
import com.diorama.client.DioramaView;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.client.codex.CodexInset;
import com.witchatelier.mc.client.codex.Demonstration;
import com.witchatelier.mc.client.codex.SealStudy;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** A Diorama scene in a page of the codex. */
public record DioramaCodexInset(DioramaView view, boolean captioned) implements CodexInset {
    public static @Nullable CodexInset registered(String scene) {
        return DioramaRegistry.getAllScenes().stream()
                .filter(s -> s.id().getNamespace().equals(WitchAtelierMod.MOD_ID) && s.id().getPath().equals(scene))
                .findFirst().map(s -> new DioramaCodexInset(new DioramaView(s, null), true)).orElse(null);
    }

    public static CodexInset of(Demonstration demonstration, SealStudy study, List<SealStudy> all, @Nullable CodexInset previous) {
        SealScene scene = SealScene.of(demonstration, study, SealScene.Frame.around(comparable(study, all), demonstration.roof()));
        DioramaView view = new DioramaView(scene.blocks(), new SealScenePainter(scene));
        if (previous instanceof DioramaCodexInset inset && !inset.captioned()) {
            view.lookLike(inset.view());
        }
        return new DioramaCodexInset(view, false);
    }

    /** A jet much higher than the rest of the page would make everything else tiny. */
    private static List<SealStudy> comparable(SealStudy study, List<SealStudy> all) {
        return study.shape() == null ? List.of(study) : all.stream().filter(s -> s.shape() != null && s.shape().kind() == study.shape().kind()).toList();
    }

    @Override
    public void tick() {
        this.view.tick();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float partialTicks) {
        this.view.extractRenderState(graphics, x0, y0, x1, y1, partialTicks);
    }

    @Override
    public void rotate(double dragX, double dragY) {
        this.view.rotate(dragX, dragY);
    }

    @Override
    public void zoom(double scroll) {
        this.view.zoom(scroll);
    }

    @Override
    public @Nullable Component caption() {
        return this.captioned ? this.view.player().scene().steps().get(this.view.player().currentStepIndex()).label() : null;
    }
}
