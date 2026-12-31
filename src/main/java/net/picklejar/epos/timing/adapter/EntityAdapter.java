package net.picklejar.epos.timing.adapter;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import net.picklejar.epos.timing.InteractionPipeline;
import net.picklejar.epos.timing.model.InteractionContext;
import net.picklejar.epos.timing.model.InteractionContextFactory;

public class EntityAdapter {
    @SubscribeEvent
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getSide() != LogicalSide.SERVER) return;

        ServerPlayer player = (ServerPlayer) event.getEntity();

        InteractionContext context = InteractionContextFactory.forEntityClick(
                player, event.getHand(), event.getItemStack(),
                event.getTarget());

        if (InteractionPipeline.instance().handle(context)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
