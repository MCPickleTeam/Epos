package net.picklejar.epos.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.io.IOException;
import java.util.Optional;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.NewWorld;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.common.config.WorldChoice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin implements NewWorld {
    @Unique
    private final WorldChoice epos$choice = new WorldChoice();

    @Override
    public WorldChoice epos$choice() {
        return epos$choice;
    }

    @ModifyExpressionValue(method = "createNewWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/worldselection/CreateWorldScreen;createNewWorldDirectory(Lnet/minecraft/client/Minecraft;Ljava/lang/String;Ljava/nio/file/Path;)Ljava/util/Optional;"))
    private Optional<LevelStorageSource.LevelStorageAccess> epos$keepOres(Optional<LevelStorageSource.LevelStorageAccess> created) {
        created.ifPresent(world -> {
            try {
                ModConfigs.newWorld(world.getLevelPath(Epos.SERVER_CONFIG).toAbsolutePath().normalize(), epos$choice);
            } catch (IOException | RuntimeException exception) {
                Epos.LOGGER.warn("Couldnt keep the settings of the new world: " + exception);
            }
        });
        return created;
    }
}
