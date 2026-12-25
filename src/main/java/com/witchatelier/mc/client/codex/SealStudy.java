package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SpellGeometry;
import com.witchatelier.core.magic.spell.SpellVisual;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

public record SealStudy(SealSketch sketch, @Nullable Seal seal, @Nullable Influence influence, SpellVisual.@Nullable Shape shape) {
    private static final double SHAKE = 0.14;
    private static final SpellVisual.Point TARGET = new SpellVisual.Point(0.9, 0.28, 0.33);
    private static final Map<Demonstration, CompletableFuture<SealStudy>> STUDIES = new HashMap<>();

    static @Nullable SealStudy of(Demonstration demonstration) {
        return STUDIES.computeIfAbsent(demonstration, d -> CompletableFuture.supplyAsync(() -> make(d), Util.backgroundExecutor())).getNow(null);
    }

    public static SealStudy make(Demonstration demonstration) {
        SealSketch sketch = demonstration.shaky() ? demonstration.sketch().shaky(0.14) : demonstration.sketch();
        Seal seal = sketch.read();
        if (seal == null) {
            return new SealStudy(sketch, null, null, null);
        }

        Influence influence = Influence.of(seal);
        SpellVisual.Point aim = seal.form() == Seal.Form.RAIN ? new SpellVisual.Point(0.0, -1.0, 0.0) : SpellGeometry.aim(seal);
        if (seal.follows()) {
            aim = TARGET;
        }

        return new SealStudy(sketch, seal, influence, new SpellGeometry(seal).shape(aim, influence));
    }

    List<Component> figures() {
        if (this.seal == null) {
            return List.of(Component.translatable("codex.witch_atelier.figures.nothing"));
        }

        if (this.seal.element() == null) {
            return List.of(Component.translatable("codex.witch_atelier.figures.burst"));
        }

        Component power = Component.translatable("codex.witch_atelier.figures.power", String.format(Locale.ROOT, "%.1f", this.seal.power()));
        int lasting = 0;

        for (int i = 0; i < this.seal.lasting().size(); i++) {
            lasting = ((int[])this.seal.lasting().get(i)).length > 0 ? i + 1 : lasting;
        }

        if (lasting > 0) {
            power = Component.translatable("codex.witch_atelier.figures.ink", Seal.resistance(lasting));
        } else if (Math.abs(this.influence.temperature() - 20) >= 15) {
            power = power.copy().append(" - " + Math.round(this.influence.temperature() / 10.0F) * 10 + " °C");
        }

        return this.seal.form() == Seal.Form.CRUSH && !this.seal.reversed()
            ? List.of(power, Component.translatable("codex.witch_atelier.figures.at_once", (int)this.seal.precision()))
            : List.of(
                power,
                Component.translatable("codex.witch_atelier.figures.precision", (int)this.seal.precision(), Math.round(this.seal.durationTicks() / 20.0F))
            );
    }
}
