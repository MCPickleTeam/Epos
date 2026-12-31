package net.picklejar.epos.client.smithing;

public interface HeatGlow {
    void epos$glow(int colour);

    void epos$grade(int colour, boolean foil, boolean bright);

    void epos$tint(int colour);
}
