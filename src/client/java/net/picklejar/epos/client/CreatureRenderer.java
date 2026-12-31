package net.picklejar.epos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.epos.entity.ModEntities;
import net.picklejar.epos.entity.creature.Creature;
import net.picklejar.epos.entity.creature.CreatureKind;
import net.picklejar.epos.entity.creature.CreatureVariant;
import org.jspecify.annotations.Nullable;

public final class CreatureRenderer extends MobRenderer<Creature, CreatureRenderer.State, CreatureModel> {
    public static final class State extends LivingEntityRenderState {
        CreatureLook look;
        CreatureModel model;
        Identifier texture;
        @Nullable Identifier glow;
        Identifier animations;
        List<String> hides = List.of();
        String move = "";
        float moveSeconds;
        float moveWeight;
        String before = "";
        float beforeSeconds;
        float beforeWeight;
        float gait;
        float pace;
    }

    private static final float BLEND_TICKS = 4;

    public CreatureRenderer(EntityRendererProvider.Context context) {
        super(context, CreatureModel.empty(), 0.7F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
                if (state.glow != null) {
                    collector.order(1).submitModel(state.model, state, pose, RenderTypes.eyes(state.glow), light, OverlayTexture.NO_OVERLAY,
                            state.outlineColor, null);
                }
            }
        });
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Creature mob, State state, float partial) {
        super.extractRenderState(mob, state, partial);
        Identifier kind = mob.kindId();
        Optional<CreatureVariant> variant = mob.variant();
        state.look = CreatureLook.of(mob.registryAccess(), kind);
        state.model = CreatureLook.model(variant.flatMap(CreatureVariant::model).orElse(state.look.model()));
        state.texture = CreatureLook.texture(variant.flatMap(CreatureVariant::texture).orElse(state.look.texture()));
        state.glow = variant.flatMap(CreatureVariant::glow).or(state.look::glow).map(CreatureLook::texture).orElse(null);
        state.animations = state.look.animations().orElse(kind);
        state.hides = variant.map(CreatureVariant::hides).orElse(List.of());
        float since = Math.max(0, mob.tickCount + partial - mob.shownAt);
        float in = Mth.clamp(since / BLEND_TICKS, 0, 1);
        state.move = animation(mob, mob.shown);
        state.moveSeconds = since / 20;
        state.moveWeight = in;
        state.before = in < 1 ? animation(mob, mob.before) : "";
        state.beforeSeconds = Math.max(0, mob.tickCount + partial - mob.beforeAt) / 20;
        state.beforeWeight = 1 - in;
        state.gait = (float) Mth.lerp(partial, mob.gaitO, mob.gait);
        state.pace = Mth.lerp(partial, mob.paceO, mob.pace);
    }

    private static String animation(Creature mob, String move) {
        CreatureKind.Move found = mob.kind() == null ? null : mob.kind().moves().get(move);
        return found == null ? "" : found.animation();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        model = state.model;
        super.submit(state, pose, collector, camera);
    }

    @Override
    protected void scale(State state, PoseStack pose) {
        pose.scale(state.look.scale(), state.look.scale(), state.look.scale());
    }

    @Override
    protected float getShadowRadius(State state) {
        return state.look.shadow() * state.scale;
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return state.texture;
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        ModEntities.CREATURES.forEach(type -> event.registerEntityRenderer(type.get(), CreatureRenderer::new));
    }
}
