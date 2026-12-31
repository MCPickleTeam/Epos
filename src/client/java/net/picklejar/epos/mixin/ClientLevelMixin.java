package net.picklejar.epos.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.picklejar.epos.client.AverageColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "getClientLeafTintColor", at = @At("RETURN"), cancellable = true)
    private void epos$leafColor(BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() == -1) {
            cir.setReturnValue(AverageColor.of(((ClientLevel) (Object) this).getBlockState(pos)));
        }
    }
}
