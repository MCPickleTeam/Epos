package net.picklejar.epos.worldgen;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.map.MapDescriptor;
import net.picklejar.epos.map.MapDescriptorLoader;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.handler.ServerState;

import java.io.IOException;
import java.util.Optional;

public final class TerrumbraMapRuntime {
    private static volatile RuntimeData cached;

    private static volatile boolean warned;

    static {
        ServerState.onStop(() -> warned = false);
    }

    private TerrumbraMapRuntime() {
    }

    public static TerrumbraMapData.MapLocation under(ServerPlayer player) {
        try {
            RuntimeData runtime = current();
            return runtime.map().locationAt(player.getBlockX(), player.getBlockZ(), runtime.seed());
        } catch (RuntimeException exception) {
            if (!warned) {
                warned = true;
                Epos.LOGGER.warn("Couldnt read the map under a player: " + exception);
            }
            return null;
        }
    }

    public static MapDescriptor descriptor(MinecraftServer server) throws IOException {
        return MapDescriptorLoader.load(server.getResourceManager(), map(server)).enlarged(source(server).map(MapDrivenBiomeSource::mapSize).orElse(1));
    }

    public static Identifier map(MinecraftServer server) {
        return source(server).map(MapDrivenBiomeSource::map).orElse(MapDrivenBiomeSource.TERRAL);
    }

    private static Optional<MapDrivenBiomeSource> source(MinecraftServer server) {
        var stem = server.getWorldGenSettings().dimensions().dimensions().get(Epos.TERRUMBRA_STEM);
        return stem != null && stem.generator().getBiomeSource() instanceof MapDrivenBiomeSource source ? Optional.of(source) : Optional.empty();
    }

    public static RuntimeData current() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            throw new IllegalStateException("Terrumbra map data requested before the server is available");
        }

        ResourceManager resources = server.getResourceManager();
        long seed = server.getWorldGenSettings().options().seed();
        RuntimeData current = cached;
        if (current != null && current.resources() == resources && current.seed() == seed) {
            return current;
        }

        synchronized (TerrumbraMapRuntime.class) {
            current = cached;
            if (current == null || current.resources() != resources || current.seed() != seed) {
                try {
                    current = new RuntimeData(resources, seed, TerrumbraMapData.load(resources, map(server), descriptor(server), seed));
                    cached = current;
                } catch (IOException exception) {
                    throw new IllegalStateException("Unable to load Terrumbra map data", exception);
                }
            }
        }
        return current;
    }

    public record RuntimeData(ResourceManager resources, long seed, TerrumbraMapData map) {
    }
}