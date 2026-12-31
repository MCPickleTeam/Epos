package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.worldgen.settlement.SettlementType;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class MapSigns {
    private static final String SIGNS = "textures/gui/map/signs/";
    private static final String SHAPES = "textures/gui/map/shapes/";
    private static final String PICTURE = ".png";
    private static final List<Identifier> SHAPE_FILES = List.of(file(SHAPES, "circle"), file(SHAPES, "square"), file(SHAPES, "triangle"));
    static final int[] COLOURS = {0xFFB8402E, 0xFFD98A32, 0xFFE3C44A, 0xFF5F8F45, 0xFF4A7FA8, 0xFF8259A0, 0xFFF1E8D2, 0xFF3A332C};
    private static final Picture NOTHING = new Picture(0, 0, new Dot[0]);

    private static final Map<Identifier, Picture> READ = new HashMap<>();

    private enum Dot {
        NONE, INK, FILL
    }

    record Picture(int width, int height, Dot[] dots) {
        private Dot at(int x, int y) {
            return x < width ? dots[y * width + x] : Dot.NONE;
        }

        void draw(GuiGraphicsExtractor graphics, int centreX, int centreY, int ink, int fill) {
            int left = centreX - width / 2;
            int top = centreY - height / 2;
            for (int y = 0; y < height; y++) {
                int from = 0;
                for (int x = 1; x <= width; x++) {
                    if (at(x, y) != at(from, y)) {
                        if (at(from, y) != Dot.NONE) {
                            graphics.fill(left + from, top + y, left + x, top + y + 1, at(from, y) == Dot.INK ? ink : fill);
                        }
                        from = x;
                    }
                }
            }
        }

        void paint(NativeImage image, int centreX, int centreY, int ink, int fill) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int toX = centreX - width / 2 + x;
                    int toY = centreY - height / 2 + y;
                    if (at(x, y) != Dot.NONE && toX >= 0 && toY >= 0 && toX < image.getWidth() && toY < image.getHeight()) {
                        image.setPixel(toX, toY, at(x, y) == Dot.INK ? ink : fill);
                    }
                }
            }
        }
    }

    private MapSigns() {
    }

    private static Identifier file(String folder, String name) {
        return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, folder + name + PICTURE);
    }

    static void forget() {
        READ.clear();
    }

    static List<Identifier> all() {
        return Minecraft.getInstance().getResourceManager().listResources(SIGNS.substring(0, SIGNS.length() - 1),
                        found -> found.getPath().endsWith(PICTURE)).keySet().stream()
                .map(found -> found.withPath(path -> path.substring(SIGNS.length(), path.length() - PICTURE.length()))).sorted().toList();
    }

    static Picture sign(Identifier sign) {
        Picture found = read(sign.withPath(path -> SIGNS + path + PICTURE));
        return found == NOTHING ? read(SettlementType.PLAIN_SIGN.withPath(path -> SIGNS + path + PICTURE)) : found;
    }

    static Picture shape(int shape) {
        return read(SHAPE_FILES.get(shape));
    }

    private static Picture read(Identifier file) {
        return READ.computeIfAbsent(file, name -> {
            var resource = Minecraft.getInstance().getResourceManager().getResource(name);
            if (resource.isEmpty()) {
                return NOTHING;
            }
            try (InputStream input = resource.get().open(); NativeImage image = NativeImage.read(input)) {
                Dot[] dots = new Dot[image.getWidth() * image.getHeight()];
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int colour = image.getPixel(x, y);
                        dots[y * image.getWidth() + x] = colour >>> 24 < 0x80 ? Dot.NONE : (colour >> 8 & 0xFF) < 0x80 ? Dot.INK : Dot.FILL;
                    }
                }
                return new Picture(image.getWidth(), image.getHeight(), dots);
            } catch (IOException exception) {
                IgnemAdFerrum.LOGGER.warn("Couldnt read the map sign " + name + ": " + exception.getMessage());
                return NOTHING;
            }
        });
    }
}
