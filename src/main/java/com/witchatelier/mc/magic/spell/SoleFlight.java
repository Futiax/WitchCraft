package com.witchatelier.mc.magic.spell;

import com.witchatelier.mc.WitchAtelierMod;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.common.NeoForgeMod;

/** Lets whoever has a seal under their feet fly the way one does with an elytra, except that they have no wings to hold them up. */
public final class SoleFlight {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(WitchAtelierMod.MOD_ID, "sole_flight");

    private SoleFlight() {
    }

    /** The game tells the wearer's client, and ends the flight by itself once nothing allows it any more. */
    static void allow(LivingEntity entity, boolean allowed) {
        AttributeInstance gliding = entity.getAttribute(NeoForgeMod.GLIDING_FLIGHT);
        if (gliding == null || allowed == gliding.hasModifier(ID)) {
            return;
        }
        if (allowed) {
            gliding.addTransientModifier(new AttributeModifier(ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
        } else {
            gliding.removeModifier(ID);
        }
    }

    /** Whether something they wear glides, such as an elytra. */
    public static boolean hasWings(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (LivingEntity.canGlideUsing(entity.getItemBySlot(slot), slot)) {
                return true;
            }
        }
        return false;
    }

    /** Whether only the seal keeps them in the air. */
    public static boolean isWingless(LivingEntity entity) {
        AttributeInstance gliding = entity.getAttribute(NeoForgeMod.GLIDING_FLIGHT);
        return gliding != null && gliding.hasModifier(ID) && !hasWings(entity);
    }
}
