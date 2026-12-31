package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.equipment.EposInventoryMenu;

public record OpenInventoryC2S() implements CustomPacketPayload {
    public static final OpenInventoryC2S INSTANCE = new OpenInventoryC2S();
    public static final Type<OpenInventoryC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "open_inventory"));
    public static final StreamCodec<ByteBuf, OpenInventoryC2S> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenInventoryC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
                player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new EposInventoryMenu(id, inventory),
                        Component.translatable("container.inventory")));
            }
        });
    }
}
