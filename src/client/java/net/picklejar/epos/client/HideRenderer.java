package net.picklejar.epos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.Epos;
import net.picklejar.epos.craft.HidePatches;
import net.picklejar.epos.craft.WorkFrameBlock;
import net.picklejar.epos.craft.WorkFrameBlockEntity;
import org.jspecify.annotations.Nullable;

public final class HideRenderer implements BlockEntityRenderer<WorkFrameBlockEntity, HideRenderer.State> {
    private static final SpriteId SCRAPED = new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.fromNamespaceAndPath(Epos.MODID, "block/hide_stretched_3"));
    private static final SpriteId SOFT = new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.fromNamespaceAndPath(Epos.MODID, "block/leather_stretched_soft"));
    private static final int KNEADED = 3;
    private static final float OFF_THE_HIDE = 0.012F;
    private static final float CUT_OFF_THE_HIDE = 0.016F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int THIN = 0xFFE8A890;
    private static final int SLIT = 0xFF2A1410;
    private final TextureAtlasSprite scraped;
    private final TextureAtlasSprite soft;

    public HideRenderer(BlockEntityRendererProvider.Context context) {
        scraped = context.sprites().get(SCRAPED);
        soft = context.sprites().get(SOFT);
    }

    public static final class State extends BlockEntityRenderState {
        int columns;
        int rows;
        int[] wear = new int[0];
        boolean alongX;
        @Nullable TextureAtlasSprite sprite;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WorkFrameBlockEntity frame, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(frame, state, partialTicks, camera, breakProgress);
        HidePatches hide = frame.hide();
        state.columns = hide == null ? 0 : hide.columns();
        state.rows = hide == null ? 0 : hide.rows();
        state.sprite = frame.getBlockState().getValue(WorkFrameBlock.STAGE) == KNEADED ? soft : scraped;
        state.alongX = frame.getBlockState().getValue(WorkFrameBlock.FACING).getAxis() == Direction.Axis.Z;
        state.wear = new int[state.columns * state.rows * 2];
        for (int i = 0; i < state.wear.length; i++) {
            int patch = i % (state.columns * state.rows);
            state.wear[i] = hide.wear(patch % state.columns, patch / state.columns, i != patch);
        }
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, State state, float left, float bottom, float right, float top, float depth, int colour) {
        float[] at = {left, bottom, right, bottom, right, top, left, top};
        for (int i = 0; i < 4; i++) {
            float across = at[i * 2];
            float up = at[i * 2 + 1];
            buffer.addVertex(pose, state.alongX ? across : depth, up, state.alongX ? depth : across).setColor(colour)
                    .setUv(state.sprite.getU(across), state.sprite.getV(1 - up)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords).setNormal(pose, 0, 1, 0);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int patches = state.columns * state.rows;
        if (patches == 0) {
            return;
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(state.sprite.atlasLocation()), (p, buffer) -> {
            float wide = HidePatches.WIDTH / state.columns;
            float high = HidePatches.HEIGHT / state.rows;
            for (int i = 0; i < state.wear.length; i++) {
                int wear = state.wear[i];
                if (wear == HidePatches.DIRTY) {
                    continue;
                }
                int patch = i % patches;
                float side = i == patch ? 1 : -1;
                float left = HidePatches.LEFT + patch % state.columns * wide;
                float bottom = HidePatches.BOTTOM + patch / state.columns * high;
                quad(buffer, p, state, left, bottom, left + wide, bottom + high, 0.5F + side * OFF_THE_HIDE, wear == HidePatches.CLEAN ? WHITE : THIN);
                if (wear == HidePatches.CUT) {
                    quad(buffer, p, state, left + wide * 0.4F, bottom + high * 0.15F, left + wide * 0.6F, bottom + high * 0.85F,
                            0.5F + side * CUT_OFF_THE_HIDE, SLIT);
                }
            }
        });
    }
}
