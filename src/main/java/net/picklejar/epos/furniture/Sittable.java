package net.picklejar.epos.furniture;

public interface Sittable {
    double HEIGHT = 0.5;

    default boolean backed() {
        return false;
    }
}
