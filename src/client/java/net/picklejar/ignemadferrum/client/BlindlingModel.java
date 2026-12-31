package net.picklejar.ignemadferrum.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.picklejar.ignemadferrum.client.anim.BoneAnimations;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class BlindlingModel extends EntityModel<BlindlingRenderer.State> {
    private static final Map<String, String> BONES = Map.ofEntries(
            Map.entry("body", "full"), Map.entry("head", "body"), Map.entry("jaw", "head"),
            Map.entry("left_arm", "body"), Map.entry("left_arm_down", "left_arm"),
            Map.entry("left_finger1", "left_arm_down"), Map.entry("left_finger2", "left_arm_down"),
            Map.entry("left_finger3", "left_arm_down"), Map.entry("big_finger_left", "left_arm_down"),
            Map.entry("right_arm", "body"), Map.entry("right_arm_down", "right_arm"),
            Map.entry("right_finger1", "right_arm_down"), Map.entry("right_finger2", "right_arm_down"),
            Map.entry("right_finger3", "right_arm_down"), Map.entry("big_finger_right", "right_arm_down"),
            Map.entry("left_leg", "full"), Map.entry("left_leg_down", "left_leg"), Map.entry("left_foot", "left_leg_down"),
            Map.entry("right_leg", "full"), Map.entry("right_leg_down", "right_leg"), Map.entry("right_foot", "right_leg_down"));
    private static final float WALK_STEP = 1.125F;
    private static final float RUN_STEP = 2.16F;
    private static final float CLIMB_STEP = 0.7F;
    private static final float RUN_LENGTH = 0.6F;
    private static final float HIT = 0.39F;
    private static final float ATTACK_LENGTH = 0.8F;

    private final Map<String, ModelPart> bones = new HashMap<>();

    public BlindlingModel(ModelPart root) {
        super(root);
        bones.put("full", root.getChild("full"));
        BONES.keySet().forEach(this::bone);
    }

    private ModelPart bone(String name) {
        ModelPart known = bones.get(name);
        if (known == null) {
            known = bone(BONES.get(name)).getChild(name);
            bones.put(name, known);
        }
        return known;
    }

    @Override
    public void setupAnim(BlindlingRenderer.State state) {
        super.setupAnim(state);
        float rest = 1;
        if (state.gesture != null) {
            apply(state.gesture, state.gestureSeconds, state.gestureWeight);
            rest -= state.gestureWeight;
        }
        if (state.before != null) {
            float weight = Math.min(rest, state.beforeWeight);
            apply(state.before, state.beforeSeconds, weight);
            rest -= weight;
        }
        if (state.climbing || state.clinging) {
            apply(state.clinging ? "blindling_cling" : "blindling_climb", state.clinging ? state.ageInTicks / 20 : state.climbed / CLIMB_STEP, rest);
            return;
        }
        if (state.attack >= 0) {
            float done = state.attack;
            float seconds = done < state.hitAt ? done / state.hitAt * HIT : HIT + (done - state.hitAt) / (1 - state.hitAt) * (ATTACK_LENGTH - HIT);
            float weight = rest * Math.min(1, Math.min(done / 0.08F, (1 - done) / 0.08F));
            apply(state.leftPaw ? "blindling_attack_left" : "blindling_attack", seconds, weight);
            rest -= weight;
        }
        float moving = Mth.clamp(state.pace / 0.04F, 0, 1);
        float running = Mth.clamp((state.pace - 0.11F) / 0.07F, 0, 1);
        apply("blindling_idle", state.ageInTicks / 20, rest * (1 - moving));
        apply("blindling_walk", state.gait / WALK_STEP, rest * moving * (1 - running));
        apply("blindling_run", state.gait / RUN_STEP * RUN_LENGTH, rest * moving * running);
        look(state, rest);
    }

    private void look(BlindlingRenderer.State state, float weight) {
        ModelPart full = bones.get("full");
        ModelPart body = bones.get("body");
        ModelPart head = bones.get("head");
        Quaternionf above = new Quaternionf().rotationZYX(full.zRot, full.yRot, full.xRot)
                .mul(new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot));
        Quaternionf turn = new Quaternionf().rotationZYX(0, Mth.clamp(state.yRot, -70, 70) * Mth.DEG_TO_RAD * weight,
                Mth.clamp(state.xRot, -40, 40) * Mth.DEG_TO_RAD * weight);
        Vector3f turned = new Quaternionf(above).invert().mul(turn).mul(above)
                .mul(new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot)).getEulerAnglesZYX(new Vector3f());
        head.xRot = turned.x;
        head.yRot = turned.y;
        head.zRot = turned.z;
    }

    private void apply(String name, float seconds, float weight) {
        BoneAnimations.Animation animation = BoneAnimations.get(name);
        if (animation == null || weight <= 0.001F) {
            return;
        }
        float at = animation.loop ? Mth.positiveModulo(seconds, animation.length) : Math.max(0, seconds);
        for (Map.Entry<String, ModelPart> bone : bones.entrySet()) {
            BoneAnimations.BonePose pose = animation.sample(bone.getKey(), at);
            if (pose == null) {
                continue;
            }
            ModelPart part = bone.getValue();
            if (pose.rotation() != null) {
                part.xRot -= pose.rotation()[0] * Mth.DEG_TO_RAD * weight;
                part.yRot -= pose.rotation()[1] * Mth.DEG_TO_RAD * weight;
                part.zRot += pose.rotation()[2] * Mth.DEG_TO_RAD * weight;
            }
            if (pose.position() != null) {
                part.x -= pose.position()[0] * weight;
                part.y -= pose.position()[1] * weight;
                part.z += pose.position()[2] * weight;
            }
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition full = root.addOrReplaceChild("full", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 25.0F, 7.0F, -0.1745F, 0.0F, 0.0F));
        PartDefinition body = full.addOrReplaceChild("body", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -15.8958F, 2.5264F, 1.2654F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_1", CubeListBuilder.create()
                .texOffs(0, 68).addBox(-2.368F, -2.924F, -2.35F, 5.0F, 8.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, -1.5006F, -0.324F, -0.4363F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_2", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-4.488F, -6.094F, -3.478F, 9.0F, 6.0F, 10.0F),
                PartPose.offsetAndRotation(0.0F, -9.0863F, -2.3661F, 0.2182F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_3", CubeListBuilder.create()
                .texOffs(68, 58).addBox(-2.368F, -2.394F, -1.692F, 5.0F, 7.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, -7.1546F, -1.1487F, 0.2182F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_4", CubeListBuilder.create()
                .texOffs(40, 93).addBox(-2.248F, -5.334F, -1.692F, 3.0F, 9.0F, 4.0F),
                PartPose.offsetAndRotation(1.0F, -7.1546F, 0.7312F, 0.2182F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_5", CubeListBuilder.create()
                .texOffs(38, 15).addBox(-3.428F, -0.394F, -4.512F, 7.0F, 5.0F, 9.0F),
                PartPose.offsetAndRotation(0.0F, -16.1109F, -5.2322F, 0.8727F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_6", CubeListBuilder.create()
                .texOffs(38, 43).mirror().addBox(-1.308F, -4.334F, -4.888F, 3.0F, 8.0F, 9.0F).mirror(false),
                PartPose.offsetAndRotation(4.0698F, -12.3825F, -2.3247F, 0.211F, -0.056F, 0.2559F));
        body.addOrReplaceChild("cube_7", CubeListBuilder.create()
                .texOffs(38, 43).addBox(-1.308F, -4.334F, -4.888F, 3.0F, 8.0F, 9.0F),
                PartPose.offsetAndRotation(-4.0698F, -12.3825F, -2.3247F, 0.211F, 0.056F, -0.2559F));
        body.addOrReplaceChild("cube_8", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-2.398F, -0.134F, -2.32F, 5.0F, 9.0F, 5.0F, new CubeDeformation(0.5F)),
                PartPose.offsetAndRotation(0.0F, -4.4406F, 0.616F, -0.2618F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_9", CubeListBuilder.create()
                .texOffs(38, 29).addBox(-3.443F, -0.409F, -4.497F, 7.0F, 5.0F, 9.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -16.1109F, -4.2922F, 0.9599F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_10", CubeListBuilder.create()
                .texOffs(0, 31).addBox(-4.503F, -2.819F, -4.92F, 9.0F, 6.0F, 10.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -12.6835F, -0.3991F, 0.3927F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_11", CubeListBuilder.create()
                .texOffs(70, 26).addBox(-5.548F, -6.744F, 0.235F, 11.0F, 9.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, -11.9483F, 3.5021F, 0.6109F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_12", CubeListBuilder.create()
                .texOffs(88, 61).addBox(-5.548F, -6.094F, 0.846F, 11.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, -14.1464F, 5.7667F, 0.9599F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_13", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8.728F, 0.0F, -7.332F, 17.0F, 0.0F, 15.0F),
                PartPose.offsetAndRotation(0.0F, -15.5621F, -4.4212F, 0.8727F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_14", CubeListBuilder.create()
                .texOffs(92, 30).addBox(-5.548F, -5.436F, 1.692F, 11.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, -15.7252F, 5.1508F, 1.3963F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_15", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8.728F, 0.0F, -5.452F, 17.0F, 0.0F, 15.0F),
                PartPose.offsetAndRotation(0.0F, -15.5621F, -6.3012F, 0.3927F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_16", CubeListBuilder.create()
                .texOffs(62, 43).addBox(-2.383F, -4.409F, -2.617F, 5.0F, 9.0F, 6.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -7.1546F, -1.1487F, 0.3927F, 0.0F, 0.0F));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -20.6941F, -8.3464F, -0.829F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_17", CubeListBuilder.create()
                .texOffs(104, 0).addBox(-1.308F, -0.394F, -3.102F, 3.0F, 5.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, -4.3257F, 3.2697F, 0.8727F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_18", CubeListBuilder.create()
                .texOffs(60, 73).addBox(-1.308F, -0.394F, 0.658F, 3.0F, 5.0F, 1.0F),
                PartPose.offsetAndRotation(-0.94F, -4.3257F, 3.2697F, 0.8727F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_19", CubeListBuilder.create()
                .texOffs(20, 60).addBox(-2.368F, -1.864F, -2.632F, 5.0F, 6.0F, 7.0F),
                PartPose.offsetAndRotation(0.0F, -5.45F, -0.278F, 1.3526F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_20", CubeListBuilder.create()
                .texOffs(114, 95).addBox(-2.214F, -7.444F, -0.188F, 4.0F, 5.0F, 2.0F),
                PartPose.offsetAndRotation(0.0F, -4.4664F, -0.0907F, 1.3963F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_21", CubeListBuilder.create()
                .texOffs(42, 106).addBox(-1.4164F, -6.4584F, -2.0536F, 3.0F, 4.0F, 2.0F, new CubeDeformation(0.24F)),
                PartPose.offsetAndRotation(-0.3F, -5.4664F, -0.7907F, 1.309F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_22", CubeListBuilder.create()
                .texOffs(44, 60).addBox(-2.383F, -0.88F, -2.6606F, 5.0F, 6.0F, 7.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -5.75F, -1.278F, 1.3526F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_23", CubeListBuilder.create()
                .texOffs(114, 102).addBox(-2.229F, -6.4628F, -0.2602F, 4.0F, 5.0F, 2.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -5.1664F, -1.0907F, 1.3963F, 0.0F, 0.0F));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -3.2853F, -2.0979F, -0.2182F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_24", CubeListBuilder.create()
                .texOffs(84, 112).addBox(-1.838F, -4.1425F, -1.324F, 4.0F, 6.0F, 2.0F),
                PartPose.offsetAndRotation(-0.3F, 0.3104F, -0.6925F, 2.0071F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_25", CubeListBuilder.create()
                .texOffs(114, 88).addBox(-1.8379F, -4.0825F, -0.196F, 4.0F, 5.0F, 2.0F, new CubeDeformation(-0.001F)),
                PartPose.offsetAndRotation(-0.3F, 0.3104F, -0.6925F, 2.0071F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_26", CubeListBuilder.create()
                .texOffs(96, 116).addBox(-1.853F, -4.1576F, -1.309F, 4.0F, 6.0F, 1.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-0.3F, 0.3104F, -0.6925F, 2.0071F, 0.0F, 0.0F));
        PartDefinition leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4.5078F, -12.8139F, -2.4529F, -0.7562F, 0.7514F, -0.2022F));
        leftArm.addOrReplaceChild("cube_27", CubeListBuilder.create()
                .texOffs(40, 73).addBox(0.2026F, -2.8949F, -2.9917F, 5.0F, 5.0F, 5.0F),
                PartPose.offsetAndRotation(-0.5097F, -0.7366F, 0.4232F, 0.504F, 0.0596F, 0.6273F));
        leftArm.addOrReplaceChild("cube_28", CubeListBuilder.create()
                .texOffs(92, 36).mirror().addBox(5.3466F, -2.8349F, -2.0517F, 7.0F, 4.0F, 3.0F).mirror(false),
                PartPose.offsetAndRotation(-0.5097F, -0.7366F, 0.4232F, 0.504F, 0.0596F, 0.6273F));
        leftArm.addOrReplaceChild("cube_29", CubeListBuilder.create()
                .texOffs(70, 35).addBox(5.3316F, -2.8499F, -2.0367F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-0.5097F, -0.7366F, -0.5768F, 0.504F, 0.0596F, 0.6273F));
        leftArm.addOrReplaceChild("cube_30", CubeListBuilder.create()
                .texOffs(0, 81).addBox(0.1726F, -2.9249F, -2.9617F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.5F)),
                PartPose.offsetAndRotation(-0.5097F, -0.7366F, 0.4232F, 0.5712F, -0.4697F, 0.3114F));
        leftArm.addOrReplaceChild("cube_31", CubeListBuilder.create()
                .texOffs(0, 47).addBox(0.0F, -5.454F, -4.982F, 0.0F, 11.0F, 10.0F),
                PartPose.offsetAndRotation(3.76F, 0.94F, 0.0F, 0.4681F, 0.2032F, 0.3551F));
        PartDefinition leftArmDown = leftArm.addOrReplaceChild("left_arm_down", CubeListBuilder.create(),
                PartPose.offsetAndRotation(9.552F, 5.9668F, -0.6376F, -0.4645F, 0.142F, -0.4917F));
        leftArmDown.addOrReplaceChild("cube_32", CubeListBuilder.create()
                .texOffs(18, 94).addBox(-3.06F, -2.026F, -1.41F, 4.0F, 4.0F, 5.0F),
                PartPose.offsetAndRotation(1.7615F, 1.141F, -0.1988F, 0.9853F, -0.954F, -0.2939F));
        leftArmDown.addOrReplaceChild("cube_33", CubeListBuilder.create()
                .texOffs(60, 81).addBox(-1.59F, -1.59F, -3.29F, 3.0F, 3.0F, 7.0F),
                PartPose.offsetAndRotation(4.4036F, 4.4342F, -2.4679F, 0.9853F, -0.954F, -0.2939F));
        leftArmDown.addOrReplaceChild("cube_34", CubeListBuilder.create()
                .texOffs(96, 91).addBox(-3.075F, -2.135F, -1.395F, 4.0F, 4.0F, 5.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(1.7615F, 1.141F, -0.1988F, 0.9853F, -0.954F, -0.2939F));
        leftArmDown.addOrReplaceChild("cube_35", CubeListBuilder.create()
                .texOffs(80, 81).addBox(-1.605F, -1.605F, -3.275F, 3.0F, 3.0F, 7.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(4.4036F, 4.4342F, -2.4679F, 0.9853F, -0.954F, -0.2939F));
        PartDefinition leftFinger1 = leftArmDown.addOrReplaceChild("left_finger1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(6.7112F, 5.7596F, -4.8933F, 0.0F, 0.0F, 0.0F));
        leftFinger1.addOrReplaceChild("cube_36", CubeListBuilder.create()
                .texOffs(0, 101).addBox(-1.2046F, -0.7467F, -6.1167F, 0.0F, 4.0F, 7.0F),
                PartPose.offsetAndRotation(1.316F, 0.188F, 0.47F, 0.1779F, -0.8998F, 0.0596F));
        PartDefinition leftFinger3 = leftArmDown.addOrReplaceChild("left_finger3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(7.9162F, 5.7134F, -3.0342F, 0.0F, 0.0F, 0.0F));
        leftFinger3.addOrReplaceChild("cube_37", CubeListBuilder.create()
                .texOffs(54, 101).addBox(1.1454F, -0.7467F, -6.1167F, 0.0F, 4.0F, 7.0F),
                PartPose.offsetAndRotation(0.111F, 0.2341F, -1.3891F, 0.7519F, -0.9509F, -0.5957F));
        PartDefinition leftFinger2 = leftArmDown.addOrReplaceChild("left_finger2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(7.485F, 5.6734F, -4.3207F, 0.0F, 0.0F, 0.0F));
        leftFinger2.addOrReplaceChild("cube_38", CubeListBuilder.create()
                .texOffs(68, 101).addBox(-0.1706F, -0.7467F, -6.1167F, 0.0F, 4.0F, 7.0F),
                PartPose.offsetAndRotation(0.5422F, 0.2741F, -0.1027F, 0.549F, -0.954F, -0.2939F));
        PartDefinition bigFingerLeft = leftArmDown.addOrReplaceChild("big_finger_left", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.5551F, 4.6648F, -2.6109F, 0.0F, 0.0F, 0.0F));
        bigFingerLeft.addOrReplaceChild("cube_39", CubeListBuilder.create()
                .texOffs(20, 47).addBox(1.6658F, -0.0711F, -7.6087F, 0.0F, 4.0F, 8.0F),
                PartPose.offsetAndRotation(-1.88F, 0.0F, 0.0F, 0.5756F, 0.6336F, -0.5292F));
        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4.7523F, -12.727F, -2.4529F, -0.7209F, -0.9467F, 0.2147F));
        rightArm.addOrReplaceChild("cube_40", CubeListBuilder.create()
                .texOffs(92, 36).addBox(-12.2026F, -2.8349F, -2.0517F, 7.0F, 4.0F, 3.0F),
                PartPose.offsetAndRotation(0.7542F, -0.8235F, 0.4232F, 0.504F, -0.0596F, -0.6273F));
        rightArm.addOrReplaceChild("cube_41", CubeListBuilder.create()
                .texOffs(40, 83).addBox(-4.9386F, -2.8949F, -2.9917F, 5.0F, 5.0F, 5.0F),
                PartPose.offsetAndRotation(0.7542F, -0.8235F, 0.4232F, 0.504F, -0.0596F, -0.6273F));
        rightArm.addOrReplaceChild("cube_42", CubeListBuilder.create()
                .texOffs(84, 0).addBox(-4.9686F, -2.9249F, -2.9617F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.5F)),
                PartPose.offsetAndRotation(0.7542F, -0.8235F, 0.4232F, 0.5599F, 0.4328F, -0.3374F));
        rightArm.addOrReplaceChild("cube_43", CubeListBuilder.create()
                .texOffs(84, 43).addBox(-12.2176F, -2.8499F, -2.0367F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(1.7542F, -0.8235F, 0.4232F, 0.504F, -0.0596F, -0.6273F));
        rightArm.addOrReplaceChild("cube_44", CubeListBuilder.create()
                .texOffs(0, 47).addBox(-3.6986F, -6.0749F, -4.8717F, 0.0F, 11.0F, 10.0F),
                PartPose.offsetAndRotation(0.7542F, -0.8235F, 0.4232F, 0.504F, -0.0596F, -0.6273F));
        PartDefinition rightArmDown = rightArm.addOrReplaceChild("right_arm_down", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-9.3076F, 5.8799F, -1.5777F, -0.4518F, -0.1189F, 0.7392F));
        rightArmDown.addOrReplaceChild("cube_45", CubeListBuilder.create()
                .texOffs(100, 79).addBox(-1.18F, -2.026F, -1.41F, 4.0F, 4.0F, 5.0F),
                PartPose.offsetAndRotation(-1.7615F, 1.141F, 0.7412F, 0.9853F, 0.954F, 0.2939F));
        rightArmDown.addOrReplaceChild("cube_46", CubeListBuilder.create()
                .texOffs(20, 84).addBox(-1.59F, -1.59F, -3.29F, 3.0F, 3.0F, 7.0F),
                PartPose.offsetAndRotation(-4.4036F, 4.4342F, -1.5279F, 0.9853F, 0.954F, 0.2939F));
        rightArmDown.addOrReplaceChild("cube_47", CubeListBuilder.create()
                .texOffs(88, 51).addBox(-1.605F, -1.605F, -3.275F, 3.0F, 3.0F, 7.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-4.4036F, 4.4342F, -1.5279F, 0.9853F, 0.954F, 0.2939F));
        rightArmDown.addOrReplaceChild("cube_48", CubeListBuilder.create()
                .texOffs(96, 100).addBox(-1.195F, -2.135F, -1.395F, 4.0F, 4.0F, 5.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-1.7615F, 1.141F, 0.7412F, 0.9853F, 0.954F, 0.2939F));
        PartDefinition bigFingerRight = rightArmDown.addOrReplaceChild("big_finger_right", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.8723F, 5.4051F, -2.8004F, 0.0F, 0.0F, 0.0F));
        bigFingerRight.addOrReplaceChild("cube_49", CubeListBuilder.create()
                .texOffs(88, 67).addBox(-1.6658F, -0.0711F, -7.6087F, 0.0F, 4.0F, 8.0F),
                PartPose.offsetAndRotation(2.1972F, -0.7402F, 1.1295F, 0.4995F, -0.2735F, 0.1641F));
        PartDefinition rightFinger2 = rightArmDown.addOrReplaceChild("right_finger2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-7.0872F, 5.9476F, -3.4833F, 0.0F, 0.0F, 0.0F));
        rightFinger2.addOrReplaceChild("cube_50", CubeListBuilder.create()
                .texOffs(82, 101).addBox(0.1706F, -0.7467F, -6.1167F, 0.0F, 4.0F, 7.0F),
                PartPose.offsetAndRotation(-0.94F, 0.0F, 0.0F, 0.6363F, 0.954F, 0.2939F));
        PartDefinition rightFinger3 = rightArmDown.addOrReplaceChild("right_finger3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-8.0272F, 5.9476F, -3.4833F, 0.0F, 0.0F, 0.0F));
        rightFinger3.addOrReplaceChild("cube_51", CubeListBuilder.create()
                .texOffs(14, 103).addBox(-1.1454F, -0.7467F, -6.1167F, 0.0F, 4.0F, 7.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.6646F, 0.9509F, 0.5957F));
        PartDefinition rightFinger1 = rightArmDown.addOrReplaceChild("right_finger1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-6.6563F, 6.2046F, -3.5519F, 0.0F, 0.0F, 0.0F));
        rightFinger1.addOrReplaceChild("cube_52", CubeListBuilder.create()
                .texOffs(104, 67).addBox(1.2046F, -0.7467F, -6.1167F, 0.0F, 4.0F, 7.0F),
                PartPose.offsetAndRotation(-1.3709F, -0.2571F, 0.0687F, 0.2651F, 0.8998F, -0.0596F));
        PartDefinition rightLeg = full.addOrReplaceChild("right_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.0785F, -17.4966F, 2.1843F, 1.0472F, 0.0F, 0.0F));
        rightLeg.addOrReplaceChild("cube_53", CubeListBuilder.create()
                .texOffs(28, 106).addBox(-7.055F, -1.898F, -0.564F, 4.0F, 5.0F, 3.0F),
                PartPose.offsetAndRotation(3.1255F, 1.9963F, -3.5916F, -0.7854F, 0.0F, 0.0F));
        rightLeg.addOrReplaceChild("cube_54", CubeListBuilder.create()
                .texOffs(68, 70).addBox(-7.679F, -6.658F, -1.504F, 5.0F, 6.0F, 5.0F),
                PartPose.offsetAndRotation(3.1255F, 2.1293F, -3.7245F, -0.7854F, 0.0F, 0.0F));
        rightLeg.addOrReplaceChild("cube_55", CubeListBuilder.create()
                .texOffs(96, 109).addBox(-7.085F, -0.928F, -0.534F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.5F)),
                PartPose.offsetAndRotation(3.1255F, 1.9963F, -3.5916F, -0.7854F, 0.0F, 0.0F));
        rightLeg.addOrReplaceChild("cube_56", CubeListBuilder.create()
                .texOffs(70, 14).addBox(-7.694F, -6.733F, -1.489F, 5.0F, 7.0F, 5.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(3.1255F, 2.1293F, -3.7245F, -0.7854F, 0.0F, 0.0F));
        PartDefinition rightLegDown = rightLeg.addOrReplaceChild("right_leg_down", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.0257F, 5.2407F, -4.4392F, 0.0F, 0.0F, 0.0F));
        rightLegDown.addOrReplaceChild("cube_57", CubeListBuilder.create()
                .texOffs(90, 10).addBox(-11.4594F, -1.3556F, -0.3198F, 3.0F, 4.0F, 6.0F, new CubeDeformation(-0.01F)),
                PartPose.offsetAndRotation(10.2742F, 4.2313F, 3.5365F, 2.4435F, 0.0F, 0.0F));
        rightLegDown.addOrReplaceChild("cube_58", CubeListBuilder.create()
                .texOffs(110, 16).addBox(-7.0549F, -2.2139F, -1.6921F, 4.0F, 4.0F, 3.0F, new CubeDeformation(-0.001F)),
                PartPose.offsetAndRotation(5.1512F, -0.0609F, -0.064F, 0.1745F, 0.0F, 0.0F));
        rightLegDown.addOrReplaceChild("cube_59", CubeListBuilder.create()
                .texOffs(110, 23).addBox(-7.07F, -2.229F, -1.677F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(5.1512F, -0.0609F, -0.064F, 0.1745F, 0.0F, 0.0F));
        PartDefinition rightFoot = rightLegDown.addOrReplaceChild("right_foot", CubeListBuilder.create()
                .texOffs(108, 9).addBox(-1.59F, 7.5629F, -4.8469F, 3.0F, 3.0F, 4.0F)
                .texOffs(0, 112).addBox(-1.605F, 7.5479F, -4.8319F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-0.0658F, 4.513F, 5.2218F, -0.48F, 0.0F, 0.0F));
        rightFoot.addOrReplaceChild("cube_60", CubeListBuilder.create()
                .texOffs(110, 58).addBox(-2.12F, -2.7005F, -1.5726F, 4.0F, 4.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, -0.2123F, 0.2014F, 1.8326F, 0.0F, 0.0F));
        rightFoot.addOrReplaceChild("cube_61", CubeListBuilder.create()
                .texOffs(110, 109).addBox(-2.135F, -2.7155F, -1.5576F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -0.2123F, 0.2014F, 1.8326F, 0.0F, 0.0F));
        rightFoot.addOrReplaceChild("cube_62", CubeListBuilder.create()
                .texOffs(0, 91).addBox(-1.06F, -1.5196F, -7.4248F, 2.0F, 3.0F, 7.0F),
                PartPose.offsetAndRotation(0.0F, -0.2123F, 0.2014F, 1.309F, 0.0F, 0.0F));
        rightFoot.addOrReplaceChild("cube_63", CubeListBuilder.create()
                .texOffs(60, 91).addBox(-1.075F, -1.5346F, -7.4098F, 2.0F, 3.0F, 7.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -0.2123F, 0.2014F, 1.309F, 0.0F, 0.0F));
        rightFoot.addOrReplaceChild("cube_64", CubeListBuilder.create()
                .texOffs(114, 30).addBox(-0.793F, -0.1929F, -9.167F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, -0.2123F, 0.2014F, 1.1345F, 0.0F, 0.0F));
        PartDefinition leftLeg = full.addOrReplaceChild("left_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.3135F, -17.4966F, 2.1843F, 1.0472F, 0.0F, 0.0F));
        leftLeg.addOrReplaceChild("cube_65", CubeListBuilder.create()
                .texOffs(106, 43).addBox(2.909F, -1.898F, -0.564F, 4.0F, 5.0F, 3.0F),
                PartPose.offsetAndRotation(-3.2665F, 1.9963F, -3.5916F, -0.7854F, 0.0F, 0.0F));
        leftLeg.addOrReplaceChild("cube_66", CubeListBuilder.create()
                .texOffs(20, 73).addBox(2.285F, -6.658F, -1.504F, 5.0F, 6.0F, 5.0F),
                PartPose.offsetAndRotation(-3.2665F, 2.1293F, -3.7245F, -0.7854F, 0.0F, 0.0F));
        leftLeg.addOrReplaceChild("cube_67", CubeListBuilder.create()
                .texOffs(70, 14).addBox(2.27F, -6.733F, -1.489F, 5.0F, 7.0F, 5.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-3.2665F, 2.1293F, -3.7245F, -0.7854F, 0.0F, 0.0F));
        leftLeg.addOrReplaceChild("cube_68", CubeListBuilder.create()
                .texOffs(112, 36).addBox(2.879F, -0.928F, -0.534F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.5F)),
                PartPose.offsetAndRotation(-3.2665F, 1.9963F, -3.5916F, -0.7854F, 0.0F, 0.0F));
        PartDefinition leftLegDown = leftLeg.addOrReplaceChild("left_leg_down", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.7625F, 5.4632F, -3.9354F, 0.0F, 0.0F, 0.0F));
        leftLegDown.addOrReplaceChild("cube_69", CubeListBuilder.create()
                .texOffs(90, 10).addBox(-1.4014F, -2.4771F, -5.2198F, 3.0F, 4.0F, 6.0F, new CubeDeformation(-0.01F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.4435F, 0.0F, 0.0F));
        leftLegDown.addOrReplaceChild("cube_70", CubeListBuilder.create()
                .texOffs(42, 112).addBox(-2.1199F, -2.5916F, -2.202F, 4.0F, 4.0F, 3.0F, new CubeDeformation(-0.001F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.1745F, 0.0F, 0.0F));
        leftLegDown.addOrReplaceChild("cube_71", CubeListBuilder.create()
                .texOffs(56, 112).addBox(-2.135F, -2.6067F, -2.187F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.1745F, 0.0F, 0.0F));
        PartDefinition leftFoot = leftLegDown.addOrReplaceChild("left_foot", CubeListBuilder.create()
                .texOffs(108, 51).addBox(-1.59F, 7.6135F, -4.3325F, 3.0F, 3.0F, 4.0F)
                .texOffs(28, 114).addBox(-1.605F, 7.5985F, -4.3176F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(0.094F, 4.2399F, 4.2037F, -0.48F, 0.0F, 0.0F));
        leftFoot.addOrReplaceChild("cube_72", CubeListBuilder.create()
                .texOffs(70, 112).addBox(-2.026F, 0.9958F, -6.7851F, 4.0F, 4.0F, 3.0F),
                PartPose.offsetAndRotation(-0.094F, -4.2399F, -4.2037F, 1.8326F, 0.0F, 0.0F));
        leftFoot.addOrReplaceChild("cube_73", CubeListBuilder.create()
                .texOffs(14, 114).addBox(-2.041F, 0.9808F, -6.7701F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-0.094F, -4.2399F, -4.2037F, 1.8326F, 0.0F, 0.0F));
        leftFoot.addOrReplaceChild("cube_74", CubeListBuilder.create()
                .texOffs(78, 91).addBox(-0.966F, 4.2877F, -10.0909F, 2.0F, 3.0F, 7.0F),
                PartPose.offsetAndRotation(-0.094F, -4.2399F, -4.2037F, 1.309F, 0.0F, 0.0F));
        leftFoot.addOrReplaceChild("cube_75", CubeListBuilder.create()
                .texOffs(106, 116).addBox(-0.699F, 5.9892F, -10.7842F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-0.094F, -4.2399F, -4.2037F, 1.1345F, 0.0F, 0.0F));
        leftFoot.addOrReplaceChild("cube_76", CubeListBuilder.create()
                .texOffs(92, 20).addBox(-0.981F, 4.2727F, -10.0759F, 2.0F, 3.0F, 7.0F, new CubeDeformation(0.25F)),
                PartPose.offsetAndRotation(-0.094F, -4.2399F, -4.2037F, 1.309F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
