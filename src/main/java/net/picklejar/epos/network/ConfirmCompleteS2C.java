package net.picklejar.epos.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import net.picklejar.epos.Epos;
import net.picklejar.epos.client.InteractionProgressRenderer;


public record ConfirmCompleteS2C() implements CustomPacketPayload {

    public static final Type<ConfirmCompleteS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "confirm_complete"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfirmCompleteS2C> STREAM_CODEC =
            StreamCodec.unit(new ConfirmCompleteS2C());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConfirmCompleteS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            InteractionProgressRenderer.confirmComplete();
        });
    }
}
