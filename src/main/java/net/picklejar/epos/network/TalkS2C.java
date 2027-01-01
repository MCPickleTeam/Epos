package net.picklejar.epos.network;

import java.util.List;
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

public record TalkS2C(int person, Component line, List<Option> options, Stage stage, List<Mark> temper) implements CustomPacketPayload {
    public static final Type<TalkS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "talk"));

    public enum Stage {
        THINKS, ASKS, LAST, OVER
    }

    public enum Sign {
        PLAIN, ENOUGH, SHORT
    }

    public record Mark(Identifier icon, Sign sign, Component note) {
        static final StreamCodec<RegistryFriendlyByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Mark::icon, ByteBufCodecs.VAR_INT.map(index -> Sign.values()[Math.clamp(index, 0, Sign.values().length - 1)], Sign::ordinal), Mark::sign,
                ComponentSerialization.STREAM_CODEC, Mark::note, Mark::new);
    }

    public record Option(Component text, boolean asked, List<Mark> marks) {
        static final StreamCodec<RegistryFriendlyByteBuf, Option> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Option::text, ByteBufCodecs.BOOL, Option::asked,
                Mark.STREAM_CODEC.apply(ByteBufCodecs.list()), Option::marks, Option::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TalkS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TalkS2C::person,
            ComponentSerialization.STREAM_CODEC, TalkS2C::line,
            Option.STREAM_CODEC.apply(ByteBufCodecs.list()), TalkS2C::options,
            ByteBufCodecs.VAR_INT.map(index -> Stage.values()[Math.clamp(index, 0, Stage.values().length - 1)], Stage::ordinal), TalkS2C::stage,
            Mark.STREAM_CODEC.apply(ByteBufCodecs.list()), TalkS2C::temper,
            TalkS2C::new);

    public static volatile Consumer<TalkS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TalkS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<TalkS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
