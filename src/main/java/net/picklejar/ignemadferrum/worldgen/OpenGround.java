package net.picklejar.ignemadferrum.worldgen;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public final class OpenGround {
    private static final int RAISED = 2;

    private OpenGround() {
    }

    public static Optional<BlockPos> at(ServerLevel level, int x, int z) {
        BlockPos feet = new BlockPos(x, level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1, z);
        BlockPos ground = feet.below();
        BlockState state = level.getBlockState(ground);
        int bare = level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level,
                level.getChunkSource().randomState());
        return state.getFluidState().isEmpty() && Block.isFaceFull(state.getCollisionShape(level, ground), Direction.UP)
                && feet.getY() <= bare + RAISED ? Optional.of(feet) : Optional.empty();
    }
}
