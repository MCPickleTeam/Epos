package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.Dodge;


public record DodgeC2S() implements CustomPacketPayload {
    public static final DodgeC2S INSTANCE = new DodgeC2S();
    public static final Type<DodgeC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "dodge"));
    public static final StreamCodec<ByteBuf, DodgeC2S> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DodgeC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Dodge.dodge(player);
            }
        });
    }
}
