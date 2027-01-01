package net.picklejar.epos.client;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.FactionLore;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.faction.Reputation;
import net.picklejar.epos.faction.ReputationRank;

public class FactionsScreen extends Screen {
    private static final int BOOK_WIDTH = 380;
    private static final int BOOK_HEIGHT = 216;
    private static final int MARGIN = 16;
    private static final int ROW = 12;
    private static final int SWATCH = 7;
    private static final int LIST_ROW = 19;
    private static final int THUMB_WIDTH = 30;
    private static final int THUMB_HEIGHT = 16;
    private static final int PICTURE_HEIGHT = 66;
    private static final int PLAQUE = 32;

    private final Screen parent;
    private Factions factions = new Factions(Map.of());
    private List<Identifier> ids = List.of();
    private Identifier selected;
    private int scroll;
    private int left;
    private int top;

    public FactionsScreen(Screen parent) {
        super(Component.translatable("menu.epos.factions"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientSettings.load();
        factions = FactionSpheres.factions();
        ids = factions.all().keySet().stream().filter(id -> minecraft.player != null && FactionLore.knows(minecraft.player, id)).toList();
        if (selected == null || !ids.contains(selected)) {
            selected = ids.isEmpty() ? null : ids.getFirst();
        }
        left = (width - BOOK_WIDTH) / 2;
        top = (height - BOOK_HEIGHT) / 2;
    }

    private int listTop() {
        return top + MARGIN + 18;
    }

    private int visible() {
        return (BOOK_HEIGHT - 2 * MARGIN - 18) / LIST_ROW;
    }

    private Identifier listed(double x, double y) {
        int row = (int) Math.floor((y - listTop() + 1) / LIST_ROW);
        boolean inside = x >= left + MARGIN && x < left + BOOK_WIDTH / 2 - MARGIN && row >= 0 && row < visible();
        return inside && row + scroll < ids.size() ? ids.get(row + scroll) : null;
    }

    private boolean mappable() {
        return FullMapScreen.mapped() && selected != null && !factions.all().get(selected).seats().isEmpty() && borders(selected);
    }

    private static boolean borders(Identifier id) {
        return FactionSpheres.visible().contains(id);
    }

    private boolean overMap(double x, double y) {
        int start = left + BOOK_WIDTH / 2 + MARGIN;
        int line = top + BOOK_HEIGHT - MARGIN - 8;
        return mappable() && x >= start && x < start + font.width(Component.translatable("factions.epos.see_map")) && y >= line - 1 && y < line + 10;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        PaperUi.sheet(graphics, "factions", left, top, left + BOOK_WIDTH, top + BOOK_HEIGHT);
        int middle = left + BOOK_WIDTH / 2;
        graphics.fill(middle, top + 8, middle + 1, top + BOOK_HEIGHT - 8, PaperUi.faded(0x90));
        int start = left + MARGIN;
        PaperUi.heading(graphics, font, title.getString(), (start + middle - MARGIN) / 2, top + MARGIN, start, middle - MARGIN);
        if (ids.isEmpty()) {
            graphics.text(font, Component.translatable("factions.epos.none"), start, listTop(), PaperUi.faded(0xB0), false);
            return;
        }
        Identifier over = listed(mouseX, mouseY);
        for (int i = 0; i < visible() && i + scroll < ids.size(); i++) {
            Identifier id = ids.get(i + scroll);
            int y = listTop() + i * LIST_ROW;
            if (FullMapScreen.mapped() && borders(id)) {
                Territories.draw(graphics, id, factions.all().get(id), start, y, THUMB_WIDTH, THUMB_HEIGHT);
            }
            String name = factions.all().get(id).name().getString();
            graphics.text(font, font.plainSubstrByWidth(name, middle - MARGIN - start - THUMB_WIDTH - 6), start + THUMB_WIDTH + 6, y + 4,
                    id.equals(selected) || id.equals(over) ? PaperUi.accent() : PaperUi.ink(), false);
        }
        if (ids.size() > visible()) {
            String more = (scroll + 1) + "-" + Math.min(ids.size(), scroll + visible()) + " / " + ids.size();
            graphics.text(font, more, middle - MARGIN - font.width(more), top + BOOK_HEIGHT - MARGIN - 6, PaperUi.faded(0x90), false);
        }
        page(graphics, middle + MARGIN, left + BOOK_WIDTH - MARGIN, overMap(mouseX, mouseY));
    }

    private void named(GuiGraphicsExtractor graphics, Identifier id, int x, int y, int room, int colour) {
        Faction faction = factions.all().get(id);
        graphics.fill(x, y, x + SWATCH, y + SWATCH, 0xFF000000 | faction.color());
        graphics.outline(x, y, SWATCH, SWATCH, PaperUi.ink());
        graphics.text(font, font.plainSubstrByWidth(faction.name().getString(), room - SWATCH - 5), x + SWATCH + 5, y, colour, false);
    }

    private void page(GuiGraphicsExtractor graphics, int start, int end, boolean overMap) {
        Faction faction = factions.all().get(selected);
        int y = top + MARGIN;
        PaperUi.heading(graphics, font, faction.name().getString(), (start + end) / 2, y, start, end);
        y += 18;
        int bottom = top + BOOK_HEIGHT - MARGIN - 12;
        if (FullMapScreen.mapped() && !faction.lands().isEmpty() && borders(selected)) {
            Territories.draw(graphics, selected, faction, start, y, end - start, PICTURE_HEIGHT);
            y += PICTURE_HEIGHT + 6;
        }
        if (minecraft.player != null) {
            y = standing(graphics, start, end, y);
        }
        if (borders(selected)) {
            y = lands(graphics, "factions.epos.lands", faction.lands(), start, end, y);
            y = lands(graphics, "factions.epos.loosely_held", faction.looselyHeld(), start, end, y);
        }
        if (factions.all().keySet().stream().allMatch(id -> id.equals(selected) || factions.relation(selected, id) == Faction.Relation.NEUTRAL)) {
            graphics.text(font, Component.translatable("factions.epos.neutral"), start, y, PaperUi.faded(0xB0), false);
        }
        for (Faction.Relation relation : Faction.Relation.values()) {
            List<Identifier> others = ids.stream()
                    .filter(id -> !id.equals(selected) && factions.relation(selected, id) == relation).toList();
            if (relation == Faction.Relation.NEUTRAL || others.isEmpty() || y + 2 * ROW > bottom) {
                continue;
            }
            graphics.text(font, relation.title(), start, y, PaperUi.accent(), false);
            y += ROW;
            for (Identifier other : others.subList(0, Math.min(others.size(), (bottom - y) / ROW))) {
                named(graphics, other, start, y, end - start, PaperUi.ink());
                y += ROW;
            }
            y += 2;
        }
        if (mappable()) {
            graphics.text(font, Component.translatable("factions.epos.see_map"), start, top + BOOK_HEIGHT - MARGIN - 8,
                    overMap ? PaperUi.accent() : PaperUi.ink(), false);
        }
    }

    private int standing(GuiGraphicsExtractor graphics, int start, int end, int y) {
        var registries = minecraft.player.registryAccess();
        float reputation = Reputation.of(minecraft.player, selected);
        Optional<ReputationRank> rank = ReputationRank.of(registries, reputation);
        Optional<ReputationRank> next = ReputationRank.after(registries, reputation);
        if (rank.isEmpty()) {
            return y;
        }
        graphics.fill(start, y, end, y + PLAQUE, PaperUi.faded(0x18));
        graphics.outline(start, y, end - start, PLAQUE, PaperUi.faded(0x70));
        String number = number(reputation);
        graphics.text(font, rank.get().name(), start + 5, y + 4, PaperUi.accent(), false);
        graphics.text(font, number, end - 5 - font.width(number), y + 4, PaperUi.ink(), false);
        float from = rank.get().from();
        float to = next.map(ReputationRank::from).orElse(Reputation.MOST);
        int room = end - start - 10;
        graphics.fill(start + 5, y + 15, end - 5, y + 18, PaperUi.faded(0x40));
        graphics.fill(start + 5, y + 15, start + 5 + Math.round(room * Math.clamp((reputation - from) / Math.max(1, to - from), 0, 1)), y + 18, PaperUi.accent());
        next.ifPresent(one -> graphics.text(font, Component.translatable("reputation.epos.next", one.name(), number(to - reputation)),
                start + 5, y + 21, PaperUi.faded(0xB0), false));
        return y + PLAQUE + 5;
    }

    private static String number(float reputation) {
        return String.format(Locale.ROOT, "%.1f", reputation);
    }

    private int lands(GuiGraphicsExtractor graphics, String key, List<String> lands, int start, int end, int y) {
        if (lands.isEmpty()) {
            return y;
        }
        Component words = Component.translatable(key).withColor(PaperUi.accent()).append(": ")
                .append(Component.literal(String.join(", ", lands)).withColor(PaperUi.ink()));
        for (var line : font.split(words, end - start)) {
            graphics.text(font, line, start, y, PaperUi.ink(), false);
            y += 10;
        }
        return y + 3;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Identifier picked = listed(event.x(), event.y());
        if (event.button() == 0 && picked != null) {
            selected = picked;
            return true;
        }
        if (event.button() == 0 && overMap(event.x(), event.y())) {
            ClientSettings.showSpheres = true;
            FactionSpheres.showOnly(List.of(selected));
            minecraft.setScreen(FullMapScreen.on(this, factions.all().get(selected).seats().getFirst()));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, ids.size() - visible()));
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
