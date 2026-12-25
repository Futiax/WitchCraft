package com.witchatelier.mc.compat.diorama;

import com.diorama.client.DioramaPainter;
import com.mojang.blaze3d.vertex.PoseStack;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.SymbolTrace.Pixel;
import com.witchatelier.core.magic.spell.SpellVisual.Kind;
import com.witchatelier.mc.client.magic.SpellMesh;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

record SealScenePainter(SealScene scene) implements DioramaPainter {
    private static final float INK_HEIGHT = 0.01F;
    private static final double EYE_DISTANCE = 400.0;

    public void paint(PoseStack poseStack, SubmitNodeCollector collector, float time, Vector3fc toViewer) {
        Vec3 center = this.scene.centerAt(time);
        float gap = (float)this.scene.gapAt(time);
        if (!this.scene.grinds() || time < 50.0F) {
            List<Pixel> trace = this.scene.trace();
            int drawn = (int)(trace.size() * Math.clamp((time - 6.0F) / 42.0F, 0.0F, 1.0F));
            boolean spent = this.scene.shape() != null && this.scene.shape().kind() == Kind.BURST;
            double worn = this.scene.shape() == null ? 0.0 : Math.clamp((time - 50.0F) / (spent ? 6.0 : 120.0), 0.0, 1.0);
            int color = InkType.SILVERWOOD.renderArgb(false, worn);
            float half = 0.015625F;
            collector.order(1).submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
                for (Pixel pixel : trace.subList(0, drawn)) {
                    float x = (float)center.x + pixel.u() / 32.0F + (pixel.u() < 0 ? -gap : gap);
                    float y = (float)center.y + 0.01F;
                    float z = (float)center.z + pixel.v() / 32.0F;
                    buffer.addVertex(pose, x - half, y, z - half).setColor(color);
                    buffer.addVertex(pose, x - half, y, z + half).setColor(color);
                    buffer.addVertex(pose, x + half, y, z + half).setColor(color);
                    buffer.addVertex(pose, x + half, y, z - half).setColor(color);
                }
            });
        }

        if (this.scene.shape() != null && time >= 50.0F) {
            double closing = Math.clamp((time - 170.0F) / 12.0, 0.0, 1.0);
            Vec3 eye = center.add(new Vec3(toViewer.x(), toViewer.y(), toViewer.z()).scale(400.0));
            SpellMesh mesh = new SpellMesh();
            mesh.add(this.scene.shapeAt(time), time - 50.0F, 1.0 - closing, this.scene.ground(), center, Direction.UP, eye);
            mesh.submit(poseStack, collector.order(2));
        }
    }
}
