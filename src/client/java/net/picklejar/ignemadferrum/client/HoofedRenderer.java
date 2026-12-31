package net.picklejar.ignemadferrum.client;

import java.util.function.Supplier;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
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
import net.picklejar.ignemadferrum.entity.Hoofed;
import net.picklejar.ignemadferrum.entity.ModEntities;

public final class HoofedRenderer extends MobRenderer<Hoofed, HoofedRenderer.State, HoofedModel> {
    public static final class State extends LivingEntityRenderState {
        String move = "";
        float moveSeconds;
        float moveWeight;
        String before = "";
        float beforeSeconds;
        float beforeWeight;
        float gait;
        float pace;
    }

    enum Kind {
        MOOSE("moose", 0.9F, 1.8F, 3.4F, false, MooseShape.BONES, MooseShape::layer),
        REARER("rearer", 0.65F, 1.9F, 3.9F, true, RearerShape.BONES, RearerShape::layer);

        final String name;
        final float shadow;
        final float walkStep;
        final float runStep;
        final boolean glowing;
        final String[] bones;
        final Supplier<LayerDefinition> shape;
        final ModelLayerLocation layer;

        Kind(String name, float shadow, float walkStep, float runStep, boolean glowing, String[] bones, Supplier<LayerDefinition> shape) {
            this.name = name;
            this.shadow = shadow;
            this.walkStep = walkStep;
            this.runStep = runStep;
            this.glowing = glowing;
            this.bones = bones;
            this.shape = shape;
            this.layer = new ModelLayerLocation(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, name), "main");
        }

        Identifier texture(String suffix) {
            return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/entity/" + name + suffix + ".png");
        }
    }

    private static final float BLEND_TICKS = 4;
    private final Identifier texture;

    private HoofedRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context, new HoofedModel(context.bakeLayer(kind.layer), kind), kind.shadow);
        texture = kind.texture("");
        if (kind.glowing) {
            RenderType eyes = RenderTypes.eyes(kind.texture("_glow"));
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return eyes;
                }
            });
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Hoofed mob, State state, float partial) {
        super.extractRenderState(mob, state, partial);
        float since = Math.max(0, mob.tickCount + partial - mob.shownAt);
        float in = Mth.clamp(since / BLEND_TICKS, 0, 1);
        state.move = mob.shown.animation;
        state.moveSeconds = since / 20;
        state.moveWeight = in;
        state.before = in < 1 ? mob.before.animation : "";
        state.beforeSeconds = Math.max(0, mob.tickCount + partial - mob.beforeAt) / 20;
        state.beforeWeight = 1 - in;
        state.gait = (float) Mth.lerp(partial, mob.gaitO, mob.gait);
        state.pace = Mth.lerp(partial, mob.paceO, mob.pace);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return texture;
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Kind kind : Kind.values()) {
            event.registerLayerDefinition(kind.layer, kind.shape::get);
        }
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MOOSE.get(), context -> new HoofedRenderer(context, Kind.MOOSE));
        event.registerEntityRenderer(ModEntities.REARER.get(), context -> new HoofedRenderer(context, Kind.REARER));
    }
}
