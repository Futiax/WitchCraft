package com.witchatelier.mc.block.entity;

import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.mc.block.SpellDetectorBlock;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Remembers which elements reached it, and when, until the world is closed. */
public class SpellDetectorBlockEntity extends BlockEntity {
    /** Spells act every other tick at most. */
    private static final int INTERVAL = 2;
    /** An element felt less than that long ago still counts as there: some only strike now and then. */
    private static final int LASTS = 12;

    /** Game time each element was last felt. */
    private final Map<SpellElement, Long> felt = new EnumMap<>(SpellElement.class);
    private @Nullable SpellElement shown;

    public SpellDetectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPELL_DETECTOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SpellDetectorBlockEntity detector) {
        if (level.getGameTime() % INTERVAL != 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        SealManager.reaching(server, pos).forEach(detector::feel);
        long now = level.getGameTime();
        SpellElement latest = detector.felt.entrySet().stream().filter(e -> now - e.getValue() <= LASTS).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        boolean powered = latest != null;
        if (powered && latest != detector.shown) {
            detector.shown = latest;
            detector.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
        if (state.getValue(SpellDetectorBlock.POWERED) != powered) {
            level.setBlockAndUpdate(pos, state.setValue(SpellDetectorBlock.POWERED, powered));
        }
    }

    /** A spell of that element has just touched it. */
    public void feel(SpellElement element) {
        if (this.level != null) {
            this.felt.put(element, this.level.getGameTime());
        }
    }

    /** The last element that it felt. */
    public @Nullable SpellElement shown() {
        return this.shown;
    }

    public boolean hasFelt(SpellElement element) {
        return this.felt.containsKey(element);
    }

    /** What it felt since the world was opened, the latest first. */
    public List<Component> report() {
        List<Component> lines = new ArrayList<>();
        if (this.level == null || this.felt.isEmpty()) {
            return List.of(Component.translatable("message.witch_atelier.detector.nothing").withStyle(ChatFormatting.GRAY));
        }
        long now = this.level.getGameTime();
        this.felt.entrySet().stream().sorted(Map.Entry.<SpellElement, Long>comparingByValue().reversed()).forEach(e -> {
            Component name = Component.translatable("spell.witch_atelier.element." + e.getKey().symbolId());
            long ago = now - e.getValue();
            lines.add(ago <= LASTS ? Component.translatable("message.witch_atelier.detector.now", name).withStyle(ChatFormatting.GREEN)
                    : Component.translatable("message.witch_atelier.detector.before", name, ago / 20).withStyle(ChatFormatting.GRAY));
        });
        return lines;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        SpellElement before = this.shown;
        String id = input.getStringOr("element", "");
        this.shown = SpellElement.DRAWN.stream().filter(e -> e.symbolId().equals(id)).findFirst().orElse(null);
        if (this.level != null && this.level.isClientSide() && this.shown != before) {
            // Its color is read while the chunk is meshed
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.shown != null) {
            output.putString("element", this.shown.symbolId());
        }
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }
}
