package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatMode;

public record CombatModeC2S(boolean inFight) implements CustomPacketPayload {
    public static final Type<CombatModeC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "combat_mode"));
    public static final StreamCodec<ByteBuf, CombatModeC2S> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(CombatModeC2S::new, CombatModeC2S::inFight);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CombatModeC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                CombatMode.set(player, packet.inFight() && !net.picklejar.epos.entity.Captivity.bound(player));
            }
        });
    }
}
