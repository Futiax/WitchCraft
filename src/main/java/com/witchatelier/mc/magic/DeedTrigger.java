package com.witchatelier.mc.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Something done with magic, told apart by its name. Advancements ask for it with {@code "deed"}. */
public final class DeedTrigger extends SimpleCriterionTrigger<DeedTrigger.Instance> {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    void trigger(ServerPlayer player, String deed) {
        trigger(player, instance -> instance.deed().equals(deed));
    }

    public record Instance(Optional<Holder<LootItemCondition>> player, String deed) implements SimpleCriterionTrigger.SimpleInstance {
        private static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.fieldOf("deed").forGetter(Instance::deed)
        ).apply(i, Instance::new));
    }
}
