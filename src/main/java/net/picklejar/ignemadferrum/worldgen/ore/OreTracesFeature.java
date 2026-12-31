package net.picklejar.ignemadferrum.worldgen.ore;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.worldgen.DepositShape;
import net.picklejar.ignemadferrum.furniture.LyingItems;
import net.picklejar.ignemadferrum.map.KnownDeposits;

public final class OreTracesFeature extends Feature<NoneFeatureConfiguration> {
    private static final int DEEP = 60;
    private static final double SHALLOW_SHARE = 0.15;
    private static final double DEEP_SHARE = 0.08;
    private static final double LEAST_SPOTS = 8;
    private static final double AREA_OF_TRY = 64;

    public OreTracesFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!ModConfigs.getOres().deposits()) {
            return false;
        }
        ServerLevel server = context.level().getLevel();
        BlockPos pos = context.origin();
        for (DepositFeature.Config config : KnownDeposits.kinds(server).values()) {
            if (config.trace().isEmpty()) {
                continue;
            }
            for (DepositFeature.Site site : DepositFeature.near(server, config, pos.getX(), pos.getZ(), config.farthest())) {
                if (lies(context.level(), config, site.shape(), pos, context.random())) {
                    return LyingItems.lay(context.level(), pos, some(config.trace().get(), context.random()));
                }
            }
        }
        return false;
    }

    private static List<ItemStack> some(Item trace, RandomSource random) {
        return Stream.generate(() -> new ItemStack(trace)).limit(1 + random.nextInt(LyingItems.MOST - 1)).toList();
    }

    private static boolean lies(WorldGenLevel level, DepositFeature.Config config, DepositShape shape, BlockPos pos, RandomSource random) {
        int span = shape.span();
        if (Math.abs(pos.getX() - shape.x()) > span || Math.abs(pos.getZ() - shape.z()) > span) {
            return false;
        }
        double share = pos.getY() - shape.y() > DEEP ? DEEP_SHARE : SHALLOW_SHARE;
        if (random.nextDouble() >= Math.max(share, LEAST_SPOTS * AREA_OF_TRY / shape.footprint())) {
            return false;
        }
        BlockPos.MutableBlockPos under = pos.mutable();
        for (int y = Math.min(pos.getY() - 1, shape.y() + shape.tall()); y >= Math.max(level.getMinY(), shape.y() - shape.tall()); y--) {
            if (shape.grain(config.density(), config.richShare(), pos.getX(), y, pos.getZ()) != DepositShape.Grain.NONE
                    && OreVariants.is(level.getBlockState(under.setY(y)).getBlock(), config.ore())) {
                return true;
            }
        }
        return false;
    }
}
