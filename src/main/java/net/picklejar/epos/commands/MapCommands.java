package net.picklejar.epos.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.epos.debug.DebugCommands;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.map.MapExploration;
import net.picklejar.epos.worldgen.MappedLand;
import net.picklejar.epos.worldgen.TerrumbraMapData;
import net.picklejar.epos.worldgen.TerrumbraMapRuntime;

import java.util.Locale;
import java.util.Set;

public final class MapCommands {
    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("epos")
                .then(Commands.literal("map")
                        .then(Commands.literal("reveal")
                                .requires(source -> EposPermissions.has(source, EposPermissions.DEBUG))
                                .then(Commands.literal("all").executes(context -> reveal(context.getSource(), null)))
                                .then(Commands.literal("region").then(Commands.argument("region", StringArgumentType.greedyString())
                                        .suggests(DebugCommands.REGIONS).executes(context -> reveal(context.getSource(),
                                                StringArgumentType.getString(context, "region"))))))
                        .then(Commands.literal("conceal")
                                .requires(source -> EposPermissions.has(source, EposPermissions.DEBUG))
                                .executes(context -> conceal(context.getSource())))
                        .then(Commands.literal("info")
                                .executes(context -> showInfo(context.getSource())))));
    }

    private static int reveal(CommandSourceStack source, String region) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (MappedLand.of(source.getServer()).isEmpty()) {
            source.sendFailure(Component.translatable("commands.epos.debug.no_world"));
            return 0;
        }
        Set<String> regions = TerrumbraMapRuntime.current().map().regions();
        if (region != null && !regions.contains(region)) {
            source.sendFailure(Component.translatable("commands.epos.debug.no_region", region));
            return 0;
        }
        MapExploration.open(player, region == null ? regions : Set.of(region));
        source.sendSuccess(() -> region == null ? Component.translatable("commands.epos.map.revealed_all")
                : Component.translatable("commands.epos.map.revealed", region), false);
        return 1;
    }

    private static int conceal(CommandSourceStack source) throws CommandSyntaxException {
        MapExploration.close(source.getPlayerOrException());
        source.sendSuccess(() -> Component.translatable("commands.epos.map.concealed"), false);
        return 1;
    }

    private int showInfo(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BlockPos position = player.blockPosition();
        String dimension = player.level().dimension().identifier().toString();
        String biome = player.level().getBiome(position).unwrapKey()
                .map(key -> key.identifier().toString()).orElse("unknown");
        source.sendSuccess(() -> Component.translatable("commands.epos.map.position", dimension,
                position.getX(), position.getY(), position.getZ(), biome), false);
        if (!MappedLand.is(player.level())) {
            return 1;
        }
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        TerrumbraMapData.MapLocation mapLocation = runtime.map().locationAt(
                position.getX(), position.getZ(), runtime.seed());

        if (!mapLocation.inBounds()) {
            source.sendSuccess(() -> Component.translatable("commands.epos.map.outside"), false);
            return 1;
        }

        String color = String.format(Locale.ROOT, "#%06X", mapLocation.color());
        source.sendSuccess(() -> Component.translatable(mapLocation.hasBiomePack() ? "commands.epos.map.pixel"
                : "commands.epos.map.pixel_bare", mapLocation.pixelX(), mapLocation.pixelZ(), color, mapLocation.name()), false);
        if (EposPermissions.has(source, EposPermissions.DEBUG)) {
            showSpheres(source, mapLocation.pixelX(), mapLocation.pixelZ());
        }
        return 1;
    }

    private static void showSpheres(CommandSourceStack source, int pixelX, int pixelZ) {
        Factions.Sphere sphere = Factions.of(source.registryAccess()).at(pixelX, pixelZ);
        sphere.holds().forEach(hold -> source.sendSuccess(hold::words, false));
        if (sphere.disputed()) {
            source.sendSuccess(() -> Component.translatable("factions.epos.disputed"), false);
        }
    }
}