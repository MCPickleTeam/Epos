package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.neoforged.neoforge.client.model.quad.MutableQuad;
import org.joml.Vector3f;

final class VeinCut {
    private static final float SAME = 0.01F;

    private VeinCut() {
    }

    static List<MutableQuad> solid(BakedQuad quad) {
        MutableQuad whole = new MutableQuad().setFrom(quad);
        TextureAtlasSprite sprite = quad.materialInfo().sprite();
        SpriteContents pixels = sprite.contents();
        if (!pixels.transparency().hasTransparent()) {
            return List.of(whole);
        }
        float[] u = new float[BakedQuad.VERTEX_COUNT];
        float[] v = new float[BakedQuad.VERTEX_COUNT];
        float left = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int corner = 0; corner < u.length; corner++) {
            u[corner] = (whole.u(corner) - sprite.getU0()) / (sprite.getU1() - sprite.getU0()) * pixels.width();
            v[corner] = (whole.v(corner) - sprite.getV0()) / (sprite.getV1() - sprite.getV0()) * pixels.height();
            left = Math.min(left, u[corner]);
            right = Math.max(right, u[corner]);
            top = Math.min(top, v[corner]);
            bottom = Math.max(bottom, v[corner]);
        }
        if (right - left < SAME || bottom - top < SAME) {
            return List.of();
        }
        Vector3f[][] corners = new Vector3f[2][2];
        for (int corner = 0; corner < u.length; corner++) {
            corners[u[corner] - left > (right - left) / 2 ? 1 : 0][v[corner] - top > (bottom - top) / 2 ? 1 : 0] = whole.copyPosition(corner);
        }
        if (corners[0][0] == null || corners[0][1] == null || corners[1][0] == null || corners[1][1] == null) {
            return List.of();
        }
        List<MutableQuad> cut = new ArrayList<>();
        for (int[] patch : patches(pixels, Math.round(left), Math.round(top), Math.round(right), Math.round(bottom))) {
            MutableQuad piece = whole.copy();
            for (int corner = 0; corner < u.length; corner++) {
                float across = (Math.clamp(u[corner] - left > (right - left) / 2 ? patch[2] : patch[0], left, right) - left) / (right - left);
                float down = (Math.clamp(v[corner] - top > (bottom - top) / 2 ? patch[3] : patch[1], top, bottom) - top) / (bottom - top);
                Vector3f upper = new Vector3f(corners[0][0]).lerp(corners[1][0], across);
                Vector3f lower = new Vector3f(corners[0][1]).lerp(corners[1][1], across);
                piece.setPosition(corner, upper.lerp(lower, down));
            }
            cut.add(piece);
        }
        return cut;
    }

    private static List<int[]> patches(SpriteContents pixels, int left, int top, int right, int bottom) {
        int x0 = Math.clamp(left, 0, pixels.width());
        int x1 = Math.clamp(right, 0, pixels.width());
        int y1 = Math.clamp(bottom, 0, pixels.height());
        boolean[][] taken = new boolean[pixels.width()][pixels.height()];
        List<int[]> patches = new ArrayList<>();
        for (int y = Math.clamp(top, 0, pixels.height()); y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if (taken[x][y] || Pixels.clear(pixels, x, y)) {
                    continue;
                }
                int wide = x;
                while (wide < x1 && !taken[wide][y] && !Pixels.clear(pixels, wide, y)) {
                    wide++;
                }
                int tall = y + 1;
                while (tall < y1 && free(pixels, taken, x, wide, tall)) {
                    tall++;
                }
                for (int i = x; i < wide; i++) {
                    for (int j = y; j < tall; j++) {
                        taken[i][j] = true;
                    }
                }
                patches.add(new int[]{x, y, wide, tall});
            }
        }
        return patches;
    }

    private static boolean free(SpriteContents pixels, boolean[][] taken, int from, int to, int row) {
        for (int x = from; x < to; x++) {
            if (taken[x][row] || Pixels.clear(pixels, x, row)) {
                return false;
            }
        }
        return true;
    }
}
