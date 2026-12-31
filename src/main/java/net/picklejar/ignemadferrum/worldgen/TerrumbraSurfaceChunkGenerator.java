package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;
import net.picklejar.ignemadferrum.common.worldgen.ColumnSlope;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TerrumbraSurfaceChunkGenerator extends NoiseBasedChunkGenerator {
    private static final int BED_DEPTH = 3;
    private static final double LAYER_ROUGHNESS = 2.5;
    private static final Identifier LAYER_GRAIN = Identifier.fromNamespaceAndPath("epos", "terrumbra_surface_grain");
    public static final MapCodec<TerrumbraSurfaceChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(generator -> generator.biomeSource),
                    NoiseGeneratorSettings.CODEC.fieldOf("settings")
                            .forGetter(TerrumbraSurfaceChunkGenerator::generatorSettings)
            ).apply(instance, instance.stable(TerrumbraSurfaceChunkGenerator::new)));

    public TerrumbraSurfaceChunkGenerator(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> settings) {
        super(biomeSource, settings);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState,
                             ChunkAccess protoChunk) {
        super.buildSurface(region, structureManager, randomState, protoChunk);
        if (!SharedConstants.debugVoidTerrain(protoChunk.getPos()) && !SharedConstants.DEBUG_DISABLE_SURFACE) {
            applySurfaceMaterials(randomState, protoChunk);
        }
    }

    private void applySurfaceMaterials(RandomState randomState, ChunkAccess chunk) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        TerrumbraMapData map = runtime.map();
        ChunkPos chunkPos = chunk.getPos();
        Map<Identifier, TerrumbraMapData.SurfaceMaterialProfile> profiles = new HashMap<>();
        Map<Identifier, BlockState> blocks = new HashMap<>();
        Map<Identifier, NormalNoise> noises = new HashMap<>();
        Map<Long, Double> surfaceHeights = new HashMap<>();
        SurfaceHeightFunction heightFunction = (x, z) -> surfaceHeights.computeIfAbsent(columnKey(x, z),
                ignored -> surfaceHeight(randomState, x, z));

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int blockX = chunkPos.getMinBlockX() + localX;
                int blockZ = chunkPos.getMinBlockZ() + localZ;
                int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, localX, localZ);
                if (!chunk.getHeightAccessorForGeneration().isInsideBuildHeight(surfaceY)) {
                    continue;
                }

                Holder<Biome> biome = this.biomeSource.getNoiseBiome(QuartPos.fromBlock(blockX),
                        QuartPos.fromBlock(surfaceY), QuartPos.fromBlock(blockZ), randomState.sampler());
                Identifier biomeId = biome.unwrapKey().map(ResourceKey::identifier).orElse(null);
                if (biomeId == null) {
                    continue;
                }
                TerrumbraMapData.SurfaceMaterialProfile profile = profiles.computeIfAbsent(biomeId,
                        map::surfaceMaterialsFor);
                if (profile.strata() != null) {
                    applyStrata(chunk, profile.strata(), blockX, surfaceY, blockZ, blocks);
                }
                if (profile.rockLayers() != null) {
                    applyRockLayers(chunk, profile.rockLayers(), randomState, noises, blockX, surfaceY, blockZ, blocks);
                }

                Identifier bed = map.riverGroundAt(blockX, blockZ, runtime.seed());
                if (bed != null) {
                    applyRiverBed(chunk, block(blocks, bed), blockX, blockZ, BED_DEPTH);
                    continue;
                }

                BlockState current = chunk.getBlockState(new BlockPos(blockX, surfaceY, blockZ));
                if (current.isAir() || !current.getFluidState().isEmpty()) {
                    continue;
                }
                if (map.cliffs() != null && applyCliff(chunk, map, profile, biome.value(), randomState, noises, blocks,
                        blockX, surfaceY, blockZ, runtime.seed(), heightFunction)) {
                    continue;
                }

                Identifier material = snowMaterial(profile, randomState, noises, blockX, blockZ, surfaceY,
                        heightFunction);
                if (material == null) {
                    material = heightBandMaterial(profile, randomState, noises, blockX, blockZ, surfaceY);
                }
                if (material == null) {
                    material = patchMaterial(profile, randomState, noises, blockX, blockZ, surfaceY, heightFunction);
                }
                if (material == null) {
                    continue;
                }

                BlockState state = block(blocks, material);
                if (profile.rockLayers() != null && state == this.generatorSettings().value().defaultBlock()) {
                    state = block(blocks, profile.rockLayers().getFirst().block());
                }
                chunk.setBlockState(new BlockPos(blockX, surfaceY, blockZ), state);
            }
        }
    }

    private static boolean applyCliff(ChunkAccess chunk, TerrumbraMapData map, TerrumbraMapData.SurfaceMaterialProfile profile,
                                      Biome biome, RandomState randomState, Map<Identifier, NormalNoise> noises,
                                      Map<Identifier, BlockState> blocks, int blockX, int surfaceY, int blockZ, long seed,
                                      SurfaceHeightFunction surfaceHeight) {
        CliffFaces cliffs = map.cliffs();
        boolean river = map.riverCliffAt(blockX, blockZ, seed);
        if (!river && (map.waterDistanceBlocksAt(blockX, blockZ) > cliffs.reach() || cliffs.ownFace(profile))) {
            return false;
        }
        double lowest = ColumnSlope.lowestNeighborHeight(blockX, blockZ, (x, z) -> x >> 4 == blockX >> 4 && z >> 4 == blockZ >> 4
                ? chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x & 15, z & 15) + 1.0 : surfaceHeight.heightAt(x, z));
        if (surfaceY + 1.5 - lowest < cliffs.drop()
                || noiseValue(randomState, noises, cliffs.noise(), blockX, blockZ) > cliffs.turf()) {
            return false;
        }
        MapDescriptor.Face face = cliffs.faceOf(profile, chunk, blockX, surfaceY, blockZ);
        if (face == null) {
            return false;
        }
        if (river) {
            face = cliffs.seam(face, map.riverSeamAt(blockX, blockZ, seed));
        }
        List<MapDescriptor.Part> mix = face.suiting(biome.getModifiedClimateSettings().downfall());
        int bottom = Math.max(surfaceY - cliffs.depth() + 1, (int) Math.floor(lowest) - 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = surfaceY; y >= bottom; y--) {
            double roll = (HashCommon.mix(Mth.getSeed(blockX, y, blockZ) ^ seed) >>> 11) * 0x1.0p-53;
            chunk.setBlockState(pos.set(blockX, y, blockZ), block(blocks, Identifier.parse(MapDescriptor.Part.pick(mix, roll).block())));
        }
        return true;
    }

    private static BlockState block(Map<Identifier, BlockState> blocks, Identifier material) {
        return blocks.computeIfAbsent(material, id -> BuiltInRegistries.BLOCK.getOptional(id)
                .orElseThrow(() -> new IllegalStateException("Unknown Terrumbra surface block: " + id))
                .defaultBlockState());
    }

    private static void applyRiverBed(ChunkAccess chunk, BlockState bed, int blockX, int blockZ, int depth) {
        int floor = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, blockX & 15, blockZ & 15);
        for (int y = floor; y > floor - depth; y--) {
            chunk.setBlockState(new BlockPos(blockX, y, blockZ), bed);
        }
    }

    private void applyStrata(ChunkAccess chunk, TerrumbraMapData.Strata strata, int blockX, int surfaceY, int blockZ,
                             Map<Identifier, BlockState> blocks) {
        BlockState rock = this.generatorSettings().value().defaultBlock();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = Math.min(surfaceY, strata.to() - 1); y >= strata.from(); y--) {
            pos.set(blockX, y, blockZ);
            if (chunk.getBlockState(pos) != rock) {
                continue;
            }
            Identifier bed = strata.blockAt(y);
            BlockState state = blocks.computeIfAbsent(bed, id -> BuiltInRegistries.BLOCK.getOptional(id)
                    .orElseThrow(() -> new IllegalStateException("Unknown Terrumbra strata block: " + id))
                    .defaultBlockState());
            chunk.setBlockState(pos, state);
        }
    }

    private void applyRockLayers(ChunkAccess chunk, List<TerrumbraMapData.RockLayer> layers, RandomState randomState,
                                 Map<Identifier, NormalNoise> noises, int blockX, int surfaceY, int blockZ,
                                 Map<Identifier, BlockState> blocks) {
        BlockState rock = this.generatorSettings().value().defaultBlock();
        double grain = noiseValue(randomState, noises, LAYER_GRAIN, blockX, blockZ) * LAYER_ROUGHNESS;
        int top = surfaceY;
        for (int index = 0; index < layers.size(); index++) {
            TerrumbraMapData.RockLayer layer = layers.get(index);
            int bottom = chunk.getMinY();
            if (index < layers.size() - 1) {
                bottom = Math.max(bottom, layerBottom(layer, grain, randomState, noises, blockX, blockZ));
            }
            BlockState state = block(blocks, layer.block());
            for (int y = top; y >= bottom; y--) {
                LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                if (section.getBlockState(blockX & 15, y & 15, blockZ & 15) == rock) {
                    section.setBlockState(blockX & 15, y & 15, blockZ & 15, state, false);
                }
            }
            top = Math.min(top, bottom - 1);
        }
    }

    private static int layerBottom(TerrumbraMapData.RockLayer layer, double grain, RandomState randomState,
                                   Map<Identifier, NormalNoise> noises, int blockX, int blockZ) {
        return (int) Math.floor(layer.downTo() + grain + layer.variation()
                * noise(randomState, noises, layer.noise()).getValue(blockX, layer.downTo() * 16.0, blockZ));
    }

    public Block rockAt(RandomState randomState, int blockX, int blockY, int blockZ) {
        Identifier biome = this.biomeSource.getNoiseBiome(QuartPos.fromBlock(blockX), QuartPos.fromBlock(blockY),
                QuartPos.fromBlock(blockZ), randomState.sampler()).unwrapKey().map(ResourceKey::identifier).orElse(null);
        List<TerrumbraMapData.RockLayer> layers = biome == null ? null
                : TerrumbraMapRuntime.current().map().surfaceMaterialsFor(biome).rockLayers();
        if (layers == null) {
            return this.generatorSettings().value().defaultBlock().getBlock();
        }
        Map<Identifier, NormalNoise> noises = new HashMap<>();
        double grain = noiseValue(randomState, noises, LAYER_GRAIN, blockX, blockZ) * LAYER_ROUGHNESS;
        for (TerrumbraMapData.RockLayer layer : layers.subList(0, layers.size() - 1)) {
            if (blockY >= layerBottom(layer, grain, randomState, noises, blockX, blockZ)) {
                return block(new HashMap<>(), layer.block()).getBlock();
            }
        }
        return block(new HashMap<>(), layers.getLast().block()).getBlock();
    }

    private static double surfaceHeight(RandomState randomState, int blockX, int blockZ) {
        return randomState.router().finalDensity().compute(new DensityFunction.SinglePointContext(blockX, 0, blockZ));
    }

    private static Identifier snowMaterial(TerrumbraMapData.SurfaceMaterialProfile profile, RandomState randomState,
                                           Map<Identifier, NormalNoise> noises, int blockX, int blockZ, int surfaceY,
                                           SurfaceHeightFunction surfaceHeight) {
        TerrumbraMapData.SnowMaterial snow = profile.snow();
        if (snow == null || !snow.enabled()) {
            return null;
        }
        if (!ColumnSlope.isWithinNeighborHeightDifference(blockX, blockZ, surfaceY + 1.0,
                snow.maxSlopeDifference(), surfaceHeight::heightAt)) {
            return null;
        }
        double snowLine = snow.height() + noiseValue(randomState, noises, snow.boundaryNoise(), blockX, blockZ)
                * snow.boundaryVariation();
        return surfaceY >= snowLine ? snow.block() : null;
    }

    private static Identifier heightBandMaterial(TerrumbraMapData.SurfaceMaterialProfile profile,
                                                 RandomState randomState, Map<Identifier, NormalNoise> noises,
                                                 int blockX, int blockZ, int surfaceY) {
        if (profile.heightBands().isEmpty()) {
            return null;
        }
        double boundaryOffset = noiseValue(randomState, noises, profile.heightBandNoise(), blockX, blockZ)
                * profile.heightBandVariation();
        for (TerrumbraMapData.HeightBand band : profile.heightBands()) {
            if (surfaceY >= band.minY() + boundaryOffset && surfaceY <= band.maxY() + boundaryOffset) {
                return band.block();
            }
        }
        return null;
    }

    private static Identifier patchMaterial(TerrumbraMapData.SurfaceMaterialProfile profile,
                                            RandomState randomState, Map<Identifier, NormalNoise> noises,
                                            int blockX, int blockZ, int surfaceY,
                                            SurfaceHeightFunction surfaceHeight) {
        for (TerrumbraMapData.PatchMaterial patch : profile.patches()) {
            if ((patch.minY() != null && surfaceY < patch.minY())
                    || (patch.maxY() != null && surfaceY > patch.maxY())
                    || (patch.maxNeighborHeightDifference() != null
                    && !ColumnSlope.isWithinNeighborHeightDifference(blockX, blockZ, surfaceY + 1.0,
                    patch.maxNeighborHeightDifference(), surfaceHeight::heightAt))
                    || (patch.minNeighborHeightDifference() != null
                    && ColumnSlope.isWithinNeighborHeightDifference(blockX, blockZ, surfaceY + 1.0,
                    patch.minNeighborHeightDifference(), surfaceHeight::heightAt))) {
                continue;
            }
            double value = noiseValue(randomState, noises, patch.noise(), blockX, blockZ);
            if (between(value, patch.minThreshold(), patch.maxThreshold())) {
                return patch.block();
            }
            if (patch.edgeNoise() != null
                    && between(value, patch.edgeMinThreshold(), patch.edgeMaxThreshold())
                    && between(noiseValue(randomState, noises, patch.edgeNoise(), blockX, blockZ),
                    patch.edgeNoiseMinThreshold(), patch.edgeNoiseMaxThreshold())) {
                return patch.block();
            }
        }
        return null;
    }

    private static double noiseValue(RandomState randomState, Map<Identifier, NormalNoise> noises,
                                     Identifier noiseId, int blockX, int blockZ) {
        return noise(randomState, noises, noiseId).getValue(blockX, 0.0, blockZ);
    }

    private static NormalNoise noise(RandomState randomState, Map<Identifier, NormalNoise> noises, Identifier noiseId) {
        return noises.computeIfAbsent(noiseId, id -> randomState.getOrCreateNoise(
                ResourceKey.create(Registries.NOISE, id)));
    }

    private static boolean between(double value, double min, double max) {
        return value >= min && value <= max;
    }

    private static long columnKey(int blockX, int blockZ) {
        return (long) blockX << 32 | blockZ & 0xFFFFFFFFL;
    }

    @FunctionalInterface
    private interface SurfaceHeightFunction {
        double heightAt(int blockX, int blockZ);
    }

}