package net.picklejar.epos.talk;

import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.api.EposEvents;
import net.picklejar.epos.network.SpeechS2C;

public final class Speech {
    private static final double HEARD_WITHIN = 50;

    private Speech() {
    }

    public static void say(LivingEntity speaker, Component words) {
        if (!(speaker.level() instanceof ServerLevel level)) {
            return;
        }
        var event = NeoForge.EVENT_BUS.post(new EposEvents.Speech(speaker, words));
        if (event.isCanceled()) {
            return;
        }
        PacketDistributor.sendToPlayersTrackingEntity(speaker, new SpeechS2C(speaker.getId(), event.words()));
        var line = new OutgoingChatMessage.Disguised(event.words());
        var voice = ChatType.bind(ChatType.CHAT, speaker);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(speaker) <= HEARD_WITHIN * HEARD_WITHIN) {
                player.sendChatMessage(line, false, voice);
            }
        }
    }
}
