package net.picklejar.ignemadferrum.fire;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

final class Collapse {
    private static final int MOST = 2048;
    private static final int LEAVES_BROKEN = 16;
    private static final double WIDE = 0.9;
    private static final int STONES = 128;
    private static final int TALLEST = 32;

    private Collapse() {
    }

    static void around(ServerLevel level, BlockPos gone) {
        if (!Burning.ours()) {
            return;
        }
        Deque<BlockPos> open = new ArrayDeque<>(wood(level, gone));
        open.add(gone);
        for (int left = STONES; left > 0 && !open.isEmpty(); ) {
            BlockPos pos = open.poll();
            if (!FallingBlock.isFree(level.getBlockState(pos))) {
                continue;
            }
            for (BlockPos leant : BlockPos.betweenClosed(pos.offset(-Masonry.REACHES, 0, -Masonry.REACHES), pos.offset(Masonry.REACHES, 1, Masonry.REACHES))) {
                if (level.isLoaded(leant) && Masonry.falls(level, leant)) {
                    BlockPos near = leant.immutable();
                    drop(level, near);
                    open.add(near);
                    open.addAll(wood(level, near));
                    left--;
                }
            }
        }
    }

    private static List<BlockPos> wood(ServerLevel level, BlockPos gone) {
        LongSet seen = new LongOpenHashSet();
        List<BlockPos> loose = new ArrayList<>();
        for (BlockPos near : BlockPos.betweenClosed(gone.offset(-1, -1, -1), gone.offset(1, 1, 1))) {
            if (!seen.contains(near.asLong()) && level.isLoaded(near) && joins(level, near, level.getBlockState(near))) {
                loose.addAll(piece(level, near.immutable(), seen));
            }
        }
        loose.sort(Comparator.comparingInt(BlockPos::getY));
        loose.forEach(pos -> drop(level, pos));
        return loose;
    }

    private static List<BlockPos> piece(ServerLevel level, BlockPos start, LongSet seen) {
        LongSet own = new LongOpenHashSet();
        List<BlockPos> piece = new ArrayList<>();
        PriorityQueue<BlockPos> next = new PriorityQueue<>(Comparator.comparingInt(BlockPos::getY));
        next.add(start);
        own.add(start.asLong());
        boolean held = false;
        List<BlockPos> leans = new ArrayList<>();
        while (!next.isEmpty() && !held) {
            BlockPos pos = next.poll();
            piece.add(pos);
            held = own.size() > MOST || rests(level, pos, leans);
            for (BlockPos foot : leans) {
                if (own.add(foot.asLong())) {
                    next.add(foot);
                }
            }
            leans.clear();
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                if (held || own.contains(near.asLong())) {
                    continue;
                }
                if (seen.contains(near.asLong()) || !level.isLoaded(near)) {
                    held = true;
                } else if (joins(level, near, level.getBlockState(near))) {
                    own.add(near.asLong());
                    next.add(near.immutable());
                }
            }
        }
        seen.addAll(own);
        return held ? List.of() : piece;
    }

    private static boolean rests(ServerLevel level, BlockPos pos, List<BlockPos> leans) {
        for (Direction side : Direction.values()) {
            if (side == Direction.UP) {
                continue;
            }
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) {
                return true;
            }
            BlockState state = level.getBlockState(next);
            if (!state.canBeReplaced() && !leafy(level, next, state) && !joins(level, next, state) && holds(level, next, state, side) && stands(level, next, leans)) {
                return true;
            }
        }
        return false;
    }

    private static boolean stands(ServerLevel level, BlockPos stone, List<BlockPos> leans) {
        BlockPos foot = stone;
        for (int left = TALLEST; left > 0; left--) {
            BlockPos under = foot.below();
            BlockState state = level.getBlockState(under);
            if (Masonry.natural(Masonry.real(level, foot))) {
                return true;
            }
            if (joins(level, under, state)) {
                leans.add(under);
                return false;
            }
            if (FallingBlock.isFree(state) || leafy(level, under, state)) {
                return Masonry.steady(level, foot);
            }
            foot = under;
        }
        return true;
    }

    private static boolean holds(ServerLevel level, BlockPos pos, BlockState state, Direction side) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        if (side != Direction.DOWN) {
            return state.isFaceSturdy(level, pos, side.getOpposite());
        }
        return !shape.isEmpty() && (shape.max(Direction.Axis.Y) >= WIDE || shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X) >= WIDE);
    }

    static boolean joins(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || leafy(level, pos, state)) {
            return false;
        }
        if (level.getBlockEntity(pos) instanceof EmberBlockEntity ember) {
            return !ember.glows() && !Burning.flimsy(level, pos, ember.wood());
        }
        return (state.is(Burning.CHARRED_WOOD) || state.is(Burning.ONLY_SMOULDERS) || Burning.burns(level, pos, state)) && !Burning.flimsy(level, pos, state);
    }

    static boolean leafy(ServerLevel level, BlockPos pos, BlockState state) {
        return state.is(BlockTags.LEAVES) || level.getBlockEntity(pos) instanceof EmberBlockEntity ember && ember.wood().is(BlockTags.LEAVES);
    }

    private static void drop(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockPos under = pos.below();
        for (int left = LEAVES_BROKEN; left > 0 && (level.getBlockState(under).isAir() || level.getBlockState(under).is(BlockTags.LEAVES)); left--) {
            if (!level.getBlockState(under).isAir()) {
                level.destroyBlock(under, true);
            }
            under = under.below();
        }
        if (state.isAir() || !FallingBlock.isFree(level.getBlockState(pos.below()))) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof EmberBlockEntity ember) {
            ember.comeDown(level, pos, state);
            return;
        }
        if (state.hasBlockEntity() || Burning.twin(state) != null) {
            level.destroyBlock(pos, true);
            return;
        }
        Tumble.start(level, pos, state);
    }
}
