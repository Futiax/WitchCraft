package com.diorama.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Vector3fc;

/** Adds custom geometry to a scene, in scene coordinates. */
@FunctionalInterface
public interface DioramaPainter {
    /**
     * @param time     tick of the scene, with the fraction of the current one
     * @param toViewer unit vector towards the viewer; there is no perspective, so it is the same everywhere
     */
    void paint(PoseStack poseStack, SubmitNodeCollector collector, float time, Vector3fc toViewer);
}
