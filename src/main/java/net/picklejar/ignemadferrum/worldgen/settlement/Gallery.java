package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

public record Gallery(int depth, int height, float chance, BlockStateProvider foot, BlockStateProvider wall, BlockStateProvider window,
                      BlockStateProvider floor, BlockStateProvider ceiling, BlockStateProvider beam, BlockStateProvider roof,
                      BlockStateProvider ridge, BlockStateProvider contents, float contentsChance) {
    static final int NONE = Integer.MIN_VALUE;
    private static final int UNEVEN = 3;
    private static final int BURIED = 8;
    private static final int BAY = 3;
    private static final double EAVE = 1.2;
    private static final double DOOR = 0.8;
    static final Codec<Gallery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(4, 12).fieldOf("depth").forGetter(Gallery::depth),
            Codec.intRange(3, 8).fieldOf("height").forGetter(Gallery::height),
            Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Gallery::chance),
            BlockStateProvider.CODEC.fieldOf("foot").forGetter(Gallery::foot),
            BlockStateProvider.CODEC.fieldOf("wall").forGetter(Gallery::wall),
            BlockStateProvider.CODEC.fieldOf("window").forGetter(Gallery::window),
            BlockStateProvider.CODEC.fieldOf("floor").forGetter(Gallery::floor),
            BlockStateProvider.CODEC.fieldOf("ceiling").forGetter(Gallery::ceiling),
            BlockStateProvider.CODEC.fieldOf("beam").forGetter(Gallery::beam),
            BlockStateProvider.CODEC.fieldOf("roof").forGetter(Gallery::roof),
            BlockStateProvider.CODEC.fieldOf("ridge").forGetter(Gallery::ridge),
            BlockStateProvider.CODEC.fieldOf("contents").forGetter(Gallery::contents),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("contents_chance", 0.0F).forGetter(Gallery::contentsChance)
    ).apply(instance, Gallery::new));

    interface Run {
        double inside(int x, int z);

        int level(int x, int z);

        double door(int x, int z);
    }

    int level(int[] tops) {
        int least = Integer.MAX_VALUE;
        int most = Integer.MIN_VALUE;
        long sum = 0L;
        for (int top : tops) {
            least = Math.min(least, top);
            most = Math.max(most, top);
            sum += top;
        }
        return most - least > UNEVEN ? NONE : Math.round((float) sum / tops.length);
    }

    boolean covers(double inside) {
        return inside >= 0.0 && inside <= depth;
    }

    boolean build(WorldGenLevel level, Terrain terrain, RandomSource random, Run run, int x, int z) {
        double inside = run.inside(x, z);
        boolean covered = covers(inside);
        int base = NONE;
        Direction inward = Direction.NORTH;
        if (covered) {
            base = run.level(x, z);
        } else if (inside > -EAVE && inside < depth + EAVE) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                if (covers(run.inside(x + way.getStepX(), z + way.getStepZ()))) {
                    base = Math.max(base, run.level(x + way.getStepX(), z + way.getStepZ()));
                    inward = way;
                }
            }
        }
        if (base == NONE) {
            return false;
        }
        double slopeX = run.inside(x + 1, z) - run.inside(x - 1, z);
        double slopeZ = run.inside(x, z + 1) - run.inside(x, z - 1);
        Direction.Axis across = Math.abs(slopeX) >= Math.abs(slopeZ) ? Direction.Axis.X : Direction.Axis.Z;
        int along = across == Direction.Axis.X ? z : x;
        boolean joist = Math.floorMod(along, BAY) == 0;
        int eave = base + height + 1;
        int half = Math.max(0, Mth.floor(Math.min(inside, depth - inside) * 2.0 + 1.0));
        int top = eave + half / 2;
        if (!covered) {
            BlockPos end = new BlockPos(x, eave, z);
            if (terrain.top(x, z) >= eave - 1) {
                return false;
            }
            level.setBlock(end, joist ? beam(level, random, end, inward.getAxis())
                    : slab(roof.getState(level, random, end), SlabType.BOTTOM), 2);
            return false;
        }
        boolean wall = false;
        for (Direction way : Direction.Plane.HORIZONTAL) {
            int besideX = x + way.getStepX();
            int besideZ = z + way.getStepZ();
            wall |= !covers(run.inside(besideX, besideZ)) || run.level(besideX, besideZ) != base;
        }
        boolean door = wall && inside > depth / 2.0 && run.door(x, z) <= DOOR;
        boolean window = wall && !door && Math.floorMod(along, BAY * 2) == BAY - 1;
        for (int y = Math.max(terrain.found(level, x, z), base - BURIED); y <= base; y++) {
            put(level, random, y == base && !wall ? floor : foot, x, y, z);
        }
        for (int y = base + 1; y < eave; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            if (!wall || door && y <= base + 2) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            } else {
                put(level, random, y == base + 1 ? foot : window && y == base + 2 ? this.window : this.wall, x, y, z);
            }
        }
        if (!wall && random.nextFloat() < contentsChance && inside < depth / 2.0) {
            put(level, random, contents, x, base + 1, z);
        }
        BlockPos plate = new BlockPos(x, eave, z);
        level.setBlock(plate, joist ? beam(level, random, plate, across) : (wall ? ridge : ceiling).getState(level, random, plate), 2);
        for (int y = eave + 1; y < top; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            level.setBlock(pos, wall ? this.wall.getState(level, random, pos) : Blocks.AIR.defaultBlockState(), 2);
        }
        if (top > eave) {
            put(level, random, ridge, x, top, z);
        }
        BlockPos crown = new BlockPos(x, top + 1, z);
        if (half % 2 == 1) {
            level.setBlock(crown, slab(roof.getState(level, random, crown), SlabType.BOTTOM), 2);
        }
        for (int y = top + 2; y <= terrain.top(x, z) + 1; y++) {
            level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        return true;
    }

    private static void put(WorldGenLevel level, RandomSource random, BlockStateProvider blocks, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        level.setBlock(pos, blocks.getState(level, random, pos), 2);
    }

    private static BlockState slab(BlockState state, SlabType type) {
        return state.trySetValue(BlockStateProperties.SLAB_TYPE, type);
    }

    private BlockState beam(WorldGenLevel level, RandomSource random, BlockPos pos, Direction.Axis axis) {
        return beam.getState(level, random, pos).trySetValue(BlockStateProperties.AXIS, axis);
    }
}
