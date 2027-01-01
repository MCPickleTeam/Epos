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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;

public record TradeS2C(int person, Component line, int money, int purse, List<Good> goods, List<Good> belongings, boolean fresh, int asked, int patience)
        implements CustomPacketPayload {
    public static final Type<TradeS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "trade"));

    public record Good(ItemStack stack, int tenths, int most) {
        static final StreamCodec<RegistryFriendlyByteBuf, Good> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Good::stack, ByteBufCodecs.VAR_INT, Good::tenths, ByteBufCodecs.VAR_INT, Good::most, Good::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TradeS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TradeS2C::person,
            ComponentSerialization.STREAM_CODEC, TradeS2C::line,
            ByteBufCodecs.VAR_INT, TradeS2C::money,
            ByteBufCodecs.VAR_INT, TradeS2C::purse,
            Good.STREAM_CODEC.apply(ByteBufCodecs.list()), TradeS2C::goods,
            Good.STREAM_CODEC.apply(ByteBufCodecs.list()), TradeS2C::belongings,
            ByteBufCodecs.BOOL, TradeS2C::fresh,
            ByteBufCodecs.INT, TradeS2C::asked,
            ByteBufCodecs.VAR_INT, TradeS2C::patience,
            TradeS2C::new);

    public static volatile Consumer<TradeS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TradeS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<TradeS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
