package net.picklejar.ignemadferrum.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.KnownSettlements;

public record DepositsS2C(boolean survey, boolean reset, List<KnownSettlements.Place> places,
                             List<KnownSettlements.Road> roads) implements CustomPacketPayload {
    public static final Type<DepositsS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "deposits"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DepositsS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DepositsS2C::survey,
            ByteBufCodecs.BOOL, DepositsS2C::reset,
            ByteBufCodecs.collection(ArrayList::new, SettlementsS2C.PLACE), packet -> new ArrayList<>(packet.places()),
            ByteBufCodecs.collection(ArrayList::new, SettlementsS2C.ROAD), packet -> new ArrayList<>(packet.roads()),
            DepositsS2C::new);

    public static volatile Consumer<DepositsS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DepositsS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<DepositsS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
