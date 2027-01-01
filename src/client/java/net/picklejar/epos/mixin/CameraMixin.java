package net.picklejar.epos.mixin;

import net.picklejar.epos.client.anim.GatherPose;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.client.LockOn;
import net.picklejar.epos.client.TalkView;
import net.picklejar.epos.client.anim.CaptivePose;
import net.picklejar.epos.client.smithing.StationView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Unique
    private static final double EPOS_SHOULDER = 0.85;
    @Unique
    private static final double EPOS_UP = 0.12;
    @Unique
    private static final double EPOS_PULL_IN = 1.4;
    @Unique
    private static double epos$blend;

    @Shadow
    private boolean detached;

    @Shadow
    public abstract Vec3 position();

    @Shadow
    public abstract boolean isDetached();

    @Shadow
    public abstract Entity entity();

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void epos$overTheShoulder(float partialTick, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isDetached() && entity() == minecraft.player
                && StationView.movesCamera()) {
            Vec3 at = StationView.camera(position());
            setPosition(at.x, at.y, at.z);
            return;
        }
        if (!isDetached() && entity() == minecraft.player) {
            Vec3 low = TalkView.camera(CaptivePose.camera(minecraft.player, GatherPose.camera(position())));
            setPosition(low.x, low.y, low.z);
            if (TalkView.showsPlayer()) {
                detached = true;
                return;
            }
        }
        boolean wanted = LockOn.active() && isDetached() && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK
                && entity() == minecraft.player;
        epos$blend = Mth.clamp(epos$blend + (wanted ? 0.08 : -0.12), 0, 1);
        if (epos$blend <= 0 || entity() == null) {
            return;
        }
        double ease = epos$blend * epos$blend * (3 - 2 * epos$blend);
        float yaw = entity().getViewYRot(partialTick) * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 from = position();
        Vec3 to = from.add(right.scale(EPOS_SHOULDER * ease)).add(0, EPOS_UP * ease, 0).add(forward.scale(EPOS_PULL_IN * ease));
        var hit = entity().level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity()));
        if (hit.getType() != HitResult.Type.MISS) {
            to = hit.getLocation().add(from.subtract(to).normalize().scale(0.2));
        }
        setPosition(to.x, to.y, to.z);
    }
}
