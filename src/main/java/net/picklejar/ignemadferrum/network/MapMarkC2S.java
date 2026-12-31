package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.MapMarks;

public record MapMarkC2S(MapMarks.Change change, MapMarks.Mark mark) implements CustomPacketPayload {
    public static final Type<MapMarkC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "map_mark_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MapMarkC2S> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> MapMarks.Change.values()[Math.floorMod(index, MapMarks.Change.values().length)],
                    MapMarks.Change::ordinal), MapMarkC2S::change,
            MapMarksS2C.MARK, MapMarkC2S::mark,
            MapMarkC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MapMarkC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                MapMarks.mark(player, packet.change(), packet.mark());
            }
        });
    }
}
