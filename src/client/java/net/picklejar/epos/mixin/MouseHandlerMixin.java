package net.picklejar.epos.mixin;

import net.minecraft.client.MouseHandler;
import net.picklejar.epos.client.TalkView;
import net.picklejar.epos.client.smithing.StationView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void epos$cursorAtStation(CallbackInfo ci) {
        if (StationView.working() || TalkView.talking()) {
            ci.cancel();
        }
    }
}
