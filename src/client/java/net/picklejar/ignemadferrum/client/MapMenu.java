package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.map.MapMarks;
import net.picklejar.ignemadferrum.network.MapMarkC2S;
import net.picklejar.ignemadferrum.network.MapNoteC2S;
import net.picklejar.ignemadferrum.network.MapTeleportC2S;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class MapMenu {
    private static final int LINE = 11;
    private static final int PAD = 6;
    private static final int ASIDE = 12;
    private static final int LEAST = 104;
    private static final int MOST = 170;
    private static final int TILE = 20;
    private static final int SWATCH = 13;

    private final FullMapScreen screen;
    private final MapPlaces.Spot spot;
    private final List<Area> areas = new ArrayList<>();
    private boolean pictures;
    private int left;
    private int top;
    private int right;
    private int bottom;

    private record Area(int left, int top, int right, int bottom, Runnable action) {
        boolean holds(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
    }

    private record Row(Component text, Runnable action) {
    }

    MapMenu(FullMapScreen screen, MapPlaces.Spot spot, boolean pictures) {
        this.screen = screen;
        this.spot = spot;
        this.pictures = pictures;
    }

    MapPlaces.Spot spot() {
        return spot;
    }

    boolean there() {
        return MapPlaces.alive(spot);
    }

    boolean holds(double x, double y) {
        return right > left && x >= left - 2 && x < right + 2 && y >= top - 2 && y < bottom + 2;
    }

    void away() {
        right = left;
        areas.clear();
    }

    boolean click(double x, double y) {
        for (Area area : List.copyOf(areas)) {
            if (area.holds(x, y)) {
                area.action().run();
                return true;
            }
        }
        return holds(x, y);
    }

    void draw(GuiGraphicsExtractor graphics, Font font, CloudyClouds.Theme style, int anchorX, int anchorY,
              int minX, int minY, int maxX, int maxY, int mouseX, int mouseY) {
        int ink = 0xFF000000 | style.ink;
        int accent = 0xFF000000 | style.accent;
        int paper = 0xFF000000 | style.paper;
        List<Row> rows = pictures ? pictureRows() : rows();
        List<Identifier> signs = pictures && !spot.own() ? MapSigns.all() : List.of();
        List<FormattedCharSequence> title = font.split(MapPlaces.title(spot), MOST - PAD * 2);
        String words = MapPlaces.words(spot);
        List<FormattedCharSequence> said = words.isEmpty() || spot.own() ? List.of() : font.split(Component.literal(words), MOST - PAD * 2);
        int width = LEAST;
        for (FormattedCharSequence line : title) {
            width = Math.max(width, font.width(line) + PAD * 2);
        }
        for (FormattedCharSequence line : said) {
            width = Math.max(width, font.width(line) + PAD * 2);
        }
        for (Row row : rows) {
            width = Math.max(width, font.width(row.text()) + PAD * 2);
        }
        if (pictures) {
            width = Math.max(width, spot.own() ? SWATCH * MapMarks.COLOURS + PAD * 2 : TILE * 5 + PAD * 2);
        }
        int across = (width - PAD * 2) / TILE;
        int tiles = !pictures ? 0 : spot.own() ? TILE + SWATCH + 4 : (signs.size() + across - 1) / across * TILE + 2;
        int height = PAD + (title.size() + said.size()) * LINE + 4 + tiles + rows.size() * LINE + PAD - 2;
        left = anchorX + ASIDE + width > maxX ? anchorX - ASIDE - width : anchorX + ASIDE;
        left = Math.clamp(left, minX, Math.max(minX, maxX - width));
        top = Math.clamp(anchorY - PAD - LINE / 2, minY, Math.max(minY, maxY - height));
        right = left + width;
        bottom = top + height;
        areas.clear();

        FullMapScreen.drawNote(graphics, left, top, right, bottom, style);
        int y = top + PAD;
        for (FormattedCharSequence line : title) {
            graphics.text(font, line, left + PAD, y, accent, false);
            y += LINE;
        }
        for (FormattedCharSequence line : said) {
            graphics.text(font, line, left + PAD, y, ink, false);
            y += LINE;
        }
        graphics.fill(left + PAD, y, right - PAD, y + 1, 0x60000000 | style.ink);
        y += 4;
        if (pictures && spot.own()) {
            MapMarks.Mark mark = MapPlaces.mark(spot);
            int step = (width - PAD * 2) / MapMarks.SHAPES;
            for (int shape = 0; shape < MapMarks.SHAPES; shape++) {
                int chosen = shape;
                Area area = new Area(left + PAD + shape * step, y, left + PAD + (shape + 1) * step, y + TILE,
                        () -> alter(MapPlaces.mark(spot).looking(chosen, MapPlaces.mark(spot).colour())));
                choice(graphics, area, mark.shape() == shape, mouseX, mouseY, accent, style);
                MapSigns.shape(shape).draw(graphics, (area.left() + area.right()) / 2, y + TILE / 2, ink, MapSigns.COLOURS[mark.colour()]);
            }
            y += TILE + 2;
            for (int colour = 0; colour < MapMarks.COLOURS; colour++) {
                int chosen = colour;
                Area area = new Area(left + PAD + colour * SWATCH, y, left + PAD + (colour + 1) * SWATCH, y + SWATCH,
                        () -> alter(MapPlaces.mark(spot).looking(MapPlaces.mark(spot).shape(), chosen)));
                choice(graphics, area, mark.colour() == colour, mouseX, mouseY, accent, style);
                graphics.fill(area.left() + 2, y + 2, area.right() - 2, y + SWATCH - 2, ink);
                graphics.fill(area.left() + 3, y + 3, area.right() - 3, y + SWATCH - 3, MapSigns.COLOURS[colour]);
            }
            y += SWATCH + 2;
        } else if (pictures) {
            Identifier now = MapPlaces.sign(spot);
            for (int i = 0; i < signs.size(); i++) {
                Identifier sign = signs.get(i);
                Area area = new Area(left + PAD + i % across * TILE, y + i / across * TILE, left + PAD + (i % across + 1) * TILE,
                        y + (i / across + 1) * TILE, () -> note(MapPlaces.words(spot), Optional.of(sign)));
                choice(graphics, area, sign.equals(now), mouseX, mouseY, accent, style);
                MapSigns.sign(sign).draw(graphics, (area.left() + area.right()) / 2, (area.top() + area.bottom()) / 2, ink, paper);
            }
            y += tiles;
        }
        for (Row row : rows) {
            Area area = new Area(left + 2, y - 1, right - 2, y + LINE - 1, row.action());
            areas.add(area);
            boolean hovered = area.holds(mouseX, mouseY);
            if (hovered) {
                graphics.fill(area.left(), area.top(), area.right(), area.bottom(), 0x30000000 | style.ink);
            }
            graphics.text(font, row.text(), left + PAD, y, hovered ? accent : ink, false);
            y += LINE;
        }
    }

    private void choice(GuiGraphicsExtractor graphics, Area area, boolean chosen, int mouseX, int mouseY, int accent, CloudyClouds.Theme style) {
        areas.add(area);
        if (area.holds(mouseX, mouseY)) {
            graphics.fill(area.left(), area.top(), area.right(), area.bottom(), 0x30000000 | style.ink);
        }
        if (chosen) {
            graphics.outline(area.left(), area.top(), area.right() - area.left(), area.bottom() - area.top(), accent);
        }
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        if (FullMapScreen.canTeleport()) {
            rows.add(new Row(Component.translatable("map.epos.menu.teleport"), () -> {
                ClientPacketDistributor.sendToServer(new MapTeleportC2S(spot.x(), spot.z()));
                Minecraft.getInstance().setScreen(null);
            }));
        }
        rows.add(new Row(Component.translatable(MapPlaces.words(spot).isEmpty() ? "map.epos.menu.comment" : "map.epos.menu.comment_change"), this::write));
        rows.add(new Row(Component.translatable("map.epos.menu.picture"), () -> pictures = true));
        rows.add(new Row(Component.translatable("map.epos.menu.copy"),
                () -> Minecraft.getInstance().keyboardHandler.setClipboard(spot.x() + ", " + spot.z())));
        if (spot.own()) {
            boolean hidden = MapPlaces.mark(spot).hidden();
            rows.add(new Row(Component.translatable(hidden ? "map.epos.menu.show" : "map.epos.menu.hide"),
                    () -> alter(MapPlaces.mark(spot).hiding(!hidden))));
            rows.add(new Row(Component.translatable("map.epos.menu.remove"),
                    () -> ClientPacketDistributor.sendToServer(new MapMarkC2S(MapMarks.Change.REMOVE, MapPlaces.mark(spot)))));
        }
        return rows;
    }

    private List<Row> pictureRows() {
        List<Row> rows = new ArrayList<>();
        if (!spot.own() && MapPlaces.redrawn(spot)) {
            rows.add(new Row(Component.translatable("map.epos.menu.usual"), () -> note(MapPlaces.words(spot), Optional.empty())));
        }
        rows.add(new Row(Component.translatable("map.epos.menu.back"), () -> pictures = false));
        return rows;
    }

    private void write() {
        Minecraft.getInstance().setScreen(new MapNoteScreen(screen, MapPlaces.words(spot), text -> {
            if (!spot.own()) {
                note(text, MapPlaces.redrawn(spot) ? Optional.of(MapPlaces.sign(spot)) : Optional.empty());
            } else if (there()) {
                alter(MapPlaces.mark(spot).saying(text));
            }
        }));
    }

    private static void alter(MapMarks.Mark mark) {
        ClientPacketDistributor.sendToServer(new MapMarkC2S(MapMarks.Change.ALTER, mark));
    }

    private void note(String text, Optional<Identifier> sign) {
        ClientPacketDistributor.sendToServer(new MapNoteC2S(new MapMarks.Note(spot.x(), spot.z(), text, sign)));
    }
}
