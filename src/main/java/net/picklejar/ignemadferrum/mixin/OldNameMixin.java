package net.picklejar.ignemadferrum.mixin;

import java.io.DataInput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.picklejar.ignemadferrum.handler.OldName;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NbtIo.class)
public abstract class OldNameMixin {
    @Inject(method = "read(Ljava/io/DataInput;Lnet/minecraft/nbt/NbtAccounter;)Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private static void epos$oldName(DataInput input, NbtAccounter accounter, CallbackInfoReturnable<CompoundTag> info) {
        OldName.rename(info.getReturnValue());
    }
}
