package net.picklejar.ignemadferrum.client;

import java.util.Set;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.picklejar.ignemadferrum.fire.Hearths;

public record AshenTint(BlockTintSource living) implements BlockTintSource {
    private static final int ASHEN = 0xFFA8A39C;
    private static final Block ASH = Hearths.block("ash_layer");

    @Override
    public int color(BlockState state) {
        return living.color(state);
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockState(pos.above()).is(ASH) ? ASHEN : living.colorInWorld(state, level, pos);
    }

    @Override
    public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return living.colorAsTerrainParticle(state, level, pos);
    }

    @Override
    public Set<Property<?>> relevantProperties() {
        return living.relevantProperties();
    }
}
