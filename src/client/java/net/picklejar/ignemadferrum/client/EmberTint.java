package net.picklejar.ignemadferrum.client;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.fire.EmberBlock;
import net.picklejar.ignemadferrum.fire.EmberBlockEntity;

public record EmberTint(int layer) implements BlockTintSource {
    private static final int LAYERS = 4;
    private static final int PLAIN = -1;

    public static List<BlockTintSource> all() {
        return IntStream.range(0, LAYERS).<BlockTintSource>mapToObj(EmberTint::new).toList();
    }

    @Override
    public int color(BlockState state) {
        return PLAIN;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        BlockState burning = level.getModelData(pos).get(EmberBlockEntity.BURNING);
        if (burning == null || burning.getBlock() instanceof EmberBlock) {
            return PLAIN;
        }
        BlockTintSource own = Minecraft.getInstance().getBlockColors().getTintSource(burning, layer);
        return own == null ? PLAIN : own.colorInWorld(burning, level, pos);
    }
}
