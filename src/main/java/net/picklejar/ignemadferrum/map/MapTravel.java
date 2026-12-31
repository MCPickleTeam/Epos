package net.picklejar.ignemadferrum.map;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;

public final class MapTravel {
    private static final int GROUND = 3;

    private MapTravel() {
    }

    public static CompletableFuture<Optional<BlockPos>> arrive(ServerPlayer player, ServerLevel level, int x, int z) {
        if (!level.getWorldBorder().isWithinBounds(x, z)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        UUID id = player.getUUID();
        return level.getChunkSource().addTicketAndLoadWithRadius(TicketType.PLAYER_SPAWN, new ChunkPos(x >> 4, z >> 4), GROUND)
                .thenApplyAsync(ground -> Optional.ofNullable(level.getServer().getPlayerList().getPlayer(id))
                        .flatMap(now -> land(now, level, x, z)), level.getServer());
    }

    private static Optional<BlockPos> land(ServerPlayer player, ServerLevel level, int x, int z) {
        BlockPos spot = Settlements.of(level).landing(level, x, z)
                .orElseGet(() -> level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)));
        boolean moved = player.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(),
                player.getYRot(), player.getXRot(), true);
        return moved ? Optional.of(spot) : Optional.empty();
    }
}
