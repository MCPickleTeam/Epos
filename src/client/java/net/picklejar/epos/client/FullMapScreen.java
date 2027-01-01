package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.Epos;
import net.picklejar.epos.EposClient;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.common.map.MapDescriptor;
import net.picklejar.epos.common.map.MapProjection;
import net.picklejar.epos.common.map.RiverNetwork;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.map.MapDescriptorLoader;
import net.picklejar.epos.map.MapExploration;
import net.picklejar.epos.map.MapMarks;
import net.picklejar.epos.worldgen.MapDrivenBiomeSource;
import net.picklejar.epos.network.MapMarkC2S;
import net.picklejar.epos.network.MapTeleportC2S;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public class FullMapScreen extends Screen {
    private static final Identifier MAP_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            Epos.MODID, "dynamic/world_map");
    private static final Identifier TABLE_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            Epos.MODID, "textures/gui/map/table.png");
    private static final Identifier ICONS_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            Epos.MODID, "textures/gui/map/icons.png");
    private static final Identifier COMPASS_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            Epos.MODID, "textures/gui/map/compass.png");
    private static final Identifier MARKERS_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            Epos.MODID, "textures/gui/map/markers.png");

    private static boolean mapLoadAttempted;
    private static MapProjection projection;
    private static MapDescriptor descriptor;
    private static int size = 1;
    private static ResourceKey<Level> land;
    private static Identifier map = MapDrivenBiomeSource.TERRAL;
    private static int mapWidth;
    private static int mapHeight;
    private static String loadError;
    private static short[] pixelPack;
    private static String[] packNames = new String[0];
    private static int[] packCentreX = new int[0];
    private static int[] packCentreZ = new int[0];
    private static final double PACK_LABEL_MIN_ZOOM = 1.0;
    private static int[] mapPixels;
    private static DynamicTexture mapTexture;
    private static int paintedFogVersion = Integer.MIN_VALUE;
    private static long lastFogPaint;
    private static final int NO_FOG = Integer.MIN_VALUE + 1;
    private static final long FOG_REPAINT_INTERVAL_MS = 2000;

    private static final double BASE_SCALE_OF_WHOLE_MAP = 3.0;
    private static final double MIN_ZOOM = 1.0;
    private static final double SPHERE_ZOOM = 2.5;
    private static final double MAX_ZOOM = 20.0;
    private static final int MAP_WIDGET_SIZE = 10;
    private static final int CONTROL_STEP = 13;
    private static final int COMPASS_SIZE = 32;
    private static final int TABLE_TILE = 64;
    private static final int MARKER_SIZE = 12;
    private static final int MARKER_PLAYER = 0;
    private static final float PLAYER_HEAD_LIFT = 2.5F;
    private static final int MARGIN_SIDE = 26;
    private static final int MARGIN_TOP = 22;
    private static final int MARGIN_BOTTOM = 28;
    private static final int SHEET_INSET = 8;

    private final Screen parent;
    private final List<MapControl> controls = new ArrayList<>();
    private int sheetLeft;
    private int sheetTop;
    private int sheetRight;
    private int sheetBottom;
    private int viewportX;
    private int viewportY;
    private int viewportWidth;
    private int viewportHeight;
    private int mapX;
    private int mapY;
    private int drawnMapWidth;
    private int drawnMapHeight;
    private double zoom = 1.0;
    private double panX;
    private double panY;
    private boolean dragging;
    private boolean dragMoved;
    private double dragStartX;
    private double dragStartY;
    private boolean initialViewConfigured;
    private boolean compactView;
    private Faction.Seat focus;
    private SphereMenu sphereMenu;
    private MapMenu menu;
    private int lastMouseX;
    private int lastMouseY;

    private enum MapAction {
        ADD_MARK, TOGGLE_PLAYER, TOGGLE_WAYPOINTS, TOGGLE_HIDDEN_WAYPOINTS,
        TOGGLE_LABELS, TOGGLE_SEPIA, TOGGLE_FULLSCREEN, ZOOM_IN, ZOOM_OUT, FIT,
        CENTER_PLAYER, CLOSE, CYCLE_FOG_THEME, TOGGLE_SPHERES
    }

    private record MapControl(MapAction action, int column, int row, int icon, String tooltipKey) {}

    public FullMapScreen(Screen parent) {
        super(Component.translatable("map.epos.title"));
        this.parent = parent;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(net.picklejar.epos.network.OpenedC2S.MAP);
    }

    static FullMapScreen on(Screen parent, Faction.Seat seat) {
        FullMapScreen screen = new FullMapScreen(parent);
        screen.focus = seat;
        return screen;
    }

    @Override
    protected void init() {
        ClientSettings.load();
        MapSigns.forget();
        loadMap(minecraft);
        calculateMapBounds();
        sphereMenu = new SphereMenu();
        controls.clear();
        controls.add(new MapControl(MapAction.ZOOM_IN, -1, 0, 0, "map.epos.zoom_in"));
        controls.add(new MapControl(MapAction.ZOOM_OUT, -1, 1, 1, "map.epos.zoom_out"));
        controls.add(new MapControl(MapAction.FIT, -1, 2, 2, "map.epos.fit"));
        controls.add(new MapControl(MapAction.CENTER_PLAYER, -1, 3, 3, "map.epos.center_player"));
        controls.add(new MapControl(MapAction.TOGGLE_FULLSCREEN, -1, 4, 5, "map.epos.fullscreen"));
        controls.add(new MapControl(MapAction.TOGGLE_SEPIA, -1, 5, 6, "map.epos.sepia"));
        controls.add(new MapControl(MapAction.CYCLE_FOG_THEME, -1, 6, 16, "map.epos.fog_theme"));
        controls.add(new MapControl(MapAction.CLOSE, -1, 7, 4, "map.epos.back"));
        controls.add(new MapControl(MapAction.TOGGLE_LABELS, 1, 0, 7, "map.epos.toggle_labels"));
        controls.add(new MapControl(MapAction.TOGGLE_WAYPOINTS, 1, 1, 8, "map.epos.toggle_waypoints"));
        controls.add(new MapControl(MapAction.TOGGLE_PLAYER, 1, 2, 9, "map.epos.toggle_player"));
        controls.add(new MapControl(MapAction.TOGGLE_HIDDEN_WAYPOINTS, 1, 3, 10, "map.epos.toggle_hidden_waypoints"));
        controls.add(new MapControl(MapAction.ADD_MARK, 1, 4, 11, "map.epos.add_mark"));
        if (seesSpheres()) {
            controls.add(new MapControl(MapAction.TOGGLE_SPHERES, 1, 5, 17, "map.epos.toggle_spheres"));
        }

        if (!initialViewConfigured && projection != null) {
            zoom = MIN_ZOOM;
            panX = 0;
            panY = 0;
            updateMapDimensions();
            updateMapPosition();
            if (focus == null) {
                centerOnPlayerAtCurrentZoom();
            } else {
                zoom = SPHERE_ZOOM;
                centreOn(focus.x(), focus.z());
            }
            initialViewConfigured = true;
        }
    }

    private record Loaded(NativeImage image, MapDescriptor descriptor) {
    }

    private static final java.util.concurrent.ExecutorService WORKER = java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Epos map");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private static java.util.concurrent.CompletableFuture<Loaded> loading;
    private static java.util.concurrent.CompletableFuture<Integer> painting;

    public static void preload(Minecraft minecraft) {
        if (loading == null && !mapLoadAttempted) {
            Identifier wanted = map;
            loading = java.util.concurrent.CompletableFuture.supplyAsync(() -> read(minecraft, wanted), WORKER);
        }
    }

    private static void loadMap(Minecraft minecraft) {
        if (mapLoadAttempted || !mapped()) {
            return;
        }
        preload(minecraft);
        Loaded loaded = loading.join();
        mapLoadAttempted = true;
        loading = null;
        if (loaded == null) {
            return;
        }
        mapPixels = loaded.image().getPixels();
        mapTexture = new DynamicTexture(() -> "Epos world map", loaded.image());
        minecraft.getTextureManager().register(MAP_TEXTURE_ID, mapTexture);
        mapWidth = loaded.image().getWidth();
        mapHeight = loaded.image().getHeight();
        descriptor = loaded.descriptor();
        project();
        refreshFog();
    }

    static Territories.Chart chart() {
        loadMap(Minecraft.getInstance());
        return pixelPack == null || mapPixels == null ? null
                : new Territories.Chart(mapPixels, pixelPack, packNames, mapWidth, mapHeight);
    }

    static void show(ResourceKey<Level> where, Identifier shown, int times) {
        boolean before = mapped();
        land = where;
        size = times;
        if (!map.equals(shown) || mapped() != before) {
            map = shown;
            forget();
            if (mapped()) {
                preload(Minecraft.getInstance());
            }
        }
        if (descriptor != null) {
            project();
        }
    }

    static boolean mapped() {
        return !MapExploration.NOWHERE.equals(land);
    }

    static Identifier map() {
        return mapped() ? map : null;
    }

    private static void forget() {
        if (painting != null) {
            painting.join();
            painting = null;
        }
        loading = null;
        mapLoadAttempted = false;
        loadError = null;
        descriptor = null;
        projection = null;
        mapPixels = null;
        pixelPack = null;
        paintedFogVersion = Integer.MIN_VALUE;
        Territories.clear();
    }

    private static void project() {
        MapDescriptor sized = descriptor.enlarged(size);
        projection = new MapProjection(sized.blocksPerPixel(), sized.originX(), sized.originZ(), mapWidth, mapHeight);
    }

    private static Loaded read(Minecraft minecraft, Identifier id) {
        try {
            MapDescriptor config = MapDescriptorLoader.load(minecraft.getResourceManager(), id);
            Identifier mapId = Identifier.tryParse(config.map());
            if (mapId == null) {
                throw new IOException("Invalid map identifier: " + config.map());
            }

            InputStream mapInput;
            var resource = minecraft.getResourceManager().getResource(mapId);
            if (resource.isPresent()) {
                mapInput = resource.get().open();
            } else {
                String classpathPath = "/data/" + mapId.getNamespace() + "/" + mapId.getPath();
                mapInput = FullMapScreen.class.getResourceAsStream(classpathPath);
                if (mapInput == null) {
                    throw new IOException("Map resource not found: " + mapId);
                }
            }

            NativeImage image;
            try (InputStream input = mapInput) {
                image = NativeImage.read(input);
            }

            int loadedMapWidth = image.getWidth();
            int loadedMapHeight = image.getHeight();
            readPackNames(minecraft, id, config, image, loadedMapWidth, loadedMapHeight);
            return new Loaded(image, config);
        } catch (IOException | RuntimeException exception) {
            loadError = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            Epos.LOGGER.warn("[Epos map] The map could not be read: " + loadError);
            return null;
        }
    }

    private static void readPackNames(Minecraft minecraft, Identifier id, MapDescriptor config, NativeImage image, int width, int height) {
        try {
            var resource = minecraft.getResourceManager().getResource(
                    id.withSuffix(".json"));
            if (resource.isEmpty()) {
                return;
            }
            JsonObject names;
            try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                names = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("color_names");
            }
            if (names == null) {
                return;
            }
            Map<Integer, Integer> indexByColor = new HashMap<>();
            List<String> list = new ArrayList<>();
            for (var entry : names.entrySet()) {
                indexByColor.put(Integer.parseInt(entry.getKey().substring(1), 16), list.size());
                list.add(entry.getValue().getAsString());
            }
            int[] land = config.rivers().map(rivers -> RiverNetwork.fill(image.getPixels(), width, height, rivers::drawn))
                    .orElseGet(image::getPixels);
            short[] packs = new short[width * height];
            long[] sumX = new long[list.size()];
            long[] sumZ = new long[list.size()];
            long[] count = new long[list.size()];
            int lastArgb = 0;
            int lastPack = -1;
            boolean any = false;
            for (int z = 0; z < height; z++) {
                for (int x = 0; x < width; x++) {
                    int argb = land[z * width + x];
                    int pack;
                    if (any && argb == lastArgb) {
                        pack = lastPack;
                    } else {
                        Integer index = indexByColor.get(argb & 0xFFFFFF);
                        if (index == null) {
                            int abgr = (argb & 0xFF00FF00) | ((argb & 0xFF) << 16) | ((argb >> 16) & 0xFF);
                            index = indexByColor.get(abgr & 0xFFFFFF);
                        }
                        pack = index == null ? -1 : index;
                        lastArgb = argb;
                        lastPack = pack;
                        any = true;
                    }
                    packs[z * width + x] = (short) pack;
                    if (pack >= 0) {
                        sumX[pack] += x;
                        sumZ[pack] += z;
                        count[pack]++;
                    }
                }
            }
            int[] centreX = new int[list.size()];
            int[] centreZ = new int[list.size()];
            for (int i = 0; i < list.size(); i++) {
                centreX[i] = count[i] == 0 ? -1 : (int) (sumX[i] / count[i]);
                centreZ[i] = count[i] == 0 ? -1 : (int) (sumZ[i] / count[i]);
            }
            pixelPack = packs;
            packNames = list.toArray(new String[0]);
            packCentreX = centreX;
            packCentreZ = centreZ;
        } catch (IOException | RuntimeException exception) {
            pixelPack = null;
        }
    }

    private static String packNameAt(int pixelX, int pixelZ) {
        if (pixelPack == null || pixelX < 0 || pixelZ < 0 || pixelX >= mapWidth || pixelZ >= mapHeight) {
            return null;
        }
        int pack = pixelPack[pixelZ * mapWidth + pixelX];
        return pack < 0 || !CloudyClouds.packSeen(pack) ? null : packNames[pack];
    }

    private static boolean fogReady() {
        return paintedFogVersion != Integer.MIN_VALUE;
    }

    private static void refreshFog() {
        if (mapTexture == null || mapPixels == null) {
            return;
        }
        if (painting != null) {
            if (!painting.isDone()) {
                return;
            }
            paintedFogVersion = painting.join();
            painting = null;
            mapTexture.upload();
        }
        boolean fog = CloudyClouds.active();
        int version = fog ? CloudyClouds.version() : NO_FOG;
        long now = System.currentTimeMillis();
        if (version == paintedFogVersion || fog && paintedFogVersion != NO_FOG && fogReady()
                && now - lastFogPaint < FOG_REPAINT_INTERVAL_MS) {
            return;
        }
        lastFogPaint = now;
        NativeImage image = mapTexture.getPixels();
        int[] source = mapPixels;
        int width = mapWidth;
        int height = mapHeight;
        if (!fog) {
            painting = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                copy(image, source, width, height);
                return NO_FOG;
            }, WORKER);
            return;
        }
        CloudyClouds.Painter painter = CloudyClouds.painter();
        short[] packs = pixelPack;
        String[] names = packNames;
        painting = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            int[] fogged = new int[source.length];
            painter.paint(source, fogged, packs, names, width, height);
            copy(image, fogged, width, height);
            return version;
        }, WORKER);
    }

    private static void copy(NativeImage image, int[] pixels, int width, int height) {
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                image.setPixel(x, z, pixels[z * width + x]);
            }
        }
    }

    private void calculateMapBounds() {
        int insetX = compactView ? Math.max(SHEET_INSET, width / 8) : SHEET_INSET;
        int insetY = compactView ? Math.max(SHEET_INSET, height / 10) : SHEET_INSET;
        sheetLeft = insetX;
        sheetTop = insetY;
        sheetRight = width - insetX;
        sheetBottom = height - insetY;
        viewportX = sheetLeft + MARGIN_SIDE;
        viewportY = sheetTop + MARGIN_TOP;
        viewportWidth = Math.max(1, sheetRight - MARGIN_SIDE - viewportX);
        viewportHeight = Math.max(1, sheetBottom - MARGIN_BOTTOM - viewportY);
        if (projection == null) {
            return;
        }
        updateMapDimensions();
        clampPan();
        updateMapPosition();
    }

    private void updateMapDimensions() {
        double whole = Math.min(viewportWidth / (double) mapWidth, viewportHeight / (double) mapHeight);
        double cover = Math.max(viewportWidth / (double) mapWidth, viewportHeight / (double) mapHeight);
        double fitScale = Math.max(whole * BASE_SCALE_OF_WHOLE_MAP, cover);
        double scale = fitScale * zoom;
        drawnMapWidth = Math.max(1, (int) Math.round(mapWidth * scale));
        drawnMapHeight = Math.max(1, (int) Math.round(mapHeight * scale));
    }

    private void updateMapPosition() {
        mapX = viewportX + (viewportWidth - drawnMapWidth) / 2 + (int) Math.round(panX);
        mapY = viewportY + (viewportHeight - drawnMapHeight) / 2 + (int) Math.round(panY);
    }

    private void clampPan() {
        int centeredX = viewportX + (viewportWidth - drawnMapWidth) / 2;
        int centeredY = viewportY + (viewportHeight - drawnMapHeight) / 2;
        if (drawnMapWidth <= viewportWidth) {
            panX = 0;
        } else {
            panX = Math.clamp(panX, viewportX + viewportWidth - centeredX - drawnMapWidth,
                    viewportX - centeredX);
        }
        if (drawnMapHeight <= viewportHeight) {
            panY = 0;
        } else {
            panY = Math.clamp(panY, viewportY + viewportHeight - centeredY - drawnMapHeight,
                    viewportY - centeredY);
        }
    }

    private void zoomAt(double mouseX, double mouseY, double factor) {
        if (projection == null) {
            return;
        }

        double mapPixelX = (mouseX - mapX) / (drawnMapWidth / (double) mapWidth);
        double mapPixelY = (mouseY - mapY) / (drawnMapHeight / (double) mapHeight);
        zoom = Math.clamp(zoom * factor, MIN_ZOOM, MAX_ZOOM);
        updateMapDimensions();
        int centeredX = viewportX + (viewportWidth - drawnMapWidth) / 2;
        int centeredY = viewportY + (viewportHeight - drawnMapHeight) / 2;
        panX = mouseX - centeredX - mapPixelX * (drawnMapWidth / (double) mapWidth);
        panY = mouseY - centeredY - mapPixelY * (drawnMapHeight / (double) mapHeight);
        clampPan();
        updateMapPosition();
    }

    private void centerOnPlayer() {
        var player = Minecraft.getInstance().player;
        if (player == null || projection == null) {
            return;
        }

        zoom = Math.max(zoom, 1.5);
        centerOnPlayerAtCurrentZoom();
    }

    private void fitMap() {
        zoom = MIN_ZOOM;
        panX = 0;
        panY = 0;
        updateMapDimensions();
        clampPan();
        updateMapPosition();
    }

    private void centerOnPlayerAtCurrentZoom() {
        var player = Minecraft.getInstance().player;
        if (player == null || projection == null) {
            return;
        }

        centreOn((player.getX() - projection.getOriginX()) / projection.getScale(),
                (player.getZ() - projection.getOriginZ()) / projection.getScale());
    }

    private void centreOn(double pixelX, double pixelZ) {
        calculateMapBounds();
        int centeredX = viewportX + (viewportWidth - drawnMapWidth) / 2;
        int centeredY = viewportY + (viewportHeight - drawnMapHeight) / 2;
        panX = viewportX + viewportWidth / 2.0 - centeredX
                - pixelX * (drawnMapWidth / (double) mapWidth);
        panY = viewportY + viewportHeight / 2.0 - centeredY
                - pixelZ * (drawnMapHeight / (double) mapHeight);
        clampPan();
        updateMapPosition();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        CloudyClouds.Theme style = CloudyClouds.theme();
        int ink = 0xFF000000 | style.ink;
        int accent = 0xFF000000 | style.accent;

        drawTable(graphics);
        drawSheet(graphics, style);

        if (projection == null) {
            graphics.centeredText(font, Component.translatable(mapped() ? "map.epos.load_error" : "commands.epos.debug.no_world").getString(),
                    width / 2, height / 2 - 10, accent);
            if (loadError != null) {
                graphics.centeredText(font, loadError, width / 2, height / 2 + 4, ink);
            }
            drawControls(graphics, mouseX, mouseY, style);
            return;
        }

        graphics.fill(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight,
                0xFF000000 | style.paper);
        graphics.enableScissor(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight);
        refreshFog();
        if (fogReady()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_TEXTURE_ID, mapX, mapY,
                    0.0F, 0.0F, drawnMapWidth, drawnMapHeight, mapWidth, mapHeight, mapWidth, mapHeight);
        }
        if (CloudyClouds.active() && fogReady()) {
            CloudyClouds.drawClouds(graphics, mapX, mapY, drawnMapWidth / (double) mapWidth,
                    viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight);
        }

        boolean spheres = spheresOn();
        if (spheres) {
            FactionSpheres.draw(graphics, mapX, mapY, drawnMapWidth, drawnMapHeight, mapWidth, mapHeight, WORKER);
        }
        MapPlaces.View view = view();
        MapPlaces.draw(graphics, view, ink, 0xFF000000 | style.paper);
        boolean overMenu = menu != null && menu.holds(mouseX, mouseY) || spheres && sphereMenu.holds(mouseX, mouseY);
        MapPlaces.Spot hovered = overMenu ? null : MapPlaces.at(view, mouseX, mouseY);

        if (ClientSettings.showLabels && !spheres && zoom >= PACK_LABEL_MIN_ZOOM && pixelPack != null) {
            for (int pack = 0; pack < packNames.length; pack++) {
                if (packCentreX[pack] < 0 || !CloudyClouds.packSeen(pack)) {
                    continue;
                }
                int labelX = mapX + (int) Math.round((packCentreX[pack] + 0.5) * drawnMapWidth / mapWidth);
                int labelY = mapY + (int) Math.round((packCentreZ[pack] + 0.5) * drawnMapHeight / mapHeight);
                if (labelX < viewportX - 100 || labelX > viewportX + viewportWidth + 100
                        || labelY < viewportY - 10 || labelY > viewportY + viewportHeight + 10) {
                    continue;
                }
                String name = packNames[pack];
                inkText(graphics, name, labelX - font.width(name) / 2, labelY - 4, ink, style);
            }
        }

        var player = Minecraft.getInstance().player;
        if (player != null) {
            double pixelX = (player.getX() - projection.getOriginX()) / projection.getScale();
            double pixelZ = (player.getZ() - projection.getOriginZ()) / projection.getScale();
            boolean playerOnMap = pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight;
            if (playerOnMap && ClientSettings.showPlayerMarker) {
                int markerX = mapX + (int) Math.round((pixelX + 0.5) * drawnMapWidth / mapWidth);
                int markerY = mapY + (int) Math.round((pixelZ + 0.5) * drawnMapHeight / mapHeight);
                graphics.pose().pushMatrix();
                graphics.pose().translate(markerX, markerY);
                graphics.pose().rotate((float) Math.toRadians(player.getYRot()));
                graphics.pose().translate(0, PLAYER_HEAD_LIFT);
                drawMarker(graphics, MARKER_PLAYER, 0, 0, ink, accent);
                graphics.pose().popMatrix();
            }
        }

        if (ClientSettings.showLabels) {
            for (MapMarks.Mark mark : MapPlaces.marks()) {
                double x = view.x(mark.x());
                double y = view.y(mark.z());
                if (view.holds(x, y)) {
                    inkText(graphics, mark.text(), (int) Math.round(x) + 8, (int) Math.round(y) - 4, ink, style);
                }
            }
        }
        if (spheres) {
            for (Faction faction : FactionSpheres.chosen().all().values()) {
                for (Faction.Seat seat : faction.seats()) {
                    PaperUi.diamond(graphics, mapX + (int) Math.round(seat.x() * drawnMapWidth / mapWidth),
                            mapY + (int) Math.round(seat.z() * drawnMapHeight / mapHeight), 0xFF000000 | faction.color());
                }
                faction.seats().stream().findFirst().ifPresent(seat -> inkText(graphics, faction.name().getString(),
                        mapX + (int) Math.round(seat.x() * drawnMapWidth / mapWidth) + 6,
                        mapY + (int) Math.round(seat.z() * drawnMapHeight / mapHeight) + 6, ink, style));
            }
        }
        if (hovered != null && (menu == null || !hovered.equals(menu.spot()))) {
            inkText(graphics, MapPlaces.title(hovered).getString(), mouseX + 8, mouseY - 9, accent, style);
            MapPlaces.standing(graphics, hovered, mouseX + 7, mouseY - 23, ink);
        }

        if (ClientSettings.sepiaMap) {
            graphics.fill(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight,
                    0x35A87945);
        }
        int compassX = viewportX + viewportWidth - COMPASS_SIZE - 6;
        int compassY = viewportY + viewportHeight - COMPASS_SIZE - 6;
        graphics.blit(RenderPipelines.GUI_TEXTURED, COMPASS_TEXTURE_ID, compassX, compassY, 0, 0,
                COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, 64, 32, ink);
        graphics.blit(RenderPipelines.GUI_TEXTURED, COMPASS_TEXTURE_ID, compassX, compassY, COMPASS_SIZE, 0,
                COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, 64, 32, accent);
        graphics.disableScissor();

        drawMapRule(graphics, style);
        drawTitle(graphics, style);

        MapCursor cursor = overMenu ? null : cursorAt(mouseX, mouseY);
        int footerY = viewportY + viewportHeight + 8;
        if (player != null) {
            double pixelX = (player.getX() - projection.getOriginX()) / projection.getScale();
            double pixelZ = (player.getZ() - projection.getOriginZ()) / projection.getScale();
            String position = Component.translatable("map.epos.position", player.getBlockX(), player.getBlockZ()).getString();
            String pixel = pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight
                    ? Component.translatable("map.epos.position_pixel", (int) pixelX, (int) pixelZ).getString()
                    : Component.translatable("map.epos.outside").getString();
            graphics.text(font, position + "  " + pixel, viewportX, footerY, ink, false);
        }
        String zoomText = Component.translatable("map.epos.zoom", Math.round(zoom * 100)).getString();
        graphics.text(font, zoomText, viewportX + viewportWidth - font.width(zoomText), footerY, ink, false);
        String note = Component.translatable("map.epos.instructions").getString();
        graphics.text(font, note, width / 2 - font.width(note) / 2, footerY + 10,
                fade(ink, 0xA0), false);

        if (cursor != null) {
            String coordinates = Component.translatable("map.epos.coordinates", cursor.pixelX(), cursor.pixelZ(),
                    cursor.worldX(), cursor.worldZ()).getString();
            String teleport = canTeleport() ? Component.translatable("map.epos.teleport",
                    KeyNames.of(EposClient.MAP_TELEPORT_KEY)).getString() : null;
            String words = hovered == null || hovered.own() ? "" : MapPlaces.words(hovered);
            String pack = words.isEmpty() ? packNameAt(cursor.pixelX(), cursor.pixelZ()) : words;
            List<Line> lines = new ArrayList<>();
            if (pack != null) {
                lines.add(new Line(pack, accent));
            }
            if (spheres) {
                Factions.Sphere sphere = FactionSpheres.chosen().at(cursor.pixelX() + 0.5, cursor.pixelZ() + 0.5);
                sphere.holds().forEach(hold -> lines.add(new Line(hold.words().getString(), ink)));
                if (sphere.disputed()) {
                    lines.add(new Line(Component.translatable("factions.epos.disputed").getString(), accent));
                }
            }
            lines.add(new Line(coordinates, ink));
            if (teleport != null) {
                lines.add(new Line(teleport, accent));
            }
            int textWidth = lines.stream().mapToInt(line -> font.width(line.text())).max().orElse(0);
            int textHeight = lines.size() * 11 - 1;
            int tooltipX = Math.clamp(mouseX + 12, viewportX + 6,
                    Math.max(viewportX + 6, viewportX + viewportWidth - textWidth - 12));
            int tooltipY = Math.clamp(mouseY + 12, viewportY + 6,
                    Math.max(viewportY + 6, viewportY + viewportHeight - textHeight - 10));
            drawNote(graphics, tooltipX - 4, tooltipY - 3, tooltipX + textWidth + 4, tooltipY + textHeight + 1, style);
            for (int i = 0; i < lines.size(); i++) {
                graphics.text(font, lines.get(i).text(), tooltipX, tooltipY + i * 11, lines.get(i).colour(), false);
            }
        }
        if (spheres) {
            sphereMenu.draw(graphics, font, style, viewportX + viewportWidth, viewportY, viewportY + viewportHeight - COMPASS_SIZE - 6,
                    mouseX, mouseY);
        }
        drawControls(graphics, mouseX, mouseY, style);
        drawMenu(graphics, view, style, mouseX, mouseY);
    }

    private record Line(String text, int colour) {
    }

    private void drawMenu(GuiGraphicsExtractor graphics, MapPlaces.View view, CloudyClouds.Theme style, int mouseX, int mouseY) {
        if (menu == null) {
            return;
        }
        double x = view.x(menu.spot().x());
        double y = view.y(menu.spot().z());
        if (menu.there() && view.holds(x, y)) {
            menu.draw(graphics, font, style, (int) Math.round(x), (int) Math.round(y), viewportX + 4, viewportY + 4,
                    viewportX + viewportWidth - 4, viewportY + viewportHeight - 4, mouseX, mouseY);
        } else {
            menu.away();
        }
    }

    private MapPlaces.View view() {
        double pixelWidth = drawnMapWidth / (double) mapWidth;
        double pixelHeight = drawnMapHeight / (double) mapHeight;
        return new MapPlaces.View(
                mapX + (0.5 - projection.getOriginX() / (double) projection.getScale()) * pixelWidth,
                mapY + (0.5 - projection.getOriginZ() / (double) projection.getScale()) * pixelHeight,
                pixelWidth / projection.getScale(), pixelHeight / projection.getScale(),
                viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight);
    }

    private void drawTable(GuiGraphicsExtractor graphics) {
        for (int y = 0; y < height; y += TABLE_TILE) {
            for (int x = 0; x < width; x += TABLE_TILE) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, TABLE_TEXTURE_ID, x, y, 0, 0,
                        TABLE_TILE, TABLE_TILE, TABLE_TILE, TABLE_TILE);
            }
        }
    }

    private void drawSheet(GuiGraphicsExtractor graphics, CloudyClouds.Theme style) {
        PaperUi.sheet(graphics, "map", sheetLeft, sheetTop, sheetRight, sheetBottom);
    }

    private void drawMapRule(GuiGraphicsExtractor graphics, CloudyClouds.Theme style) {
        int ink = 0xFF000000 | style.ink;
        int left = viewportX - 2;
        int top = viewportY - 2;
        int right = viewportX + viewportWidth + 1;
        int bottom = viewportY + viewportHeight + 1;
        graphics.outline(left, top, right - left + 1, bottom - top + 1, ink);
        graphics.outline(left - 2, top - 2, right - left + 5, bottom - top + 5, fade(ink, 0x80));
        int[][] corners = {{left - 1, top - 1}, {right + 1, top - 1}, {left - 1, bottom + 1}, {right + 1, bottom + 1}};
        for (int[] corner : corners) {
            for (int d = -3; d <= 3; d++) {
                int half = 3 - Math.abs(d);
                graphics.fill(corner[0] - half, corner[1] + d, corner[0] + half + 1, corner[1] + d + 1, ink);
            }
        }
    }

    private void drawTitle(GuiGraphicsExtractor graphics, CloudyClouds.Theme style) {
        String text = title.getString();
        int textWidth = font.width(text);
        int y = viewportY - 15;
        int ruleY = y + 4;
        int ink = 0xFF000000 | style.ink;
        graphics.text(font, text, width / 2 - textWidth / 2, y, 0xFF000000 | style.accent, false);
        graphics.fill(viewportX + 12, ruleY, width / 2 - textWidth / 2 - 8, ruleY + 1, ink);
        graphics.fill(width / 2 + textWidth / 2 + 8, ruleY, viewportX + viewportWidth - 12, ruleY + 1, ink);
    }

    static void drawNote(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom,
                                 CloudyClouds.Theme style) {
        graphics.fill(left + 2, top + 2, right + 2, bottom + 2, 0x50000000);
        graphics.fill(left, top, right, bottom, 0xFF000000 | lighten(style.paper, 0.35));
        graphics.outline(left, top, right - left, bottom - top, 0xFF000000 | style.ink);
    }

    private void inkText(GuiGraphicsExtractor graphics, String text, int x, int y, int colour, CloudyClouds.Theme style) {
        int halo = 0xFF000000 | lighten(style.paper, 0.2);
        graphics.text(font, text, x - 1, y, halo, false);
        graphics.text(font, text, x + 1, y, halo, false);
        graphics.text(font, text, x, y - 1, halo, false);
        graphics.text(font, text, x, y + 1, halo, false);
        graphics.text(font, text, x, y, colour, false);
    }

    private static void drawMarker(GuiGraphicsExtractor graphics, int marker, int x, int y, int outline, int fill) {
        int u = marker * MARKER_SIZE * 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, MARKERS_TEXTURE_ID, x - MARKER_SIZE / 2, y - MARKER_SIZE / 2,
                u + MARKER_SIZE, 0, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, 72, MARKER_SIZE, fill);
        graphics.blit(RenderPipelines.GUI_TEXTURED, MARKERS_TEXTURE_ID, x - MARKER_SIZE / 2, y - MARKER_SIZE / 2,
                u, 0, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, 72, MARKER_SIZE, outline);
    }

    private static int fade(int argb, int alpha) {
        return (alpha << 24) | (argb & 0xFFFFFF);
    }

    private static int lighten(int rgb, double t) {
        int r = (int) (((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) * t);
        int g = (int) (((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) * t);
        int b = (int) ((rgb & 0xFF) + (255 - (rgb & 0xFF)) * t);
        return (r << 16) | (g << 8) | b;
    }

    private void drawControls(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CloudyClouds.Theme style) {
        int ink = 0xFF000000 | style.ink;
        MapControl hoveredControl = null;
        for (MapControl control : controls) {
            int x = controlX(control);
            int y = controlY(control);
            boolean hovered = isMouseOver(control, mouseX, mouseY);
            boolean enabled = isControlEnabled(control);
            int colour = !enabled ? fade(ink, 0x45)
                    : hovered ? 0xFF000000 | style.accent
                    : controlOff(control) ? fade(ink, 0x70) : ink;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS_TEXTURE_ID, x, y, control.icon() * MAP_WIDGET_SIZE, 0,
                    MAP_WIDGET_SIZE, MAP_WIDGET_SIZE, MAP_WIDGET_SIZE, MAP_WIDGET_SIZE, 256, 16, colour);
            if (hovered) {
                hoveredControl = control;
            }
        }
        if (hoveredControl != null) {
            String tooltip = Component.translatable(hoveredControl.tooltipKey()).getString();
            int x = controlX(hoveredControl);
            int tooltipX = hoveredControl.column() < 0 ? x + MAP_WIDGET_SIZE + 8 : x - font.width(tooltip) - 8;
            tooltipX = Math.clamp(tooltipX, 4, Math.max(4, width - font.width(tooltip) - 8));
            int tooltipY = Math.clamp(controlY(hoveredControl) + 1, 4, Math.max(4, height - 18));
            drawNote(graphics, tooltipX - 4, tooltipY - 3, tooltipX + font.width(tooltip) + 4, tooltipY + 11, style);
            graphics.text(font, tooltip, tooltipX, tooltipY, ink, false);
        }
    }

    private int controlX(MapControl control) {
        return control.column() < 0
                ? viewportX - MARGIN_SIDE / 2 - MAP_WIDGET_SIZE / 2 - 2
                : viewportX + viewportWidth + MARGIN_SIDE / 2 - MAP_WIDGET_SIZE / 2 + 2;
    }

    private int controlY(MapControl control) {
        return viewportY + 2 + control.row() * CONTROL_STEP;
    }

    private boolean isMouseOver(MapControl control, double mouseX, double mouseY) {
        int x = controlX(control);
        int y = controlY(control);
        return mouseX >= x - 1 && mouseX < x + MAP_WIDGET_SIZE + 1
                && mouseY >= y - 1 && mouseY < y + MAP_WIDGET_SIZE + 1;
    }

    private boolean isControlEnabled(MapControl control) {
        if (control.action() == MapAction.CLOSE) {
            return true;
        }
        if (projection == null) {
            return false;
        }
        return switch (control.action()) {
            case CENTER_PLAYER, TOGGLE_PLAYER -> Minecraft.getInstance().player != null;
            case ZOOM_IN -> zoom < MAX_ZOOM;
            case ZOOM_OUT -> zoom > MIN_ZOOM;
            case ADD_MARK -> onTheMap();
            default -> true;
        };
    }

    private static boolean onTheMap() {
        var player = Minecraft.getInstance().player;
        return player != null && player.level().dimension().equals(land);
    }

    private boolean controlOff(MapControl control) {
        return switch (control.action()) {
            case TOGGLE_PLAYER -> !ClientSettings.showPlayerMarker;
            case TOGGLE_WAYPOINTS -> !ClientSettings.showWaypoints;
            case TOGGLE_HIDDEN_WAYPOINTS -> !ClientSettings.showHiddenWaypoints;
            case TOGGLE_LABELS -> !ClientSettings.showLabels;
            case TOGGLE_SEPIA -> !ClientSettings.sepiaMap;
            case TOGGLE_SPHERES -> !ClientSettings.showSpheres;
            default -> false;
        };
    }

    private record MapCursor(int pixelX, int pixelZ, int worldX, int worldZ) {}

    private MapCursor cursorAt(double screenX, double screenY) {
        if (projection == null || drawnMapWidth <= 0 || drawnMapHeight <= 0
                || screenX < mapX || screenX >= mapX + drawnMapWidth
                || screenY < mapY || screenY >= mapY + drawnMapHeight) {
            return null;
        }

        int pixelX = (int) Math.floor((screenX - mapX) * mapWidth / drawnMapWidth);
        int pixelZ = (int) Math.floor((screenY - mapY) * mapHeight / drawnMapHeight);
        if (!projection.isInMapBounds(pixelX, pixelZ)) {
            return null;
        }
        int worldX = projection.pixelToBlockX(pixelX) + projection.getScale() / 2;
        int worldZ = projection.pixelToBlockZ(pixelZ) + projection.getScale() / 2;
        return new MapCursor(pixelX, pixelZ, worldX, worldZ);
    }

    private void select(double screenX, double screenY) {
        MapPlaces.Spot spot = MapPlaces.at(view(), screenX, screenY);
        menu = spot == null ? null : new MapMenu(this, spot, false);
    }

    private void markHere() {
        var player = minecraft.player;
        minecraft.setScreen(new MapNoteScreen(this, "", text -> {
            ClientPacketDistributor.sendToServer(new MapMarkC2S(MapMarks.Change.PLACE, new MapMarks.Mark(0, 0, 0, 0, text, false)));
            ClientSettings.showWaypoints = true;
            centerOnPlayerAtCurrentZoom();
            menu = new MapMenu(this, new MapPlaces.Spot(player.getBlockX(), player.getBlockZ(), true), true);
        }));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (EposClient.OPEN_MAP_KEY.matches(event)) {
            return true;
        }
        if (menu != null && event.isEscape()) {
            menu = null;
            return true;
        }
        if (EposClient.MAP_TELEPORT_KEY.matches(event) && canTeleport()) {
            MapCursor cursor = cursorAt(lastMouseX, lastMouseY);
            if (cursor != null) {
                MapPlaces.Spot spot = MapPlaces.at(view(), lastMouseX, lastMouseY);
                ClientPacketDistributor.sendToServer(spot == null ? new MapTeleportC2S(cursor.worldX(), cursor.worldZ())
                        : new MapTeleportC2S(spot.x(), spot.z()));
                minecraft.setScreen(null);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    static boolean canTeleport() {
        return projection != null && canSurvey();
    }

    private static boolean spheresOn() {
        return ClientSettings.showSpheres && seesSpheres();
    }

    private static boolean seesSpheres() {
        FactionSpheres.factions();
        return !FactionSpheres.visible().isEmpty();
    }

    static boolean canSurvey() {
        var player = Minecraft.getInstance().player;
        return player != null && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && menu != null && menu.click(event.x(), event.y())) {
            return true;
        }
        if (event.button() == 0 && spheresOn() && sphereMenu.click(event.x(), event.y())) {
            return true;
        }
        if (event.button() == 0) {
            for (MapControl control : controls) {
                if (isMouseOver(control, event.x(), event.y())) {
                    if (isControlEnabled(control)) {
                        activateControl(control.action());
                    }
                    return true;
                }
            }
        }
        if (event.button() == 0 && projection != null
                && event.x() >= viewportX && event.x() < viewportX + viewportWidth
                && event.y() >= viewportY && event.y() < viewportY + viewportHeight) {
            dragging = true;
            dragMoved = false;
            dragStartX = event.x();
            dragStartY = event.y();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void activateControl(MapAction action) {
        activate(action);
        ClientSettings.save();
    }

    private void activate(MapAction action) {
        switch (action) {
            case ADD_MARK -> markHere();
            case TOGGLE_PLAYER -> ClientSettings.showPlayerMarker = !ClientSettings.showPlayerMarker;
            case TOGGLE_WAYPOINTS -> ClientSettings.showWaypoints = !ClientSettings.showWaypoints;
            case TOGGLE_HIDDEN_WAYPOINTS -> ClientSettings.showHiddenWaypoints = !ClientSettings.showHiddenWaypoints;
            case TOGGLE_LABELS -> ClientSettings.showLabels = !ClientSettings.showLabels;
            case TOGGLE_SEPIA -> ClientSettings.sepiaMap = !ClientSettings.sepiaMap;
            case TOGGLE_SPHERES -> ClientSettings.showSpheres = !ClientSettings.showSpheres;
            case TOGGLE_FULLSCREEN -> {
                compactView = !compactView;
                calculateMapBounds();
            }
            case ZOOM_IN -> zoomAt(viewportX + viewportWidth / 2.0,
                    viewportY + viewportHeight / 2.0, 1.25);
            case ZOOM_OUT -> zoomAt(viewportX + viewportWidth / 2.0,
                    viewportY + viewportHeight / 2.0, 1.0 / 1.25);
            case FIT -> fitMap();
            case CENTER_PLAYER -> centerOnPlayer();
            case CLOSE -> onClose();
            case CYCLE_FOG_THEME -> {
                CloudyClouds.cycleTheme();
                paintedFogVersion = Integer.MIN_VALUE;
            }
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging && event.button() == 0) {
            dragging = false;
            if (!dragMoved) {
                select(event.x(), event.y());
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (dragging && event.button() == 0) {
            if (Math.hypot(event.x() - dragStartX, event.y() - dragStartY) > 3.0) {
                dragMoved = true;
            }
            panX += deltaX;
            panY += deltaY;
            clampPan();
            updateMapPosition();
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (spheresOn() && sphereMenu.scroll(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (projection != null && scrollY != 0
                && mouseX >= viewportX && mouseX < viewportX + viewportWidth
                && mouseY >= viewportY && mouseY < viewportY + viewportHeight) {
            zoomAt(mouseX, mouseY, scrollY > 0 ? 1.25 : 1.0 / 1.25);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}