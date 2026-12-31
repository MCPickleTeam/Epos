package net.picklejar.epos.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.epos.debug.DebugCommands;
import net.picklejar.epos.map.KnownSettlements;
import net.picklejar.epos.worldgen.TerrumbraMapRuntime;
import net.picklejar.epos.worldgen.settlement.Settlements;

import java.util.List;
import net.picklejar.epos.worldgen.MappedLand;

public final class SettlementCommands {
    private static final int REACH = 4096;

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("epos")
                .then(Commands.literal("settlements")
                        .requires(source -> EposPermissions.has(source, EposPermissions.SETTLEMENTS))
                        .then(Commands.literal("locate").executes(context -> locate(context.getSource())))
                        .then(Commands.literal("reveal").executes(context -> reveal(context.getSource(), null))
                                .then(Commands.argument("region", StringArgumentType.greedyString()).suggests(DebugCommands.REGIONS)
                                        .executes(context -> reveal(context.getSource(), StringArgumentType.getString(context, "region")))))
                        .then(Commands.literal("conceal").executes(context -> conceal(context.getSource())))));
    }

    private static int reveal(CommandSourceStack source, String region) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = MappedLand.level(source.getServer());
        if (level == null) {
            source.sendFailure(Component.translatable("commands.epos.debug.no_world"));
            return 0;
        }
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        if (region != null && !runtime.map().regions().contains(region)) {
            source.sendFailure(Component.translatable("commands.epos.debug.no_region", region));
            return 0;
        }
        if (!KnownSettlements.survey(player, level, site -> region == null || runtime.map().locationAt(
                site.centre().getX(), site.centre().getZ(), runtime.seed()).name().equals(region), totals -> source.sendSuccess(() ->
                Component.translatable("commands.epos.settlements.revealed", totals[0], totals[1]), false))) {
            source.sendFailure(Component.translatable("commands.epos.settlements.busy"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.epos.settlements.counting"), false);
        return 1;
    }

    private static int conceal(CommandSourceStack source) throws CommandSyntaxException {
        KnownSettlements.conceal(source.getPlayerOrException());
        source.sendSuccess(() -> Component.translatable("commands.epos.settlements.concealed"), false);
        return 1;
    }

    private static int locate(CommandSourceStack source) {
        BlockPos from = BlockPos.containing(source.getPosition());
        Settlements settlements = Settlements.of(source.getLevel());
        List<Settlements.Site> found = settlements.near(from.getX(), from.getZ(), REACH);
        if (found.isEmpty()) {
            source.sendFailure(Component.translatable("commands.epos.settlements.none", REACH));
            return 0;
        }
        Settlements.Site site = found.getFirst();
        BlockPos centre = site.centre();
        String place = centre.getX() + " " + (centre.getY() + 1) + " " + centre.getZ();
        int roads = settlements.roads(site).size();
        source.sendSuccess(() -> Component.translatable("commands.epos.settlements.nearest",
                settlements.title(site).orElseGet(() -> Component.translatable(site.name().toLanguageKey("settlement"))),
                Component.literal(place).withStyle(style -> style.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + place))),
                (int) site.distance(from.getX(), from.getZ()), settlements.yards(site), roads), false);
        return 1;
    }
}
