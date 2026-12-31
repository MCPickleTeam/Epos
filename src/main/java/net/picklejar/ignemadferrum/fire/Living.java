package net.picklejar.ignemadferrum.fire;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.worldgen.ThicketBlock;

final class Living {
    private static final TagKey<Block> LOGS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "living_logs"));
    private static final int MOST = 64;

    private Living() {
    }

    static boolean grows(ServerLevel level, BlockPos pos, BlockState state) {
        return leaf(state) || state.is(LOGS) && crowned(level, pos);
    }

    private static boolean leaf(BlockState state) {
        return state.getBlock() instanceof ThicketBlock || !state.getValueOrElse(LeavesBlock.PERSISTENT, true);
    }

    private static boolean crowned(ServerLevel level, BlockPos trunk) {
        LongSet seen = new LongOpenHashSet();
        Deque<BlockPos> next = new ArrayDeque<>();
        next.add(trunk);
        seen.add(trunk.asLong());
        while (!next.isEmpty()) {
            BlockPos log = next.poll();
            for (BlockPos near : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
                if (!level.isLoaded(near)) {
                    continue;
                }
                BlockState state = level.getBlockState(near);
                if (leaf(state)) {
                    return true;
                }
                if (state.is(LOGS) && seen.size() < MOST && seen.add(near.asLong())) {
                    next.addLast(near.immutable());
                }
            }
        }
        return false;
    }
}
