package net.picklejar.ignemadferrum.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.SoulFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.fire.Burning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({FireBlock.class, SoulFireBlock.class})
public abstract class FlameSurvivalMixin {
    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void iaf$noFlameBlocks(BlockState state, LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        if (Burning.ours()) {
            info.setReturnValue(false);
        }
    }
}
