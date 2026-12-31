package net.picklejar.epos.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.picklejar.epos.client.NewWorld;
import net.picklejar.epos.client.WorldSizeScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldCreationUiState.class)
abstract class WorldCreationUiStateMixin {
    @Shadow
    @Final
    private List<WorldCreationUiState.WorldTypeEntry> normalPresetList;
    @Shadow
    @Final
    private List<WorldCreationUiState.WorldTypeEntry> altPresetList;

    @Inject(method = "updatePresetLists", at = @At("TAIL"))
    private void epos$offered(CallbackInfo info) {
        normalPresetList.removeIf(NewWorld::hidden);
        altPresetList.removeIf(NewWorld::hidden);
    }

    @ModifyReturnValue(method = "getPresetEditor", at = @At("RETURN"))
    private PresetEditor epos$sizes(PresetEditor editor) {
        return editor == null && NewWorld.mapped((WorldCreationUiState) (Object) this) ? WorldSizeScreen::new : editor;
    }
}
