package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.furniture.LyingItemsEntity;
import org.jspecify.annotations.Nullable;

public final class LyingItemsRenderer implements BlockEntityRenderer<LyingItemsEntity, ShelfRenderer.State> {
    private static final double[][] SPOTS = {{0.3, 0.32}, {0.7, 0.66}, {0.68, 0.28}, {0.32, 0.72}};

    private final ItemModelResolver resolver;

    public LyingItemsRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    @Override
    public ShelfRenderer.State createRenderState() {
        return new ShelfRenderer.State();
    }

    @Override
    public void extractRenderState(LyingItemsEntity lying, ShelfRenderer.State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(lying, state, partialTicks, camera, breakProgress);
        long signature = 1;
        for (ItemStack stack : lying.items()) {
            signature = StillItems.sign(signature, stack);
        }
        state.still = StillItems.of(lying, signature, state.lightCoords, resolver, () -> lay(lying));
    }

    private static List<StillItems.Placed> lay(LyingItemsEntity lying) {
        List<StillItems.Placed> laid = new ArrayList<>();
        int seed = ShelfRenderer.mix((int) lying.getBlockPos().asLong());
        for (int i = 0; i < lying.items().size(); i++) {
            laid.add(ShelfRenderer.lying(lying.items().get(i), seed + i, SPOTS[(i + (seed & 3)) % SPOTS.length]));
        }
        return laid;
    }

    @Override
    public void submit(ShelfRenderer.State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        state.still.submit(pose, collector, state.lightCoords);
    }
}
