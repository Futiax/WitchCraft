package com.witchatelier.mc.client.codex;

import com.witchatelier.core.magic.spell.Influence;
import com.witchatelier.core.magic.spell.SealSketch;
import java.util.List;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public record Demonstration(
    Component label,
    Component text,
    SealSketch sketch,
    boolean shaky,
    List<Demonstration.Prop> props,
    List<Demonstration.Mover> movers,
    @Nullable BlockState ground,
    int roof
) {
    public boolean underBoots() {
        return this.movers.stream().anyMatch(mover -> mover.motion() == Demonstration.Motion.WORN);
    }

    public enum Motion {
        WORN,
        IN,
        OUT,
        WHIRL,
        LIFT,
        HANG,
        PINNED,
        THROWN,
        TURNED_AWAY,
        HELD,
        STILL,
        SPARED,
        BOB,
        TELEPORTED,
        DANCE,
        BUNDLE,
        VANISH,
        MIMIC;
    }

    public record Mover(Item item, Item after, Demonstration.Motion motion) {
        public Mover(Item item, Demonstration.Motion motion) {
            this(item, item, motion);
        }
    }

    public record Prop(int dirX, int dirZ, BlockState before, Function<Influence, BlockState> after) {
    }
}
