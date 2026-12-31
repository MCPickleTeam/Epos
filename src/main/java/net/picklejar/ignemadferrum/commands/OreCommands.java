package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.worldgen.DepositShape;
import net.picklejar.ignemadferrum.map.KnownDeposits;
import net.picklejar.ignemadferrum.worldgen.ore.DepositFeature;
import net.picklejar.ignemadferrum.worldgen.ore.OreStrip;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class OreCommands {
    private static final int REACH = 6000;
    private static final int NEAR = 1500;
    private static final int STRIP = 1;

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("epos")
                .then(Commands.literal("ores")
                        .requires(source -> IafPermissions.has(source, IafPermissions.ORES))
                        .then(Commands.literal("locate").executes(context -> locate(context.getSource(), null))
                                .then(deposit().executes(context -> locate(context.getSource(), chosen(context)))))
                        .then(Commands.literal("reveal").executes(context -> reveal(context.getSource(), null))
                                .then(deposit().executes(context -> reveal(context.getSource(), chosen(context)))))
                        .then(Commands.literal("conceal").executes(context -> conceal(context.getSource())))
                        .then(Commands.literal("strip").executes(context -> strip(context.getSource())))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Identifier> deposit() {
        return Commands.argument("deposit", IdentifierArgument.id()).suggests((context, builder) ->
                SharedSuggestionProvider.suggestResource(KnownDeposits.kinds(context.getSource().getLevel()).keySet(), builder));
    }

    private static Identifier chosen(CommandContext<CommandSourceStack> context) {
        return IdentifierArgument.getId(context, "deposit");
    }

    private static int search(CommandSourceStack source, Identifier wanted, boolean nearest, Consumer<List<KnownDeposits.Deposit>> then) {
        ServerLevel level = source.getLevel();
        if (!ModConfigs.getOres().deposits()) {
            source.sendFailure(Component.translatable("commands.epos.ores.off"));
            return 0;
        }
        BlockPos from = BlockPos.containing(source.getPosition());
        Map<Identifier, DepositFeature.Config> kinds = KnownDeposits.kinds(level);
        if (wanted != null) {
            kinds.keySet().retainAll(List.of(wanted));
        }
        source.sendSuccess(() -> Component.translatable("commands.epos.ores.searching"), false);
        CompletableFuture.supplyAsync(() -> {
                    List<KnownDeposits.Deposit> close = nearest ? KnownDeposits.near(level, kinds, from.getX(), from.getZ(), NEAR) : List.of();
                    return close.isEmpty() ? KnownDeposits.near(level, kinds, from.getX(), from.getZ(), REACH) : close;
                }, Util.backgroundExecutor())
                .whenCompleteAsync((found, failure) -> {
                    if (failure != null) {
                        IgnemAdFerrum.LOGGER.warn("Couldnt look for deposits", failure);
                    } else if (found.isEmpty()) {
                        source.sendFailure(Component.translatable("commands.epos.ores.none", REACH));
                    } else {
                        then.accept(found);
                    }
                }, source.getServer());
        return 1;
    }

    private static int locate(CommandSourceStack source, Identifier wanted) {
        BlockPos from = BlockPos.containing(source.getPosition());
        return search(source, wanted, true, found -> {
            KnownDeposits.Deposit deposit = found.stream()
                    .min(Comparator.comparingDouble(one -> away(one.site().shape(), from))).orElseThrow();
            DepositShape shape = deposit.site().shape();
            String place = shape.x() + " " + shape.y() + " " + shape.z();
            source.sendSuccess(() -> Component.translatable("commands.epos.ores.nearest", deposit.title(),
                    Component.literal(place).withStyle(style -> style.withColor(ChatFormatting.GREEN)
                            .withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + place))),
                    (int) away(shape, from),
                    shape.span() * 2), false);
        });
    }

    private static int reveal(CommandSourceStack source, Identifier wanted) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        return search(source, wanted, false, found -> {
            if (!player.hasDisconnected()) {
                KnownDeposits.reveal(player, found);
                source.sendSuccess(() -> Component.translatable("commands.epos.ores.revealed", found.size(), REACH), false);
            }
        });
    }

    private static int conceal(CommandSourceStack source) throws CommandSyntaxException {
        KnownDeposits.conceal(source.getPlayerOrException());
        source.sendSuccess(() -> Component.translatable("commands.epos.ores.concealed"), false);
        return 1;
    }

    private static int strip(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        MinecraftServer server = source.getServer();
        ChunkPos middle = ChunkPos.containing(BlockPos.containing(source.getPosition()));
        List<ChunkPos> chunks = ChunkPos.rangeClosed(middle, STRIP).toList();
        int[] ores = {0};
        for (int i = 0; i < chunks.size(); i++) {
            ChunkPos chunk = chunks.get(i);
            boolean last = i == chunks.size() - 1;
            server.schedule(new TickTask(server.getTickCount() + i, () -> {
                ores[0] += OreStrip.strip(level, chunk);
                if (last) {
                    source.sendSuccess(() -> Component.translatable("commands.epos.ores.stripped", ores[0]), true);
                }
            }));
        }
        return 1;
    }

    private static double away(DepositShape shape, BlockPos from) {
        return Math.hypot(shape.x() - from.getX(), shape.z() - from.getZ());
    }
}
