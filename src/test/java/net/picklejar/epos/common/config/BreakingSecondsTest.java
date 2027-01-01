package net.picklejar.epos.common.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BreakingSecondsTest {
    private static final double IRON = 6;

    private static double seconds(PlayStyle style, String kind, double hardness) {
        TimingConfig timing = new TimingConfig();
        style.write(new WorldGameplayConfig(), timing, new OreConfig());
        double health = Math.max(hardness * timing.getBreakHealthPerHardness(), timing.getBreakingHealth().get(kind));
        long ticks = Math.round(timing.getBreakSwingTicks() * timing.getBreakingMultiplier());
        return Math.ceil(health / (IRON * timing.getBreakPowerPerSpeed())) * ticks / 20;
    }

    @Test
    void hardThingsTakeTheirTime() {
        Map<String, double[]> expected = Map.of(
                "rock", new double[] {1.5, 7, 20},
                "ores", new double[] {3, 7, 20},
                "masonry", new double[] {2, 10, 30},
                "planks", new double[] {2, 7, 20},
                "doors", new double[] {3, 12, 35});
        expected.forEach((kind, wanted) -> {
            assertEquals(wanted[1], seconds(PlayStyle.STANDARD, kind, wanted[0]), 0.5, kind);
            assertEquals(wanted[2], seconds(PlayStyle.REALISTIC, kind, wanted[0]), 0.5, kind);
        });
    }

    @Test
    void casualGoesByHardnessAlone() {
        TimingConfig timing = new TimingConfig();
        PlayStyle.CASUAL.write(new WorldGameplayConfig(), timing, new OreConfig());
        timing.getBreakingHealth().forEach((kind, health) -> assertEquals(0, health, kind));
    }

    @Test
    void aNewConfigIsTheStandardOne() {
        TimingConfig timing = new TimingConfig();
        PlayStyle.STANDARD.write(new WorldGameplayConfig(), timing, new OreConfig());
        assertEquals(new TimingConfig().getBreakingHealth(), timing.getBreakingHealth());
    }
}
