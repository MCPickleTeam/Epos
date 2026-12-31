package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;
import net.neoforged.neoforge.fluids.FluidStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.vat.KettleBlockEntity;
import net.picklejar.ignemadferrum.vat.Liquid;
import net.picklejar.ignemadferrum.vat.LiquidBlockEntity;
import net.picklejar.ignemadferrum.vat.VatBlockEntity;
import net.picklejar.ignemadferrum.vat.Vats;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class LiquidRenderer<T extends LiquidBlockEntity> implements BlockEntityRenderer<T, LiquidRenderer.State> {
    private static final float EIGHTH = (float) Math.tan(Math.PI / 8);
    private static final float LIES = 0.34F;
    private static final float BOBS = 0.012F;
    private final ItemModelResolver resolver;
    private final Function<T, List<ItemStack>> floats;
    private final float bottom;
    private final float top;
    private final float radius;

    private LiquidRenderer(BlockEntityRendererProvider.Context context, Function<T, List<ItemStack>> floats, float bottom, float top, float radius) {
        resolver = context.itemModelResolver();
        this.floats = floats;
        this.bottom = bottom / 16;
        this.top = top / 16;
        this.radius = radius / 16;
    }

    public static LiquidRenderer<VatBlockEntity> vat(BlockEntityRendererProvider.Context context) {
        return new LiquidRenderer<>(context, vat -> vat.closed() ? List.of() : vat.items(), 1.6F, 13.5F, 5.9F);
    }

    public static LiquidRenderer<KettleBlockEntity> kettle(BlockEntityRendererProvider.Context context) {
        return new LiquidRenderer<>(context, kettle -> List.of(kettle.made()), 1, 8, 4.9F);
    }

    public static void models(RegisterFluidModelsEvent event) {
        for (Liquid liquid : Liquid.values()) {
            Material still = new Material(liquid.thick() ? Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "block/tar_still") : Identifier.withDefaultNamespace("block/water_still"));
            event.register(new FluidModel.Unbaked(still, still, null, FluidTintSources.constant(liquid.colour())), Vats.fluid(liquid), Vats.flowing(liquid));
        }
    }

    public static final class State extends BlockEntityRenderState {
        final List<ItemStackRenderState> items = new ArrayList<>();
        @Nullable TextureAtlasSprite sprite;
        int colour;
        float height;
        float time;
        boolean wet;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T vessel, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(vessel, state, partialTicks, camera, breakProgress);
        FluidStack liquid = vessel.liquid();
        state.wet = !liquid.isEmpty() && !(vessel instanceof VatBlockEntity vat && vat.closed());
        state.height = Mth.lerp(liquid.isEmpty() ? 0 : vessel.filled(), bottom, top);
        state.time = vessel.getLevel() == null ? 0 : vessel.getLevel().getGameTime() % 24000 + partialTicks;
        if (state.wet) {
            FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(liquid.getFluid().defaultFluidState());
            state.sprite = model.stillMaterial().sprite();
            state.colour = model.fluidTintSource() == null ? -1 : model.fluidTintSource().colorInWorld(liquid.getFluid().defaultFluidState(),
                    vessel.getBlockState(), Minecraft.getInstance().level, vessel.getBlockPos());
        }
        state.items.clear();
        for (ItemStack stack : floats.apply(vessel)) {
            if (!stack.isEmpty()) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, stack, ItemDisplayContext.FIXED, vessel.getLevel(), null, state.items.size());
                state.items.add(item);
            }
        }
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, State state, float farther, float wideFar, float nearer, float wideNear) {
        float[] at = {0.5F - wideFar, farther, 0.5F - wideNear, nearer, 0.5F + wideNear, nearer, 0.5F + wideFar, farther};
        for (int i = 0; i < 4; i++) {
            buffer.addVertex(pose, at[i * 2], state.height, at[i * 2 + 1]).setColor(state.colour).setUv(state.sprite.getU(at[i * 2]), state.sprite.getV(at[i * 2 + 1]))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords).setNormal(pose, 0, 1, 0);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.wet && state.sprite != null) {
            float half = radius * EIGHTH;
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(state.sprite.atlasLocation()), (p, buffer) -> {
                quad(buffer, p, state, 0.5F - radius, half, 0.5F - half, radius);
                quad(buffer, p, state, 0.5F - half, radius, 0.5F + half, radius);
                quad(buffer, p, state, 0.5F + half, radius, 0.5F + radius, half);
            });
        }
        for (int i = 0; i < state.items.size(); i++) {
            float turn = Mth.TWO_PI * i / state.items.size() + 0.6F;
            float out = state.items.size() == 1 ? 0 : radius * 0.5F;
            pose.pushPose();
            pose.translate(0.5F + Mth.cos(turn) * out, state.height + 0.012F + (state.wet ? BOBS * Mth.sin(state.time * 0.06F + i * 2) : i * 0.004F), 0.5F + Mth.sin(turn) * out);
            pose.mulPose(Axis.YP.rotationDegrees(i * 77 + 20));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(LIES, LIES, LIES);
            state.items.get(i).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
