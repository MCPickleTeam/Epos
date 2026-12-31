package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigSection;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@ConfigFile("epos/ores.yml")
public final class OreConfig {
    public static final String OLD_MODE = "i" + "af";
    public static final List<String> MODES = List.of("vanilla", "light", "epos", "custom");

    @ConfigValue("mode")
    @Comment("""
            How ore lies in the ground. Chosen when a world is created and kept in its serverconfig/epos/ores.yml;
            the file in config/ is the default for new worlds. Read when a world is opened, changes only new chunks:
              vanilla - many small veins everywhere, rich and poor ore blocks mixed
              light   - half as many of those veins, and real deposits as well
              epos    - only real deposits: rare, large, each in the rock it belongs to
              custom  - as many of both as deposit_multiplier and vein_multiplier say
            """)
    @Setter
    private String mode = "epos";

    @ConfigValue("vanilla_world_mode")
    @Comment("The mode a new world without Terrumbra starts with. Only the file in config/ counts.")
    @Setter
    private String vanillaWorldMode = "vanilla";

    @ConfigValue("deposit_multiplier")
    @Comment("Mode custom: how many real deposits there are, from 0 to 4. 1 is as many as in light and epos.")
    @Setter
    private double depositMultiplier = 1.0;

    @ConfigValue("vein_multiplier")
    @Comment("Mode custom: how many small veins there are, from 0 to 2. 1 is as many as in vanilla, 0.5 as in light.")
    @Setter
    private double veinMultiplier = 0.5;

    @ConfigValue("stray_multiplier")
    @Comment("Small deposits outside the lands an ore belongs to, in every mode with deposits, from 0 to 4. 0 turns them off.")
    @Setter
    private double strayMultiplier = 1.0;

    @ConfigValue("poor_share")
    @Comment("What part of a small vein is poor ore, from 0 to 1 (every mode but epos).")
    @Setter
    private double poorShare = 0.4;

    @ConfigSection("tin_ore")
    private final OreSettings tinOre = OreSettings.defaults(true, 20, 9, -32, 64);

    @ConfigSection("poor_tin_ore")
    private final OreSettings poorTinOre = OreSettings.defaults(true, 12, 8, -16, 32);

    @ConfigSection("silver_ore")
    private final OreSettings silverOre = OreSettings.defaults(true, 12, 7, -48, 16);

    @ConfigSection("poor_silver_ore")
    private final OreSettings poorSilverOre = OreSettings.defaults(true, 10, 6, -32, 32);

    @ConfigSection("poor_iron_ore")
    private final OreSettings poorIronOre = OreSettings.defaults(true, 15, 9, -16, 64);

    @ConfigSection("poor_copper_ore")
    private final OreSettings poorCopperOre = OreSettings.defaults(true, 12, 11, -16, 128);

    @ConfigSection("poor_gold_ore")
    private final OreSettings poorGoldOre = OreSettings.defaults(true, 8, 7, -48, 32);

    @Getter
    @NoArgsConstructor
    public static final class OreSettings {
        @ConfigValue("enabled")
        @Comment("Enable generation for this ore")
        private boolean enabled;

        @ConfigValue("veinsPerChunk")
        @Comment("Veins per chunk")
        private int veinsPerChunk;

        @ConfigValue("veinSize")
        @Comment("Vein size")
        private int veinSize;

        @ConfigValue("minY")
        @Comment("Minimum Y level")
        private int minY;

        @ConfigValue("maxY")
        @Comment("Maximum Y level")
        private int maxY;

        private OreSettings(boolean enabled, int veinsPerChunk, int veinSize, int minY, int maxY) {
            this.enabled = enabled;
            this.veinsPerChunk = veinsPerChunk;
            this.veinSize = veinSize;
            this.minY = minY;
            this.maxY = maxY;
        }

        static OreSettings defaults(boolean enabled, int veinsPerChunk, int veinSize, int minY, int maxY) {
            return new OreSettings(enabled, veinsPerChunk, veinSize, minY, maxY);
        }
    }

    public String startMode(boolean terrumbra) {
        return terrumbra ? mode : vanillaWorldMode;
    }

    public double veinShare() {
        return switch (mode) {
            case "vanilla" -> 1.0;
            case "epos" -> 0.0;
            case "custom" -> veinMultiplier;
            default -> 0.5;
        };
    }

    public double depositShare() {
        return switch (mode) {
            case "vanilla" -> 0.0;
            case "custom" -> depositMultiplier;
            default -> 1.0;
        };
    }

    public double strayShare() {
        return mode.equals("vanilla") ? 0.0 : strayMultiplier;
    }

    public boolean scattered() {
        return veinShare() > 0.0;
    }

    public boolean deposits() {
        return depositShare() > 0.0 || strayShare() > 0.0;
    }

    public OreSettings getOreSettings(String id) {
        return switch (id) {
            case "tin_ore" -> getTinOre();
            case "poor_tin_ore" -> getPoorTinOre();
            case "silver_ore" -> getSilverOre();
            case "poor_silver_ore" -> getPoorSilverOre();
            case "poor_iron_ore" -> getPoorIronOre();
            case "poor_copper_ore" -> getPoorCopperOre();
            case "poor_gold_ore" -> getPoorGoldOre();
            default -> null;
        };
    }
}
