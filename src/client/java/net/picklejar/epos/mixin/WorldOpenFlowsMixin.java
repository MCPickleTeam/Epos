package net.picklejar.epos.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Lifecycle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.server.WorldStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import net.picklejar.epos.worldgen.MappedLand;

@Mixin(WorldOpenFlows.class)
abstract class WorldOpenFlowsMixin {
    @ModifyVariable(method = "confirmWorldCreation", at = @At("HEAD"), argsOnly = true)
    private static boolean epos$knownWorld(boolean skipWarning, Minecraft minecraft, CreateWorldScreen parent, Lifecycle lifecycle, Runnable task) {
        return skipWarning || MappedLand.in(parent.getUiState().getSettings().selectedDimensions().dimensions().entrySet()).isPresent();
    }

    @ModifyExpressionValue(method = "openWorldCheckWorldStemCompatibility", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/PrimaryLevelData;hasConfirmedExperimentalWarning()Z"))
    private boolean epos$knownSave(boolean confirmed, @Local(argsOnly = true) WorldStem stem) {
        return confirmed || MappedLand.in(stem.worldDataAndGenSettings().genSettings().dimensions().dimensions().entrySet()).isPresent();
    }
}
