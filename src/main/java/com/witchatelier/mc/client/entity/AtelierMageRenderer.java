package com.witchatelier.mc.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.witchatelier.mc.world.entity.AtelierMage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Each mage wears the skin of a player, always the same one. The game fetches it as it does for player heads:
 * until it comes, or without a connection, the mage has one of the default skins.
 */
public class AtelierMageRenderer extends HumanoidMobRenderer<AtelierMage, AtelierMageRenderer.State, HumanoidModel<AtelierMageRenderer.State>> {
    /** One player id per line. */
    private static final String RESOURCE = "/assets/witch_atelier/mage_skins.txt";
    private static final List<ResolvableProfile> PLAYERS = load();

    private final PlayerSkinRenderCache skins;
    private final HumanoidModel<State> wide;
    private final HumanoidModel<State> slim;

    public static class State extends HumanoidRenderState {
        private PlayerSkin skin = DefaultPlayerSkin.getDefaultSkin();
    }

    public AtelierMageRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        this.skins = context.getPlayerSkinRenderCache();
        this.wide = this.model;
        this.slim = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM));
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
                context.getEquipmentRenderer()
        ));
    }

    private static List<ResolvableProfile> load() {
        try (InputStream in = AtelierMageRenderer.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + RESOURCE);
            }
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().map(String::strip).filter(line -> !line.isEmpty())
                    .map(id -> ResolvableProfile.createUnresolved(UUID.fromString(id))).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(AtelierMage mage, State state, float partialTicks) {
        super.extractRenderState(mage, state, partialTicks);
        state.skin = this.skins.getOrDefault(PLAYERS.get(Math.floorMod(mage.getUUID().hashCode(), PLAYERS.size()))).playerSkin();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = state.skin.model() == PlayerModelType.SLIM ? this.slim : this.wide;
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return state.skin.body().texturePath();
    }
}
