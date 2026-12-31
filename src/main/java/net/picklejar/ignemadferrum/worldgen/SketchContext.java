package net.picklejar.ignemadferrum.worldgen;

import net.minecraft.world.level.levelgen.DensityFunction;

public record SketchContext(int blockX, int blockY, int blockZ) implements DensityFunction.FunctionContext {
}
