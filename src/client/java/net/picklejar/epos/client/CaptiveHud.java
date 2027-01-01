package net.picklejar.epos.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.InputEvent;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.furniture.FettersBlock;

public final class CaptiveHud {
    private static final int WIDE = 82;

    private CaptiveHud() {
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && Captivity.bound(player) && (event.isAttack() || event.isUseItem() && !player.getItemInHand(event.getHand()).has(DataComponents.FOOD))) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    public static void render(GuiGraphicsExtractor gui) {
        Minecraft minecraft = Minecraft.getInstance();
        Captivity.Bonds bonds = minecraft.player == null ? null : Captivity.of(minecraft.player);
        int width = gui.guiWidth();
        int height = gui.guiHeight();
        if (bonds != null && bonds.kind() != FettersBlock.Kind.HEADSMAN_BLOCK && minecraft.level != null) {
            float left = Mth.clamp((bonds.until() - minecraft.level.getGameTime()) / (float) Math.max(1, bonds.until() - bonds.since()), 0, 1);
            int x = (width - WIDE) / 2;
            int y = height / 2 + 24;
            gui.fill(x - 1, y - 1, x + WIDE + 1, y + 3, 0xA0000000);
            gui.fill(x, y, x + Math.round(WIDE * left), y + 2, 0xFFD8C49A);
        }
    }
}
