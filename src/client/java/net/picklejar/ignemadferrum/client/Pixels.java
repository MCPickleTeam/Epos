package net.picklejar.ignemadferrum.client;

import net.minecraft.client.renderer.texture.SpriteContents;

public final class Pixels {
    private static final int SOLID = 0xFFA0A0A0;

    private Pixels() {
    }

    public static int at(SpriteContents sprite, int x, int y) {
        try {
            return sprite.getOriginalImage().getPixel(x, y);
        } catch (IllegalStateException | IllegalArgumentException freed) {
            return SOLID;
        }
    }

    public static boolean clear(SpriteContents sprite, int x, int y) {
        return at(sprite, x, y) >>> 24 == 0;
    }
}
