package net.picklejar.ignemadferrum.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.picklejar.ignemadferrum.client.anim.BoneAnimations;

public final class HoofedModel extends EntityModel<HoofedRenderer.State> {
    private static final float RUN_LIFT = 0.12F;
    private final Map<String, ModelPart> bones = new HashMap<>();
    private final HoofedRenderer.Kind kind;

    public HoofedModel(ModelPart root, HoofedRenderer.Kind kind) {
        super(root);
        this.kind = kind;
        find(root);
    }

    private void find(ModelPart part) {
        for (String name : kind.bones) {
            if (part.hasChild(name) && bones.putIfAbsent(name, part.getChild(name)) == null) {
                find(part.getChild(name));
            }
        }
    }

    @Override
    public void setupAnim(HoofedRenderer.State state) {
        super.setupAnim(state);
        float rest = 1;
        if (!state.move.isEmpty()) {
            apply(state.move, state.moveSeconds, state.moveWeight);
            rest -= state.moveWeight;
        }
        if (!state.before.isEmpty()) {
            float weight = Math.min(rest, state.beforeWeight);
            apply(state.before, state.beforeSeconds, weight);
            rest -= weight;
        }
        float moving = Mth.clamp(state.pace / 0.04F, 0, 1);
        float running = Mth.clamp((state.pace - RUN_LIFT) / 0.06F, 0, 1);
        apply("idle", state.ageInTicks / 20, rest * (1 - moving));
        apply("walk", stride("walk", state.gait / kind.walkStep), rest * moving * (1 - running));
        apply("run", stride("run", state.gait / kind.runStep), rest * moving * running);
        ModelPart neck = bones.get("neck");
        ModelPart head = bones.get("head");
        float yaw = Mth.clamp(state.yRot, -60, 60) * Mth.DEG_TO_RAD * rest;
        float pitch = Mth.clamp(state.xRot, -30, 30) * Mth.DEG_TO_RAD * rest;
        neck.yRot += yaw * 0.5F;
        head.yRot += yaw * 0.5F;
        head.xRot += pitch * 0.7F;
    }

    private float stride(String name, float cycles) {
        BoneAnimations.Animation animation = BoneAnimations.get(kind.name + "_" + name);
        return animation == null ? 0 : cycles * animation.length;
    }

    private void apply(String name, float seconds, float weight) {
        BoneAnimations.Animation animation = BoneAnimations.get(kind.name + "_" + name);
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
}
