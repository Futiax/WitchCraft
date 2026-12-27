package com.witchatelier.mc.registry;

import com.witchatelier.mc.WitchAtelierMod;
import com.witchatelier.mc.magic.ChunkInkData;
import com.witchatelier.mc.magic.GroundTraces;
import com.witchatelier.mc.magic.PlayerMasteryData;
import com.witchatelier.mc.magic.spell.ConjuredBlocks;
import com.witchatelier.mc.magic.spell.CrushedBlocks;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, WitchAtelierMod.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ChunkInkData>> CHUNK_INK =
            ATTACHMENTS.register("chunk_ink", () -> AttachmentType.builder(ChunkInkData::new)
                    .serialize(ChunkInkData.MAP_CODEC)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ConjuredBlocks>> CONJURED =
            ATTACHMENTS.register("conjured", () -> AttachmentType.builder(() -> new ConjuredBlocks())
                    .serialize(ConjuredBlocks.MAP_CODEC)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CrushedBlocks>> CRUSHED =
            ATTACHMENTS.register("crushed", () -> AttachmentType.builder(() -> new CrushedBlocks())
                    .serialize(CrushedBlocks.MAP_CODEC)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<GroundTraces>> TRACES =
            ATTACHMENTS.register("traces", () -> AttachmentType.builder(() -> new GroundTraces())
                    .serialize(GroundTraces.MAP_CODEC)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerMasteryData>> PLAYER_MASTERY =
            ATTACHMENTS.register("player_mastery", () -> AttachmentType.builder(() -> new PlayerMasteryData())
                    .serialize(PlayerMasteryData.MAP_CODEC)
                    .copyOnDeath()
                    .sync(PlayerMasteryData.STREAM_CODEC)
                    .build());

    private ModAttachments() {
    }
}
