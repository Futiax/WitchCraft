package com.witchatelier.mc.client.entity;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * What a mage wears, in one's own shapes: a tall pointed hat without a brim, a mantle with its shoulder cape, trousers under a sash,
 * and boots. It takes the pose of the armor model it stands in for, so it fits whoever wears armor.
 * <p>
 * The {@code attire} job of {@code tools} reads the calls to {@code piece} below to know what to paint, and where: keep one per line, with plain numbers.
 */
public final class MageAttireModel extends Model<HumanoidRenderState> {
    private static final List<String> LIMBS = List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg");
    /** The mantle hangs down whichever way its wearer bends. */
    private static final float HANGS_BACK = 0.8F;
    private static final float WIND_OF_WALKING = 0.55F;

    private final HumanoidModel<HumanoidRenderState> worn;

    private MageAttireModel(LayerDefinition shape, HumanoidModel<HumanoidRenderState> worn) {
        super(shape.bakeRoot(), RenderTypes::armorCutoutNoCull);
        this.worn = worn;
    }

    @Override
    public void setupAnim(HumanoidRenderState state) {
        super.setupAnim(state);
        this.worn.setupAnim(state);
        follow("head", this.worn.head);
        follow("body", this.worn.body);
        follow("right_arm", this.worn.rightArm);
        follow("left_arm", this.worn.leftArm);
        follow("right_leg", this.worn.rightLeg);
        follow("left_leg", this.worn.leftLeg);
        ModelPart body = this.root.getChild("body");
        if (body.hasChild("mantle")) {
            body.getChild("mantle").xRot += Math.min(1.0F, state.walkAnimationSpeed) * WIND_OF_WALKING - body.xRot * HANGS_BACK;
        }
        ModelPart head = this.root.getChild("head");
        if (head.hasChild("tassel")) {
            head.getChild("tassel").xRot -= Math.clamp(head.xRot, -1.0F, 1.0F);
        }
    }

    private void follow(String limb, ModelPart leader) {
        ModelPart part = this.root.getChild(limb);
        part.loadPose(leader.storePose());
        part.visible = leader.visible;
    }

    private static LayerDefinition hat() {
        MeshDefinition mesh = limbs();
        PartDefinition head = mesh.getRoot().getChild("head");
        piece(head, "band", 0, 0, -4.5F, -9, -4.5F, 9, 3, 9, 0.25F, 0, 0, 0, 0, 0, 0, false);
        piece(head, "stud", 124, 0, -0.5F, -9.6F, -5.3F, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, false);
        PartDefinition cone = piece(head, "cone", 36, 0, -4, -3, -4, 8, 3, 8, 0.1F, 0, -9.2F, 0, -0.04F, 0, 0.02F, false);
        PartDefinition middle = piece(cone, "middle", 68, 0, -3, -3, -3, 6, 3, 6, 0, 0, -3, 0, -0.06F, 0, 0.04F, false);
        PartDefinition high = piece(middle, "high", 92, 0, -2, -3, -2, 4, 3, 4, 0, 0, -3, 0, -0.08F, 0, 0.06F, false);
        piece(high, "tip", 108, 0, -1, -4, -1, 2, 4, 2, 0, 0, -3, 0, -0.12F, 0, 0.12F, false);
        // Sewn to the tip, but a child of the head, so that it hangs straight
        piece(head, "tassel", 120, 0, -0.5F, 0, -0.5F, 1, 5, 1, 0.1F, 2.7F, -21.4F, 2.1F, 0, 0, 0, false);
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition robe() {
        MeshDefinition mesh = limbs();
        PartDefinition body = mesh.getRoot().getChild("body");
        piece(body, "coat", 0, 12, -4, 0, -2, 8, 12, 4, 0.55F, 0, 0, 0, 0, 0, 0, false);
        piece(body, "cape", 24, 12, -4, 0, -2, 8, 5, 4, 1.05F, 0, 0.4F, 0, 0, 0, 0, false);
        piece(body, "mantle", 0, 28, -6, 0, 0, 12, 20, 1, 0, 0, 0.6F, 1.2F, 0.13F, 0, 0, false);
        PartDefinition rightArm = mesh.getRoot().getChild("right_arm");
        piece(rightArm, "right_sleeve", 64, 12, -3, -2, -2, 4, 11, 4, 0.4F, 0, 0, 0, 0, 0, 0, false);
        piece(rightArm, "right_shoulder", 48, 12, -3, -2, -2, 4, 5, 4, 1, 0, 0.4F, 0, 0, 0, 0, false);
        piece(rightArm, "right_cuff", 80, 12, -3, 6, -2, 4, 3, 4, 0.8F, 0, 0, 0, 0, 0, 0, false);
        PartDefinition leftArm = mesh.getRoot().getChild("left_arm");
        piece(leftArm, "left_sleeve", 64, 12, -1, -2, -2, 4, 11, 4, 0.4F, 0, 0, 0, 0, 0, 0, true);
        piece(leftArm, "left_shoulder", 48, 12, -1, -2, -2, 4, 5, 4, 1, 0, 0.4F, 0, 0, 0, 0, true);
        piece(leftArm, "left_cuff", 80, 12, -1, 6, -2, 4, 3, 4, 0.8F, 0, 0, 0, 0, 0, 0, true);
        // The skirt opens in the middle, and each half goes with its leg
        piece(mesh.getRoot().getChild("right_leg"), "right_skirt", 96, 12, -3, -1, -3, 5, 9, 6, 0.3F, 0, 0, 0, 0, 0, 0.05F, false);
        piece(mesh.getRoot().getChild("left_leg"), "left_skirt", 96, 12, -2, -1, -3, 5, 9, 6, 0.3F, 0, 0, 0, 0, 0, -0.05F, true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition leggings() {
        MeshDefinition mesh = limbs();
        PartDefinition body = mesh.getRoot().getChild("body");
        piece(body, "tunic", 0, 0, -4, 6, -2, 8, 6, 4, 0.35F, 0, 0, 0, 0, 0, 0, false);
        piece(body, "sash", 24, 0, -4, 9, -2, 8, 2, 4, 0.8F, 0, 0, 0, 0, 0, 0, false);
        piece(body, "buckle", 48, 0, -1, 9, -3.4F, 2, 2, 1, 0, 0, 0, 0, 0, 0, 0, false);
        piece(body, "pouch", 48, 4, 4.3F, 10, -1.5F, 2, 3, 3, 0, 0, 0, 0, 0, 0, -0.08F, false);
        piece(mesh.getRoot().getChild("right_leg"), "right_trouser", 0, 12, -2, 0, -2, 4, 12, 4, 0.3F, 0, 0, 0, 0, 0, 0, false);
        piece(mesh.getRoot().getChild("left_leg"), "left_trouser", 0, 12, -2, 0, -2, 4, 12, 4, 0.3F, 0, 0, 0, 0, 0, 0, true);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static LayerDefinition boots() {
        MeshDefinition mesh = limbs();
        PartDefinition rightLeg = mesh.getRoot().getChild("right_leg");
        piece(rightLeg, "right_shaft", 50, 28, -2, 6, -2, 4, 5, 4, 0.5F, 0, 0, 0, 0, 0, 0, false);
        piece(rightLeg, "right_turn", 66, 28, -2, 6, -2, 4, 1, 4, 0.85F, 0, 0, 0, 0, 0, 0, false);
        piece(rightLeg, "right_sole", 82, 28, -2, 11, -3, 4, 1, 5, 0.6F, 0, 0, 0, 0, 0, 0, false);
        piece(rightLeg, "right_toe", 102, 28, -2, 9, -3, 4, 2, 1, 0.45F, 0, 0, 0, 0, 0, 0, false);
        PartDefinition leftLeg = mesh.getRoot().getChild("left_leg");
        piece(leftLeg, "left_shaft", 50, 28, -2, 6, -2, 4, 5, 4, 0.5F, 0, 0, 0, 0, 0, 0, true);
        piece(leftLeg, "left_turn", 66, 28, -2, 6, -2, 4, 1, 4, 0.85F, 0, 0, 0, 0, 0, 0, true);
        piece(leftLeg, "left_sole", 82, 28, -2, 11, -3, 4, 1, 5, 0.6F, 0, 0, 0, 0, 0, 0, true);
        piece(leftLeg, "left_toe", 102, 28, -2, 9, -3, 4, 2, 1, 0.45F, 0, 0, 0, 0, 0, 0, true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static MeshDefinition limbs() {
        MeshDefinition mesh = new MeshDefinition();
        LIMBS.forEach(limb -> mesh.getRoot().addOrReplaceChild(limb, CubeListBuilder.create(), PartPose.ZERO));
        return mesh;
    }

    /** One box: its place on the texture, corner, size and margin, then the point it is fixed at and how it is turned. */
    private static PartDefinition piece(PartDefinition on, String name, int u, int v, float x, float y, float z, float width, float height, float depth, float margin,
                                        float atX, float atY, float atZ, float turnX, float turnY, float turnZ, boolean mirrored) {
        return on.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).mirror(mirrored).addBox(x, y, z, width, height, depth, new CubeDeformation(margin)),
                PartPose.offsetAndRotation(atX, atY, atZ, turnX, turnY, turnZ));
    }

    /** Has every piece of the attire worn with these shapes. */
    public static final class Extension implements IClientItemExtensions {
        /** Models are only posed when they are drawn: two kinds of wearers cannot share one. */
        private final Map<HumanoidModel<?>, Map<EquipmentSlot, MageAttireModel>> shapes = new HashMap<>();

        /** The game made new models for everyone. */
        public void forget() {
            this.shapes.clear();
        }

        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public Model getGenericArmorModel(ItemStack stack, EquipmentClientInfo.LayerType layer, Model original) {
            Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
            boolean grown = layer == EquipmentClientInfo.LayerType.HUMANOID || layer == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS;
            if (!grown || equippable == null || !equippable.slot().isArmor() || !(original instanceof HumanoidModel<?> worn)) {
                return original;
            }
            return this.shapes.computeIfAbsent(worn, wearer -> new EnumMap<>(EquipmentSlot.class))
                    .computeIfAbsent(equippable.slot(), slot -> new MageAttireModel(shape(slot), (HumanoidModel<HumanoidRenderState>) worn));
        }

        private static LayerDefinition shape(EquipmentSlot slot) {
            return switch (slot) {
                case HEAD -> hat();
                case CHEST -> robe();
                case LEGS -> leggings();
                default -> boots();
            };
        }
    }
}
