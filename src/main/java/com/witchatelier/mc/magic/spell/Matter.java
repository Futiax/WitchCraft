package com.witchatelier.mc.magic.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.witchatelier.core.magic.spell.Conduction;
import com.witchatelier.core.magic.spell.Current;
import com.witchatelier.mc.WitchAtelierMod;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * How well a block or a fluid lets heat and electricity through. Data packs give these, in
 * {@code data/witch_atelier/data_maps/block/matter.json} and {@code .../fluid/matter.json}: what is not there lets nothing through.
 *
 * @param heatResistance     for one block
 * @param heatCapacity       of one block, in millions of joules per degree
 * @param electricResistance for one block, in ohms: 1 for water
 * @param cooling            what the blocks around a fluid lose to it, {@link com.witchatelier.core.magic.spell.Conduction#AIR} for air
 * @param hottest            temperature that it does not go over, such as that at which water boils
 */
@EventBusSubscriber(modid = WitchAtelierMod.MOD_ID)
public record Matter(double heatResistance, double heatCapacity, double electricResistance, double cooling, double hottest) {
    /** Most heat resistance of what is worth following: a bit over that of water. */
    private static final double CONDUCTS_HEAT = 5.0;
    /** Lets nothing through. */
    public static final Matter INSULATOR = new Matter(Double.POSITIVE_INFINITY, 2.0, Double.POSITIVE_INFINITY, 0.0, Double.POSITIVE_INFINITY);
    private static final Codec<Double> POSITIVE = Codec.doubleRange(0.001, Double.MAX_VALUE);
    private static final Codec<Matter> CODEC = RecordCodecBuilder.create(matter -> matter.group(
            POSITIVE.optionalFieldOf("heat_resistance", INSULATOR.heatResistance).forGetter(Matter::heatResistance),
            POSITIVE.optionalFieldOf("heat_capacity", INSULATOR.heatCapacity).forGetter(Matter::heatCapacity),
            POSITIVE.optionalFieldOf("electric_resistance", INSULATOR.electricResistance).forGetter(Matter::electricResistance),
            POSITIVE.optionalFieldOf("cooling", INSULATOR.cooling).forGetter(Matter::cooling),
            Codec.DOUBLE.optionalFieldOf("max_temperature", INSULATOR.hottest).forGetter(Matter::hottest)).apply(matter, Matter::new));
    private static final Identifier ID = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "matter");
    // Players see them in the tooltips
    private static final DataMapType<Block, Matter> BLOCKS = DataMapType.builder(ID, Registries.BLOCK, CODEC).synced(CODEC, false).build();
    private static final DataMapType<Fluid, Matter> FLUIDS = DataMapType.builder(ID, Registries.FLUID, CODEC).synced(CODEC, false).build();

    @SubscribeEvent
    static void onRegister(RegisterDataMapTypesEvent event) {
        event.register(BLOCKS);
        event.register(FLUIDS);
    }

    /** In a block that holds a fluid, heat and electricity go through whichever is easier. */
    public static Matter of(BlockState state) {
        Matter block = state.typeHolder().getData(BLOCKS);
        Matter fluid = state.getFluidState().isEmpty() ? null : state.getFluidState().typeHolder().getData(FLUIDS);
        if (block == null || fluid == null) {
            return block != null ? block : fluid != null ? fluid : INSULATOR;
        }
        return new Matter(Math.min(block.heatResistance, fluid.heatResistance), Math.max(block.heatCapacity, fluid.heatCapacity),
                Math.min(block.electricResistance, fluid.electricResistance), Math.max(block.cooling, fluid.cooling),
                block.conductsHeat() ? block.hottest : fluid.hottest);
    }

    /** For the tooltips and {@code /atelier debug}. */
    public List<Component> describe() {
        List<Component> lines = new ArrayList<>();
        lines.add(this.heatResistance < Double.POSITIVE_INFINITY ? Component.translatable("matter.witch_atelier.heat", number(this.heatResistance), number(this.heatCapacity))
                : Component.translatable("matter.witch_atelier.heat.none"));
        lines.add(this.electricResistance < Double.POSITIVE_INFINITY ? Component.translatable("matter.witch_atelier.electricity", prefixed(this.electricResistance))
                : Component.translatable("matter.witch_atelier.electricity.none"));
        if (this.cooling > 0.0) {
            lines.add(Component.translatable("matter.witch_atelier.cooling", number(this.cooling / Conduction.AIR)));
        }
        if (this.hottest < Double.POSITIVE_INFINITY) {
            lines.add(Component.translatable("matter.witch_atelier.max_temperature", number(this.hottest)));
        }
        return lines;
    }

    /** With the prefix of its unit, such as 10.5 k. */
    static String prefixed(double value) {
        return value >= 1.0E12 ? number(value / 1.0E12) + " T" : value >= 1.0E9 ? number(value / 1.0E9) + " G" : value >= 1.0E6 ? number(value / 1.0E6) + " M" : value >= 1000.0 ? number(value / 1000.0) + " k" : number(value) + " ";
    }

    static String number(double value) {
        return BigDecimal.valueOf(value).round(new MathContext(3)).stripTrailingZeros().toPlainString();
    }

    /** Well enough for heat to go on to the next block. In stone or in wood, it stays on the surface. */
    boolean conductsHeat() {
        return this.heatResistance <= CONDUCTS_HEAT;
    }

    /** Well enough for lightning to get through a block of it. */
    boolean conductsElectricity() {
        return this.electricResistance <= Current.MOST;
    }
}
