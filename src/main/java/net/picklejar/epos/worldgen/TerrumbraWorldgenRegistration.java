package net.picklejar.epos.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.DiskConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.picklejar.epos.worldgen.ore.DepositFeature;
import net.picklejar.epos.worldgen.ore.OreExtrasFeature;
import net.picklejar.epos.worldgen.ore.OreTracesFeature;

public final class TerrumbraWorldgenRegistration {
    private TerrumbraWorldgenRegistration() {
    }

    public static void register(RegisterEvent event) {
        event.register(Registries.BIOME_SOURCE,
                Identifier.fromNamespaceAndPath("epos", "map_biome_source"), () -> MapDrivenBiomeSource.CODEC);
        event.register(Registries.DENSITY_FUNCTION_TYPE,
                Identifier.fromNamespaceAndPath("epos", "map_parameter"), () -> MapParameterDensityFunction.CODEC.codec());
        event.register(Registries.DENSITY_FUNCTION_TYPE,
                Identifier.fromNamespaceAndPath("epos", "relief_forms"), () -> ReliefFormsDensityFunction.CODEC.codec());
        event.register(Registries.DENSITY_FUNCTION_TYPE,
                Identifier.fromNamespaceAndPath("epos", "dry_river"), () -> DryRiverDensityFunction.CODEC.codec());
        event.register(Registries.DENSITY_FUNCTION_TYPE,
                Identifier.fromNamespaceAndPath("epos", "fbm"), () -> FbmDensityFunction.CODEC.codec());
        event.register(Registries.CHUNK_GENERATOR,
                Identifier.fromNamespaceAndPath("epos", "terrumbra_surface"),
                () -> TerrumbraSurfaceChunkGenerator.CODEC);
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "quagmire_patch"),
                () -> new QuagmirePatchFeature(DiskConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "water_plant_patch"),
                () -> new WaterPlantPatchFeature(BlockStateConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "natural_bridge"),
                () -> new NaturalBridgeFeature(RockFormationConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "grown_tree"),
                () -> new GrownTreeFeature(GrownTreeConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "kurgan"),
                () -> new KurganFeature(KurganConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "ground_litter"),
                () -> new GroundLitterFeature(GroundLitterFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "creeper"),
                () -> new CreeperFeature(CreeperFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "bark_growth"),
                () -> new BarkGrowthFeature(BarkGrowthFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "heap"),
                () -> new HeapFeature(HeapFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "lying_log"),
                () -> new LyingLogFeature(LyingLogFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "brook"),
                () -> new BrookFeature(BrookFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "ore_extras"),
                () -> new OreExtrasFeature(NoneFeatureConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "ore_traces"),
                () -> new OreTracesFeature(NoneFeatureConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("epos", "deposit"),
                () -> new DepositFeature(DepositFeature.Config.CODEC));
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "under_trees"), () -> UnderTreesFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "tree_density"), () -> TreeDensityPlacementModifier.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "tree_count"), () -> VariantTreeCountPlacement.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "in_variant"), () -> InVariantFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "y_range"), () -> YRangeFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "river_shore"), () -> RiverShoreFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "outside_settlements"), () -> OutsideSettlementsFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "off_road"), () -> OffRoadFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("epos", "climate"), () -> ClimateFilter.TYPE);
    }
}