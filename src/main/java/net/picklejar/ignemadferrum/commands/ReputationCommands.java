package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.ignemadferrum.faction.Faction;
import net.picklejar.ignemadferrum.faction.Factions;
import net.picklejar.ignemadferrum.faction.Reputation;

public final class ReputationCommands {
    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("epos")
                .then(Commands.literal("reputation")
                        .requires(source -> IafPermissions.has(source, IafPermissions.REPUTATION))
                        .then(Commands.literal("get").then(Commands.argument("player", EntityArgument.player())
                                .executes(ReputationCommands::get)))
                        .then(change("set", false))
                        .then(change("add", true))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> change(String name, boolean add) {
        return Commands.literal(name).then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("faction", IdentifierArgument.id())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                Factions.of(context.getSource().registryAccess()).all().keySet(), builder))
                        .then(Commands.argument("amount", FloatArgumentType.floatArg(-Reputation.MOST, Reputation.MOST))
                                .executes(context -> change(context, add)))));
    }

    private static int change(CommandContext<CommandSourceStack> context, boolean add) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        Identifier id = IdentifierArgument.getId(context, "faction");
        Faction faction = Factions.of(context.getSource().registryAccess()).all().get(id);
        if (faction == null) {
            context.getSource().sendFailure(Component.translatable("commands.epos.reputation.no_faction", id.toString()));
            return 0;
        }
        float amount = FloatArgumentType.getFloat(context, "amount");
        Reputation.set(player, id, add ? Reputation.of(player, id) + amount : amount);
        tell(context.getSource(), player, id, faction);
        return 1;
    }

    private static int get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        Map<Identifier, Faction> factions = Factions.of(context.getSource().registryAccess()).all();
        factions.forEach((id, faction) -> {
            if (Reputation.of(player, id) != 0) {
                tell(context.getSource(), player, id, faction);
            }
        });
        if (Reputation.all(player).values().stream().allMatch(value -> value == 0)) {
            context.getSource().sendSuccess(() -> Component.translatable("commands.epos.reputation.none", player.getDisplayName()), false);
        }
        return 1;
    }

    private static void tell(CommandSourceStack source, ServerPlayer player, Identifier id, Faction faction) {
        source.sendSuccess(() -> Component.translatable("commands.epos.reputation", player.getDisplayName(), faction.name(),
                Reputation.words(player, id)), false);
    }
}
