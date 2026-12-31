package net.picklejar.ignemadferrum.client;

import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.model.quad.MutableQuad;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.fire.Burning;
import net.picklejar.ignemadferrum.fire.Charring;
import net.picklejar.ignemadferrum.fire.EmberBlock;
import net.picklejar.ignemadferrum.fire.EmberBlockEntity;
import org.jspecify.annotations.Nullable;

public final class CharredModel implements DynamicBlockStateModel {
    private static final int PLAIN = -1;
    private static final int CHAR = 0xFF2B2624;
    private static final int GLOW = 15;
    private static final int REMEMBERED = 4096;
    private final Material.Baked veins;
    private final Material.Baked specks;
    private final int count;
    private final Map<BlockStateModelPart, BlockStateModelPart> smouldering = remembered();
    private final Map<BlockStateModelPart, BlockStateModelPart> hot = remembered();
    private final Map<BlockStateModelPart, BlockStateModelPart> flaring = remembered();
    private final Map<BlockStateModelPart, BlockStateModelPart> charred = remembered();

    private CharredModel(Material.Baked veins, Material.Baked specks, int count) {
        this.veins = veins;
        this.specks = specks;
        this.count = count;
    }

    private static Map<BlockStateModelPart, BlockStateModelPart> remembered() {
        return CacheBuilder.newBuilder().weakKeys().maximumSize(REMEMBERED).<BlockStateModelPart, BlockStateModelPart>build().asMap();
    }

    public static void register(RegisterBlockStateModels event) {
        event.registerModel(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "charred"), Unbaked.CODEC);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        BlockState burnt = level.getModelData(pos).get(EmberBlockEntity.BURNING);
        if (burnt == null || burnt.getBlock() instanceof EmberBlock) {
            burnt = EmberBlockEntity.usual(count);
        }
        EmberBlock.Stage stage = state.getValueOrElse(EmberBlock.STAGE, EmberBlock.Stage.SMOKE);
        BlockState into = stage == EmberBlock.Stage.HOT || stage == EmberBlock.Stage.CHARRED ? Charring.charred(burnt) : null;
        BlockState shown = into == null ? burnt : into;
        int tone = into == null ? CHAR : PLAIN;
        List<BlockStateModelPart> own = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(shown).collectParts(level, pos, shown, random, own);
        if (stage == EmberBlock.Stage.SMOKE) {
            parts.addAll(own);
            return;
        }
        if (stage == EmberBlock.Stage.SMOULDER || stage == EmberBlock.Stage.COOLING) {
            own.forEach(part -> parts.add(smouldering.computeIfAbsent(part, whole -> burn(whole, PLAIN, specks))));
            return;
        }
        boolean glows = stage == EmberBlock.Stage.HOT && (Burning.flimsy(level, pos, burnt) || !Burning.flares(level, pos, burnt));
        Map<BlockStateModelPart, BlockStateModelPart> known = glows ? hot : stage == EmberBlock.Stage.HOT ? flaring : charred;
        own.forEach(part -> parts.add(known.computeIfAbsent(part, whole -> burn(whole, tone, glows ? veins : null))));
    }

    private BlockStateModelPart burn(BlockStateModelPart part, int tone, Material.@Nullable Baked glow) {
        List<List<BakedQuad>> quads = new ArrayList<>();
        for (Direction side : Direction.values()) {
            quads.add(burn(part.getQuads(side), tone, glow));
        }
        quads.add(burn(part.getQuads(null), tone, glow));
        return new Part(quads, part.useAmbientOcclusion(), part.particleMaterial(), part.materialFlags() | BakedQuad.FLAG_ANIMATED);
    }

    private List<BakedQuad> burn(List<BakedQuad> quads, int tone, Material.@Nullable Baked glow) {
        List<BakedQuad> burnt = new ArrayList<>();
        for (BakedQuad quad : quads) {
            MutableQuad dark = new MutableQuad().setFrom(quad);
            for (int corner = 0; corner < BakedQuad.VERTEX_COUNT; corner++) {
                dark.setColor(corner, ARGB.multiply(dark.color(corner), tone));
            }
            burnt.add(dark.toBakedQuad());
        }
        for (BakedQuad quad : glow != null ? quads : List.<BakedQuad>of()) {
            VeinCut.solid(quad).forEach(solid -> burnt.add(solid.setSprite(glow).bakeUvsFromPosition().setColor(-1).setTintIndex(-1)
                    .setShade(false).setAmbientOcclusion(false).setLightEmission(GLOW).toBakedQuad()));
        }
        return List.copyOf(burnt);
    }

    @Override
    public Material.Baked particleMaterial() {
        return veins;
    }

    @Override
    public int materialFlags() {
        return BakedQuad.FLAG_ANIMATED;
    }

    private record Part(List<List<BakedQuad>> quads, boolean useAmbientOcclusion, Material.Baked particleMaterial, int materialFlags)
            implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) {
            return quads.get(side == null ? Direction.values().length : side.ordinal());
        }
    }

    public record Unbaked(Identifier veins, Identifier specks, int count) implements CustomUnbakedBlockStateModel {
        private static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("veins").forGetter(Unbaked::veins),
                Identifier.CODEC.fieldOf("specks").forGetter(Unbaked::specks),
                Codec.INT.fieldOf("count").forGetter(Unbaked::count)).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> codec() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new CharredModel(baker.materials().get(new Material(veins), veins::toString), baker.materials().get(new Material(specks), specks::toString), count);
        }
    }
}
