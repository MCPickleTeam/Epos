package net.picklejar.epos.commands;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.timing.model.TimerClass;
import net.picklejar.epos.timing.model.TimerResolver;

public class InteractionCommands {
    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("epos")
                        .then(Commands.literal("interaction")
                                .then(Commands.literal("status")
                                        .executes(context -> showStatus(context.getSource())))
                                .then(Commands.literal("reload")
                                        .requires(source -> EposPermissions.has(source, EposPermissions.INTERACTION_RELOAD))
                                        .executes(context -> reload(context.getSource()))))
                        .then(Commands.literal("config")
                                .then(Commands.literal("reload")
                                        .requires(source -> EposPermissions.has(source, EposPermissions.CONFIG_RELOAD))
                                        .executes(context -> reload(context.getSource())))));
    }

    private int reload(CommandSourceStack source) {
        for (String warning : ModConfigs.reload()) {
            Epos.LOGGER.warn("[Epos config] " + warning);
            source.sendFailure(Component.literal("[Epos] " + warning));
        }
        Epos.applySettings();
        Epos.applyTimingChange(source.getServer());
        source.sendSuccess(() -> Component.literal("[Epos] this world's settings reloaded (serverconfig/epos: timing, gameplay). vanilla_changes is in config/epos and needs a world restart"), true);
        return 1;
    }

    private int showStatus(CommandSourceStack source) {
        var timing = ModConfigs.getTiming();

        if (!timing.isEnabled()) {
            source.sendSuccess(() -> Component.literal("[Epos] Interaction timing module is disabled"), false);
            return 1;
        }

        source.sendSuccess(() -> Component.literal("[Epos] Interaction timing: enabled, globalMultiplier=" + timing.getGlobalMultiplier()), false);

        var resolver = TimerResolver.instance();
        source.sendSuccess(() -> Component.literal("[Epos] Timer classes:"), false);
        for (TimerClass tc : TimerClass.values()) {
            source.sendSuccess(() -> Component.literal("  • " + tc.getId() + " (baseTicks=" + tc.getBaseTicks() + ")"), false);
        }

        return 1;
    }
}
