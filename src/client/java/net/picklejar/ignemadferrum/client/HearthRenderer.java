package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.fire.HearthBlock;
import net.picklejar.ignemadferrum.fire.HearthBlockEntity;
import net.picklejar.ignemadferrum.fire.HearthLay;
import net.picklejar.ignemadferrum.fire.Hearths;
import org.jspecify.annotations.Nullable;

public final class HearthRenderer implements BlockEntityRenderer<HearthBlockEntity, HearthRenderer.State> {
    private static final float LOG_LONG = HearthLay.LONG;
    private static final float STICK_ACROSS = 0.68F;
    private static final float STICK_UP = HearthLay.STICK * 16;
    private static final float TWIGS = 0.85F;
    private static final float LUMP = 0.34F;
    private static final float LUMP_UP = 1.7F;
    private static final float LUMP_AWAY = 2.1F * HearthLay.PIXEL;
    private static final float FOOD = 0.375F;
    private static final float FOOD_UP = HearthLay.FOOD * 16;
    private final ItemModelResolver resolver;

    public HearthRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    private record Laid(ItemStackRenderState item, HearthLay.Spot spot, float drop) {
    }

    private record Food(ItemStackRenderState item, int slot, float height) {
    }

    public static final class State extends BlockEntityRenderState {
        final List<ItemStackRenderState> brushwood = new ArrayList<>();
        final List<Laid> laid = new ArrayList<>();
        final List<Food> food = new ArrayList<>();
        Direction facing = Direction.NORTH;
        int seed;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    private ItemStackRenderState resolve(HearthBlockEntity hearth, ItemStack stack, int seed) {
        ItemStackRenderState item = new ItemStackRenderState();
        resolver.updateForTopItem(item, stack, ItemDisplayContext.FIXED, hearth.getLevel(), null, seed);
        return item;
    }

    @Override
    public void extractRenderState(HearthBlockEntity hearth, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(hearth, state, partialTicks, camera, breakProgress);
        state.brushwood.clear();
        state.laid.clear();
        state.food.clear();
        state.facing = hearth.getBlockState().getValue(CampfireBlock.FACING);
        state.seed = (int) hearth.getBlockPos().asLong();
        ItemStack twigs = new ItemStack(Hearths.item("brushwood"));
        for (int i = 0; i < hearth.brushwood() && !hearth.getBlockState().getValue(HearthBlock.EMBERS); i++) {
            state.brushwood.add(resolve(hearth, twigs, state.seed + i));
        }
        HearthLay lay = HearthLay.of(hearth);
        for (int i = 0; i < lay.spots().size(); i++) {
            HearthLay.Spot spot = lay.spots().get(i);
            boolean top = i == lay.spots().size() - 1 || lay.spots().stream().skip(i + 1).noneMatch(next -> next.cell() == spot.cell());
            state.laid.add(new Laid(resolve(hearth, spot.stack(), state.seed + 7 + i), spot, top ? ShelfRenderer.drop(hearth.placedAt[spot.cell()]) : 0));
        }
        for (int slot = 0; slot < hearth.getItems().size(); slot++) {
            if (!hearth.getItems().get(slot).isEmpty()) {
                state.food.add(new Food(resolve(hearth, hearth.getItems().get(slot), state.seed + 40 + slot), slot,
                        lay.under(slot) + ShelfRenderer.drop(hearth.servedAt[slot])));
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.brushwood.size(); i++) {
            pose.pushPose();
            pose.translate(0.5F, TWIGS / 2 + i * HearthLay.TWIGS_STEP, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(i * 97F + (state.seed & 31)));
            pose.translate(i == 0 ? 0 : 0.5F * HearthLay.PIXEL, 0, 0);
            pose.scale(TWIGS, TWIGS, TWIGS);
            state.brushwood.get(i).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        for (Laid laid : state.laid) {
            pose.pushPose();
            pose.translate(0.5F, laid.spot().height() + laid.drop(), 0.5F);
            if (laid.spot().cell() == HearthLay.CENTRE) {
                lump(state, pose, laid.spot());
            } else {
                ring(state, pose, laid.spot());
            }
            laid.item().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        for (Food food : state.food) {
            pose.pushPose();
            pose.translate(0.5F, food.height() + HearthLay.FOOD / 2, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(-Direction.from2DDataValue((food.slot() + state.facing.get2DDataValue()) % 4).toYRot()));
            pose.translate(-HearthLay.FOOD_AWAY, 0, -HearthLay.FOOD_AWAY);
            pose.mulPose(Axis.YP.rotationDegrees(lean(state.seed + food.slot(), 25)));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(FOOD, FOOD, FOOD_UP);
            food.item().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    private static float lean(int seed, float most) {
        return ((ShelfRenderer.mix(seed) & 255) / 127.5F - 1) * most;
    }

    private static void ring(State state, PoseStack pose, HearthLay.Spot spot) {
        pose.mulPose(Axis.YP.rotationDegrees(180F - state.facing.toYRot() - 90F * spot.cell()));
        pose.translate(spot.aside(), 0, spot.out());
        pose.mulPose(Axis.YP.rotationDegrees(90F));
        pose.mulPose(Axis.XP.rotationDegrees(-90F));
        if (spot.stick() == 0) {
            pose.translate(0, 0, 1.5F * HearthLay.PIXEL);
            pose.scale(1, LOG_LONG, 1);
        } else {
            pose.translate(0, 0, HearthLay.STICK / 2);
            pose.mulPose(Axis.ZP.rotationDegrees(lean(state.seed + spot.cell() * 5 + spot.level() * 11 + spot.stick(), 4)));
            pose.scale(STICK_ACROSS, STICK_ACROSS, STICK_UP);
            pose.mulPose(Axis.ZP.rotationDegrees(-45));
        }
    }

    private static void lump(State state, PoseStack pose, HearthLay.Spot spot) {
        int layer = spot.level() / HearthLay.LUMPS;
        int hash = state.seed + spot.level() * 31;
        pose.mulPose(Axis.YP.rotationDegrees(spot.level() * 90F + layer * 45F + (state.seed & 63)));
        pose.translate(LUMP_AWAY * (layer % 2 == 0 ? 1 : 0.6F), HearthLay.LUMP_STEP / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(lean(hash, 180)));
        pose.mulPose(Axis.XP.rotationDegrees(90 + lean(hash + 1, 16)));
        pose.mulPose(Axis.YP.rotationDegrees(lean(hash + 2, 16)));
        pose.scale(LUMP, LUMP, LUMP_UP);
    }
}
