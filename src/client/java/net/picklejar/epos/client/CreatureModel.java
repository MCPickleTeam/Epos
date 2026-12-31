package net.picklejar.epos.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.picklejar.epos.client.anim.BoneAnimations;

public final class CreatureModel extends EntityModel<CreatureRenderer.State> {
    private static final float WALKS_FROM = 0.04F;
    private static final float RUN_BLEND = 0.06F;

    private final Map<String, ModelPart> bones = new HashMap<>();

    CreatureModel(ModelPart root, Set<String> names) {
        super(root);
        find(root, names);
    }

    static CreatureModel empty() {
        return new CreatureModel(new ModelPart(List.of(), Map.of()), Set.of());
    }

    private void find(ModelPart part, Set<String> names) {
        for (String name : names) {
            if (part.hasChild(name) && bones.putIfAbsent(name, part.getChild(name)) == null) {
                find(part.getChild(name), names);
            }
        }
    }

    @Override
    public void setupAnim(CreatureRenderer.State state) {
        super.setupAnim(state);
        bones.forEach((name, bone) -> bone.visible = !state.hides.contains(name));
        float rest = 1;
        if (!state.move.isEmpty()) {
            apply(state, state.move, state.moveSeconds, state.moveWeight);
            rest -= state.moveWeight;
        }
        if (!state.before.isEmpty()) {
            float weight = Math.min(rest, state.beforeWeight);
            apply(state, state.before, state.beforeSeconds, weight);
            rest -= weight;
        }
        float moving = Mth.clamp(state.pace / WALKS_FROM, 0, 1);
        float running = Mth.clamp((state.pace - state.look.runsFrom()) / RUN_BLEND, 0, 1);
        apply(state, "idle", state.ageInTicks / 20, rest * (1 - moving));
        apply(state, "walk", stride(state, "walk", state.look.walkStep()), rest * moving * (1 - running));
        apply(state, "run", stride(state, "run", state.look.runStep()), rest * moving * running);
        float yaw = Mth.clamp(state.yRot, -60, 60) * Mth.DEG_TO_RAD * rest;
        ModelPart neck = bones.get("neck");
        ModelPart head = bones.get("head");
        if (neck != null) {
            neck.yRot += yaw * 0.5F;
        }
        if (head != null) {
            head.yRot += neck == null ? yaw : yaw * 0.5F;
            head.xRot += Mth.clamp(state.xRot, -30, 30) * Mth.DEG_TO_RAD * rest * 0.7F;
        }
    }

    private static float stride(CreatureRenderer.State state, String name, float step) {
        BoneAnimations.Animation animation = BoneAnimations.get(state.animations, name);
        return animation == null ? 0 : state.gait / (step * state.look.scale() * state.scale) * animation.length;
    }

    private void apply(CreatureRenderer.State state, String name, float seconds, float weight) {
        Identifier set = state.animations;
        BoneAnimations.Animation animation = BoneAnimations.get(set, name);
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
