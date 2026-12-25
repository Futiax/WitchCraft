package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.Seal;
import com.witchatelier.core.magic.spell.SealSketch;
import com.witchatelier.core.magic.spell.SpellGeometry;
import com.witchatelier.core.magic.spell.SpellVisual;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * What the magic engine makes of an example. Reading a large seal takes a while, so it is done in the background, once.
 *
 * @param sketch as finally drawn, for a shaking hand
 * @param seal   null if there is nothing to read
 * @param shape  what it looks like, or null if nothing happens
 */
public record SealStudy(SealSketch sketch, @Nullable Seal seal, @Nullable Influence influence, SpellVisual.@Nullable Shape shape) {
    private static final double SHAKE = 0.14;
    /** Where the target of a spell that follows one is: next to the ring, see {@link Demonstration.Motion#STILL}. */
    private static final SpellVisual.Point TARGET = new SpellVisual.Point(0.9, 0.28, 0.33);
    /** Only used by the render thread. */
    private static final Map<Demonstration, CompletableFuture<SealStudy>> STUDIES = new HashMap<>();

    /** @return null while it is being studied */
    static @Nullable SealStudy of(Demonstration demonstration) {
        return STUDIES.computeIfAbsent(demonstration, d -> CompletableFuture.supplyAsync(() -> make(d), Util.backgroundExecutor())).getNow(null);
    }

    public static SealStudy make(Demonstration demonstration) {
        SealSketch sketch = demonstration.shaky() ? demonstration.sketch().shaky(SHAKE) : demonstration.sketch();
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

    /** Two short lines of figures. */
    List<Component> figures() {
        if (this.seal == null) {
            return List.of(Component.translatable("codex.witch_atelier.figures.nothing"));
        }
        if (this.seal.element() == null) {
            return List.of(Component.translatable("codex.witch_atelier.figures.burst"));
        }
        Component power = Component.translatable("codex.witch_atelier.figures.power", String.format(Locale.ROOT, "%.1f", this.seal.power()));
        if (Math.abs(this.influence.temperature() - Influence.AMBIENT) >= 15) {
            power = power.copy().append(" - " + Math.round(this.influence.temperature() / 10.0F) * 10 + " \u00B0C");
        }
        if (this.seal.form() == Seal.Form.CRUSH && !this.seal.reversed()) {
            return List.of(power, Component.translatable("codex.witch_atelier.figures.at_once", (int) this.seal.precision()));
        }
        return List.of(power, Component.translatable("codex.witch_atelier.figures.precision", (int) this.seal.precision()));
    }
}
