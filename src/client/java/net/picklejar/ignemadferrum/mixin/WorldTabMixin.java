package net.picklejar.ignemadferrum.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.picklejar.ignemadferrum.client.NewWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
abstract class WorldTabMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void iaf$ores(CreateWorldScreen screen, CallbackInfo info, @Local GridLayout.RowHelper helper) {
        NewWorld.ores(helper, ((NewWorld) screen).iaf$choice(), screen.getUiState());
    }
}
