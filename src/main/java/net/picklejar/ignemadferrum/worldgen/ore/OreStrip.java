package net.picklejar.ignemadferrum.worldgen.ore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

public final class OreStrip {
    private OreStrip() {
    }

    public static int strip(ServerLevel level, ChunkPos at) {
        LevelChunk chunk = level.getChunk(at.x(), at.z());
        int ores = 0;
        for (int y = chunk.getMaxY(); y >= chunk.getMinY(); y--) {
            if (chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) {
                continue;
            }
            for (BlockPos pos : BlockPos.betweenClosed(at.getMinBlockX(), y, at.getMinBlockZ(), at.getMaxBlockX(), y, at.getMaxBlockZ())) {
                BlockState state = chunk.getBlockState(pos);
                if (BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_ore")) {
                    ores++;
                } else if (!state.isAir() && !state.is(Blocks.BEDROCK)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
                }
            }
        }
        return ores;
    }
}
