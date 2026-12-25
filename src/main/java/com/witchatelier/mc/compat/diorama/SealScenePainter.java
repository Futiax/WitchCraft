package com.witchatelier.mc.compat.diorama;

import com.diorama.client.DioramaPainter;
import com.mojang.blaze3d.vertex.PoseStack;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.client.magic.SpellMesh;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.List;

/** The ink and the spell of a {@link SealScene}. */
record SealScenePainter(SealScene scene) implements DioramaPainter {
    private static final float INK_HEIGHT = 0.01F;
    /** There is no perspective in a scene: far enough not to make any. */
    private static final double EYE_DISTANCE = 400.0;

    @Override
    public void paint(PoseStack poseStack, SubmitNodeCollector collector, float time, Vector3fc toViewer) {
        Vec3 center = this.scene.centerAt(time);
        float gap = (float) this.scene.gapAt(time);
        if (!this.scene.grinds() || time < SealScene.START) {
            List<SymbolTrace.Pixel> trace = this.scene.trace();
            int drawn = (int) (trace.size() * Math.clamp((time - SealScene.DRAWING) / (SealScene.START - 2 - SealScene.DRAWING), 0.0F, 1.0F));
            boolean spent = this.scene.shape() != null && this.scene.shape().kind() == SpellVisual.Kind.BURST;
            double worn = spent ? Math.clamp((time - SealScene.START) / 6.0, 0.0, 1.0) : 0.0;
            int color = InkType.SILVERWOOD.renderArgb(false, worn);
            float half = 0.5F / 32.0F;
            collector.order(1).submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
                for (SymbolTrace.Pixel pixel : trace.subList(0, drawn)) {
                    float x = (float) center.x + pixel.u() / 32.0F + (pixel.u() < 0 ? -gap : gap);
                    float y = (float) center.y + INK_HEIGHT;
                    float z = (float) center.z + pixel.v() / 32.0F;
                    buffer.addVertex(pose, x - half, y, z - half).setColor(color);
                    buffer.addVertex(pose, x - half, y, z + half).setColor(color);
                    buffer.addVertex(pose, x + half, y, z + half).setColor(color);
                    buffer.addVertex(pose, x + half, y, z - half).setColor(color);
                }
            });
        }
        if (this.scene.shape() != null && time >= SealScene.START) {
            double closing = Math.clamp((time - SealScene.END) / SpellVisual.CLOSING_TICKS, 0.0, 1.0);
            Vec3 eye = center.add(new Vec3(toViewer.x(), toViewer.y(), toViewer.z()).scale(EYE_DISTANCE));
            SpellMesh mesh = new SpellMesh();
            mesh.add(this.scene.shapeAt(time), time - SealScene.START, 1.0 - closing, this.scene.ground(), center, Direction.UP, eye);
            mesh.submit(poseStack, collector.order(2));
        }
    }
}
