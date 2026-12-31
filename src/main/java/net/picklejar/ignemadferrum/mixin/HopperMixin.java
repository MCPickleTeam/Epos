package net.picklejar.ignemadferrum.mixin;

import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.picklejar.ignemadferrum.item.Carrying;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HopperBlockEntity.class)
public abstract class HopperMixin {
    @Inject(method = "canPlaceItemInContainer", at = @At("HEAD"), cancellable = true)
    private static void iaf$kept(Container container, ItemStack stack, int slot, Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (Carrying.kept(stack)) {
            cir.setReturnValue(false);
        }
    }
}
