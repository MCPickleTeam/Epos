package net.picklejar.epos.debug;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.commands.EposPermissions;
import net.picklejar.epos.map.MapTravel;
import net.picklejar.epos.worldgen.TerrumbraMapData;
import net.picklejar.epos.worldgen.TerrumbraMapRuntime;
import net.picklejar.epos.worldgen.settlement.Settlements;
import net.picklejar.epos.worldgen.MappedLand;

public final class DebugCommands {
    private static final int NEAREST_REACH = 1000;
    private static final int LONGEST_REACH = 16000;
    private static final String NOTES = "epos_notes.txt";
    private static final List<String> HELP = List.of("epos debug tp region ", "epos debug tp place ", "epos settlements reveal",
            "epos settlements conceal", "epos map reveal ", "epos map conceal", "epos debug check ", "epos debug note ");
    private static final AtomicBoolean SEARCHING = new AtomicBoolean();

    public static final SuggestionProvider<CommandSourceStack> REGIONS = (context, builder) ->
            MappedLand.of(context.getSource().getServer()).isEmpty() ? builder.buildFuture()
                    : SharedSuggestionProvider.suggest(TerrumbraMapRuntime.current().map().regions(), builder);

    private DebugCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("epos").then(Commands.literal("debug")
                .requires(source -> EposPermissions.has(source, EposPermissions.DEBUG))
                .executes(context -> help(context.getSource()))
                .then(Commands.literal("tp")
                        .then(Commands.literal("region").then(region()
                                .executes(context -> toRegion(context.getSource(), StringArgumentType.getString(context, "region")))))
                        .then(Commands.literal("place").then(kind()
                                .executes(context -> toPlace(context, null, false))
                                .then(Commands.literal("random").executes(context -> toPlace(context, null, true)))
                                .then(Commands.literal("region").then(region().executes(context ->
                                        toPlace(context, StringArgumentType.getString(context, "region"), true)))))))
                .then(Commands.literal("check")
                        .executes(context -> checks(context.getSource()))
                        .then(Commands.argument("check", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                        registry(context.getSource()).keySet(), builder))
                                .executes(context -> check(context.getSource(), IdentifierArgument.getId(context, "check")))))
                .then(Commands.literal("note").then(Commands.argument("text", StringArgumentType.greedyString())
                        .executes(context -> note(context.getSource(), StringArgumentType.getString(context, "text")))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> region() {
        return Commands.argument("region", StringArgumentType.greedyString()).suggests(REGIONS);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Identifier> kind() {
        return Commands.argument("kind", IdentifierArgument.id()).suggests((context, builder) -> {
            ServerLevel level = MappedLand.level(context.getSource().getServer());
            return level == null ? builder.buildFuture()
                    : SharedSuggestionProvider.suggestResource(Settlements.of(level).kinds(), builder);
        });
    }

    private static Registry<DebugCheck> registry(CommandSourceStack source) {
        return source.registryAccess().lookupOrThrow(DebugCheck.REGISTRY);
    }

    private static int fail(CommandSourceStack source, String key, Object... arguments) {
        source.sendFailure(Component.translatable("commands.epos.debug." + key, arguments));
        return 0;
    }

    private static MutableComponent suggestion(MutableComponent text, String command) {
        return text.withStyle(style -> style.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent.SuggestCommand("/" + command)));
    }

    private static int help(CommandSourceStack source) {
        for (String command : HELP) {
            String key = "commands.epos.debug.help." + command.strip().substring("epos ".length()).replace(' ', '_');
            source.sendSuccess(() -> suggestion(Component.literal("/" + command), command)
                    .append(Component.literal(" - ").append(Component.translatable(key)).withStyle(ChatFormatting.GRAY)), false);
        }
        return HELP.size();
    }

    private static int toRegion(CommandSourceStack source, String region) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = MappedLand.level(source.getServer());
        if (level == null) {
            return fail(source, "no_world");
        }
        Optional<BlockPos> heart = TerrumbraMapRuntime.current().map().heart(region);
        if (heart.isEmpty()) {
            return fail(source, "no_region", region);
        }
        return arrive(source, player, level, Component.literal(region), heart.get());
    }

    private static int arrive(CommandSourceStack source, ServerPlayer player, ServerLevel level, Component name, BlockPos spot) {
        source.sendSuccess(() -> Component.translatable("commands.epos.debug.travelling", name), false);
        MapTravel.arrive(player, level, spot.getX(), spot.getZ()).whenCompleteAsync((arrived, failure) -> {
            if (failure != null) {
                Epos.LOGGER.warn("Couldnt travel to " + spot, failure);
                fail(source, "failed");
            } else if (arrived.isEmpty()) {
                fail(source, "outside", name);
            } else {
                source.sendSuccess(() -> Component.translatable("commands.epos.debug.arrived", name,
                        arrived.get().getX(), arrived.get().getY(), arrived.get().getZ()), false);
            }
        }, source.getServer());
        return 1;
    }

    private static int toPlace(CommandContext<CommandSourceStack> context, String region, boolean random) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Identifier kind = IdentifierArgument.getId(context, "kind");
        MinecraftServer server = source.getServer();
        ServerLevel level = MappedLand.level(server);
        if (level == null) {
            return fail(source, "no_world");
        }
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        if (region != null && !runtime.map().regions().contains(region)) {
            return fail(source, "no_region", region);
        }
        Settlements settlements = Settlements.of(level);
        if (!settlements.kinds().contains(kind)) {
            return fail(source, "no_kind", kind.toString());
        }
        if (!SEARCHING.compareAndSet(false, true)) {
            return fail(source, "busy");
        }
        source.sendSuccess(() -> Component.translatable("commands.epos.debug.searching"), false);
        UUID id = player.getUUID();
        int x = player.getBlockX();
        int z = player.getBlockZ();
        CompletableFuture.supplyAsync(() -> find(settlements, runtime, kind, region, random, x, z), Util.backgroundExecutor())
                .whenComplete((spot, failure) -> SEARCHING.set(false))
                .whenCompleteAsync((spot, failure) -> {
                    ServerPlayer now = server.getPlayerList().getPlayer(id);
                    if (failure != null) {
                        Epos.LOGGER.warn("Couldnt find " + kind, failure);
                        fail(source, "failed");
                    } else if (spot.isEmpty()) {
                        fail(source, "not_found", kind.toString());
                    } else if (now != null) {
                        arrive(source, now, level, Component.literal(kind.toString()), spot.get());
                    }
                }, server);
        return 1;
    }

    private static Optional<BlockPos> find(Settlements settlements, TerrumbraMapRuntime.RuntimeData runtime, Identifier kind,
                                           String region, boolean random, int x, int z) {
        TerrumbraMapData map = runtime.map();
        if (settlements.isRetreat(kind)) {
            BlockPos from = region != null ? map.heart(region).orElseThrow()
                    : random ? pick(settlements.all()).map(Settlements.Site::centre).orElse(new BlockPos(x, 0, z))
                    : new BlockPos(x, 0, z);
            for (int reach = NEAREST_REACH; reach <= LONGEST_REACH; reach *= 2) {
                Optional<BlockPos> found = settlements.retreat(kind, from.getX(), from.getZ(), reach);
                if (found.isPresent()) {
                    return found.filter(pos -> region == null
                            || map.locationAt(pos.getX(), pos.getZ(), runtime.seed()).name().equals(region));
                }
            }
            return Optional.empty();
        }
        List<Settlements.Site> sites = settlements.all().stream().filter(site -> site.name().equals(kind))
                .filter(site -> site.distance(x, z) > site.size().radius())
                .filter(site -> region == null || map.locationAt(site.centre().getX(), site.centre().getZ(), runtime.seed())
                        .name().equals(region)).toList();
        return (random ? pick(sites) : sites.stream().min(Comparator.comparingDouble(site -> site.distance(x, z))))
                .map(Settlements.Site::centre);
    }

    private static <T> Optional<T> pick(List<T> all) {
        return all.isEmpty() ? Optional.empty() : Optional.of(all.get(ThreadLocalRandom.current().nextInt(all.size())));
    }

    private static int checks(CommandSourceStack source) {
        Registry<DebugCheck> checks = registry(source);
        checks.keySet().stream().sorted().forEach(id -> source.sendSuccess(() ->
                suggestion(Component.literal(id.toString()), "epos debug check " + id)
                        .append(Component.literal(" - ").append(checks.getValueOrThrow(key(id)).title())
                                .withStyle(ChatFormatting.GRAY)), false));
        return checks.size();
    }

    private static ResourceKey<DebugCheck> key(Identifier id) {
        return ResourceKey.create(DebugCheck.REGISTRY, id);
    }

    private static int check(CommandSourceStack source, Identifier id) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        DebugCheck check = registry(source).getValue(id);
        if (check == null) {
            return fail(source, "no_check", id.toString());
        }
        check.items().forEach((item, count) -> {
            for (int left = count; left > 0; ) {
                ItemStack stack = new ItemStack(item);
                stack.setCount(Math.min(left, stack.getMaxStackSize()));
                left -= stack.getCount();
                player.getInventory().placeItemBackInInventory(stack);
            }
        });
        source.sendSuccess(() -> check.title().copy().withStyle(ChatFormatting.GOLD), false);
        for (int i = 0; i < check.steps().size(); i++) {
            Component line = Component.literal(i + 1 + ". ").append(check.steps().get(i));
            source.sendSuccess(() -> line, false);
        }
        source.sendSuccess(() -> suggestion(Component.translatable("commands.epos.debug.write_note"),
                "epos debug note " + id + ": "), false);
        for (String command : check.commands()) {
            source.getServer().getCommands().performPrefixedCommand(source, command);
        }
        return 1;
    }

    private static int note(CommandSourceStack source, String text) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BlockPos at = player.blockPosition();
        TerrumbraMapData.MapLocation region = MappedLand.is(player.level())
                ? TerrumbraMapRuntime.under(player) : null;
        String version = ModList.get().getModContainerById(Epos.MODID)
                .map(mod -> mod.getModInfo().getVersion().toString()).orElse("?");
        String line = String.join(" | ", LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(), "epos " + version,
                "seed " + player.level().getSeed(), player.level().dimension().identifier().toString(),
                at.getX() + " " + at.getY() + " " + at.getZ(), region == null ? "-" : region.name(),
                player.level().getBiome(at).unwrapKey().map(key -> key.identifier().toString()).orElse("-"),
                player.getScoreboardName(), text) + System.lineSeparator();
        Path file = source.getServer().getServerDirectory().resolve(NOTES).toAbsolutePath().normalize();
        try {
            Files.writeString(file, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            Epos.LOGGER.warn("Couldnt write a note to " + file, exception);
            return fail(source, "note_failed");
        }
        source.sendSuccess(() -> Component.translatable("commands.epos.debug.noted", file.toString()), false);
        return 1;
    }
}
