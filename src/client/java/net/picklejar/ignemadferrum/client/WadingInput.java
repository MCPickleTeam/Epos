package net.picklejar.ignemadferrum.client;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.ignemadferrum.mixin.ClientInputAccessor;
import net.picklejar.ignemadferrum.movement.Wading;

public final class WadingInput {
    private static final double AIR_GRIP = 0.14;
    private static final double RISE_GRIP = 0.375;

    private WadingInput() {
    }

    public static void onMovement(MovementInputUpdateEvent event) {
        Wading wading = Wading.through(event.getEntity());
        if (wading != null) {
            ((ClientInputAccessor) event.getInput()).iaf$setMoveVector(event.getInput().getMoveVector().scale(wading.walk()));
        }
    }

    public static void onTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        Wading wading = player.isLocalPlayer() ? Wading.through(player) : null;
        if (wading == null) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double side = player.onGround() ? wading.walk() : 1 - (1 - wading.walk()) * AIR_GRIP;
        double up = motion.y * (motion.y < 0 ? wading.fall() : 1 - (1 - wading.fall()) * RISE_GRIP);
        Wading here = Wading.of(player.level().getBlockState(player.blockPosition()));
        if (here != null && player.isJumping() && !player.isInWater() && !StaminaHud.winded()) {
            up = Math.max(up, here.climbed());
        }
        player.setDeltaMovement(motion.x * side, up, motion.z * side);
    }
}
