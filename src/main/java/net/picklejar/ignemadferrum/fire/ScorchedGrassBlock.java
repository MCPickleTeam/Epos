package net.picklejar.ignemadferrum.fire;

import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;
import org.jspecify.annotations.Nullable;

public class ScorchedGrassBlock extends Block {
    public ScorchedGrassBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        return Blocks.GRASS_BLOCK.getToolModifiedState(Blocks.GRASS_BLOCK.defaultBlockState(), context, ability, simulate);
    }
}
