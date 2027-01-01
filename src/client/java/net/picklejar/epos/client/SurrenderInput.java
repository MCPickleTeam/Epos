package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.EposClient;
import net.picklejar.epos.network.SurrenderC2S;
import org.lwjgl.glfw.GLFW;

public final class SurrenderInput {
    public static final KeyMapping SURRENDER_KEY = new KeyMapping("key.epos.surrender", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, EposClient.KEYS);

    private SurrenderInput() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        boolean pressed = false;
        while (SURRENDER_KEY.consumeClick()) {
            pressed = true;
        }
        if (pressed && Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().getConnection().hasChannel(SurrenderC2S.TYPE)) {
            CombatRose.clear();
            LockOn.letGo();
            ClientPacketDistributor.sendToServer(SurrenderC2S.INSTANCE);
        }
    }
}
