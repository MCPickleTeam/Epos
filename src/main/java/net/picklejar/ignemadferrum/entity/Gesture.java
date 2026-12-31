package net.picklejar.ignemadferrum.entity;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum Gesture implements StringRepresentable {
    NONE("none", "", 0, 0),
    HOWL("howl", "howl", 48, 0),
    SNIFF("sniff", "sniff", 100, 0),
    DIG("dig", "dig", 80, 0),
    RISE("rise", "rise", 100, 0),
    SNARL("snarl", "snarl", 34, 0),
    CROUCH("crouch", "pounce", 60, 0),
    LEAP("leap", "pounce", 60, 0.46F);

    public static final Codec<Gesture> CODEC = StringRepresentable.fromEnum(Gesture::values);

    private final String name;
    public final String animation;
    public final int ticks;
    public final float from;

    Gesture(String name, String animation, int ticks, float from) {
        this.name = name;
        this.animation = animation;
        this.ticks = ticks;
        this.from = from;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public static Gesture byIndex(int index) {
        return index > 0 && index < values().length ? values()[index] : NONE;
    }

    public interface Performer {
        void perform(Gesture gesture);

        Gesture performing();

        boolean perched();

        void letGo();

        default boolean lurking() {
            return false;
        }

        default void hush() {
        }
    }
}
