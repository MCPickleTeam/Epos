package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.talk.Talks;

public record TradeC2S(int person, List<Pick> takes, List<Pick> gives, int offer, boolean leaves) implements CustomPacketPayload {
    private static final int MOST_PICKS = 64;
    public static final Type<TradeC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "trade_offer"));

    public record Pick(int index, int count) {
        static final StreamCodec<ByteBuf, Pick> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pick::index, ByteBufCodecs.VAR_INT, Pick::count, Pick::new);
    }

    public static final StreamCodec<ByteBuf, TradeC2S> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TradeC2S::person,
            Pick.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_PICKS)), TradeC2S::takes,
            Pick.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_PICKS)), TradeC2S::gives,
            ByteBufCodecs.INT, TradeC2S::offer,
            ByteBufCodecs.BOOL, TradeC2S::leaves,
            TradeC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TradeC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Talks.trade(player, packet);
            }
        });
    }
}
