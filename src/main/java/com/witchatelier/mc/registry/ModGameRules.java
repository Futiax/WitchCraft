package com.witchatelier.mc.registry;

import com.mojang.serialization.Codec;
import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModGameRules {
    public static final DeferredRegister<GameRule<?>> GAME_RULES = DeferredRegister.create(Registries.GAME_RULE, WitchAtelierMod.MOD_ID);

    /** Whether spells leave marks on the blocks they hit. */
    public static final DeferredHolder<GameRule<?>, GameRule<Boolean>> SPELL_TRACES = GAME_RULES.register("spell_traces",
            () -> new GameRule<>(GameRuleCategory.UPDATES, GameRuleType.BOOL, BooleanArgument.INSTANCE, GameRuleTypeVisitor::visitBoolean,
                    Codec.BOOL, on -> on ? 1 : 0, true, FeatureFlagSet.of()));

    private ModGameRules() {
    }
}
