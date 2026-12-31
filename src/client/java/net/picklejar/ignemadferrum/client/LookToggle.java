package net.picklejar.ignemadferrum.client;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public enum LookToggle {
    WORN_SOILING(() -> ClientSettings.wornSoiling, on -> {
        ClientSettings.wornSoiling = on;
        WornLayer.clear();
    }, true, false),
    SMOKE(() -> ClientSettings.smoke, on -> ClientSettings.smoke = on, true, false),
    LUSH_GRASS(() -> ClientSettings.lushGrass, on -> ClientSettings.lushGrass = on, true, false),
    DEEP_DETAIL(() -> ClientSettings.deepDetail, on -> ClientSettings.deepDetail = on, false, true);

    private final BooleanSupplier value;
    private final Consumer<Boolean> change;
    public final boolean byDefault;
    public final boolean rebuildsChunks;

    LookToggle(BooleanSupplier value, Consumer<Boolean> change, boolean byDefault, boolean rebuildsChunks) {
        this.value = value;
        this.change = change;
        this.byDefault = byDefault;
        this.rebuildsChunks = rebuildsChunks;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "settings.epos." + id();
    }

    public boolean on() {
        return value.getAsBoolean();
    }

    public void set(boolean on) {
        change.accept(on);
    }
}
