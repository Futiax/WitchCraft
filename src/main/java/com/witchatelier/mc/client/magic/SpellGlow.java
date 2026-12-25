package com.witchatelier.mc.client.magic;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.RenderPipelines.AdditiveVisualEffectParameters;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jspecify.annotations.Nullable;

public final class SpellGlow {
    private static final RenderPipeline PIPELINE = vanilla(null)
        .toBuilder()
        .withLocation(Identifier.fromNamespaceAndPath("witch_atelier", "pipeline/spell_glow"))
        .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
        .withCull(false)
        .build();
    static final RenderType RENDER_TYPE = RenderType.create("witch_atelier_spell_glow", RenderSetup.builder(SpellGlow::pipeline).createRenderSetup());

    private SpellGlow() {
    }

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerDynamicPipelines((registrar, context) -> registrar.registerOit(SpellGlow::pipeline));
    }

    private static RenderPipeline pipeline(@Nullable OitStage stage) {
        return stage == null ? PIPELINE : vanilla(stage);
    }

    private static RenderPipeline vanilla(@Nullable OitStage stage) {
        return RenderPipelines.additiveVisualEffect(new AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage));
    }
}
