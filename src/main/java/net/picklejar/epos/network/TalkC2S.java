package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.talk.Talks;

public record TalkC2S(int person, int choice) implements CustomPacketPayload {
    public static final int LEAVE = -1;
    public static final Type<TalkC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "talk_choice"));
    public static final StreamCodec<ByteBuf, TalkC2S> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TalkC2S::person, ByteBufCodecs.VAR_INT, TalkC2S::choice, TalkC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TalkC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Talks.choose(player, packet.person(), packet.choice());
            }
        });
    }
}
