package net.picklejar.epos.client.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.smithing.ModularTools;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

public record OwnPart(String slot, ItemTransforms transforms, Matrix4fc at) implements ItemModel {
    @Override
    public void update(ItemStackRenderState output, ItemStack tool, ItemModelResolver resolver, ItemDisplayContext context,
            @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);
        ItemStack part = ModularTools.ownLook(tool, slot);
        if (part.isEmpty()) {
            return;
        }
        if (tool.hasFoil()) {
            part.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        PieceLayers layers = (PieceLayers) output;
        int before = layers.epos$count();
        resolver.appendItemLayers(output, part, ItemDisplayContext.NONE, level, owner, seed);
        layers.epos$place(before, transforms.getTransform(context), at);
    }

    public record Unbaked(String slot, Identifier base) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("slot").forGetter(Unbaked::slot),
                Identifier.CODEC.fieldOf("base").forGetter(Unbaked::base)).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(base);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return new OwnPart(slot, context.blockModelBaker().getModel(base).getTopTransforms(), new Matrix4f(transformation));
        }
    }
}
