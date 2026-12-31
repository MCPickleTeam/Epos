package net.picklejar.epos.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.picklejar.epos.entity.BlindlingVariant.Climate;

import java.util.List;

public final class ClimateFilter extends PlacementFilter {
    public static final MapCodec<ClimateFilter> CODEC = ExtraCodecs.nonEmptyList(Climate.CODEC.listOf()).fieldOf("climates")
            .xmap(ClimateFilter::new, filter -> filter.climates);
    public static final PlacementModifierType<ClimateFilter> TYPE = () -> CODEC;

    private final List<Climate> climates;

    private ClimateFilter(List<Climate> climates) {
        this.climates = climates;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        var biome = context.getLevel().getBiome(pos).value();
        return climates.stream().anyMatch(climate -> climate.suits(biome));
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
