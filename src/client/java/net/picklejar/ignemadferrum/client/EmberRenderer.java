package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.fire.EmberBlockEntity;
import org.jspecify.annotations.Nullable;

public class EmberRenderer implements BlockEntityRenderer<EmberBlockEntity, EmberRenderer.State> {
    public EmberRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static class State extends BlockEntityRenderState {
        private @Nullable BlockEntityRenderState housed;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EmberBlockEntity ember, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(ember, state, partialTicks, camera, breaking);
        BlockEntity housed = ember.housed();
        state.housed = housed == null ? null : Minecraft.getInstance().getBlockEntityRenderDispatcher().tryExtractRenderState(housed, partialTicks, breaking, null);
    }

    @Override
    public boolean shouldRender(EmberBlockEntity ember, Vec3 camera) {
        return ember.houses() && BlockEntityRenderer.super.shouldRender(ember, camera);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (state.housed != null) {
            Minecraft.getInstance().getBlockEntityRenderDispatcher().submit(state.housed, poses, nodes, camera);
        }
    }
}
