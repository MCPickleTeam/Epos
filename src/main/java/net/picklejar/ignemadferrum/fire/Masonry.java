package net.picklejar.ignemadferrum.fire;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

final class Masonry {
    private static final TagKey<Block> NATURAL = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "natural_ground"));
    private static final double WIDE = 0.9;
    static final int REACHES = 2;

    private Masonry() {
    }

    static BlockState real(ServerLevel level, BlockPos pos) {
        BlockState state = EmberBlock.beneath(level, pos, level.getBlockState(pos));
        return level.getBlockEntity(pos) instanceof EmberBlockEntity ember && ember.wood().is(Burning.ONLY_SMOULDERS) ? ember.wood() : state;
    }

    static boolean natural(BlockState state) {
        return state.is(NATURAL);
    }

    static boolean falls(ServerLevel level, BlockPos pos) {
        BlockState state = real(level, pos);
        return built(level, pos, state) && FallingBlock.isFree(level.getBlockState(pos.below())) && !steady(level, pos);
    }

    static boolean steady(ServerLevel level, BlockPos start) {
        int reach = real(level, start).is(Burning.ONLY_SMOULDERS) ? 1 : 1 + Math.floorMod(start.hashCode(), REACHES);
        Map<BlockPos, Integer> steps = new HashMap<>(Map.of(start, 0));
        Queue<BlockPos> next = new ArrayDeque<>(steps.keySet());
        while (!next.isEmpty()) {
            BlockPos pos = next.poll();
            if (natural(real(level, pos)) || !FallingBlock.isFree(level.getBlockState(pos.below()))) {
                return true;
            }
            int step = steps.get(pos) + 1;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos near = pos.relative(side);
                if (step > reach || steps.containsKey(near)) {
                    continue;
                }
                if (!level.isLoaded(near)) {
                    return true;
                }
                BlockState state = real(level, near);
                if (natural(state) || built(level, near, state) || Collapse.joins(level, near, level.getBlockState(near))) {
                    steps.put(near, step);
                    next.add(near);
                }
            }
        }
        return false;
    }

    private static boolean built(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.canBeReplaced() || natural(state) || state.getBlock() instanceof FallingBlock || state.getDestroySpeed(level, pos) < 0
                || Collapse.leafy(level, pos, state) || !state.is(Burning.ONLY_SMOULDERS) && Collapse.joins(level, pos, state)) {
            return false;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && (state.is(BlockTags.WALLS) || shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X) >= WIDE
                || shape.max(Direction.Axis.Z) - shape.min(Direction.Axis.Z) >= WIDE);
    }
}
