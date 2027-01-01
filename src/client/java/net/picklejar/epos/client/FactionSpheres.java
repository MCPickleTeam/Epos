package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.Epos;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.FactionLore;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.map.MapPackInfo;

final class FactionSpheres {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Epos.MODID, "dynamic/faction_spheres");
    private static final int STEP = 3;
    private static final int HATCH = 4;
    private static final int FAINTEST = 0x30;
    private static final int DEEPEST = 0xA0;
    private static final int EDGE = 0xF0;

    private static RegistryAccess source;
    private static Identifier land;
    private static Factions factions = new Factions(Map.of());
    private static CompletableFuture<int[]> painting;
    private static Factions chosen = factions;
    private static Set<Identifier> seen = Set.of();
    private static Factions inWork;
    private static Factions painted;

    private FactionSpheres() {
    }

    static Factions factions() {
        var connection = Minecraft.getInstance().getConnection();
        RegistryAccess current = connection == null ? null : connection.registryAccess();
        Identifier map = FullMapScreen.map();
        if (current != source || !Objects.equals(map, land)) {
            source = current;
            land = map;
            factions = current == null ? new Factions(Map.of())
                    : Factions.of(current).within(name -> map == null || MapPackInfo.elsewhere(map, name));
            choose();
            painting = null;
            painted = null;
            Territories.clear();
        }
        return factions;
    }

    static Factions chosen() {
        factions();
        if (!visible().equals(seen)) {
            choose();
        }
        return chosen;
    }

    static Set<Identifier> visible() {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return Set.of();
        }
        boolean all = FullMapScreen.canSurvey() && (player.isCreative() || player.isSpectator());
        return factions.all().entrySet().stream().filter(entry -> all || FactionLore.knowsBorders(player, entry.getValue().lands()))
                .map(Map.Entry::getKey).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    static boolean shows(Identifier id) {
        return !ClientSettings.hiddenSpheres.contains(id.toString());
    }

    static void toggle(Identifier id) {
        if (!ClientSettings.hiddenSpheres.remove(id.toString())) {
            ClientSettings.hiddenSpheres.add(id.toString());
        }
        choose();
        ClientSettings.save();
    }

    static void showOnly(Collection<Identifier> ids) {
        ClientSettings.hiddenSpheres.clear();
        factions().all().keySet().stream().filter(id -> !ids.contains(id)).map(Identifier::toString).forEach(ClientSettings.hiddenSpheres::add);
        choose();
        ClientSettings.save();
    }

    private static void choose() {
        Map<Identifier, Faction> left = new TreeMap<>(factions.all());
        seen = visible();
        left.keySet().removeIf(id -> !shows(id) || !seen.contains(id));
        chosen = new Factions(left);
    }

    static void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int mapWidth, int mapHeight, Executor worker) {
        Factions shown = chosen();
        int columns = Math.ceilDiv(mapWidth, STEP);
        int rows = Math.ceilDiv(mapHeight, STEP);
        if (painting != null && painting.isDone()) {
            show(painting.join(), columns, rows);
            painting = null;
            painted = inWork;
        }
        if (painted != shown && painting == null) {
            inWork = shown;
            painting = CompletableFuture.supplyAsync(() -> paint(shown, columns, rows), worker);
        }
        if (painted != null) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0.0F, 0.0F,
                    (int) Math.round(width * (double) columns * STEP / mapWidth),
                    (int) Math.round(height * (double) rows * STEP / mapHeight), columns, rows, columns, rows);
        }
    }

    private static void show(int[] pixels, int columns, int rows) {
        NativeImage image = new NativeImage(columns, rows, false);
        for (int i = 0; i < pixels.length; i++) {
            image.setPixel(i % columns, i / columns, pixels[i]);
        }
        Minecraft.getInstance().getTextureManager().register(TEXTURE, new DynamicTexture(() -> "Epos faction spheres", image));
    }

    private static int[] paint(Factions factions, int columns, int rows) {
        int[] pixels = new int[columns * rows];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (held(factions, column, row)) {
                    pixels[row * columns + column] = colour(factions.at((column + 0.5) * STEP, (row + 0.5) * STEP), column, row);
                }
            }
        }
        factions.all().values().forEach(faction -> outline(pixels, faction, columns, rows));
        return pixels;
    }

    private static boolean held(Factions factions, int column, int row) {
        for (Faction faction : factions.all().values()) {
            if (reaches(faction, column, row)) {
                return true;
            }
        }
        return false;
    }

    private static int colour(Factions.Sphere sphere, int column, int row) {
        Factions.Hold shown = sphere.disputed() && Math.floorMod(column + row, 2 * HATCH) < HATCH
                ? sphere.rivals().getFirst() : sphere.holds().getFirst();
        int alpha = FAINTEST + (int) ((DEEPEST - FAINTEST) * Math.min(1, shown.influence()));
        return alpha << 24 | shown.faction().color() & 0xFFFFFF;
    }

    private static void outline(int[] pixels, Faction faction, int columns, int rows) {
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (reaches(faction, column, row) && !(reaches(faction, column - 1, row) && reaches(faction, column + 1, row)
                        && reaches(faction, column, row - 1) && reaches(faction, column, row + 1))) {
                    pixels[row * columns + column] = EDGE << 24 | faction.color() & 0xFFFFFF;
                }
            }
        }
    }

    private static boolean reaches(Faction faction, int column, int row) {
        for (Faction.Seat seat : faction.seats()) {
            if (Math.hypot((column + 0.5) * STEP - seat.x(), (row + 0.5) * STEP - seat.z()) < seat.radius()) {
                return true;
            }
        }
        return false;
    }
}
