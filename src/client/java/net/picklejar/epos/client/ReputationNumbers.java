package net.picklejar.epos.client;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.FactionLore;
import net.picklejar.epos.faction.Reputation;

public final class ReputationNumbers {
    private static final long SHOWN_MS = 3500;
    private static final long FADE_MS = 600;
    private static final int SETTLES = 40;
    private static final int ROW = 11;
    private static final int GAIN = 0x8FCB6B;
    private static final int LOSS = 0xE0664F;
    private static final Map<Identifier, Change> CHANGES = new LinkedHashMap<>();
    private static LocalPlayer owner;
    private static Map<Identifier, Float> before = Map.of();
    private static Set<Identifier> heard = Set.of();

    private record Change(float amount, long since) {
    }

    private ReputationNumbers() {
    }

    public static void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            owner = null;
            CHANGES.clear();
            return;
        }
        Map<Identifier, Float> now = Reputation.all(player);
        if (player != owner || player.tickCount < SETTLES) {
            owner = player;
        } else if (now != before) {
            now.forEach((faction, value) -> {
                float by = value - before.getOrDefault(faction, 0.0F);
                if (Math.abs(by) > 0.001F) {
                    Change running = CHANGES.remove(faction);
                    CHANGES.put(faction, new Change(by + (running == null ? 0 : running.amount()), Util.getMillis()));
                }
            });
        }
        before = now;
        Set<Identifier> known = FactionLore.heard(player);
        if (known != heard && player.tickCount >= SETTLES) {
            var factions = FactionSpheres.factions().all();
            known.stream().filter(id -> !heard.contains(id) && factions.containsKey(id))
                    .forEach(id -> TerritoryToast.show(Notices.KNOWLEDGE, factions.get(id).name().getString()));
        }
        heard = known;
        CHANGES.values().removeIf(change -> Util.getMillis() - change.since() > SHOWN_MS);
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || CHANGES.isEmpty()) {
            return;
        }
        var factions = FactionSpheres.factions().all();
        int y = graphics.guiHeight() / 4;
        for (var entry : CHANGES.entrySet()) {
            Faction faction = factions.get(entry.getKey());
            float amount = entry.getValue().amount();
            String number = String.format(Locale.ROOT, "%+.1f", amount);
            if (faction == null || !heard.contains(entry.getKey()) || number.endsWith("0.0")) {
                continue;
            }
            int alpha = (int) (255 * Math.clamp((SHOWN_MS - Util.getMillis() + entry.getValue().since()) / (float) FADE_MS, 0.05F, 1));
            Component name = faction.name();
            int x = (graphics.guiWidth() - mc.font.width(name) - 5 - mc.font.width(number)) / 2;
            graphics.text(mc.font, name, x, y, alpha << 24 | 0xF2EEE4, true);
            graphics.text(mc.font, number, x + mc.font.width(name) + 5, y, alpha << 24 | (amount > 0 ? GAIN : LOSS), true);
            y += ROW;
        }
    }
}
