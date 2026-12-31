package net.picklejar.ignemadferrum.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.fire.Burning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void iaf$flicker(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo info) {
        if (Burning.flicker(level, pos)) {
            info.cancel();
        }
    }

    @Inject(method = {"getBurnOdds(Lnet/minecraft/world/level/block/state/BlockState;)I", "getIgniteOdds(Lnet/minecraft/world/level/block/state/BlockState;)I"}, at = @At("HEAD"), cancellable = true)
    private void iaf$neverBurns(BlockState state, CallbackInfoReturnable<Integer> info) {
        if (state.is(Burning.NEVER_BURNS)) {
            info.setReturnValue(0);
        }
    }
}
