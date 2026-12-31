package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

public record MapParameterDensityFunction(Parameter parameter) implements DensityFunction.SimpleFunction {
    private static final Codec<Parameter> PARAMETER_CODEC = StringRepresentable.fromEnum(Parameter::values);
    public static final KeyDispatchDataCodec<MapParameterDensityFunction> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    PARAMETER_CODEC.fieldOf("parameter").forGetter(MapParameterDensityFunction::parameter)
            ).apply(instance, MapParameterDensityFunction::new)));

    private static final double WATER_DISTANCE_CAP = 1024.0;

    @Override
    public double compute(FunctionContext context) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        if (parameter == Parameter.WATER_DISTANCE) {
            return Math.min(WATER_DISTANCE_CAP, runtime.map().waterDistanceBlocksAt(context.blockX(), context.blockZ()));
        }
        if (parameter == Parameter.RIVER_CEILING) {
            return runtime.map().riverCeilingAt(context.blockX(), context.blockZ(), runtime.seed());
        }
        return runtime.map().landAt(context, runtime.seed()).value(parameter.terrainParameter().ordinal());
    }

    @Override
    public double minValue() {
        return switch (parameter) {
            case BASE_HEIGHT, RIVER_CEILING -> -64.0;
            case AMPLITUDE, RIDGE_STRENGTH, RIDGE_SHARPNESS, NOISE_SCALE, NOISE_OCTAVES,
                    NOISE_LACUNARITY, NOISE_PERSISTENCE, WATER_DISTANCE -> 0.0;
        };
    }

    @Override
    public double maxValue() {
        return switch (parameter) {
            case BASE_HEIGHT -> 320.0;
            case AMPLITUDE -> 4096.0;
            case RIDGE_STRENGTH -> 262_144.0;
            case RIDGE_SHARPNESS -> 1.0;
            case NOISE_SCALE -> 8.0;
            case NOISE_OCTAVES -> 8.0;
            case NOISE_LACUNARITY -> 4.0;
            case NOISE_PERSISTENCE -> 1.0;
            case WATER_DISTANCE -> WATER_DISTANCE_CAP;
            case RIVER_CEILING -> TerrumbraMapData.NO_RIVER;
        };
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }

    public enum Parameter implements StringRepresentable {
        BASE_HEIGHT("base_height", TerrumbraMapData.TerrainParameter.BASE_HEIGHT),
        AMPLITUDE("amplitude", TerrumbraMapData.TerrainParameter.AMPLITUDE),
        RIDGE_STRENGTH("ridge_strength", TerrumbraMapData.TerrainParameter.RIDGE_STRENGTH),
        RIDGE_SHARPNESS("ridge_sharpness", TerrumbraMapData.TerrainParameter.RIDGE_SHARPNESS),
        NOISE_SCALE("noise_scale", TerrumbraMapData.TerrainParameter.NOISE_SCALE),
        NOISE_OCTAVES("noise_octaves", TerrumbraMapData.TerrainParameter.NOISE_OCTAVES),
        NOISE_LACUNARITY("noise_lacunarity", TerrumbraMapData.TerrainParameter.NOISE_LACUNARITY),
        NOISE_PERSISTENCE("noise_persistence", TerrumbraMapData.TerrainParameter.NOISE_PERSISTENCE),
        WATER_DISTANCE("water_distance", null),
        RIVER_CEILING("river_ceiling", null);

        private final String serializedName;
        private final TerrumbraMapData.TerrainParameter terrainParameter;

        Parameter(String serializedName, TerrumbraMapData.TerrainParameter terrainParameter) {
            this.serializedName = serializedName;
            this.terrainParameter = terrainParameter;
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }

        public TerrumbraMapData.TerrainParameter terrainParameter() {
            return terrainParameter;
        }
    }
}