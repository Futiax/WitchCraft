package com.witchatelier.mc.magic;

import com.witchatelier.core.magic.InkFaceGrid;
import com.witchatelier.core.magic.InkType;
import com.witchatelier.core.magic.MasteryProgress;
import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.MasteryProgress.PracticeOutcome;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.core.magic.spell.SpellVisual.Kind;
import com.witchatelier.core.magic.spell.SpellVisual.Point;
import com.witchatelier.core.magic.spell.SpellVisual.Shape;
import com.witchatelier.mc.item.MagicPenItem;
import com.witchatelier.mc.magic.ChunkInkData.FaceKey;
import com.witchatelier.mc.magic.InkInventoryHelper.InkSupply;
import com.witchatelier.mc.magic.spell.JoinedFeet;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.magic.spell.SoleThrust;
import com.witchatelier.mc.registry.ModAttachments;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class InkNetwork {
    private InkNetwork() {
    }

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("6");
        registrar.playToServer(InkNetwork.InkStrokePayload.TYPE, InkNetwork.InkStrokePayload.STREAM_CODEC, InkNetwork::handleInkStroke);
        registrar.playToServer(InkNetwork.ClearFaceInkPayload.TYPE, InkNetwork.ClearFaceInkPayload.STREAM_CODEC, InkNetwork::handleClearFace);
        registrar.playToServer(InkNetwork.SubmitDrawingPayload.TYPE, InkNetwork.SubmitDrawingPayload.STREAM_CODEC, InkNetwork::handleSubmitDrawing);
        registrar.playToServer(InkNetwork.TraceSymbolPayload.TYPE, InkNetwork.TraceSymbolPayload.STREAM_CODEC, InkNetwork::handleTraceSymbol);
        registrar.playToServer(InkNetwork.SoleGlidePayload.TYPE, InkNetwork.SoleGlidePayload.STREAM_CODEC, InkNetwork::handleSoleGlide);
        registrar.playToServer(InkNetwork.JoinFeetPayload.TYPE, InkNetwork.JoinFeetPayload.STREAM_CODEC, InkNetwork::handleJoinFeet);
        registrar.playToClient(InkNetwork.FaceInkUpdatePayload.TYPE, InkNetwork.FaceInkUpdatePayload.STREAM_CODEC);
        registrar.playToClient(InkNetwork.ChunkInkSyncPayload.TYPE, InkNetwork.ChunkInkSyncPayload.STREAM_CODEC);
        registrar.playToClient(InkNetwork.MasterySyncPayload.TYPE, InkNetwork.MasterySyncPayload.STREAM_CODEC);
        registrar.playToClient(InkNetwork.SpellVisualPayload.TYPE, InkNetwork.SpellVisualPayload.STREAM_CODEC);
        registrar.playToClient(InkNetwork.SpellEndPayload.TYPE, InkNetwork.SpellEndPayload.STREAM_CODEC);
        registrar.playToClient(InkNetwork.SoleThrustPayload.TYPE, InkNetwork.SoleThrustPayload.STREAM_CODEC);
    }

    static void writePixels(RegistryFriendlyByteBuf buf, byte[] pixels) {
        buf.writeVarInt(pixels.length);
        int start = 0;

        while (start < pixels.length) {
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
        if (length >= 0 && length <= 1024) {
            byte[] pixels = new byte[length];
            int start = 0;

            while (start < length) {
                byte value = buf.readByte();
                int run = buf.readVarInt();
                if (run <= 0 || run > length - start) {
                    throw new DecoderException("Invalid ink run " + run);
                }

                Arrays.fill(pixels, start, start + run, value);
                start += run;
            }

            return pixels;
        } else {
            throw new DecoderException("Invalid ink face size " + length);
        }
    }

    private static void handleInkStroke(InkNetwork.InkStrokePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ServerLevel var16 = player.level();
            BlockPos pos = payload.pos();
            if (SoleInk.isSole(pos)) {
                strokeSole(player, payload);
            } else if (!(player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 100.0)) {
                if (var16.isLoaded(pos) && !var16.getBlockState(pos).isAir()) {
                    InkType inkToUse = InkType.EMPTY;
                    if (!payload.erase()) {
                        InkSupply supply = InkInventoryHelper.findActiveInk(player);
                        if (!supply.hasInk()) {
                            return;
                        }

                        inkToUse = supply.inkType();
                    }

                    LevelChunk chunk = var16.getChunkAt(pos);
                    ChunkInkData chunkInk = (ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK);
                    InkFaceGrid grid = payload.erase() ? chunkInk.getFace(pos, payload.face()) : chunkInk.getOrCreateFace(pos, payload.face());
                    if (grid != null) {
                        int changedPixels = 0;

                        for (int index : payload.pixels()) {
                            int u = Math.floorMod(index, 32);
                            int v = Math.floorDiv(index, 32);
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
                        broadcastFaceUpdate(var16, pos, payload.face(), grid.isEmpty() ? null : grid);
                        if (changedPixels > 0) {
                            SealManager.onInkChanged(var16, pos, payload.face(), player);
                        }
                    }
                }
            }
        }
    }

    private static void payForInk(ServerPlayer player, int changedPixels) {
        int inkCost = Math.max(1, (changedPixels + 3) / 4);
        if (!InkInventoryHelper.consumeInk(player, inkCost)) {
            InkSupply supply = InkInventoryHelper.findActiveInk(player);
            if (supply.remainingInk() > 0) {
                InkInventoryHelper.consumeInk(player, supply.remainingInk());
            }
        }
    }

    private static void strokeSole(ServerPlayer player, InkNetwork.InkStrokePayload payload) {
        ItemStack boots = SoleInk.drawnBy(player);
        InkSupply supply = InkInventoryHelper.findActiveInk(player);
        if (boots != null && (payload.erase() || supply.hasInk())) {
            JoinedFeet.part(player);
            int[] changed = new int[]{0};
            SoleInk.edit(boots, payload.pos(), grid -> {
                for (int index : payload.pixels()) {
                    if (grid.setPixel(Math.floorMod(index, 32), Math.floorDiv(index, 32), payload.erase() ? InkType.EMPTY : supply.inkType())) {
                        changed[0]++;
                    }
                }
            });
            if (changed[0] > 0 && !payload.erase()) {
                payForInk(player, changed[0]);
            }
        }
    }

    private static void handleSoleGlide(InkNetwork.SoleGlidePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            JoinedFeet.glide(player, payload.gliding());
        }
    }

    private static void handleJoinFeet(InkNetwork.JoinFeetPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            if (payload.joined()) {
                JoinedFeet.join(player);
            } else {
                JoinedFeet.part(player);
            }
        }
    }

    private static void handleSubmitDrawing(InkNetwork.SubmitDrawingPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ServerLevel var17 = player.level();
            BlockPos anchor = payload.anchor();
            int gridSize = payload.gridSize();
            if ((gridSize == 1 || gridSize == 3 || gridSize == 5)
                && !(player.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) > 100.0)
                && (player.getMainHandItem().getItem() instanceof MagicPenItem || player.getOffhandItem().getItem() instanceof MagicPenItem)) {
                PlayerMasteryData data = ((PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY)).copy();
                com.witchatelier.core.magic.SymbolCatalog.Entry symbol = SymbolCatalog.find(payload.symbolId()).orElse(null);
                if (symbol != null && data.isKnown(symbol.id())) {
                    double precision = FocusDrawing.score(var17, anchor, payload.face(), gridSize, symbol.id());
                    String score = formatPercent(precision);
                    List<InkFaceGrid> drawing = FocusDrawing.inkedFaces(var17, anchor, payload.face(), gridSize);
                    if (drawing.stream().anyMatch(InkFaceGrid::isTraced)) {
                        player.sendOverlayMessage(
                            Component.translatable("message.witch_atelier.mastery.traced", symbol.displayName(), score).withStyle(ChatFormatting.GRAY)
                        );
                    } else {
                        boolean counted = drawing.stream().noneMatch(InkFaceGrid::isPracticed) && data.progress().countHandDrawing(symbol.id(), precision);
                        PracticeOutcome outcome = data.progress().recordPractice(symbol.id(), precision);
                        int drawings = data.progress().handDrawings(symbol.id());
                        if (!outcome.passed()) {
                            boolean mastered = outcome.required() <= 0.0;
                            if (counted) {
                                player.setData(ModAttachments.PLAYER_MASTERY, data);
                                syncMasteryToPlayer(player);
                                if (mastered) {
                                    clearDrawing(var17, anchor, payload.face(), gridSize);
                                } else {
                                    drawing.forEach(grid -> grid.setPracticed(true));
                                    FocusDrawing.positions(anchor, payload.face(), gridSize)
                                        .stream()
                                        .filter(var17::isLoaded)
                                        .forEach(pos -> var17.getChunkAt(pos).markUnsaved());
                                }

                                var17.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
                            }

                            Component message = mastered
                                ? Component.translatable("message.witch_atelier.mastery.score", symbol.displayName(), score)
                                : Component.translatable("message.witch_atelier.mastery.failed", symbol.displayName(), score, formatPercent(outcome.required()));
                            player.sendOverlayMessage(
                                counted
                                    ? Component.empty()
                                        .append(message)
                                        .append(Component.translatable("message.witch_atelier.mastery.practiced", drawings))
                                        .withStyle(ChatFormatting.AQUA)
                                    : message.copy().withStyle(ChatFormatting.GRAY)
                            );
                        } else {
                            player.setData(ModAttachments.PLAYER_MASTERY, data);
                            syncMasteryToPlayer(player);
                            clearDrawing(var17, anchor, payload.face(), gridSize);
                            var17.playSound(
                                null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, outcome.newlyMastered() ? 1.0F : 1.6F
                            );
                            player.sendOverlayMessage(
                                outcome.newlyMastered()
                                    ? Component.translatable("message.witch_atelier.mastery.unlocked", symbol.displayName(), score)
                                        .withStyle(ChatFormatting.GOLD)
                                    : Component.translatable(
                                            "message.witch_atelier.mastery.progress", symbol.displayName(), score, outcome.stage(), MasteryProgress.MAX_STAGE
                                        )
                                        .withStyle(ChatFormatting.AQUA)
                            );
                        }
                    }
                }
            }
        }
    }

    private static void clearDrawing(ServerLevel level, BlockPos anchor, Direction face, int gridSize) {
        for (BlockPos pos : FocusDrawing.positions(anchor, face, gridSize)) {
            if (level.isLoaded(pos)) {
                clearFace(level, pos, face);
            }
        }
    }

    private static void handleTraceSymbol(InkNetwork.TraceSymbolPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            AutoTracer.start(player, payload);
        }
    }

    public static String formatPercent(double percent) {
        double floored = Math.floor(percent * 1000.0) / 1000.0;
        String text = String.format(Locale.ROOT, "%.3f", floored);
        return text.replaceAll("\\.?0+$", "");
    }

    private static void clearFace(ServerLevel level, BlockPos pos, Direction face) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (((ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK)).removeFace(pos, face)) {
            chunk.markUnsaved();
            broadcastFaceUpdate(level, pos, face, null);
        }
    }

    private static void handleClearFace(InkNetwork.ClearFaceInkPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ServerLevel var6 = player.level();
            BlockPos pos = payload.pos();
            if (SoleInk.isSole(pos)) {
                ItemStack boots = SoleInk.drawnBy(player);
                if (boots != null) {
                    JoinedFeet.part(player);
                    SoleInk.edit(boots, pos, InkFaceGrid::clear);
                }
            } else if (!(player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 100.0) && var6.isLoaded(pos)) {
                clearFace(var6, pos, payload.face());
                SealManager.onInkChanged(var6, pos, payload.face(), player);
            }
        }
    }

    public static void broadcastFaceUpdate(ServerLevel level, BlockPos pos, Direction face, InkFaceGrid grid) {
        byte[] raw = grid != null && !grid.isEmpty() ? grid.rawPixels() : new byte[0];
        int precision = grid == null ? 100 : grid.precisionScore();
        boolean engraved = grid != null && grid.isEngraved();
        PacketDistributor.sendToPlayersTrackingChunk(
            level, ChunkPos.containing(pos), new InkNetwork.FaceInkUpdatePayload(pos.immutable(), face, raw, precision, engraved), new CustomPacketPayload[0]
        );
    }

    public static void sendChunkInkToPlayer(ServerPlayer player, LevelChunk chunk) {
        ChunkInkData data = (ChunkInkData)chunk.getData(ModAttachments.CHUNK_INK);
        if (!data.isEmpty()) {
            List<InkNetwork.FaceInkUpdatePayload> list = new ArrayList<>();

            for (Entry<FaceKey, InkFaceGrid> entry : data.faces().entrySet()) {
                InkFaceGrid grid = entry.getValue();
                if (!grid.isEmpty()) {
                    list.add(
                        new InkNetwork.FaceInkUpdatePayload(
                            entry.getKey().pos(), entry.getKey().face(), grid.rawPixels(), grid.precisionScore(), grid.isEngraved()
                        )
                    );
                }
            }

            if (!list.isEmpty()) {
                ChunkPos cp = chunk.getPos();
                PacketDistributor.sendToPlayer(player, new InkNetwork.ChunkInkSyncPayload(cp.x(), cp.z(), list), new CustomPacketPayload[0]);
            }
        }
    }

    public static void syncMasteryToPlayer(ServerPlayer player) {
        PlayerMasteryData data = (PlayerMasteryData)player.getData(ModAttachments.PLAYER_MASTERY);
        PacketDistributor.sendToPlayer(player, new InkNetwork.MasterySyncPayload(data), new CustomPacketPayload[0]);
    }

    public record ChunkInkSyncPayload(int chunkX, int chunkZ, List<InkNetwork.FaceInkUpdatePayload> faces) implements CustomPacketPayload {
        public static final Type<InkNetwork.ChunkInkSyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "chunk_ink_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.ChunkInkSyncPayload> STREAM_CODEC = new StreamCodec<RegistryFriendlyByteBuf, InkNetwork.ChunkInkSyncPayload>() {
            public InkNetwork.ChunkInkSyncPayload decode(RegistryFriendlyByteBuf buf) {
                int cx = buf.readVarInt();
                int cz = buf.readVarInt();
                int count = Math.min(4096, buf.readVarInt());
                List<InkNetwork.FaceInkUpdatePayload> faces = new ArrayList<>(count);

                for (int i = 0; i < count; i++) {
                    faces.add(InkNetwork.FaceInkUpdatePayload.STREAM_CODEC.decode(buf));
                }

                return new InkNetwork.ChunkInkSyncPayload(cx, cz, faces);
            }

            public void encode(RegistryFriendlyByteBuf buf, InkNetwork.ChunkInkSyncPayload p) {
                buf.writeVarInt(p.chunkX);
                buf.writeVarInt(p.chunkZ);
                buf.writeVarInt(p.faces.size());

                for (InkNetwork.FaceInkUpdatePayload face : p.faces) {
                    InkNetwork.FaceInkUpdatePayload.STREAM_CODEC.encode(buf, face);
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ClearFaceInkPayload(BlockPos pos, Direction face) implements CustomPacketPayload {
        public static final Type<InkNetwork.ClearFaceInkPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "clear_face_ink"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.ClearFaceInkPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            InkNetwork.ClearFaceInkPayload::pos,
            Direction.STREAM_CODEC,
            InkNetwork.ClearFaceInkPayload::face,
            InkNetwork.ClearFaceInkPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record FaceInkUpdatePayload(BlockPos pos, Direction face, byte[] pixels, int precision, boolean engraved) implements CustomPacketPayload {
        public static final Type<InkNetwork.FaceInkUpdatePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "face_ink_update"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.FaceInkUpdatePayload> STREAM_CODEC = new StreamCodec<RegistryFriendlyByteBuf, InkNetwork.FaceInkUpdatePayload>() {
            public InkNetwork.FaceInkUpdatePayload decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                Direction face = Direction.STREAM_CODEC.decode(buf);
                byte[] pixels = InkNetwork.readPixels(buf);
                int precision = buf.readVarInt();
                boolean engraved = buf.readBoolean();
                return new InkNetwork.FaceInkUpdatePayload(pos, face, pixels, precision, engraved);
            }

            public void encode(RegistryFriendlyByteBuf buf, InkNetwork.FaceInkUpdatePayload p) {
                BlockPos.STREAM_CODEC.encode(buf, p.pos);
                Direction.STREAM_CODEC.encode(buf, p.face);
                InkNetwork.writePixels(buf, p.pixels);
                buf.writeVarInt(p.precision);
                buf.writeBoolean(p.engraved);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record InkStrokePayload(BlockPos pos, Direction face, int[] pixels, boolean erase, int precision) implements CustomPacketPayload {
        public static final Type<InkNetwork.InkStrokePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "ink_stroke"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.InkStrokePayload> STREAM_CODEC = new StreamCodec<RegistryFriendlyByteBuf, InkNetwork.InkStrokePayload>() {
            public InkNetwork.InkStrokePayload decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                Direction face = Direction.STREAM_CODEC.decode(buf);
                int[] pixels = buf.readVarIntArray(1024);
                boolean erase = buf.readBoolean();
                int precision = buf.readVarInt();
                return new InkNetwork.InkStrokePayload(pos, face, pixels, erase, precision);
            }

            public void encode(RegistryFriendlyByteBuf buf, InkNetwork.InkStrokePayload p) {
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

    public record JoinFeetPayload(boolean joined) implements CustomPacketPayload {
        public static final Type<InkNetwork.JoinFeetPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "join_feet"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.JoinFeetPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, InkNetwork.JoinFeetPayload::joined, InkNetwork.JoinFeetPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record MasterySyncPayload(PlayerMasteryData data) implements CustomPacketPayload {
        public static final Type<InkNetwork.MasterySyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "mastery_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.MasterySyncPayload> STREAM_CODEC = StreamCodec.composite(
            PlayerMasteryData.STREAM_CODEC, InkNetwork.MasterySyncPayload::data, InkNetwork.MasterySyncPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SoleGlidePayload(boolean gliding) implements CustomPacketPayload {
        public static final Type<InkNetwork.SoleGlidePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "sole_glide"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.SoleGlidePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, InkNetwork.SoleGlidePayload::gliding, InkNetwork.SoleGlidePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SoleThrustPayload(SoleThrust thrust) implements CustomPacketPayload {
        public static final Type<InkNetwork.SoleThrustPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "sole_thrust"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.SoleThrustPayload> STREAM_CODEC = StreamCodec.composite(
            SoleThrust.STREAM_CODEC, InkNetwork.SoleThrustPayload::thrust, InkNetwork.SoleThrustPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SpellEndPayload(int id) implements CustomPacketPayload {
        public static final Type<InkNetwork.SpellEndPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "spell_end"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.SpellEndPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InkNetwork.SpellEndPayload::id, InkNetwork.SpellEndPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SpellVisualPayload(int id, int wearer, boolean gliding, Vec3 center, Direction face, int age, Shape shape) implements CustomPacketPayload {
        public static final Type<InkNetwork.SpellVisualPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "spell_visual"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.SpellVisualPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> payload.write(buf), InkNetwork.SpellVisualPayload::read
        );

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(this.id);
            buf.writeVarInt(this.wearer);
            buf.writeBoolean(this.gliding);
            Vec3.STREAM_CODEC.encode(buf, this.center);
            Direction.STREAM_CODEC.encode(buf, this.face);
            buf.writeVarInt(this.age);
            buf.writeEnum(this.shape.kind());
            buf.writeVarInt(this.shape.element() == null ? 0 : this.shape.element().ordinal() + 1);
            buf.writeFloat((float)this.shape.ring());
            buf.writeFloat((float)this.shape.size());
            buf.writeFloat((float)this.shape.power());
            buf.writeFloat((float)this.shape.spin());
            buf.writeFloat((float)this.shape.inwards());
            buf.writeFloat((float)this.shape.aim().x());
            buf.writeFloat((float)this.shape.aim().y());
            buf.writeFloat((float)this.shape.aim().z());
        }

        private static InkNetwork.SpellVisualPayload read(RegistryFriendlyByteBuf buf) {
            int id = buf.readVarInt();
            int wearer = buf.readVarInt();
            boolean gliding = buf.readBoolean();
            Vec3 center = Vec3.STREAM_CODEC.decode(buf);
            Direction face = Direction.STREAM_CODEC.decode(buf);
            int age = buf.readVarInt();
            Kind kind = buf.readEnum(Kind.class);
            int element = buf.readVarInt();
            if (element >= 0 && element <= SpellElement.values().length) {
                return new InkNetwork.SpellVisualPayload(
                    id,
                    wearer,
                    gliding,
                    center,
                    face,
                    age,
                    new Shape(
                        kind,
                        element == 0 ? null : SpellElement.values()[element - 1],
                        buf.readFloat(),
                        buf.readFloat(),
                        buf.readFloat(),
                        buf.readFloat(),
                        buf.readFloat(),
                        new Point(buf.readFloat(), buf.readFloat(), buf.readFloat()),
                        false
                    )
                );
            } else {
                throw new DecoderException("Unknown spell element " + element);
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SubmitDrawingPayload(BlockPos anchor, Direction face, int gridSize, String symbolId) implements CustomPacketPayload {
        public static final Type<InkNetwork.SubmitDrawingPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "submit_drawing"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.SubmitDrawingPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            InkNetwork.SubmitDrawingPayload::anchor,
            Direction.STREAM_CODEC,
            InkNetwork.SubmitDrawingPayload::face,
            ByteBufCodecs.VAR_INT,
            InkNetwork.SubmitDrawingPayload::gridSize,
            ByteBufCodecs.stringUtf8(64),
            InkNetwork.SubmitDrawingPayload::symbolId,
            InkNetwork.SubmitDrawingPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record TraceSymbolPayload(BlockPos anchor, Direction face, String symbolId, int version, int angle, int originU, int originV)
        implements CustomPacketPayload {
        public static final Type<InkNetwork.TraceSymbolPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("witch_atelier", "trace_symbol"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InkNetwork.TraceSymbolPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            InkNetwork.TraceSymbolPayload::anchor,
            Direction.STREAM_CODEC,
            InkNetwork.TraceSymbolPayload::face,
            ByteBufCodecs.stringUtf8(64),
            InkNetwork.TraceSymbolPayload::symbolId,
            ByteBufCodecs.VAR_INT,
            InkNetwork.TraceSymbolPayload::version,
            ByteBufCodecs.VAR_INT,
            InkNetwork.TraceSymbolPayload::angle,
            ByteBufCodecs.VAR_INT,
            InkNetwork.TraceSymbolPayload::originU,
            ByteBufCodecs.VAR_INT,
            InkNetwork.TraceSymbolPayload::originV,
            InkNetwork.TraceSymbolPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
