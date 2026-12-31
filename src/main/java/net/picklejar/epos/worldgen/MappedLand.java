package net.picklejar.epos.worldgen;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.picklejar.epos.Epos;

public record MappedLand(ResourceKey<Level> dimension, MapDrivenBiomeSource source) {
    public static Optional<MappedLand> in(Set<Map.Entry<ResourceKey<LevelStem>, LevelStem>> dimensions) {
        return dimensions.stream()
                .filter(entry -> entry.getValue().generator().getBiomeSource() instanceof MapDrivenBiomeSource)
                .min(Comparator.comparing((Map.Entry<ResourceKey<LevelStem>, LevelStem> entry) -> !entry.getKey().equals(Epos.TERRUMBRA_STEM))
                        .thenComparing(entry -> entry.getKey().identifier()))
                .map(entry -> new MappedLand(Registries.levelStemToLevel(entry.getKey()),
                        (MapDrivenBiomeSource) entry.getValue().generator().getBiomeSource()));
    }

    public static Optional<MappedLand> of(MinecraftServer server) {
        return in(server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM).entrySet());
    }

    public static ServerLevel level(MinecraftServer server) {
        return of(server).map(land -> server.getLevel(land.dimension())).orElse(null);
    }

    public static boolean is(ServerLevel level) {
        return level.getChunkSource().getGenerator().getBiomeSource() instanceof MapDrivenBiomeSource
                && of(level.getServer()).filter(land -> land.dimension().equals(level.dimension())).isPresent();
    }
}
