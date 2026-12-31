package net.picklejar.ignemadferrum.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.worldgen.ore.OreVariants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OreFeature.class)
public abstract class OreFeatureMixin {
    @Unique
    private static final ThreadLocal<Boolean> iaf$again = ThreadLocal.withInitial(() -> false);

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void iaf$fewer(FeaturePlaceContext<OreConfiguration> context, CallbackInfoReturnable<Boolean> cir) {
        if (iaf$again.get() || !OreVariants.scattered(context.config())) {
            return;
        }
        double share = ModConfigs.getOres().veinShare();
        if (share < 1.0 && context.random().nextDouble() >= share) {
            cir.setReturnValue(false);
        } else if (share > 1.0 && context.random().nextDouble() < share - 1.0) {
            BlockPos origin = context.origin();
            iaf$again.set(true);
            try {
                ((OreFeature) (Object) this).place(context.config(), context.level(), context.chunkGenerator(), context.random(),
                        new BlockPos((origin.getX() & ~15) + context.random().nextInt(16), origin.getY() + context.random().nextInt(17) - 8,
                                (origin.getZ() & ~15) + context.random().nextInt(16)));
            } finally {
                iaf$again.set(false);
            }
        }
    }

    @ModifyExpressionValue(method = "place", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;config()Lnet/minecraft/world/level/levelgen/feature/configurations/FeatureConfiguration;"))
    private FeatureConfiguration iaf$byRock(FeatureConfiguration config) {
        return config instanceof OreConfiguration ore && OreVariants.scattered(ore) ? OreVariants.mixed(ore) : config;
    }
}
