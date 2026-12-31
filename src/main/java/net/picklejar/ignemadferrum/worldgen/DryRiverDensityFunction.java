package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.picklejar.ignemadferrum.common.worldgen.DryRivers;

public final class DryRiverDensityFunction implements DensityFunction.SimpleFunction {
    private static final MapCodec<DryRivers.Shape> SHAPE = RecordCodecBuilder.<Settings>mapCodec(instance -> instance.group(
            Codec.LONG.optionalFieldOf("salt", 0L).forGetter(Settings::salt),
            Codec.DOUBLE.fieldOf("spacing").forGetter(Settings::spacing),
            Codec.DOUBLE.optionalFieldOf("chance", 1.0).forGetter(Settings::chance),
            Codec.DOUBLE.fieldOf("shortest").forGetter(Settings::shortest),
            Codec.DOUBLE.fieldOf("longest").forGetter(Settings::longest),
            Codec.DOUBLE.fieldOf("width").forGetter(Settings::width),
            Codec.DOUBLE.optionalFieldOf("floor", 0.2).forGetter(Settings::floor),
            Codec.DOUBLE.optionalFieldOf("branches", 0.0).forGetter(Settings::branches),
            Codec.DOUBLE.optionalFieldOf("winding", 0.8).forGetter(Settings::winding),
            Codec.DOUBLE.optionalFieldOf("ragged", 0.15).forGetter(Settings::ragged),
            Codec.BOOL.optionalFieldOf("outlet", false).forGetter(Settings::outlet)
    ).apply(instance, Settings::new)).flatXmap(Settings::shape, shape -> DataResult.success(new Settings(shape.salt(), shape.spacing(),
            shape.chance(), shape.shortest(), shape.longest(), shape.width(), shape.floor(), shape.branches(), shape.winding(), shape.ragged(), shape.outlet())));
    public static final KeyDispatchDataCodec<DryRiverDensityFunction> CODEC = KeyDispatchDataCodec.of(
            SHAPE.xmap(DryRiverDensityFunction::new, function -> function.shape));

    private final DryRivers.Shape shape;
    private volatile Bound bound;

    private DryRiverDensityFunction(DryRivers.Shape shape) {
        this.shape = shape;
    }

    @Override
    public double compute(FunctionContext context) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        Bound current = bound;
        if (current == null || current.map() != runtime.map()) {
            TerrumbraMapData map = runtime.map();
            long seed = runtime.seed();
            current = new Bound(map, new DryRivers(shape, seed, new DryRivers.Water() {
                @Override
                public DryRivers.River nearest(double blockX, double blockZ) {
                    return map.waterNear(blockX, blockZ, seed);
                }

                @Override
                public double level(double blockX, double blockZ) {
                    return map.baseHeightAt((int) Math.floor(blockX), (int) Math.floor(blockZ), seed);
                }
            }));
            bound = current;
        }
        return current.rivers().depthAt(context.blockX(), context.blockZ());
    }

    @Override
    public double minValue() {
        return 0.0;
    }

    @Override
    public double maxValue() {
        return 1.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof DryRiverDensityFunction function && shape.equals(function.shape);
    }

    @Override
    public int hashCode() {
        return shape.hashCode();
    }

    private record Bound(TerrumbraMapData map, DryRivers rivers) {
    }

    private record Settings(long salt, double spacing, double chance, double shortest, double longest, double width, double floor,
                            double branches, double winding, double ragged, boolean outlet) {
        private DataResult<DryRivers.Shape> shape() {
            try {
                return DataResult.success(new DryRivers.Shape(salt, spacing, chance, shortest, longest, width, floor, branches, winding, ragged, outlet));
            } catch (IllegalArgumentException exception) {
                return DataResult.error(exception::getMessage);
            }
        }
    }
}
