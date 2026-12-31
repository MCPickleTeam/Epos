package net.picklejar.ignemadferrum.worldgen.settlement;

import dev.theroer.datacraft.neoforge.block.WaterBasedPlantBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;
import net.picklejar.ignemadferrum.worldgen.WaterPlantPatchFeature;

import java.util.Optional;

record Pond(BuildingType.Body size, long seed) {
    private static final double LOBE = 4.5;
    private static final double RAGGED = 0.3;
    private static final double SHELVING = 1.7;
    private static final int LANDING = 1;
    private static final int DECK = 3;
    private static final int CLEAR = 3;
    private static final int STANDS = 3;
    private static final int WADING = 2;
    private static final int TRIES = 6;
    private static final double CLUMP = 3.0;
    private static final float DECKED = 0.6F;
    private static final float MUDDY = 0.45F;

    int depth(int across, int ahead) {
        if (Math.abs(across) > size.width() / 2 || Math.abs(ahead) > size.depth() / 2) {
            return 0;
        }
        double away = Math.hypot(across / (size.width() / 2 + 0.5), ahead / (size.depth() / 2 + 0.5));
        double shore = 1.0 - RAGGED * (0.5 + 0.5 * GradientNoise.sample(seed, across / LOBE, ahead / LOBE));
        int deep = Mth.ceil((1.0 - away / shore) * size.height() * SHELVING);
        return Math.clamp(deep, Math.abs(across) <= LANDING && ahead >= 0 ? 1 : 0, size.height());
    }

    private boolean shore(int across, int ahead) {
        return Direction.Plane.HORIZONTAL.stream().anyMatch(way -> depth(across + way.getStepX(), ahead + way.getStepZ()) > 0);
    }

    private boolean decked(int across, int ahead) {
        return across == 0 && ahead > size.depth() / 2 - DECK && RandomSource.create(seed).nextFloat() < DECKED;
    }

    void dig(WorldGenLevel level, RandomSource random, Optional<BlockStateProvider> bed, Optional<House.Extra> plants, Optional<BlockStateProvider> deck,
             BlockPos ground, int across, int ahead) {
        int deep = depth(across, ahead);
        for (int down = deep; down <= size.height() + 1; down++) {
            BlockPos pos = ground.below(down);
            if (!level.getBlockState(pos).blocksMotion()) {
                level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
            }
        }
        if (deep > 0 || shore(across, ahead) && random.nextFloat() < MUDDY) {
            bed.ifPresent(blocks -> level.setBlock(ground.below(deep), blocks.getState(level, random, ground.below(deep)), 2));
        }
        for (int up = 1; deep > 0 && up <= CLEAR; up++) {
            level.setBlock(ground.above(up), Blocks.AIR.defaultBlockState(), 2);
        }
        for (int down = 0; down < deep; down++) {
            level.setBlock(ground.below(down), Blocks.WATER.defaultBlockState(), 2);
        }
        if (deep > 0 && deck.isPresent() && decked(across, ahead)) {
            Fence.soak(level, random, deck.get(), ground);
        } else if (Math.abs(across) > LANDING || ahead < 0) {
            double clump = 1.0 + GradientNoise.sample(~seed, across / CLUMP, ahead / CLUMP) - (ahead > 0 ? 0.3 : 0.0);
            plants.filter(found -> random.nextFloat() < found.chance() * clump).ifPresent(found -> {
                boolean grown = false;
                for (int attempt = 0; attempt < TRIES && !grown; attempt++) {
                    grown = grow(level, random, found.blocks().getState(level, random, ground.above()), ground, deep);
                }
            });
        }
    }

    private boolean grow(WorldGenLevel level, RandomSource random, BlockState plant, BlockPos ground, int deep) {
        BlockPos bottom = ground.below(deep - 1);
        if (plant.getBlock() instanceof WaterBasedPlantBlock block) {
            if (deep == 0 || deep > WADING) {
                return false;
            }
            WaterPlantPatchFeature.raise(level, block, plant, bottom, deep, deep + 1 + random.nextInt(STANDS));
            return true;
        }
        boolean sunken = plant.getFluidState().is(FluidTags.WATER);
        BlockPos pos = sunken ? bottom : ground.above();
        if (sunken ? deep == 0 : !level.getBlockState(pos).canBeReplaced()) {
            return false;
        }
        if (!plant.canSurvive(level, pos)) {
            return false;
        }
        Fields.plant(level, plant, pos);
        return true;
    }
}
