package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Surrender;


public record SurrenderC2S() implements CustomPacketPayload {
    public static final SurrenderC2S INSTANCE = new SurrenderC2S();
    public static final Type<SurrenderC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "surrender"));
    public static final StreamCodec<ByteBuf, SurrenderC2S> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SurrenderC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Surrender.toggle(player);
            }
        });
    }
}
