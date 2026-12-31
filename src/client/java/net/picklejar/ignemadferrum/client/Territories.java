package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.faction.Faction;

final class Territories {
    private static final int SHARPNESS = 2;
    private static final double MARGIN = 1.3;
    private static final int LEAST_SPAN = 60;

    private static final Map<String, DynamicTexture> PICTURES = new HashMap<>();
    private static CloudyClouds.Theme theme;
    private static int[][] bounds;

    private Territories() {
    }

    record Chart(int[] pixels, short[] lands, String[] names, int width, int height) {
        int land(int x, int z) {
            return x < 0 || z < 0 || x >= width || z >= height ? -1 : lands[z * width + x];
        }
    }

    static void clear() {
        PICTURES.clear();
    }

    static void draw(GuiGraphicsExtractor graphics, Identifier id, Faction faction, int x, int y, int width, int height) {
        if (theme != CloudyClouds.theme()) {
            theme = CloudyClouds.theme();
            clear();
        }
        String key = id.getNamespace() + "/" + id.getPath() + "/" + width + "x" + height;
        DynamicTexture picture = PICTURES.computeIfAbsent(key, made -> picture(made, faction, width * SHARPNESS, height * SHARPNESS));
        if (picture != null) {
            PaperUi.draw(graphics, picture, x, y, width, height);
        }
        graphics.outline(x, y, width, height, PaperUi.ink());
    }

    private static DynamicTexture picture(String key, Faction faction, int width, int height) {
        Chart chart = FullMapScreen.chart();
        if (chart == null) {
            return null;
        }
        boolean[] own = marked(chart, faction.lands());
        boolean[] loose = marked(chart, faction.looselyHeld());
        int[] frame = frame(chart, own, loose);
        if (frame == null) {
            return null;
        }
        double scale = Math.max(Math.max(LEAST_SPAN, (frame[2] - frame[0]) * MARGIN) / width,
                Math.max(LEAST_SPAN, (frame[3] - frame[1]) * MARGIN) / height);
        double left = (frame[0] + frame[2] - width * scale) / 2;
        double top = (frame[1] + frame[3] - height * scale) / 2;
        int step = Math.max(1, (int) Math.round(scale));
        NativeImage image = new NativeImage(width, height, false);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int x = (int) Math.floor(left + (column + 0.5) * scale);
                int z = (int) Math.floor(top + (row + 0.5) * scale);
                image.setPixel(column, row, 0xFF000000 | colour(chart, faction, own, loose, x, z, step));
            }
        }
        DynamicTexture texture = new DynamicTexture(() -> "IAF territory " + key, image);
        Minecraft.getInstance().getTextureManager().register(
                Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "dynamic/territory/" + key), texture);
        return texture;
    }

    private static int colour(Chart chart, Faction faction, boolean[] own, boolean[] loose, int x, int z, int step) {
        int land = chart.land(x, z);
        if (land < 0) {
            return theme.paper;
        }
        int ground = chart.pixels()[z * chart.width() + x] & 0xFFFFFF;
        if (own[land]) {
            boolean edge = !inside(chart, own, x - step, z) || !inside(chart, own, x + step, z)
                    || !inside(chart, own, x, z - step) || !inside(chart, own, x, z + step);
            return edge ? faction.color() & 0xFFFFFF : blend(ground, faction.color(), 0.3);
        }
        int faded = blend(ground, theme.paper, 0.6);
        return loose[land] && Math.floorMod(x + z, 6 * step) < 2 * step ? blend(faded, faction.color(), 0.6) : faded;
    }

    private static boolean inside(Chart chart, boolean[] marked, int x, int z) {
        int land = chart.land(x, z);
        return land >= 0 && marked[land];
    }

    private static boolean[] marked(Chart chart, java.util.List<String> lands) {
        boolean[] marked = new boolean[chart.names().length];
        for (int i = 0; i < marked.length; i++) {
            marked[i] = lands.contains(chart.names()[i]);
        }
        return marked;
    }

    private static int[] frame(Chart chart, boolean[] own, boolean[] loose) {
        if (bounds == null) {
            bounds = measure(chart);
        }
        int[] frame = null;
        for (int land = 0; land < bounds.length; land++) {
            int[] each = bounds[land];
            if (each == null || !own[land] && !loose[land]) {
                continue;
            }
            frame = frame == null ? each.clone() : new int[] {Math.min(frame[0], each[0]), Math.min(frame[1], each[1]),
                    Math.max(frame[2], each[2]), Math.max(frame[3], each[3])};
        }
        return frame;
    }

    private static int[][] measure(Chart chart) {
        int[][] found = new int[chart.names().length][];
        for (int z = 0; z < chart.height(); z++) {
            for (int x = 0; x < chart.width(); x++) {
                int land = chart.lands()[z * chart.width() + x];
                if (land < 0) {
                    continue;
                }
                int[] each = found[land];
                if (each == null) {
                    found[land] = new int[] {x, z, x, z};
                } else {
                    each[0] = Math.min(each[0], x);
                    each[2] = Math.max(each[2], x);
                    each[3] = z;
                }
            }
        }
        return found;
    }

    private static int blend(int from, int to, double share) {
        int mixed = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 0xFF;
            int b = to >> shift & 0xFF;
            mixed |= (int) Math.round(a + (b - a) * share) << shift;
        }
        return mixed;
    }
}
