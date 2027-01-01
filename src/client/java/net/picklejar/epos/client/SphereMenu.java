package net.picklejar.epos.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.faction.Faction;

final class SphereMenu {
    private static final int LINE = 11;
    private static final int PAD = 5;
    private static final int SWATCH = 7;
    private static final int INDENT = SWATCH + 5;
    private static final int ASIDE = 4;

    private static boolean folded;

    private final List<Map.Entry<Identifier, Faction>> factions = FactionSpheres.factions().all().entrySet().stream()
            .filter(entry -> FactionSpheres.visible().contains(entry.getKey())).toList();
    private int scroll;
    private int left;
    private int top;
    private int right;
    private int bottom;

    private static Component title() {
        return Component.translatable("factions.epos.spheres").append(folded ? " ▶" : " ▼");
    }

    private List<Component> commands() {
        return List.of(Component.translatable("factions.epos.spheres.all"), Component.translatable("factions.epos.spheres.none"));
    }

    private int rows() {
        int room = (bottom - top - 2 * PAD) / LINE - 2;
        return factions.size() <= room ? factions.size() : Math.max(1, room - 1);
    }

    void draw(GuiGraphicsExtractor graphics, Font font, CloudyClouds.Theme style, int edge, int ceiling, int floor, int mouseX, int mouseY) {
        List<Component> widest = new ArrayList<>(commands());
        factions.forEach(entry -> widest.add(entry.getValue().name()));
        int wide = Math.max(font.width(title()), widest.stream().mapToInt(font::width).max().orElse(0) + INDENT);
        right = edge - ASIDE;
        left = right - (folded ? font.width(title()) : wide) - 2 * PAD;
        top = ceiling + ASIDE;
        bottom = Math.min(floor - ASIDE, top + 2 * PAD + (folded ? 1 : factions.size() + 2) * LINE);
        FullMapScreen.drawNote(graphics, left, top, right, bottom, style);
        int over = row(mouseX, mouseY);
        graphics.text(font, title(), left + PAD, top + PAD, over == 0 ? PaperUi.ink() : PaperUi.accent(), false);
        if (folded) {
            return;
        }
        int x = left + PAD;
        for (int i = 0; i < 2; i++) {
            boolean hovered = over == 1 && (mouseX >= half()) == (i == 1);
            graphics.text(font, commands().get(i), i == 0 ? x : half(), top + PAD + LINE, hovered ? PaperUi.accent() : PaperUi.ink(), false);
        }
        scroll = Math.clamp(scroll, 0, Math.max(0, factions.size() - rows()));
        for (int i = 0; i < rows(); i++) {
            var entry = factions.get(i + scroll);
            int y = top + PAD + (i + 2) * LINE;
            boolean shown = FactionSpheres.shows(entry.getKey());
            if (shown) {
                graphics.fill(x, y, x + SWATCH, y + SWATCH, 0xFF000000 | entry.getValue().color());
            }
            graphics.outline(x, y, SWATCH, SWATCH, PaperUi.ink());
            graphics.text(font, entry.getValue().name(), x + INDENT, y,
                    over == i + 2 ? PaperUi.accent() : shown ? PaperUi.ink() : PaperUi.faded(0x80), false);
        }
        if (rows() < factions.size()) {
            String place = (scroll + 1) + "-" + (scroll + rows()) + " / " + factions.size();
            graphics.text(font, place, right - PAD - font.width(place), bottom - PAD - LINE + 2, PaperUi.faded(0x80), false);
        }
    }

    private int half() {
        return (left + right) / 2;
    }

    boolean holds(double x, double y) {
        return x >= left && x < right && y >= top && y < bottom;
    }

    private int row(double x, double y) {
        return holds(x, y) && y >= top + PAD ? (int) ((y - top - PAD) / LINE) : -1;
    }

    boolean click(double x, double y) {
        if (!holds(x, y)) {
            return false;
        }
        int row = row(x, y);
        if (row == 0) {
            folded = !folded;
        } else if (row == 1) {
            FactionSpheres.showOnly(x < half() ? FactionSpheres.factions().all().keySet() : List.of());
        } else if (row > 1 && row - 2 < rows()) {
            FactionSpheres.toggle(factions.get(row - 2 + scroll).getKey());
        }
        return true;
    }

    boolean scroll(double x, double y, double by) {
        if (!holds(x, y)) {
            return false;
        }
        scroll -= (int) Math.signum(by);
        return true;
    }
}
