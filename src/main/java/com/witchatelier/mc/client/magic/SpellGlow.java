package com.witchatelier.mc.client.magic;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.witchatelier.mc.WitchAtelierMod;
import java.util.Optional;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jspecify.annotations.Nullable;

/** Light added to what is behind it. Same as lightning bolts, except that it does not hide what is drawn after it. */
public final class SpellGlow {
    private static final RenderPipeline PIPELINE = vanilla(null).toBuilder()
            .withLocation(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "pipeline/spell_glow"))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();

    static final RenderType RENDER_TYPE = RenderType.create("witch_atelier_spell_glow", RenderSetup.builder(SpellGlow::pipeline).createRenderSetup());

    /**
     * Draws nothing, but keeps what comes later (stained glass, water, clouds) from covering what stands in front of it.
     * The blending is there for the game to draw it along with the translucent things, after the cubes.
     */
    private static final RenderPipeline DEPTH_PIPELINE = PIPELINE.toBuilder()
            .withLocation(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "pipeline/spell_depth"))
            .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), ColorTargetState.WRITE_NONE))
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .build();

    /** Only without improved transparency, which sorts out the depth by itself. */
    static final RenderType DEPTH_TYPE = RenderType.create("witch_atelier_spell_depth", RenderSetup.nonOitBuilder(DEPTH_PIPELINE).createRenderSetup());

    private SpellGlow() {
    }

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerStaticPipeline(DEPTH_PIPELINE, RenderPassLayouts.COLOR_DEPTH);
        event.registerDynamicPipelines((registrar, context) -> registrar.registerOit(SpellGlow::pipeline));
    }

    /** With improved transparency, the game sorts out the depth by itself. */
    private static RenderPipeline pipeline(@Nullable OitStage stage) {
        return stage == null ? PIPELINE : vanilla(stage);
    }

    private static RenderPipeline vanilla(@Nullable OitStage stage) {
        return RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage));
    }
}
