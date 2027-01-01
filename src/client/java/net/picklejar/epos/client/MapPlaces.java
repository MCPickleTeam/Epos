package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.picklejar.epos.Epos;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.map.KnownSettlements;
import net.picklejar.epos.map.MapMarks;
import net.picklejar.epos.network.DepositsS2C;
import net.picklejar.epos.network.MapMarksS2C;
import net.picklejar.epos.network.SettlementsS2C;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class MapPlaces {
    private static final int DASH = 4;
    private static final int STEP = 8;
    private static final double HIGHWAYS_FROM = 400.0;
    private static final double PATHS_FROM = 160.0;
    private static final double FOOTPATHS_FROM = 48.0;
    private static final int GAP = 3;
    private static final int HOVER = 7;
    private static final int STANDING_W = 50;
    private static final float STANDING_MOST = 50;
    private static final int SPARE = 96;

    private static final Layer KNOWN = new Layer(new LinkedHashSet<>(), new LinkedHashMap<>());
    private static final Layer SURVEY = new Layer(new LinkedHashSet<>(), new LinkedHashMap<>());
    private static final Layer KNOWN_ORES = new Layer(new LinkedHashSet<>(), new LinkedHashMap<>());
    private static final Layer SURVEY_ORES = new Layer(new LinkedHashSet<>(), new LinkedHashMap<>());
    private static final Layer[] LAYERS = {SURVEY_ORES, KNOWN_ORES, SURVEY, KNOWN};
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Epos.MODID, "map_settlements");
    private static final List<MapMarks.Mark> MARKS = new ArrayList<>();
    private static final Map<BlockPos, MapMarks.Note> NOTES = new HashMap<>();

    private static DynamicTexture texture;
    private static Sheet drawn;
    private static int revision;

    private record Sheet(View view, int ink, int paper, int revision, boolean marks, boolean hidden) {
    }

    record Spot(int x, int z, boolean own) {
        private BlockPos key() {
            return new BlockPos(x, 0, z);
        }
    }

    private record Layer(Set<KnownSettlements.Place> places, Map<KnownSettlements.Road, BoundingBox> roads) {
        void clear() {
            places.clear();
            roads.clear();
        }
    }

    record View(double originX, double originZ, double blocksX, double blocksZ, int left, int top, int right, int bottom) {
        double x(double blockX) {
            return originX + blockX * blocksX;
        }

        double y(double blockZ) {
            return originZ + blockZ * blocksZ;
        }

        boolean holds(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }

        boolean sees(BoundingBox box) {
            return x(box.maxX()) >= left && x(box.minX()) < right && y(box.maxZ()) >= top && y(box.minZ()) < bottom;
        }

        boolean within(double blocksToPixel) {
            return 1.0 / blocksX <= blocksToPixel;
        }

        View spread() {
            return new View(originX, originZ, blocksX, blocksZ, left - SPARE, top - SPARE, right + SPARE, bottom + SPARE);
        }

        boolean covers(View other, double shiftX, double shiftY) {
            return blocksX == other.blocksX && blocksZ == other.blocksZ
                    && shiftX == Math.rint(shiftX) && shiftY == Math.rint(shiftY)
                    && left + shiftX <= other.left && top + shiftY <= other.top
                    && right + shiftX >= other.right && bottom + shiftY >= other.bottom;
        }
    }

    private MapPlaces() {
    }

    public static void install() {
        SettlementsS2C.clientHandler = MapPlaces::accept;
        DepositsS2C.clientHandler = MapPlaces::accept;
        MapMarksS2C.clientHandler = MapPlaces::accept;
    }

    private static void accept(SettlementsS2C packet) {
        accept(packet.survey() ? SURVEY : KNOWN, packet.survey() ? null : Notices.SETTLEMENT, packet.reset(), packet.places(), packet.roads());
    }

    private static void accept(DepositsS2C packet) {
        accept(packet.survey() ? SURVEY_ORES : KNOWN_ORES, packet.survey() ? null : Notices.DEPOSIT, packet.reset(), packet.places(), packet.roads());
    }

    private static void accept(Layer layer, Notices notice, boolean reset, List<KnownSettlements.Place> places, List<KnownSettlements.Road> roads) {
        if (reset) {
            layer.clear();
        } else if (notice != null) {
            for (KnownSettlements.Place place : places) {
                if (layer.places().stream().noneMatch(known -> known.x() == place.x() && known.z() == place.z())) {
                    TerritoryToast.show(notice, title(place).getString());
                }
            }
        }
        layer.places().removeIf(known -> places.stream().anyMatch(place -> known.x() == place.x() && known.z() == place.z()));
        layer.places().addAll(places);
        roads.forEach(road -> layer.roads().computeIfAbsent(road, MapPlaces::box));
        revision++;
    }

    private static void accept(MapMarksS2C packet) {
        MARKS.clear();
        MARKS.addAll(packet.marks());
        NOTES.clear();
        packet.notes().forEach(note -> NOTES.put(new BlockPos(note.x(), 0, note.z()), note));
        revision++;
    }

    static List<MapMarks.Mark> marks() {
        return ClientSettings.showWaypoints
                ? MARKS.stream().filter(mark -> !mark.hidden() || ClientSettings.showHiddenWaypoints).toList() : List.of();
    }

    static MapMarks.Mark mark(Spot spot) {
        return MARKS.stream().filter(mark -> mark.x() == spot.x() && mark.z() == spot.z()).findFirst().orElse(null);
    }

    private static KnownSettlements.Place place(Spot spot) {
        return Stream.of(KNOWN, SURVEY, KNOWN_ORES, SURVEY_ORES).flatMap(layer -> layer.places().stream())
                .filter(place -> place.x() == spot.x() && place.z() == spot.z()).findFirst().orElse(null);
    }

    static boolean alive(Spot spot) {
        return spot.own() ? marks().stream().anyMatch(mark -> mark.x() == spot.x() && mark.z() == spot.z()) : place(spot) != null;
    }

    static void standing(GuiGraphicsExtractor graphics, Spot spot, int x, int y, int ink) {
        Float standing = spot.own() || Minecraft.getInstance().player == null ? null : Villages.shown(Minecraft.getInstance().player, spot.x(), spot.z());
        if (standing == null) {
            return;
        }
        int mood = standing > 5 ? 0 : standing > -5 ? 1 : standing > -20 ? 2 : 3;
        TalkView.icon(graphics, Identifier.fromNamespaceAndPath(Epos.MODID, "mood/" + mood), x, y, -1);
        int from = x + TalkView.MARK + 3;
        int middle = from + STANDING_W / 2;
        int top = y + TalkView.MARK / 2 - 1;
        int end = middle + Math.round(Math.clamp(standing / STANDING_MOST, -1, 1) * STANDING_W / 2);
        graphics.fill(from, top, from + STANDING_W, top + 3, 0x60000000 | ink & 0xFFFFFF);
        graphics.fill(Math.min(middle, end), top, Math.max(middle, end), top + 3, standing < 0 ? 0xFFA8392B : 0xFF4F7F3A);
        graphics.fill(middle, top - 1, middle + 1, top + 4, 0xFF000000 | ink);
    }

    static Component title(Spot spot) {
        if (!spot.own()) {
            return title(place(spot));
        }
        String words = words(spot);
        return words.isEmpty() ? Component.translatable("map.epos.mark") : Component.literal(words);
    }

    static String words(Spot spot) {
        if (spot.own()) {
            return mark(spot).text();
        }
        MapMarks.Note note = NOTES.get(spot.key());
        return note == null ? "" : note.text();
    }

    static boolean redrawn(Spot spot) {
        MapMarks.Note note = NOTES.get(spot.key());
        return note != null && note.sign().isPresent();
    }

    static Identifier sign(Spot spot) {
        return sign(place(spot));
    }

    private static Identifier sign(KnownSettlements.Place place) {
        MapMarks.Note note = NOTES.get(new BlockPos(place.x(), 0, place.z()));
        return note == null ? place.sign() : note.sign().orElse(place.sign());
    }

    static Spot at(View view, double mouseX, double mouseY) {
        Spot found = null;
        double nearest = HOVER;
        for (Layer layer : LAYERS) {
            for (KnownSettlements.Place place : layer.places()) {
                double away = shown(view, place) ? away(view, place.x(), place.z(), mouseX, mouseY) : Double.MAX_VALUE;
                if (away <= nearest) {
                    nearest = away;
                    found = new Spot(place.x(), place.z(), false);
                }
            }
        }
        for (MapMarks.Mark mark : marks()) {
            double away = away(view, mark.x(), mark.z(), mouseX, mouseY);
            if (away <= nearest) {
                nearest = away;
                found = new Spot(mark.x(), mark.z(), true);
            }
        }
        return found;
    }

    private static boolean shown(View view, KnownSettlements.Place place) {
        return switch (place.rank()) {
            case KnownSettlements.Place.GREAT -> true;
            case KnownSettlements.Place.LONE -> view.within(FOOTPATHS_FROM);
            default -> view.within(PATHS_FROM);
        } || NOTES.containsKey(new BlockPos(place.x(), 0, place.z()));
    }

    private static double away(View view, int blockX, int blockZ, double mouseX, double mouseY) {
        double x = view.x(blockX);
        double y = view.y(blockZ);
        return view.holds(x, y) ? Math.max(Math.abs(mouseX - x), Math.abs(mouseY - y)) : Double.MAX_VALUE;
    }

    private static Component title(KnownSettlements.Place place) {
        return place.name().orElseGet(() -> Component.translatable(place.id().toLanguageKey("settlement")));
    }

    public static void clear() {
        for (Layer layer : LAYERS) {
            layer.clear();
        }
        MARKS.clear();
        NOTES.clear();
        revision++;
    }

    static void draw(GuiGraphicsExtractor graphics, View view, int ink, int paper) {
        int width = view.right() - view.left();
        int height = view.bottom() - view.top();
        if (width <= 0 || height <= 0) {
            return;
        }
        if (drawn == null || drawn.marks() != ClientSettings.showWaypoints || drawn.hidden() != ClientSettings.showHiddenWaypoints || drawn.ink() != ink || drawn.paper() != paper || drawn.revision() != revision
                || !drawn.view().covers(view, shift(view.originX(), drawn.view().originX()), shift(view.originZ(), drawn.view().originZ()))) {
            drawn = new Sheet(view.spread(), ink, paper, revision, ClientSettings.showWaypoints, ClientSettings.showHiddenWaypoints);
            paint(drawn, width + 2 * SPARE, height + 2 * SPARE);
        }
        int atX = drawn.view().left() + (int) shift(view.originX(), drawn.view().originX());
        int atY = drawn.view().top() + (int) shift(view.originZ(), drawn.view().originZ());
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, atX, atY, 0, 0, width + 2 * SPARE, height + 2 * SPARE,
                width + 2 * SPARE, height + 2 * SPARE);
    }

    private static double shift(double now, double then) {
        double shift = now - then;
        double whole = Math.rint(shift);
        return Math.abs(shift - whole) < 1.0E-6 ? whole : shift;
    }

    private static void paint(Sheet sheet, int width, int height) {
        if (texture == null || texture.getPixels().getWidth() != width || texture.getPixels().getHeight() != height) {
            texture = new DynamicTexture(() -> "Epos map settlements", new NativeImage(width, height, true));
            Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
        }
        NativeImage image = texture.getPixels();
        image.fillRect(0, 0, width, height, 0);
        for (Layer layer : LAYERS) {
            layer.roads().forEach((road, box) -> {
                if (sheet.view().sees(box) && sheet.view().within(road.main() ? HIGHWAYS_FROM : road.foot() ? FOOTPATHS_FROM : PATHS_FROM)) {
                    road(image, sheet.view(), road, sheet.ink());
                }
            });
        }
        for (Layer layer : LAYERS) {
            for (KnownSettlements.Place place : layer.places()) {
                double x = sheet.view().x(place.x());
                double y = sheet.view().y(place.z());
                if (sheet.view().holds(x, y) && shown(sheet.view(), place)) {
                    MapSigns.sign(sign(place)).paint(image, (int) Math.round(x) - sheet.view().left(),
                            (int) Math.round(y) - sheet.view().top(), sheet.ink(), sheet.paper());
                }
            }
        }
        for (MapMarks.Mark mark : marks()) {
            double x = sheet.view().x(mark.x());
            double y = sheet.view().y(mark.z());
            if (sheet.view().holds(x, y)) {
                MapSigns.shape(mark.shape()).paint(image, (int) Math.round(x) - sheet.view().left(),
                        (int) Math.round(y) - sheet.view().top(), sheet.ink(), MapSigns.COLOURS[mark.colour()]);
            }
        }
        texture.upload();
    }

    private static BoundingBox box(KnownSettlements.Road road) {
        int[] line = road.line();
        BoundingBox box = new BoundingBox(new BlockPos(line[0], 0, line[1]));
        for (int i = 2; i + 1 < line.length; i += 2) {
            box = BoundingBox.encapsulating(box, new BoundingBox(new BlockPos(line[i], 0, line[i + 1])));
        }
        return box;
    }

    private static void road(NativeImage image, View view, KnownSettlements.Road road, int ink) {
        int[] line = road.line();
        double walked = 0.0;
        for (int i = 0; i + 3 < line.length; i += 2) {
            double x = view.x(line[i]);
            double y = view.y(line[i + 1]);
            double dx = view.x(line[i + 2]) - x;
            double dy = view.y(line[i + 3]) - y;
            double length = Math.hypot(dx, dy);
            if (view.holds(x, y) || view.holds(x + dx, y + dy)) {
                for (double at = 0.0; at < length; at++) {
                    int atX = (int) Math.round(x + dx * at / length) - view.left();
                    int atY = (int) Math.round(y + dy * at / length) - view.top();
                    if (road.main()) {
                        dot(image, atX, atY, ink);
                        dot(image, atX + (Math.abs(dx) < Math.abs(dy) ? 1 : 0), atY + (Math.abs(dx) < Math.abs(dy) ? 0 : 1), ink);
                    } else if ((walked + at) % (road.foot() ? STEP : DASH + GAP) < (road.foot() ? 1 : DASH)) {
                        dot(image, atX, atY, ink);
                    }
                }
            }
            walked += length;
        }
    }

    private static void dot(NativeImage image, int x, int y, int colour) {
        if (x >= 0 && y >= 0 && x < image.getWidth() && y < image.getHeight()) {
            image.setPixel(x, y, colour);
        }
    }
}
