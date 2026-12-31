package net.picklejar.epos.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.map.MapMarks;

public record MapNoteC2S(MapMarks.Note note) implements CustomPacketPayload {
    public static final Type<MapNoteC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "map_note_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MapNoteC2S> STREAM_CODEC =
            StreamCodec.composite(MapMarksS2C.NOTE, MapNoteC2S::note, MapNoteC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MapNoteC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                MapMarks.note(player, packet.note());
            }
        });
    }
}
