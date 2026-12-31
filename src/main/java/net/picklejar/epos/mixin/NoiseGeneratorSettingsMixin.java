package net.picklejar.epos.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.picklejar.epos.common.config.ModConfigs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NoiseGeneratorSettings.class)
public abstract class NoiseGeneratorSettingsMixin {
    @ModifyReturnValue(method = "oreVeinsEnabled", at = @At("RETURN"))
    private boolean epos$onlyDeposits(boolean enabled) {
        return enabled && (ModConfigs.getOres() == null || ModConfigs.getOres().scattered());
    }
}
