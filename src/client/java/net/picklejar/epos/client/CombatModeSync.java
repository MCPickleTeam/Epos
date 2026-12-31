package net.picklejar.epos.client;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.combat.CombatMode;
import net.picklejar.epos.network.CombatModeC2S;

public final class CombatModeSync {
    private static Boolean sent;

    private CombatModeSync() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            sent = null;
            CombatMode.local = false;
            return;
        }
        boolean now = CombatRose.inFight();
        CombatMode.local = now;
        if (sent == null || sent != now) {
            sent = now;
            ClientPacketDistributor.sendToServer(new CombatModeC2S(now));
        }
    }
}
