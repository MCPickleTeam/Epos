package net.picklejar.epos.api;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.picklejar.epos.guide.Guide;

public final class EposGuide {
    private EposGuide() {
    }

    public static void action(ServerPlayer player, Identifier action) {
        Guide.action(player, action);
    }
}
