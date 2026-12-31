package net.picklejar.epos.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.picklejar.epos.Epos;
import net.picklejar.epos.network.StatusS2C;

public final class StatusHud {
    static final Identifier ICONS = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/hud/status_icons.png");

    public enum Icon {
        BLEEDING, FRACTURE, BRUISE, COLD, HEAT, WET, DIRTY, EXHAUSTED, NOISY, HIDDEN, SPOTTED, BURDEN, BLOODY;

        public String key() {
            return "status.epos." + name().toLowerCase(Locale.ROOT);
        }
    }

    public record Shown(Icon icon, boolean alarm) {}

    private static StatusS2C status;

    private StatusHud() {
    }

    public static void install() {
        StatusS2C.clientHandler = packet -> status = packet;
    }

    public static StatusS2C status() {
        return status;
    }

    public static void clear() {
        status = null;
    }

    public static List<Shown> statuses() {
        List<Shown> shown = new ArrayList<>();
        StatusS2C s = status;
        if (s == null) {
            return shown;
        }
        if (s.bleeding() > 0) {
            shown.add(new Shown(Icon.BLEEDING, s.bleeding() >= 2));
        }
        int fractures = 0;
        int bruises = 0;
        for (int zone = 0; zone < s.bruises().length; zone++) {
            fractures += s.fractures()[zone];
            bruises += s.bruises()[zone];
        }
        if (fractures > 0) {
            shown.add(new Shown(Icon.FRACTURE, true));
        }
        if (bruises > 0) {
            shown.add(new Shown(Icon.BRUISE, bruises >= 3));
        }
        if (s.has(StatusS2C.EXHAUSTED)) {
            shown.add(new Shown(Icon.EXHAUSTED, s.has(StatusS2C.SEVERE_EXHAUSTION)));
        }
        if (s.has(StatusS2C.COLD)) {
            shown.add(new Shown(Icon.COLD, s.has(StatusS2C.SEVERE_COLD)));
        }
        if (s.has(StatusS2C.HEAT)) {
            shown.add(new Shown(Icon.HEAT, false));
        }
        if (s.has(StatusS2C.WET)) {
            shown.add(new Shown(Icon.WET, s.has(StatusS2C.COLD)));
        }
        if (s.has(StatusS2C.BLOODY)) {
            shown.add(new Shown(Icon.BLOODY, s.has(StatusS2C.SOAKED_IN_BLOOD)));
        }
        if (s.has(StatusS2C.DIRTY)) {
            shown.add(new Shown(Icon.DIRTY, s.has(StatusS2C.FILTHY)));
        }
        if (s.has(StatusS2C.BURDEN)) {
            shown.add(new Shown(Icon.BURDEN, s.has(StatusS2C.HEAVY_BURDEN)));
        }
        if (s.has(StatusS2C.NOISY)) {
            shown.add(new Shown(Icon.NOISY, false));
        }
        if (s.has(StatusS2C.HIDDEN)) {
            shown.add(new Shown(Icon.HIDDEN, false));
        }
        return shown;
    }

    public static void icon(GuiGraphicsExtractor graphics, Shown shown, int x, int y) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, shown.icon().ordinal() * 16, shown.alarm() ? 16 : 0,
                16, 16, 256, 64);
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        StatusS2C s = status;
        if (player == null || s == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }
        int x = graphics.guiWidth() / 2 - 91;
        int y = graphics.guiHeight() - 58;
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        for (Shown shown : statuses()) {
            if (!shown.alarm() || blink || shown.icon() != Icon.BLEEDING) {
                icon(graphics, shown, x, y);
            }
            x += 17;
        }
    }

    public static int zoneState(StatusS2C s, int zone) {
        if (s.fractures()[zone] > 0) {
            return 3;
        }
        if (s.cuts()[zone] > 0) {
            return 2;
        }
        return s.bruises()[zone] > 0 ? 1 : 0;
    }
}
