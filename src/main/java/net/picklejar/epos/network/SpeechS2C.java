package net.picklejar.epos.network;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;

public record SpeechS2C(int speaker, Component words) implements CustomPacketPayload {
    public static final Type<SpeechS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "speech"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpeechS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpeechS2C::speaker, ComponentSerialization.STREAM_CODEC, SpeechS2C::words, SpeechS2C::new);

    public static volatile Consumer<SpeechS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SpeechS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<SpeechS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
