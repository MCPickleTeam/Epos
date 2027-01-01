package net.picklejar.epos.common.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** What the player came for. Each style is a set of starting settings, and every one of them can be changed afterwards. */
public enum PlayStyle {
    CASUAL,
    STANDARD,
    REALISTIC;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static PlayStyle of(String id) {
        for (PlayStyle style : values()) {
            if (style.id().equals(id)) {
                return style;
            }
        }
        return STANDARD;
    }

    private <T> T one(T casual, T standard, T realistic) {
        return switch (this) {
            case CASUAL -> casual;
            case STANDARD -> standard;
            case REALISTIC -> realistic;
        };
    }

    public Map<String, Boolean> features() {
        Map<String, Boolean> features = new LinkedHashMap<>();
        features.put("stamina", one(false, true, true));
        features.put("wounds", one(false, true, true));
        features.put("knowledge", one(false, true, true));
        features.put("directional_combat", one(false, true, true));
        features.put("mobs_directional", one(false, true, true));
        features.put("body_aim", one(false, false, true));
        features.put("smithing_aim", one(false, false, true));
        features.put("smithing_heat", one(false, false, true));
        features.put("hide_detail", one(false, false, true));
        features.put("lying_items", true);
        features.put("pick_by_hand", one(false, true, true));
        features.put("no_damage_rules", one(false, true, true));
        features.put("simple_crafts", one(true, false, false));
        features.put("simple_smithing", one(true, false, false));
        return features;
    }

    void write(WorldGameplayConfig gameplay, TimingConfig timing, OreConfig ores) {
        gameplay.setPlayStyle(id());
        gameplay.setInventory(one("casual", "standard", "hard"));
        Map<String, Boolean> features = new LinkedHashMap<>();
        if (gameplay.getFeatures() != null) {
            features.putAll(gameplay.getFeatures());
        }
        features.putAll(features());
        gameplay.setFeatures(features);
        gameplay.setExposureStrength(one(0.0, 0.5, 1.0));
        gameplay.setFireSpread(one("vanilla", "embers", "embers"));
        gameplay.setHearthGoOutChance(new ArrayList<>(one(List.of(0.0, 0.0, 0.0, 0.0), List.of(0.75, 0.5, 0.25, 0.0), List.of(0.75, 0.5, 0.25, 0.0))));
        gameplay.setHearthCookingMultiplier(one(1.5, 3.5, 5.0));
        gameplay.setCharcoalSeconds(one(400, 800, 1200));
        gameplay.setVatTime(one(0.33, 1.0, 2.0));
        timing.setGlobalMultiplier(one(0.5, 1.0, 1.5));
        timing.setBreakingMultiplier(one(0.5, 1.0, 1.5));
        timing.setBreakingHealth(new TreeMap<>(one(
                Map.of("rock", 0.0, "ores", 0.0, "masonry", 0.0, "planks", 0.0, "doors", 0.0),
                Map.of("rock", 66.0, "ores", 66.0, "masonry", 90.0, "planks", 66.0, "doors", 108.0),
                Map.of("rock", 120.0, "ores", 120.0, "masonry", 180.0, "planks", 120.0, "doors", 210.0))));
        timing.setCraftingMultiplier(one(0.5, 1.0, 2.0));
        timing.setBloomeryTime(one(0.5, 1.0, 2.0));
        timing.setForgeCharcoalTime(one(2.0, 1.0, 1.0));
        timing.setFiberDryTime(one(0.33, 1.0, 2.0));
        ores.setMode(one("light", "epos", "epos"));
    }
}
