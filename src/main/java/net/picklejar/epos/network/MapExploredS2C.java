package net.picklejar.epos.network;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;

public record MapExploredS2C(boolean reset, ResourceKey<Level> land, Identifier map, int size, int[] cells, String[] charted, String[] opened, String[] discovered) implements CustomPacketPayload {
    public static final Type<MapExploredS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "map_explored"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MapExploredS2C> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeBoolean(packet.reset());
                buf.writeResourceKey(packet.land());
                buf.writeIdentifier(packet.map());
                buf.writeVarInt(packet.size());
                buf.writeVarInt(packet.cells().length);
                for (int cell : packet.cells()) {
                    buf.writeInt(cell);
                }
                buf.writeVarInt(packet.charted().length);
                for (String pack : packet.charted()) {
                    buf.writeUtf(pack);
                }
                buf.writeVarInt(packet.opened().length);
                for (String pack : packet.opened()) {
                    buf.writeUtf(pack);
                }
                buf.writeVarInt(packet.discovered().length);
                for (String pack : packet.discovered()) {
                    buf.writeUtf(pack);
                }
            },
            buf -> {
                boolean reset = buf.readBoolean();
                ResourceKey<Level> land = buf.readResourceKey(Registries.DIMENSION);
                Identifier map = buf.readIdentifier();
                int size = buf.readVarInt();
                int[] cells = new int[buf.readVarInt()];
                for (int i = 0; i < cells.length; i++) {
                    cells[i] = buf.readInt();
                }
                String[] charted = new String[buf.readVarInt()];
                for (int i = 0; i < charted.length; i++) {
                    charted[i] = buf.readUtf();
                }
                String[] opened = new String[buf.readVarInt()];
                for (int i = 0; i < opened.length; i++) {
                    opened[i] = buf.readUtf();
                }
                String[] discovered = new String[buf.readVarInt()];
                for (int i = 0; i < discovered.length; i++) {
                    discovered[i] = buf.readUtf();
                }
                return new MapExploredS2C(reset, land, map, size, cells, charted, opened, discovered);
            });

    public static volatile Consumer<MapExploredS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MapExploredS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<MapExploredS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
