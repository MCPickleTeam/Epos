package net.picklejar.ignemadferrum.fire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;

public final class CharcoalPileBlock extends HeapBlock {
    public CharcoalPileBlock(Properties properties) {
        super(() -> Items.CHARCOAL, properties);
    }

    @Override
    protected boolean held(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next) || level.getBlockState(next).getBlock() instanceof EmberBlock) {
                return true;
            }
        }
        return false;
    }
}
