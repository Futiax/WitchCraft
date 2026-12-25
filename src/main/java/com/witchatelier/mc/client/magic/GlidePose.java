package com.witchatelier.mc.client.magic;

import com.witchatelier.mc.magic.spell.SoleThrust;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent.Post;
import net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre;
import org.joml.Quaternionf;

@EventBusSubscriber(modid = "witch_atelier", value = Dist.CLIENT)
public final class GlidePose {
    private static final float PACE = 0.25F;
    private static final Map<Integer, GlidePose.Lean> LEANS = new HashMap<>();
    private static boolean pushed = false;

    private GlidePose() {
    }

    @SubscribeEvent
    public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            LEANS.clear();
        } else if (!mc.isPaused()) {
            Set<Integer> gliders = SpellRenderer.gliders();
            gliders.forEach(id -> LEANS.computeIfAbsent(id, k -> new GlidePose.Lean()));
            LEANS.entrySet().removeIf(entry -> {
                GlidePose.Lean lean = entry.getValue();
                boolean glides = gliders.contains(entry.getKey());
                lean.before = lean.now;
                lean.now = lean.now + ((glides ? 1.0F : 0.0F) - lean.now) * 0.25F;
                return !glides && lean.now < 0.01F;
            });
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayerPre(Pre<?> event) {
        AvatarRenderState state = (AvatarRenderState)event.getRenderState();
        GlidePose.Lean lean = LEANS.get(state.id);
        pushed = lean != null;
        if (lean != null) {
            float share = lean.before + (lean.now - lean.before) * event.getPartialTick();
            Vec3 right = SoleThrust.right(state.bodyRot);
            event.getPoseStack().pushPose();
            event.getPoseStack().rotate(new Quaternionf().rotateAxis((float)(-Math.toRadians(45.0 * share)), (float)right.x, 0.0F, (float)right.z));
            state.xRot -= 45.0F * share;
            state.walkAnimationSpeed *= 1.0F - share;
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(Post<?> event) {
        if (pushed) {
            event.getPoseStack().popPose();
            pushed = false;
        }
    }

    private static final class Lean {
        float before;
        float now;
    }
}
