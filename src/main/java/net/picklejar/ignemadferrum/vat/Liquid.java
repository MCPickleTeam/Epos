package net.picklejar.ignemadferrum.vat;

import java.util.Locale;

public enum Liquid {
    LYE(0xFFB08A4A, false),
    TANNIN(0xFF683414, false),
    BRINE(0xFFA8C4BC, false),
    PINE_TAR(0xFF6A3412, true),
    BIRCH_TAR(0xFF241812, true);

    private final int colour;
    private final boolean thick;

    Liquid(int colour, boolean thick) {
        this.colour = colour;
        this.thick = thick;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public int colour() {
        return colour;
    }

    public boolean thick() {
        return thick;
    }
}
