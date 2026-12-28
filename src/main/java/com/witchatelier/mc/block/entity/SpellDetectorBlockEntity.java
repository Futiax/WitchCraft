package com.witchatelier.mc.block.entity;

import com.witchatelier.core.magic.spell.DetectorCondition;
import com.witchatelier.core.magic.spell.SpellEffect;
import com.witchatelier.core.magic.spell.SpellElement;
import com.witchatelier.mc.block.SpellDetectorBlock;
import com.witchatelier.mc.magic.spell.SealManager;
import com.witchatelier.mc.registry.ModBlockEntities;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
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

/** Gives a signal while what it feels meets its condition. What it felt is forgotten when the world is closed. */
public class SpellDetectorBlockEntity extends BlockEntity {
    /** Spells act every other tick at most. */
    private static final int INTERVAL = 2;
    /** How long what it felt still counts, in ticks. Even now needs some: many spells only strike every half second. */
    public static final List<Integer> MEMORIES = List.of(12, 100, 1200);

    private DetectorCondition condition = DetectorCondition.NONE;
    private int memory = MEMORIES.getFirst();
    /** Game time each signal was last felt. */
    private final Map<String, Long> felt = new HashMap<>();
    private @Nullable SpellElement shown;
    /** What counts now, and what no longer does, as the client knows them. */
    private List<String> now = List.of();
    private List<String> before = List.of();

    public SpellDetectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPELL_DETECTOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SpellDetectorBlockEntity detector) {
        if (level.getGameTime() % INTERVAL == 0 && level instanceof ServerLevel server) {
            SealManager.feel(server, detector);
            detector.update(server, state);
        }
    }

    private void update(ServerLevel level, BlockState state) {
        List<String> now = this.felt.keySet().stream().filter(this::counts).sorted().toList();
        List<String> before = this.felt.keySet().stream().filter(signal -> !counts(signal)).sorted().toList();
        SpellElement latest = Arrays.stream(SpellElement.values()).filter(e -> now.contains(e.symbolId()))
                .max(Comparator.comparingLong(e -> this.felt.get(e.symbolId()))).orElse(this.shown);
        if (latest != this.shown || !now.equals(this.now) || !before.equals(this.before)) {
            this.shown = latest;
            this.now = now;
            this.before = before;
            sync();
        }
        boolean powered = this.condition.holds(now::contains);
        if (state.getValue(SpellDetectorBlock.POWERED) != powered) {
            level.setBlockAndUpdate(this.worldPosition, state.setValue(SpellDetectorBlock.POWERED, powered));
        }
    }

    private void sync() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private boolean counts(String signal) {
        Long time = this.felt.get(signal);
        return time != null && this.level != null && this.level.getGameTime() - time <= this.memory;
    }

    /** A spell of that element has just touched it. */
    public void feel(@Nullable SpellElement element) {
        feel(DetectorCondition.ANY);
        if (element != null) {
            feel(element.symbolId());
        }
    }

    /** A spell has just done that to it. */
    public void feel(SpellEffect effect) {
        feel(effect.id());
    }

    private void feel(String signal) {
        if (this.level != null) {
            this.felt.put(signal, this.level.getGameTime());
        }
    }

    public void set(DetectorCondition condition, int memory) {
        this.condition = condition;
        this.memory = memory;
        sync();
    }

    public void forget() {
        this.felt.clear();
    }

    public DetectorCondition condition() {
        return this.condition;
    }

    /** One of {@link #MEMORIES}, unless a command says otherwise. */
    public int memory() {
        return this.memory;
    }

    /** Signals that count now. */
    public List<String> now() {
        return this.now;
    }

    /** Those that did since the world was opened, or since it was told to forget. */
    public List<String> before() {
        return this.before;
    }

    /** The last element that it felt. */
    public @Nullable SpellElement shown() {
        return this.shown;
    }

    public boolean hasFelt(SpellElement element) {
        return this.felt.containsKey(element.symbolId());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.condition = Objects.requireNonNullElse(DetectorCondition.parse(input.getStringOr("condition", "")), DetectorCondition.NONE);
        this.memory = Math.max(MEMORIES.getFirst(), input.getIntOr("memory", 0));
        SpellElement before = this.shown;
        String id = input.getStringOr("element", "");
        this.shown = Arrays.stream(SpellElement.values()).filter(e -> e.symbolId().equals(id)).findFirst().orElse(null);
        // Only sent to the client, never saved
        this.now = words(input.getStringOr("now", ""));
        this.before = words(input.getStringOr("before", ""));
        if (this.level != null && this.level.isClientSide() && this.shown != before) {
            // Its color is read while the chunk is meshed
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    private static List<String> words(String text) {
        return text.isEmpty() ? List.of() : List.of(text.split(" "));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.condition.lines().isEmpty()) {
            output.putString("condition", this.condition.toString());
        }
        output.putInt("memory", this.memory);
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
        CompoundTag tag = saveCustomOnly(registries);
        tag.putString("now", String.join(" ", this.now));
        tag.putString("before", String.join(" ", this.before));
        return tag;
    }
}
