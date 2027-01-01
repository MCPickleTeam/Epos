package net.picklejar.epos.client.anim;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.network.GatherS2C;

public final class GatherPose {
    private static final float BLEND_MS = 260;
    private static final float SINK = 8.5F;
    private static final float LEAN = 0.5F;
    private static final float HIPS = 7.5F;
    private static final float FRONT_LEG = -1.2F;
    private static final float BACK_LEG = 1.15F;
    private static final float ARM_DOWN = -0.55F;
    private static final float ARM_REACH = -1.15F;
    private static final float HANDS_UP = -2.6F;
    private static final float HANDS_APART = -0.35F;
    private static final float KNEES_BACK = 1.1F;
    private static final float ON_KNEES = 6.5F;
    private static final float RUMMAGE = 0.12F;
    private static final float BLOW = 0.9F;
    private static final double CAMERA_DOWN = 0.5;
    private static final double CAMERA_AHEAD = 0.18;
    private static final Map<Integer, Bend> BENDS = new HashMap<>();

    private static final class Bend {
        private boolean active;
        private boolean kneel;
        private boolean yields;
        private float weight;
        private long last = System.currentTimeMillis();

        private float eased() {
            long now = System.currentTimeMillis();
            float step = Math.min(100, now - last) / BLEND_MS;
            last = now;
            weight = Math.clamp(active ? weight + step : weight - step, 0, 1);
            return weight * weight * (3 - 2 * weight);
        }
    }

    private GatherPose() {
    }

    public static void receive(GatherS2C packet) {
        if (packet.bend() == GatherS2C.UPRIGHT) {
            Bend bend = BENDS.get(packet.entityId());
            if (bend != null) {
                bend.active = false;
            }
            return;
        }
        Bend bend = BENDS.computeIfAbsent(packet.entityId(), id -> new Bend());
        bend.active = true;
        bend.kneel = packet.bend() == GatherS2C.KNEEL;
        bend.yields = packet.bend() == GatherS2C.YIELD;
    }

    static void clear() {
        BENDS.clear();
    }

    private static float weight(int id) {
        Bend bend = BENDS.get(id);
        if (bend == null) {
            return 0;
        }
        float eased = bend.eased();
        if (!bend.active && bend.weight <= 0) {
            BENDS.remove(id);
        }
        return eased;
    }

    static void apply(HumanoidModel<?> model, Player player) {
        Bend bend = BENDS.get(player.getId());
        float weight = weight(player.getId());
        if (weight <= 0) {
            return;
        }
        if (bend.yields) {
            yields(model, weight);
            return;
        }
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        ModelPart main = left ? model.leftArm : model.rightArm;
        ModelPart other = left ? model.rightArm : model.leftArm;
        float busy = RUMMAGE * Mth.sin(System.currentTimeMillis() % 100000L / 1000F * 9);
        float blow = Mth.sin(player.getAttackAnim(1) * Mth.PI) * BLOW;
        main.xRot = Mth.lerp(weight, main.xRot, (bend.kneel ? ARM_DOWN : ARM_REACH) + (blow > 0 ? -blow : busy));
        main.zRot = Mth.lerp(weight, main.zRot, 0);
        if (!bend.kneel) {
            return;
        }
        other.xRot = Mth.lerp(weight, other.xRot, -0.9F);
        ModelPart front = left ? model.rightLeg : model.leftLeg;
        ModelPart back = left ? model.leftLeg : model.rightLeg;
        front.xRot = Mth.lerp(weight, front.xRot, FRONT_LEG);
        back.xRot = Mth.lerp(weight, back.xRot, BACK_LEG);
        front.yRot = Mth.lerp(weight, front.yRot, 0);
        back.yRot = Mth.lerp(weight, back.yRot, 0);
        for (ModelPart leg : new ModelPart[] {front, back}) {
            leg.y += HIPS * weight;
            leg.z += 3.0F * weight;
        }
        model.body.xRot = Mth.lerp(weight, model.body.xRot, LEAN);
        for (ModelPart part : new ModelPart[] {model.body, model.head, main, other}) {
            part.y += SINK * weight;
            part.z -= 2.5F * weight;
        }
    }

    private static void yields(HumanoidModel<?> model, float weight) {
        float shiver = 0.03F * Mth.sin(System.currentTimeMillis() % 100000L / 1000F * 13);
        model.rightArm.xRot = Mth.lerp(weight, model.rightArm.xRot, HANDS_UP + shiver);
        model.leftArm.xRot = Mth.lerp(weight, model.leftArm.xRot, HANDS_UP - shiver);
        model.rightArm.yRot = Mth.lerp(weight, model.rightArm.yRot, 0);
        model.leftArm.yRot = Mth.lerp(weight, model.leftArm.yRot, 0);
        model.rightArm.zRot = Mth.lerp(weight, model.rightArm.zRot, HANDS_APART);
        model.leftArm.zRot = Mth.lerp(weight, model.leftArm.zRot, -HANDS_APART);
        model.head.xRot += 0.25F * weight;
        for (ModelPart leg : new ModelPart[] {model.rightLeg, model.leftLeg}) {
            leg.xRot = Mth.lerp(weight, leg.xRot, KNEES_BACK);
            leg.yRot = Mth.lerp(weight, leg.yRot, 0);
            leg.y += ON_KNEES * weight;
        }
        for (ModelPart part : new ModelPart[] {model.body, model.head, model.rightArm, model.leftArm}) {
            part.y += ON_KNEES * weight;
        }
    }

    public static boolean yields(Player player) {
        Bend bend = BENDS.get(player.getId());
        return bend != null && bend.yields;
    }

    public static Vec3 camera(Vec3 from) {
        var player = Minecraft.getInstance().player;
        Bend bend = player == null ? null : BENDS.get(player.getId());
        if (bend == null || !bend.kneel && !bend.yields) {
            return from;
        }
        float weight = weight(player.getId());
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        return from.add(-Mth.sin(yaw) * CAMERA_AHEAD * weight, -CAMERA_DOWN * weight, Mth.cos(yaw) * CAMERA_AHEAD * weight);
    }
}
