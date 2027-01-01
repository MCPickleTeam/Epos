package net.picklejar.epos.client.anim;

import com.google.common.reflect.TypeToken;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.furniture.FettersBlock;

public final class CaptivePose {
    private static final float STOOP = 0.6F;
    private static final float BOW = 1.2F;
    private static final float KNEES_BACK = 1.1F;
    private static final float KNEELING = 6.5F;
    private static final float BODY = 12;
    private static final float TURNS = 35;

    private CaptivePose() {
    }

    public static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() { }, (one, state) -> {
            Captivity.Bonds bonds = Captivity.of(one);
            if (bonds != null && one.level().getBlockState(bonds.at()) instanceof BlockState held && held.getBlock() instanceof FettersBlock) {
                float front = held.getValue(FettersBlock.FACING).toYRot();
                state.yRot = Mth.clamp(Mth.wrapDegrees(state.bodyRot + state.yRot - front), -TURNS, TURNS);
                state.bodyRot = front;
                state.walkAnimationSpeed = 0;
                if (state instanceof HumanoidRenderState humanoid) {
                    humanoid.isCrouching = false;
                }
            }
        });
    }

    static void apply(HumanoidModel<?> model, LivingEntity one) {
        Captivity.Bonds bonds = Captivity.of(one);
        if (bonds == null) {
            return;
        }
        model.root().xRot = 0;
        model.root().zRot = 0;
        model.head.zRot = 0;
        float restless = 0.03F * Mth.sin(System.currentTimeMillis() % 100000L / 1000F * 2);
        switch (bonds.kind()) {
            case PILLORY -> {
                bend(model, STOOP, 0, 0);
                arms(model, -Mth.HALF_PI + 0.1F, 0.12F);
                model.head.z -= 2;
                model.head.xRot = 0.35F + restless;
                model.head.yRot *= 0.3F;
                legs(model, 0, 0);
            }
            case SHACKLES -> {
                bend(model, 0, KNEELING, 0);
                arms(model, -Mth.PI + 0.1F + restless, 0.1F);
                model.head.xRot = 0.5F + restless;
                legs(model, KNEES_BACK, KNEELING);
            }
            case HEADSMAN_BLOCK -> {
                bend(model, BOW, KNEELING, 0);
                arms(model, BOW + 0.35F, -0.25F);
                model.head.z -= 1;
                model.head.xRot = 1.35F + restless;
                model.head.yRot = 0;
                legs(model, KNEES_BACK, KNEELING);
            }
        }
    }

    private static void bend(HumanoidModel<?> model, float lean, float down, float ahead) {
        float y = BODY - BODY * Mth.cos(lean) + down;
        float z = -BODY * Mth.sin(lean) - ahead;
        model.body.xRot = lean;
        model.body.yRot = 0;
        model.body.zRot = 0;
        model.body.y = y;
        model.body.z = z;
        model.head.y = y;
        model.head.z = z;
        for (ModelPart arm : new ModelPart[] {model.rightArm, model.leftArm}) {
            arm.x = arm == model.rightArm ? -5 : 5;
            arm.y = y + 2 * Mth.cos(lean);
            arm.z = z + 2 * Mth.sin(lean);
        }
    }

    private static void arms(HumanoidModel<?> model, float pitch, float apart) {
        model.rightArm.xRot = pitch;
        model.leftArm.xRot = pitch;
        model.rightArm.yRot = apart;
        model.leftArm.yRot = -apart;
        model.rightArm.zRot = 0;
        model.leftArm.zRot = 0;
    }

    private static void legs(HumanoidModel<?> model, float pitch, float down) {
        for (ModelPart leg : new ModelPart[] {model.rightLeg, model.leftLeg}) {
            leg.xRot = pitch;
            leg.yRot = 0;
            leg.zRot = 0;
            leg.y = BODY + down;
            leg.z = 0;
        }
    }

    public static Vec3 camera(LivingEntity one, Vec3 from) {
        Captivity.Bonds bonds = one == null ? null : Captivity.of(one);
        return bonds == null ? from : from.add(0, switch (bonds.kind()) {
            case PILLORY -> -0.15;
            case SHACKLES -> -0.45;
            case HEADSMAN_BLOCK -> -0.95;
        }, 0);
    }
}
