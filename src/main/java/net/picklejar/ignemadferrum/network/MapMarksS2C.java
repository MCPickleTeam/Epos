package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.MapMarks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public record MapMarksS2C(List<MapMarks.Mark> marks, List<MapMarks.Note> notes) implements CustomPacketPayload {
    public static final Type<MapMarksS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "map_marks"));

    static final StreamCodec<RegistryFriendlyByteBuf, MapMarks.Mark> MARK = StreamCodec.composite(
            ByteBufCodecs.INT, MapMarks.Mark::x,
            ByteBufCodecs.INT, MapMarks.Mark::z,
            ByteBufCodecs.VAR_INT, MapMarks.Mark::shape,
            ByteBufCodecs.VAR_INT, MapMarks.Mark::colour,
            ByteBufCodecs.stringUtf8(MapMarks.TEXT), MapMarks.Mark::text,
            ByteBufCodecs.BOOL, MapMarks.Mark::hidden,
            MapMarks.Mark::new);
    static final StreamCodec<RegistryFriendlyByteBuf, MapMarks.Note> NOTE = StreamCodec.composite(
            ByteBufCodecs.INT, MapMarks.Note::x,
            ByteBufCodecs.INT, MapMarks.Note::z,
            ByteBufCodecs.stringUtf8(MapMarks.TEXT), MapMarks.Note::text,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), MapMarks.Note::sign,
            MapMarks.Note::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, MapMarksS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(ArrayList::new, MARK), packet -> new ArrayList<>(packet.marks()),
            ByteBufCodecs.collection(ArrayList::new, NOTE), packet -> new ArrayList<>(packet.notes()),
            MapMarksS2C::new);

    public static volatile Consumer<MapMarksS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MapMarksS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<MapMarksS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
