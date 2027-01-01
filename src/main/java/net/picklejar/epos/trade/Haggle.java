package net.picklejar.epos.trade;

public final class Haggle {
    public static final int CALM = 100;
    private static final float USUAL = 0.06F;
    private static final float LIKING = 0.07F;
    private static final float SPEECH = 0.004F;
    private static final float LEAST = 0.02F;
    private static final float MOST = 0.15F;
    private static final float REACH = 0.3F;
    private static final int REFUSAL = 28;
    private static final int GREED = 60;

    private Haggle() {
    }

    public static int reach(int volume) {
        return Math.max(1, Math.round(volume * REACH));
    }

    static float yields(float attitude, float nature, int speech) {
        return Math.clamp(USUAL + LIKING * attitude / 100 + nature + SPEECH * (speech - 1), LEAST, MOST);
    }

    static int limit(int asked, int volume, float yields) {
        return asked - (int) (volume * yields);
    }

    static int costs(int limit, int offered, int volume) {
        return REFUSAL + Math.round(GREED * Math.clamp((limit - offered) / (float) reach(volume), 0, 1));
    }

    static int counter(int stands, int limit) {
        return Math.max(limit, stands - Math.ceilDiv(stands - limit, 2));
    }
}
