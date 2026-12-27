package com.witchatelier.mc.client.magic;

import com.mojang.blaze3d.platform.NativeImage;
import com.witchatelier.core.magic.spell.TraceKind;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.FaceProjection;
import com.witchatelier.mc.magic.GroundTraces;
import com.witchatelier.mc.magic.GroundTraces.Trace;
import com.witchatelier.mc.magic.InkNetwork;
import com.witchatelier.mc.magic.spell.Traces;
import com.witchatelier.mc.registry.ModAttachments;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Draws the marks of spells, one quad for each face, just over the blocks and under the ink. */
public final class TraceRenderer {
    /** A resource pack may bring its own. Without it, the sheet is computed. */
    private static final Identifier SHEET = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "textures/effect/traces.png");
    private static final int CHUNK_RADIUS = 3;
    private static final double MAX_DISTANCE = 48.0;
    private static final double OFFSET = 0.002;
    /** In ticks: light and blocks around may have changed. */
    private static final int REFRESH = 10;

    private record Quad(Vec3[] corners, float[] us, float[] vs, Direction face, int light) {
    }

    private static List<Quad> quads = List.of();
    private static ClientLevel shown;
    private static long refreshed;
    private static boolean registered;

    private TraceRenderer() {
    }

    public static void handleTraces(InkNetwork.TracesPayload payload, IPayloadContext context) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !(level.getChunkSource().getChunk(payload.chunkX(), payload.chunkZ(), ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
            return;
        }
        GroundTraces traces = chunk.getData(ModAttachments.TRACES);
        if (payload.whole()) {
            traces.clear();
        }
        payload.traces().forEach(traces::put);
        shown = null;
    }

    public static void onExtract(ExtractLevelRenderStateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            quads = List.of();
            shown = null;
            return;
        }
        if (!registered) {
            registered = true;
            mc.getTextureManager().registerProvider(SHEET, new Sheet());
        }
        if (level == shown && Math.abs(level.getGameTime() - refreshed) < REFRESH) {
            return;
        }
        shown = level;
        refreshed = level.getGameTime();
        List<Quad> now = new ArrayList<>();
        ChunkPos center = mc.player.chunkPosition();
        Vec3 eye = mc.player.getEyePosition();
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                if (level.getChunkSource().getChunk(center.x() + dx, center.z() + dz, ChunkStatus.FULL, false) instanceof LevelChunk chunk && chunk.hasData(ModAttachments.TRACES)) {
                    for (Trace trace : chunk.getData(ModAttachments.TRACES).all().values()) {
                        if (trace.pos().closerToCenterThan(eye, MAX_DISTANCE)) {
                            add(level, trace, now);
                        }
                    }
                }
            }
        }
        quads = now;
    }

    private static void add(ClientLevel level, Trace trace, List<Quad> to) {
        BlockPos pos = trace.pos();
        BlockState state = level.getBlockState(pos);
        AABB box = state.is(trace.on()) ? Traces.box(state.getShape(level, pos)) : null;
        if (box == null) {
            return;
        }
        for (Direction face : Direction.values()) {
            BlockPos beside = pos.relative(face);
            if (!trace.shows(face) || level.getBlockState(beside).isFaceSturdy(level, beside, face.getOpposite())) {
                continue;
            }
            Vec3 low = new Vec3(pos.getX() + box.minX, pos.getY() + box.minY, pos.getZ() + box.minZ);
            Vec3 high = new Vec3(pos.getX() + box.maxX, pos.getY() + box.maxY, pos.getZ() + box.maxZ);
            Vec3[] corners = new Vec3[4];
            float[] us = new float[4];
            float[] vs = new float[4];
            // Turned at random, except for grass, whose blades point where the wind blew
            int turn = trace.kind() == TraceKind.FLATTENED ? quarters(face, trace.way()) : Math.floorMod(pos.hashCode() * 31 + face.ordinal(), 4);
            for (int i = 0; i < 4; i++) {
                double u = i == 1 || i == 2 ? 1.0 : 0.0;
                double v = i >= 2 ? 1.0 : 0.0;
                corners[i] = FaceProjection.toWorld(pos, face, u, v, 0.0);
                corners[i] = new Vec3(Math.clamp(corners[i].x, low.x, high.x), Math.clamp(corners[i].y, low.y, high.y), Math.clamp(corners[i].z, low.z, high.z))
                        .add(face.getUnitVec3().scale(OFFSET));
                int at = (i + turn) % 4;
                us[i] = (trace.strength() - 1 + (at == 1 || at == 2 ? 1.0F : 0.0F)) / TraceKind.STRONGEST;
                vs[i] = (trace.kind().row(face == Direction.UP) + (at >= 2 ? 1.0F : 0.0F)) / TraceKind.ROWS;
            }
            to.add(new Quad(corners, us, vs, face, LightCoordsUtil.getLightCoords(level, beside)));
        }
    }

    /** Quarter turns that make the top of the picture point that way. */
    private static int quarters(Direction face, Direction way) {
        Vec3 to = way.getUnitVec3();
        double u = to.dot(FaceProjection.uAxis(face));
        double v = to.dot(FaceProjection.vAxis(face));
        return v < -0.5 ? 0 : u > 0.5 ? 3 : v > 0.5 ? 2 : 1;
    }

    public static void onSubmit(SubmitCustomGeometryEvent event) {
        List<Quad> drawn = quads;
        if (drawn.isEmpty()) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.entityTranslucentCull(SHEET), (pose, buffer) -> {
            for (Quad quad : drawn) {
                Vec3 normal = quad.face().getUnitVec3();
                // Counterclockwise as seen from outside
                boolean front = quad.corners()[1].subtract(quad.corners()[0]).cross(quad.corners()[3].subtract(quad.corners()[0])).dot(normal) > 0.0;
                for (int k = 0; k < 4; k++) {
                    int i = front ? k : 3 - k;
                    Vec3 at = quad.corners()[i].subtract(camera);
                    buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(0xFFFFFFFF).setUv(quad.us()[i], quad.vs()[i])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(quad.light()).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
                }
            }
        });
    }

    private static final class Sheet extends TextureProvider2d {
        @Override
        public TextureContents prepareState(ResourceManager resources, Identifier id) throws IOException {
            if (resources.getResource(id).isPresent()) {
                return super.prepareState(resources, id);
            }
            NativeImage image = new NativeImage(TraceKind.SIZE * TraceKind.STRONGEST, TraceKind.SIZE * TraceKind.ROWS, false);
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    image.setPixel(x, y, TraceKind.pixel(x, y));
                }
            }
            return new TextureContents(image, null);
        }
    }
}
