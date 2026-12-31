package net.picklejar.ignemadferrum.worldgen.settlement;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;
import net.picklejar.ignemadferrum.worldgen.SketchContext;

public final class Terrain implements Router.Land {
    private static final int CACHE = 1 << 16;
    private static final int SHELVES = 16;
    private static final int LOOK = 5;
    private static final int DEEPEST = 32;
    private static final int WAYS = 16;
    private static final int CLIFF = 14;

    private final DensityFunction density;
    private final int seaLevel;
    private final Long2IntLinkedOpenHashMap[] shelves = shelves();
    private final Long2IntLinkedOpenHashMap[] sketches = shelves();

    Terrain(RandomState randomState, int seaLevel) {
        this.density = randomState.router().finalDensity();
        this.seaLevel = seaLevel;
    }

    private static Long2IntLinkedOpenHashMap[] shelves() {
        Long2IntLinkedOpenHashMap[] shelves = new Long2IntLinkedOpenHashMap[SHELVES];
        for (int i = 0; i < SHELVES; i++) {
            shelves[i] = new Long2IntLinkedOpenHashMap();
            shelves[i].defaultReturnValue(Integer.MIN_VALUE);
        }
        return shelves;
    }

    @Override
    public int top(int x, int z) {
        return top(shelves, new DensityFunction.SinglePointContext(x, 0, z));
    }

    @Override
    public int sketch(int x, int z) {
        return top(sketches, new SketchContext(x, 0, z));
    }

    @Override
    public boolean sketchWet(int x, int z) {
        return sketch(x, z) < seaLevel - 1;
    }

    private int top(Long2IntLinkedOpenHashMap[] shelves, DensityFunction.FunctionContext place) {
        int x = place.blockX();
        int z = place.blockZ();
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        Long2IntLinkedOpenHashMap tops = shelves[(x >> 4 ^ z >> 4) & SHELVES - 1];
        synchronized (tops) {
            int cached = tops.get(key);
            if (cached != Integer.MIN_VALUE) {
                return cached;
            }
        }
        int top = (int) Math.ceil(density.compute(place)) - 1;
        synchronized (tops) {
            tops.put(key, top);
            if (tops.size() > CACHE) {
                tops.removeFirstInt();
            }
        }
        return top;
    }

    @Override
    public boolean wet(int x, int z) {
        return top(x, z) < seaLevel - 1;
    }

    int deckY() {
        return seaLevel;
    }

    int spread(int x, int z, int radius) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int top = top(x + dx * radius, z + dz * radius);
                min = Math.min(min, top);
                max = Math.max(max, top);
            }
        }
        return min < seaLevel - 1 ? Integer.MAX_VALUE : max - min;
    }

    double prominence(int x, int z, int radius) {
        int centre = Math.max(top(x, z), seaLevel);
        double sum = 0.0;
        for (int way = 0; way < WAYS; way++) {
            double angle = way * Math.PI * 2.0 / WAYS;
            sum += Math.min(CLIFF, centre - Math.max(seaLevel, top(x + (int) (Math.cos(angle) * radius), z + (int) (Math.sin(angle) * radius))));
        }
        return sum / WAYS;
    }

    static double ease(double t) {
        double c = Math.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    void shape(WorldGenLevel level, int x, int z, int target) {
        int top = found(level, x, z);
        if (top == target) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, top, z);
        BlockState surface = level.getBlockState(pos);
        for (int y = top + LOOK; y > target; y--) {
            level.setBlock(pos.setY(y), Blocks.AIR.defaultBlockState(), 2);
        }
        if (top < target) {
            BlockState under = level.getBlockState(pos.setY(top - 1));
            for (int y = top; y < target; y++) {
                level.setBlock(pos.setY(y), under, 2);
            }
        }
        level.setBlock(pos.setY(target), surface, 2);
    }

    public int found(WorldGenLevel level, int x, int z) {
        int top = top(x, z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int from = top + LOOK;
        while (from < top + DEEPEST && ground(level.getBlockState(pos.set(x, from, z)))) {
            from++;
        }
        for (int y = from; y >= top - DEEPEST; y--) {
            if (ground(level.getBlockState(pos.set(x, y, z)))) {
                return y;
            }
        }
        return top;
    }

    private static boolean ground(BlockState state) {
        return state.blocksMotion() && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES);
    }
}
