package net.picklejar.ignemadferrum.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.io.IOException;
import java.util.Optional;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.client.NewWorld;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.config.WorldChoice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin implements NewWorld {
    @Unique
    private final WorldChoice iaf$choice = new WorldChoice();

    @Override
    public WorldChoice iaf$choice() {
        return iaf$choice;
    }

    @ModifyExpressionValue(method = "createNewWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/worldselection/CreateWorldScreen;createNewWorldDirectory(Lnet/minecraft/client/Minecraft;Ljava/lang/String;Ljava/nio/file/Path;)Ljava/util/Optional;"))
    private Optional<LevelStorageSource.LevelStorageAccess> iaf$keepOres(Optional<LevelStorageSource.LevelStorageAccess> created) {
        created.ifPresent(world -> {
            try {
                ModConfigs.newWorld(world.getLevelPath(IgnemAdFerrum.SERVER_CONFIG).toAbsolutePath().normalize(), iaf$choice);
            } catch (IOException | RuntimeException exception) {
                IgnemAdFerrum.LOGGER.warn("Couldnt keep the settings of the new world: " + exception);
            }
        });
        return created;
    }
}
