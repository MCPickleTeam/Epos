package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.client.anim.CombatAnimator;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.MobSwing;
import net.picklejar.ignemadferrum.entity.Blindling;
import net.picklejar.ignemadferrum.entity.Gesture;
import net.picklejar.ignemadferrum.entity.ModEntities;
import net.picklejar.ignemadferrum.network.SwingS2C;
import org.jspecify.annotations.Nullable;

public final class BlindlingRenderer extends MobRenderer<Blindling, BlindlingRenderer.State, BlindlingModel> {
    public static final class State extends LivingEntityRenderState {
        Identifier texture;
        @Nullable String gesture;
        float gestureSeconds;
        float gestureWeight;
        @Nullable String before;
        float beforeSeconds;
        float beforeWeight;
        boolean climbing;
        boolean clinging;
        float climbed;
        float gait;
        float pace;
        float attack;
        float hitAt = (float) MobSwing.HIT_AT;
        boolean leftPaw;
    }

    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "blindling"), "main");
    private static final RenderType EYES =
            RenderTypes.eyes(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/entity/blindling/eyes.png"));
    private static final float SIZE = 0.75F;
    private static final float BLEND_TICKS = 4;

    private BlindlingRenderer(EntityRendererProvider.Context context) {
        super(context, new BlindlingModel(context.bakeLayer(LAYER)), 0.55F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        poseStack.scale(SIZE, SIZE, SIZE);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Blindling mob, State state, float partial) {
        super.extractRenderState(mob, state, partial);
        state.texture = mob.texture();
        float since = Math.max(0, mob.tickCount + partial - mob.shownAt);
        float in = Mth.clamp(since / BLEND_TICKS, 0, 1);
        state.gesture = name(mob.shown);
        state.gestureSeconds = mob.shown.from + since / 20;
        state.gestureWeight = in;
        state.before = in < 1 ? name(mob.before) : null;
        state.beforeSeconds = mob.before.from + Math.max(0, mob.tickCount + partial - mob.beforeAt) / 20;
        state.beforeWeight = 1 - in;
        state.climbing = mob.hold() == Blindling.Hold.CLIMBING || mob.hold() == Blindling.Hold.SCALING;
        state.clinging = mob.hold() == Blindling.Hold.CLINGING;
        state.climbed = (float) Mth.lerp(partial, mob.climbedO, mob.climbed);
        state.gait = (float) Mth.lerp(partial, mob.gaitO, mob.gait);
        state.pace = Mth.lerp(partial, mob.paceO, mob.pace);
        CombatAnimator.Action action = CombatAnimator.action(mob.getId());
        boolean paw = action != null && action.kind() == SwingS2C.ATTACK
                && (action.direction() == AttackDirection.LEFT || action.direction() == AttackDirection.RIGHT);
        state.attack = paw ? action.progress() : -1;
        state.leftPaw = paw && action.direction() == AttackDirection.LEFT;
    }

    private static @Nullable String name(Gesture gesture) {
        return gesture == Gesture.NONE ? null : "blindling_" + gesture.animation;
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return state.texture;
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, BlindlingModel::createBodyLayer);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BLINDLING.get(), BlindlingRenderer::new);
    }
}
