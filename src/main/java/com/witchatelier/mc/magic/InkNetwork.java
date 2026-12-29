package com.witchatelier.mc.magic;

import java.util.Collection;
import net.minecraft.core.registries.BuiltInRegistries;
import com.witchatelier.core.magic.spell.TraceKind;
import net.minecraft.world.item.ItemStack;
import com.witchatelier.mc.magic.spell.SoleThrust;
import com.witchatelier.mc.magic.spell.JoinedFeet;
import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.spell.DetectorCondition;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.mc.block.SpellDetectorBlock;
import com.witchatelier.mc.block.entity.SpellDetectorBlockEntity;
import com.witchatelier.core.magic.spell.SpellVisual;
import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.item.SilverwoodKnifeItem;
import org.jspecify.annotations.Nullable;
import java.util.stream.Stream;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import io.netty.handler.codec.DecoderException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Client <-> Server networking for the parallel ink layer and symbol learning progression.
 */
public final class InkNetwork {
    private InkNetwork() {
    }

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("10");
        registrar.playToServer(InkStrokePayload.TYPE, InkStrokePayload.STREAM_CODEC, InkNetwork::handleInkStroke);
        registrar.playToServer(ClearFaceInkPayload.TYPE, ClearFaceInkPayload.STREAM_CODEC, InkNetwork::handleClearFace);
        registrar.playToServer(SubmitDrawingPayload.TYPE, SubmitDrawingPayload.STREAM_CODEC, InkNetwork::handleSubmitDrawing);
        registrar.playToServer(TraceSymbolPayload.TYPE, TraceSymbolPayload.STREAM_CODEC, InkNetwork::handleTraceSymbol);
        registrar.playToServer(SealPagePayload.TYPE, SealPagePayload.STREAM_CODEC, InkNetwork::handleSealPage);
        registrar.playToServer(JoinFeetPayload.TYPE, JoinFeetPayload.STREAM_CODEC, InkNetwork::handleJoinFeet);
        registrar.playToServer(SetDetectorPayload.TYPE, SetDetectorPayload.STREAM_CODEC, InkNetwork::handleSetDetector);
        // Client handlers are registered from the client side (WitchAtelierClient), so this class stays dedicated-server safe.
        registrar.playToClient(FaceInkUpdatePayload.TYPE, FaceInkUpdatePayload.STREAM_CODEC);
        registrar.playToClient(ChunkInkSyncPayload.TYPE, ChunkInkSyncPayload.STREAM_CODEC);
        registrar.playToClient(TracesPayload.TYPE, TracesPayload.STREAM_CODEC);
        registrar.playToClient(MasterySyncPayload.TYPE, MasterySyncPayload.STREAM_CODEC);
        registrar.playToClient(SpellVisualPayload.TYPE, SpellVisualPayload.STREAM_CODEC);
        registrar.playToClient(SpellEndPayload.TYPE, SpellEndPayload.STREAM_CODEC);
        registrar.playToClient(SoleThrustPayload.TYPE, SoleThrustPayload.STREAM_CODEC);
    }

    // -------------------------------------------------------------------------
    // C -> S: Ink stroke batch (pixels painted or erased on a single block face)
    // -------------------------------------------------------------------------
    public record InkStrokePayload(
            BlockPos pos,
            Direction face,
            int[] pixels,
            boolean erase,
            int precision
    ) implements CustomPacketPayload {
        public static final Type<InkStrokePayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "ink_stroke"));

        public static final StreamCodec<RegistryFriendlyByteBuf, InkStrokePayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public InkStrokePayload decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                Direction face = Direction.STREAM_CODEC.decode(buf);
                int[] pixels = buf.readVarIntArray(InkFaceGrid.PIXEL_COUNT);
                boolean erase = buf.readBoolean();
                int precision = buf.readVarInt();
                return new InkStrokePayload(pos, face, pixels, erase, precision);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, InkStrokePayload p) {
                BlockPos.STREAM_CODEC.encode(buf, p.pos);
                Direction.STREAM_CODEC.encode(buf, p.face);
                buf.writeVarIntArray(p.pixels);
                buf.writeBoolean(p.erase);
                buf.writeVarInt(p.precision);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // C -> S: Clear all ink from one block face
    // -------------------------------------------------------------------------
    public record ClearFaceInkPayload(BlockPos pos, Direction face) implements CustomPacketPayload {
        public static final Type<ClearFaceInkPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "clear_face_ink"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ClearFaceInkPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, ClearFaceInkPayload::pos,
                Direction.STREAM_CODEC, ClearFaceInkPayload::face,
                ClearFaceInkPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // C -> S: Submit the framed drawing as an attempt at a symbol
    // -------------------------------------------------------------------------
    public record SubmitDrawingPayload(BlockPos anchor, Direction face, int gridSize, String symbolId) implements CustomPacketPayload {
        public static final Type<SubmitDrawingPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "submit_drawing"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SubmitDrawingPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, SubmitDrawingPayload::anchor,
                Direction.STREAM_CODEC, SubmitDrawingPayload::face,
                ByteBufCodecs.VAR_INT, SubmitDrawingPayload::gridSize,
                ByteBufCodecs.stringUtf8(64), SubmitDrawingPayload::symbolId,
                SubmitDrawingPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // S -> C: What a running spell looks like. Repeated regularly, for players who come near later
    // -------------------------------------------------------------------------
    /** @param wearer id of who has the seal under their feet and takes it along, or -1 */
    public record SpellVisualPayload(int id, int wearer, Vec3 center, Direction face, int age, SpellVisual.Shape shape) implements CustomPacketPayload {
        public static final Type<SpellVisualPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "spell_visual"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SpellVisualPayload> STREAM_CODEC =
                StreamCodec.of((buf, payload) -> payload.write(buf), SpellVisualPayload::read);

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(this.id);
            buf.writeVarInt(this.wearer);
            Vec3.STREAM_CODEC.encode(buf, this.center);
            Direction.STREAM_CODEC.encode(buf, this.face);
            buf.writeVarInt(this.age);
            buf.writeEnum(this.shape.kind());
            // 0 for a spell without element
            buf.writeVarInt(this.shape.element() == null ? 0 : this.shape.element().ordinal() + 1);
            buf.writeVarInt(this.shape.figure() == null ? 0 : this.shape.figure().ordinal() + 1);
            buf.writeEnum(this.shape.hold());
            buf.writeFloat((float) this.shape.ring());
            buf.writeFloat((float) this.shape.size());
            buf.writeFloat((float) this.shape.power());
            buf.writeFloat((float) this.shape.spin());
            buf.writeFloat((float) this.shape.inwards());
            buf.writeFloat((float) this.shape.aim().x());
            buf.writeFloat((float) this.shape.aim().y());
            buf.writeFloat((float) this.shape.aim().z());
        }

        private static SpellVisualPayload read(RegistryFriendlyByteBuf buf) {
            int id = buf.readVarInt();
            int wearer = buf.readVarInt();
            Vec3 center = Vec3.STREAM_CODEC.decode(buf);
            Direction face = Direction.STREAM_CODEC.decode(buf);
            int age = buf.readVarInt();
            SpellVisual.Kind kind = buf.readEnum(SpellVisual.Kind.class);
            SpellElement element = readElement(buf);
            SpellElement figure = readElement(buf);
            SpellVisual.Hold hold = buf.readEnum(SpellVisual.Hold.class);
            return new SpellVisualPayload(id, wearer, center, face, age, new SpellVisual.Shape(kind, element,
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    new SpellVisual.Point(buf.readFloat(), buf.readFloat(), buf.readFloat()), false, figure, hold));
        }

        private static @Nullable SpellElement readElement(RegistryFriendlyByteBuf buf) {
            int element = buf.readVarInt();
            if (element < 0 || element > SpellElement.values().length) {
                throw new DecoderException("Unknown spell element " + element);
            }
            return element == 0 ? null : SpellElement.values()[element - 1];
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SpellEndPayload(int id) implements CustomPacketPayload {
        public static final Type<SpellEndPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "spell_end"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SpellEndPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpellEndPayload::id, SpellEndPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // C -> S: Feet put together, or parted; S -> C: how the seal under them moves their owner
    // -------------------------------------------------------------------------
    public record JoinFeetPayload(boolean joined) implements CustomPacketPayload {
        public static final Type<JoinFeetPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "join_feet"));

        public static final StreamCodec<RegistryFriendlyByteBuf, JoinFeetPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, JoinFeetPayload::joined, JoinFeetPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** What the screen of a spell detector was set to. */
    public record SetDetectorPayload(BlockPos pos, String condition, int memory, boolean open, boolean forget) implements CustomPacketPayload {
        private static final int LONGEST = 1024;

        public static final Type<SetDetectorPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "set_detector"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SetDetectorPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, SetDetectorPayload::pos, ByteBufCodecs.stringUtf8(LONGEST), SetDetectorPayload::condition, ByteBufCodecs.VAR_INT, SetDetectorPayload::memory,
                ByteBufCodecs.BOOL, SetDetectorPayload::open, ByteBufCodecs.BOOL, SetDetectorPayload::forget, SetDetectorPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SoleThrustPayload(SoleThrust thrust) implements CustomPacketPayload {
        public static final Type<SoleThrustPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "sole_thrust"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SoleThrustPayload> STREAM_CODEC = StreamCodec.composite(
                SoleThrust.STREAM_CODEC, SoleThrustPayload::thrust, SoleThrustPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // C -> S: Trace a symbol dropped from the codex. The origin is in ink pixels from the anchor's corner
    // -------------------------------------------------------------------------
    public record TraceSymbolPayload(BlockPos anchor, Direction face, String symbolId, int version, int angle,
                                     int originU, int originV) implements CustomPacketPayload {
        public static final Type<TraceSymbolPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "trace_symbol"));

        public static final StreamCodec<RegistryFriendlyByteBuf, TraceSymbolPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, TraceSymbolPayload::anchor,
                Direction.STREAM_CODEC, TraceSymbolPayload::face,
                ByteBufCodecs.stringUtf8(64), TraceSymbolPayload::symbolId,
                ByteBufCodecs.VAR_INT, TraceSymbolPayload::version,
                ByteBufCodecs.VAR_INT, TraceSymbolPayload::angle,
                ByteBufCodecs.VAR_INT, TraceSymbolPayload::originU,
                ByteBufCodecs.VAR_INT, TraceSymbolPayload::originV,
                TraceSymbolPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // C -> S: What to do with a page of one's own seals
    // -------------------------------------------------------------------------
    /** @param text only for a new name */
    public record SealPagePayload(Action action, int index, String text) implements CustomPacketPayload {
        public enum Action {
            /** The last seal closed goes in the codex; needs no index. */
            KEEP,
            RENAME,
            COPY,
            TEAR
        }

        public static final Type<SealPagePayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "seal_page"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SealPagePayload> STREAM_CODEC = StreamCodec.of((buf, payload) -> {
            buf.writeEnum(payload.action);
            buf.writeVarInt(payload.index);
            buf.writeUtf(payload.text, SealPage.MAX_NAME);
        }, buf -> new SealPagePayload(buf.readEnum(Action.class), buf.readVarInt(), buf.readUtf(SealPage.MAX_NAME)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // S -> C: Update one block face's ink grid
    // -------------------------------------------------------------------------
    public record FaceInkUpdatePayload(
            BlockPos pos,
            Direction face,
            byte[] pixels,
            int precision,
            boolean engraved
    ) implements CustomPacketPayload {
        public static final Type<FaceInkUpdatePayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "face_ink_update"));

        public static final StreamCodec<RegistryFriendlyByteBuf, FaceInkUpdatePayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public FaceInkUpdatePayload decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                Direction face = Direction.STREAM_CODEC.decode(buf);
                byte[] pixels = readPixels(buf);
                int precision = buf.readVarInt();
                boolean engraved = buf.readBoolean();
                return new FaceInkUpdatePayload(pos, face, pixels, precision, engraved);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, FaceInkUpdatePayload p) {
                BlockPos.STREAM_CODEC.encode(buf, p.pos);
                Direction.STREAM_CODEC.encode(buf, p.face);
                writePixels(buf, p.pixels);
                buf.writeVarInt(p.precision);
                buf.writeBoolean(p.engraved);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // S -> C: Full chunk ink sync when a player begins watching a chunk
    // -------------------------------------------------------------------------
    public record ChunkInkSyncPayload(int chunkX, int chunkZ, List<FaceInkUpdatePayload> faces) implements CustomPacketPayload {
        public static final Type<ChunkInkSyncPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "chunk_ink_sync"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ChunkInkSyncPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public ChunkInkSyncPayload decode(RegistryFriendlyByteBuf buf) {
                int cx = buf.readVarInt();
                int cz = buf.readVarInt();
                int count = Math.min(4096, buf.readVarInt());
                List<FaceInkUpdatePayload> faces = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    faces.add(FaceInkUpdatePayload.STREAM_CODEC.decode(buf));
                }
                return new ChunkInkSyncPayload(cx, cz, faces);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, ChunkInkSyncPayload p) {
                buf.writeVarInt(p.chunkX);
                buf.writeVarInt(p.chunkZ);
                buf.writeVarInt(p.faces.size());
                for (FaceInkUpdatePayload face : p.faces) {
                    FaceInkUpdatePayload.STREAM_CODEC.encode(buf, face);
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // -------------------------------------------------------------------------
    // S -> C: Player mastery sync
    // -------------------------------------------------------------------------
    public record MasterySyncPayload(PlayerMasteryData data) implements CustomPacketPayload {
        public static final Type<MasterySyncPayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "mastery_sync"));

        public static final StreamCodec<RegistryFriendlyByteBuf, MasterySyncPayload> STREAM_CODEC = StreamCodec.composite(
                PlayerMasteryData.STREAM_CODEC, MasterySyncPayload::data,
                MasterySyncPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Runs of identical pixels: a face is mostly empty, so this is far smaller than one byte per pixel. */
    static void writePixels(RegistryFriendlyByteBuf buf, byte[] pixels) {
        buf.writeVarInt(pixels.length);
        for (int start = 0; start < pixels.length; ) {
            int end = start + 1;
            while (end < pixels.length && pixels[end] == pixels[start]) {
                end++;
            }
            buf.writeByte(pixels[start]);
            buf.writeVarInt(end - start);
            start = end;
        }
    }

    static byte[] readPixels(RegistryFriendlyByteBuf buf) {
        int length = buf.readVarInt();
        if (length < 0 || length > InkFaceGrid.PIXEL_COUNT) {
            throw new DecoderException("Invalid ink face size " + length);
        }
        byte[] pixels = new byte[length];
        for (int start = 0; start < length; ) {
            byte value = buf.readByte();
            int run = buf.readVarInt();
            if (run <= 0 || run > length - start) {
                throw new DecoderException("Invalid ink run " + run);
            }
            Arrays.fill(pixels, start, start + run, value);
            start += run;
        }
        return pixels;
    }

    // -------------------------------------------------------------------------
    // Server Handlers
    // -------------------------------------------------------------------------
    /** The game only offers it with the right tool in hand, but anyone may send anything. */
    private static boolean mayChangeInk(ServerPlayer player, ServerLevel level, BlockPos pos, boolean erase) {
        boolean equipped = Stream.of(player.getMainHandItem(), player.getOffhandItem())
                .anyMatch(stack -> stack.getItem() instanceof MagicPenItem || erase && stack.getItem() instanceof SilverwoodKnifeItem);
        return equipped && !player.isSpectator() && player.mayBuild() && level.mayInteract(player, pos);
    }

    private static void handleInkStroke(InkStrokePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos pos = payload.pos();
        if (SoleInk.isSole(pos)) {
            strokeSole(player, payload);
            return;
        }
        // Range check (generous for multi-block Focus Mode frames up to 9 blocks away)
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 100.0) {
            return;
        }
        if (!level.isLoaded(pos) || level.getBlockState(pos).isAir() || !mayChangeInk(player, level, pos, payload.erase())) {
            return;
        }

        InkType inkToUse = InkType.EMPTY;
        int affordable = Integer.MAX_VALUE;
        if (!payload.erase()) {
            InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (!supply.hasInk()) {
                return;
            }
            inkToUse = supply.inkType();
            affordable = supply.infinite() ? Integer.MAX_VALUE : PIXELS_PER_INK * supply.remainingInk();
        }

        LevelChunk chunk = level.getChunkAt(pos);
        ChunkInkData chunkInk = chunk.getData(ModAttachments.CHUNK_INK);
        InkFaceGrid grid = payload.erase()
                ? chunkInk.getFace(pos, payload.face())
                : chunkInk.getOrCreateFace(pos, payload.face());
        if (grid == null) {
            return;
        }

        int changedPixels = 0;
        for (int index : payload.pixels()) {
            if (changedPixels >= affordable) {
                break;
            }
            int u = Math.floorMod(index, InkFaceGrid.RESOLUTION);
            int v = Math.floorDiv(index, InkFaceGrid.RESOLUTION);
            if (grid.setPixel(u, v, payload.erase() ? InkType.EMPTY : inkToUse)) {
                changedPixels++;
            }
        }

        if (changedPixels > 0 && !payload.erase()) {
            payForInk(player, changedPixels);
            grid.mergePrecision(payload.precision());
        }

        if (grid.isEmpty()) {
            chunkInk.removeFace(pos, payload.face());
        }
        chunk.markUnsaved();
        broadcastFaceUpdate(level, pos, payload.face(), grid.isEmpty() ? null : grid);
        if (changedPixels > 0) {
            SealManager.onInkChanged(level, pos, payload.face(), player);
        }
    }

    private static final int PIXELS_PER_INK = 4;

    private static void payForInk(ServerPlayer player, int changedPixels) {
        int inkCost = Math.max(1, (changedPixels + PIXELS_PER_INK - 1) / PIXELS_PER_INK);
        if (!InkInventoryHelper.consumeInk(player, inkCost)) {
            // Rollback is unnecessary if we check before, but if bottle had < inkCost, drain remaining
            InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (supply.remainingInk() > 0) {
                InkInventoryHelper.consumeInk(player, supply.remainingInk());
            }
        }
    }

    /** Under the boots being drawn on. The inventory sends the result back by itself. */
    private static void strokeSole(ServerPlayer player, InkStrokePayload payload) {
        ItemStack boots = SoleInk.drawnBy(player);
        InkInventoryHelper.InkSupply supply = InkInventoryHelper.findActiveInk(player);
        if (boots == null || !payload.erase() && !supply.hasInk()) {
            return;
        }
        JoinedFeet.part(player);
        int[] changed = {0};
        SoleInk.edit(boots, payload.pos(), grid -> {
            for (int index : payload.pixels()) {
                if (grid.setPixel(Math.floorMod(index, InkFaceGrid.RESOLUTION), Math.floorDiv(index, InkFaceGrid.RESOLUTION), payload.erase() ? InkType.EMPTY : supply.inkType())) {
                    changed[0]++;
                }
            }
        });
        if (changed[0] > 0 && !payload.erase()) {
            payForInk(player, changed[0]);
        }
    }

    private static void handleJoinFeet(JoinFeetPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            if (payload.joined()) {
                JoinedFeet.join(player);
            } else {
                JoinedFeet.part(player);
            }
        }
    }

    private static void handleSetDetector(SetDetectorPayload payload, IPayloadContext context) {
        BlockPos pos = payload.pos();
        DetectorCondition condition = DetectorCondition.parse(payload.condition());
        if (condition == null || !SpellDetectorBlockEntity.MEMORIES.contains(payload.memory()) || !(context.player() instanceof ServerPlayer player)
                || !player.level().isLoaded(pos) || !player.isWithinBlockInteractionRange(pos, 4.0) || !player.level().mayInteract(player, pos)
                || !(player.level().getBlockEntity(pos) instanceof SpellDetectorBlockEntity detector)) {
            return;
        }
        detector.set(condition, payload.memory());
        if (payload.forget()) {
            detector.forget();
        }
        if (detector.getBlockState().getValue(SpellDetectorBlock.OPEN) != payload.open()) {
            player.level().setBlockAndUpdate(pos, detector.getBlockState().setValue(SpellDetectorBlock.OPEN, payload.open()));
        }
    }

    private static void handleSubmitDrawing(SubmitDrawingPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos anchor = payload.anchor();
        int gridSize = payload.gridSize();
        if ((gridSize != 1 && gridSize != 3 && gridSize != 5)
                || player.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) > 100.0
                || !(player.getMainHandItem().getItem() instanceof MagicPenItem || player.getOffhandItem().getItem() instanceof MagicPenItem)) {
            return;
        }
        PlayerMasteryData data = player.getData(ModAttachments.PLAYER_MASTERY).copy();
        SymbolCatalog.Entry symbol = SymbolCatalog.find(payload.symbolId()).orElse(null);
        if (symbol == null || !data.isKnown(symbol.id())) {
            return;
        }

        double precision = FocusDrawing.score(level, anchor, payload.face(), gridSize, symbol.id());
        String score = formatPercent(precision);
        List<InkFaceGrid> drawing = FocusDrawing.inkedFaces(level, anchor, payload.face(), gridSize);
        if (drawing.stream().anyMatch(InkFaceGrid::isTraced)) {
            player.sendOverlayMessage(Component.translatable("message.witch_atelier.mastery.traced", symbol.displayName(), score)
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        // A drawing trains the hand once, but may be improved and submitted again to pass a stage
        boolean counted = drawing.stream().noneMatch(InkFaceGrid::isPracticed)
                && data.progress().countHandDrawing(symbol.id(), precision);
        MasteryProgress.PracticeOutcome outcome = data.progress().recordPractice(symbol.id(), precision);
        int drawings = data.progress().handDrawings(symbol.id());
        if (!outcome.passed()) {
            boolean mastered = outcome.required() <= 0.0;
            if (counted) {
                player.setData(ModAttachments.PLAYER_MASTERY, data);
                syncMasteryToPlayer(player);
                if (mastered) {
                    clearDrawing(level, anchor, payload.face(), gridSize);
                } else {
                    drawing.forEach(grid -> grid.setPracticed(true));
                    FocusDrawing.positions(anchor, payload.face(), gridSize).stream().filter(level::isLoaded)
                            .forEach(pos -> level.getChunkAt(pos).markUnsaved());
                }
                level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
            }
            Component message = mastered
                    ? Component.translatable("message.witch_atelier.mastery.score", symbol.displayName(), score)
                    : Component.translatable("message.witch_atelier.mastery.failed", symbol.displayName(), score, formatPercent(outcome.required()));
            player.sendOverlayMessage(counted
                    ? Component.empty().append(message).append(Component.translatable("message.witch_atelier.mastery.practiced", drawings)).withStyle(ChatFormatting.AQUA)
                    : message.copy().withStyle(ChatFormatting.GRAY));
            return;
        }

        player.setData(ModAttachments.PLAYER_MASTERY, data);
        syncMasteryToPlayer(player);
        Deeds.done(player, Deeds.PRACTICE);
        if (outcome.newlyMastered()) {
            Deeds.done(player, Deeds.MASTERY);
        }
        // The drawing is used up: the next stage needs a new one
        clearDrawing(level, anchor, payload.face(), gridSize);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, outcome.newlyMastered() ? 1.0F : 1.6F);
        player.sendOverlayMessage(outcome.newlyMastered()
                ? Component.translatable("message.witch_atelier.mastery.unlocked", symbol.displayName(), score).withStyle(ChatFormatting.GOLD)
                : Component.translatable("message.witch_atelier.mastery.progress", symbol.displayName(), score, outcome.stage(), MasteryProgress.MAX_STAGE)
                        .withStyle(ChatFormatting.AQUA));
    }

    private static void clearDrawing(ServerLevel level, BlockPos anchor, Direction face, int gridSize) {
        for (BlockPos pos : FocusDrawing.positions(anchor, face, gridSize)) {
            if (level.isLoaded(pos)) {
                clearFace(level, pos, face);
            }
        }
    }

    private static void handleTraceSymbol(TraceSymbolPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            AutoTracer.start(player, payload);
        }
    }

    private static void handleSealPage(SealPagePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.isAlive()) {
            switch (payload.action()) {
                case KEEP -> SealBook.keepLast(player);
                case RENAME -> SealBook.rename(player, payload.index(), payload.text());
                case COPY -> SealBook.copyOut(player, payload.index());
                case TEAR -> SealBook.tearOut(player, payload.index());
            }
        }
    }

    /** At most 3 decimals, rounded down so that a score just under a threshold never looks like it reached it. */
    public static String formatPercent(double percent) {
        double floored = Math.floor(percent * 1000.0) / 1000.0;
        String text = String.format(Locale.ROOT, "%.3f", floored);
        return text.replaceAll("\\.?0+$", "");
    }

    private static void clearFace(ServerLevel level, BlockPos pos, Direction face) {
        LevelChunk chunk = level.getChunkAt(pos);
        SealManager.disturb(level, List.of(new ChunkInkData.FaceKey(pos.immutable(), face)));
        if (chunk.getData(ModAttachments.CHUNK_INK).removeFace(pos, face)) {
            chunk.markUnsaved();
            broadcastFaceUpdate(level, pos, face, null);
        }
    }

    private static void handleClearFace(ClearFaceInkPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos pos = payload.pos();
        if (SoleInk.isSole(pos)) {
            ItemStack boots = SoleInk.drawnBy(player);
            if (boots != null) {
                JoinedFeet.part(player);
                SoleInk.edit(boots, pos, InkFaceGrid::clear);
            }
            return;
        }
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 100.0 || !level.isLoaded(pos) || !mayChangeInk(player, level, pos, true)) {
            return;
        }
        clearFace(level, pos, payload.face());
        SealManager.onInkChanged(level, pos, payload.face(), player);
    }

    /** @param whole whether these are all the marks of the chunk, or only those that changed */
    public record TracesPayload(int chunkX, int chunkZ, boolean whole, List<GroundTraces.Trace> traces) implements CustomPacketPayload {
        public static final Type<TracesPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "traces"));

        public static final StreamCodec<RegistryFriendlyByteBuf, TracesPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public TracesPayload decode(RegistryFriendlyByteBuf buf) {
                int x = buf.readVarInt();
                int z = buf.readVarInt();
                boolean whole = buf.readBoolean();
                int count = Math.min(4096, buf.readVarInt());
                List<GroundTraces.Trace> traces = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                    int look = buf.readUnsignedByte();
                    int faces = buf.readUnsignedByte();
                    traces.add(new GroundTraces.Trace(pos, TraceKind.values()[(look >> 4) % TraceKind.values().length], look & 15, faces,
                            Direction.STREAM_CODEC.decode(buf), BuiltInRegistries.BLOCK.byId(buf.readVarInt())));
                }
                return new TracesPayload(x, z, whole, traces);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, TracesPayload p) {
                buf.writeVarInt(p.chunkX);
                buf.writeVarInt(p.chunkZ);
                buf.writeBoolean(p.whole);
                buf.writeVarInt(p.traces.size());
                for (GroundTraces.Trace trace : p.traces) {
                    BlockPos.STREAM_CODEC.encode(buf, trace.pos());
                    buf.writeByte(trace.kind().ordinal() << 4 | trace.strength());
                    buf.writeByte(trace.faces());
                    Direction.STREAM_CODEC.encode(buf, trace.way());
                    buf.writeVarInt(BuiltInRegistries.BLOCK.getId(trace.on()));
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void broadcastTraces(ServerLevel level, ChunkPos at, Collection<GroundTraces.Trace> changed) {
        PacketDistributor.sendToPlayersTrackingChunk(level, at, new TracesPayload(at.x(), at.z(), false, List.copyOf(changed)));
    }

    public static void sendTracesToPlayer(ServerPlayer player, LevelChunk chunk) {
        if (chunk.hasData(ModAttachments.TRACES) && !chunk.getData(ModAttachments.TRACES).all().isEmpty()) {
            PacketDistributor.sendToPlayer(player, new TracesPayload(chunk.getPos().x(), chunk.getPos().z(), true, List.copyOf(chunk.getData(ModAttachments.TRACES).all().values())));
        }
    }

    public static void broadcastFaceUpdate(ServerLevel level, BlockPos pos, Direction face, InkFaceGrid grid) {
        byte[] raw = (grid == null || grid.isEmpty()) ? new byte[0] : grid.rawPixels();
        int precision = (grid == null) ? 100 : grid.precisionScore();
        boolean engraved = grid != null && grid.isEngraved();
        PacketDistributor.sendToPlayersTrackingChunk(
                level,
                ChunkPos.containing(pos),
                new FaceInkUpdatePayload(pos.immutable(), face, raw, precision, engraved)
        );
    }

    public static void sendChunkInkToPlayer(ServerPlayer player, LevelChunk chunk) {
        ChunkInkData data = chunk.getData(ModAttachments.CHUNK_INK);
        if (data.isEmpty()) {
            return;
        }
        List<FaceInkUpdatePayload> list = new ArrayList<>();
        for (Map.Entry<ChunkInkData.FaceKey, InkFaceGrid> entry : data.faces().entrySet()) {
            InkFaceGrid grid = entry.getValue();
            if (!grid.isEmpty()) {
                list.add(new FaceInkUpdatePayload(
                        entry.getKey().pos(),
                        entry.getKey().face(),
                        grid.rawPixels(),
                        grid.precisionScore(),
                        grid.isEngraved()
                ));
            }
        }
        if (!list.isEmpty()) {
            ChunkPos cp = chunk.getPos();
            PacketDistributor.sendToPlayer(player, new ChunkInkSyncPayload(cp.x(), cp.z(), list));
        }
    }

    public static void syncMasteryToPlayer(ServerPlayer player) {
        PlayerMasteryData data = player.getData(ModAttachments.PLAYER_MASTERY);
        PacketDistributor.sendToPlayer(player, new MasterySyncPayload(data));
    }
}
