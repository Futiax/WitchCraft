package com.witchatelier.mc.client.entity;

import com.witchatelier.mc.world.entity.AtelierMage;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public class AtelierMageRenderer extends HumanoidMobRenderer<AtelierMage, AtelierMageRenderer.State, HumanoidModel<AtelierMageRenderer.State>> {
    private static final List<Identifier> SKINS = Stream.of("alex", "ari", "efe", "kai", "makena", "noor", "steve", "sunny", "zuri")
        .map(name -> Identifier.withDefaultNamespace("textures/entity/player/wide/" + name + ".png"))
        .toList();

    public AtelierMageRenderer(Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    public AtelierMageRenderer.State createRenderState() {
        return new AtelierMageRenderer.State();
    }

    public void extractRenderState(AtelierMage mage, AtelierMageRenderer.State state, float partialTicks) {
        super.extractRenderState(mage, state, partialTicks);
        state.skin = SKINS.get(Math.floorMod(mage.getUUID().hashCode(), SKINS.size()));
    }

    public Identifier getTextureLocation(AtelierMageRenderer.State state) {
        return state.skin;
    }

    public static class State extends HumanoidRenderState {
        private Identifier skin = AtelierMageRenderer.SKINS.getFirst();
    }
}
