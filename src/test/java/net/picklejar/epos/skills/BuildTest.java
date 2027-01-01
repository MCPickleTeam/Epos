package net.picklejar.epos.skills;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class BuildTest {
    @Test
    void theStrongAreBiggerButFitThroughDoors() {
        assertTrue(Build.size(1, 1) < Build.size(8, 8));
        assertTrue(Build.size(8, 8) < Build.size(20, 20));
        assertTrue(Build.size(20, 20) * 1.02 * 1.8 < 1.95);
    }

    @Test
    void levelsStayInTheirRange() {
        Build.Ranges ranges = Build.Ranges.parse(JsonParser.parseString("{ \"strength\": [3, 5], \"vitality\": [30, 40] }").getAsJsonObject());
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 50; i++) {
            Build build = ranges.roll(random);
            assertTrue(build.strength() >= 3 && build.strength() <= 5);
            assertEquals(Skills.MAX_LEVEL, build.vitality());
        }
    }

    @Test
    void oneLevelStandsForAllFighting() {
        Build build = new Build(1, 2, 3, 12);
        assertEquals(12, build.level(Skill.LONG_BLADE));
        assertEquals(12, build.level(Skill.BOW));
        assertEquals(3, build.level(Skill.AGILITY));
    }
}
