package net.picklejar.epos.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.picklejar.epos.item.Carrying;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BundleContents.class)
public abstract class BundleContentsMixin {
    @Inject(method = "canItemBeInBundle", at = @At("HEAD"), cancellable = true)
    private static void epos$kept(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (Carrying.kept(stack)) {
            cir.setReturnValue(false);
        }
    }
}
