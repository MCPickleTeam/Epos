package net.picklejar.epos.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class WeaponStyleTest {
    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void knownStylesAreQuiet() {
        for (String style : new String[] {"one_handed", "longsword", "polearm", "heavy"}) {
            assertNull(WeaponStats.styleProblem(json("{ \"style\": \"" + style + "\" }"), "file"));
        }
        assertNull(WeaponStats.styleProblem(json("{}"), "file"));
        assertEquals(WeaponStats.POLEARM, WeaponStats.style("polearm"));
    }

    @Test
    void unknownStyleIsNamedWithItsFile() {
        String problem = WeaponStats.styleProblem(json("{ \"style\": \"longsord\" }"), "myaddon:combat/weapons/swords.json");
        assertNotNull(problem);
        for (String part : new String[] {"longsord", "myaddon:combat/weapons/swords.json", "one_handed", "longsword", "polearm", "heavy"}) {
            assertTrue(problem.contains(part), problem);
        }
        assertEquals(WeaponStats.ONE_HANDED, WeaponStats.style("longsord"));
    }
}
