package net.picklejar.epos.craft;

import java.util.Arrays;

public final class HidePatches {
    public static final int DIRTY = 0;
    public static final int CLEAN = 1;
    public static final int THIN = 2;
    public static final int CUT = 3;
    public static final float LEFT = 2 / 16F;
    public static final float BOTTOM = 3 / 16F;
    public static final float WIDTH = 12 / 16F;
    public static final float HEIGHT = 10 / 16F;
    private static final int WORTH = 55;
    private static final int WORTH_PER_LEVEL = 2;
    private static final int THIN_HARM = 4;
    private static final int CUT_HARM = 18;

    private final boolean careful;
    private final int[] wear;

    public HidePatches(boolean careful) {
        this.careful = careful;
        wear = new int[careful ? 32 : 6];
    }

    HidePatches(boolean careful, int[] saved) {
        this(careful);
        for (int i = 0; i < Math.min(saved.length, wear.length); i++) {
            wear[i] = Math.clamp(saved[i], DIRTY, CUT);
        }
    }

    public boolean careful() {
        return careful;
    }

    public int columns() {
        return careful ? 4 : 3;
    }

    public int rows() {
        return careful ? 4 : 2;
    }

    public int size() {
        return wear.length;
    }

    int[] saved() {
        return wear.clone();
    }

    public int at(double across, double up, boolean back) {
        int column = Math.clamp((int) Math.floor((across - LEFT) / WIDTH * columns()), 0, columns() - 1);
        int row = Math.clamp((int) Math.floor((up - BOTTOM) / HEIGHT * rows()), 0, rows() - 1);
        return index(column, row, back);
    }

    private int index(int column, int row, boolean back) {
        return (careful && back ? columns() * rows() : 0) + row * columns() + column;
    }

    public int wear(int column, int row, boolean back) {
        return wear[index(column, row, back)];
    }

    int scrape(int patch, boolean rough) {
        int was = wear[patch];
        if (was == DIRTY) {
            wear[patch] = CLEAN;
        } else if (careful) {
            wear[patch] = rough ? CUT : Math.min(CUT, was + 1);
        }
        return wear[patch] == was ? -1 : wear[patch];
    }

    public boolean clean() {
        return Arrays.stream(wear).noneMatch(patch -> patch == DIRTY);
    }

    int harm() {
        return Arrays.stream(wear).map(patch -> patch == CUT ? CUT_HARM : patch == THIN ? THIN_HARM : 0).sum();
    }

    int worth(int level) {
        return Math.clamp(WORTH + WORTH_PER_LEVEL * level - harm(), 0, 100);
    }
}
