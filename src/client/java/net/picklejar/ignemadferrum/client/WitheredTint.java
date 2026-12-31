package net.picklejar.ignemadferrum.client;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.stream.IntStream;

public record WitheredTint(float height) implements BlockTintSource {
    private static final int STRAW = 0xFFC9B982;
    private static final int GOLD = 0xFFFFE56B;
    private static final int BANDS = 4;
    private static final float GREENEST = 0.45F;
    private static final float DRIEST = 0.8F;
    private static final int SHADES = 8;
    private static final float GOLDEN = 0.75F;

    public static List<BlockTintSource> bands() {
        return IntStream.range(0, BANDS).<BlockTintSource>mapToObj(band -> new WitheredTint(band / (float) (BANDS - 1))).toList();
    }

    @Override
    public int color(BlockState state) {
        return faded(GrassColor.getDefaultColor(), (GREENEST + DRIEST) / 2);
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        float shade = Math.floorMod(Mth.getSeed(pos) >> 16, SHADES) / (float) (SHADES - 1);
        return faded(BiomeColors.getAverageGrassColor(level, pos), Mth.lerp(shade, GREENEST, DRIEST));
    }

    private int faded(int grass, float dryness) {
        return ARGB.srgbLerp(height * GOLDEN, ARGB.srgbLerp(dryness, ARGB.opaque(grass), STRAW), GOLD);
    }
}
