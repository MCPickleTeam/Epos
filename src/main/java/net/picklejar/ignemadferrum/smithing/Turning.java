package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

@FunctionalInterface
public interface Turning {
    BlockCapability<Turning, Direction> BLOCK = BlockCapability.createSided(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "turning"), Turning.class);

    float speed();

    static float at(Level level, BlockPos pos, Direction side) {
        Turning turning = level.getCapability(BLOCK, pos, side);
        return turning == null ? 0 : turning.speed();
    }
}
