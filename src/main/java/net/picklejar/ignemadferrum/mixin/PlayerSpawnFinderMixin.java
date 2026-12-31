package net.picklejar.ignemadferrum.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerLevel;
import net.picklejar.ignemadferrum.worldgen.OpenGround;
import net.picklejar.ignemadferrum.worldgen.TerrumbraSurfaceChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerSpawnFinder.class)
public abstract class PlayerSpawnFinderMixin {
    @Inject(method = "getOverworldRespawnPos", at = @At("HEAD"), cancellable = true)
    private static void iaf$onTheGround(ServerLevel level, int x, int z, CallbackInfoReturnable<BlockPos> found) {
        if (level.getChunkSource().getGenerator() instanceof TerrumbraSurfaceChunkGenerator) {
            found.setReturnValue(OpenGround.at(level, x, z).orElse(null));
        }
    }
}
