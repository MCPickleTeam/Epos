package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.item.PickUp;

public record PickUpC2S(int item) implements CustomPacketPayload {
    public static final Type<PickUpC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "pick_up"));
    public static final StreamCodec<ByteBuf, PickUpC2S> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(PickUpC2S::new, PickUpC2S::item);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PickUpC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                PickUp.take(player, packet.item());
            }
        });
    }
}
