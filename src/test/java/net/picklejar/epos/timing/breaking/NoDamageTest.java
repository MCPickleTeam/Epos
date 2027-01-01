package net.picklejar.epos.timing.breaking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.picklejar.epos.common.config.TimingConfig;
import org.junit.jupiter.api.Test;

class NoDamageTest {
    private static final Path TIMERS = Path.of("src/main/resources/data/epos/epos_timers");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static List<Path> files(String folder) throws IOException {
        try (Stream<Path> files = Files.list(TIMERS.resolve(folder))) {
            return files.toList();
        }
    }

    @Test
    void oneFittingToolIsEnough() {
        NoDamage.When when = NoDamage.When.read(json("{\"without\": [\"axe\", \"#c:tools/saw\"]}"));
        assertTrue(when.met(Set.of("pickaxe")::contains, false, false, 0));
        assertFalse(when.met(Set.of("axe")::contains, false, false, 0));
        assertFalse(when.met(Set.of("#c:tools/saw")::contains, false, false, 0));
    }

    @Test
    void allConditionsHaveToBeMet() {
        NoDamage.When when = NoDamage.When.read(json("{\"weak_tool\": true, \"strength_below\": 5}"));
        assertTrue(when.met(what -> false, false, true, 4));
        assertFalse(when.met(what -> false, false, false, 4));
        assertFalse(when.met(what -> false, false, true, 5));
        assertTrue(NoDamage.When.read(json("{\"bare_hand\": true}")).met(what -> false, true, true, 0));
    }

    @Test
    void exceptTakesBlocksOut() {
        NoDamage.Rule rule = NoDamage.Rule.read(json("{\"blocks\": \"#a:wood\", \"except\": \"#a:logs\", \"when\": {\"without\": \"axe\"}}"));
        assertTrue(rule.covers(Set.of("#a:wood")::contains));
        assertFalse(rule.covers(Set.of("#a:wood", "#a:logs")::contains));
    }

    @Test
    void switchedOffRulesAreSkippedAndBadOnesRefused() {
        assertNull(NoDamage.Rule.read(json("{\"enabled\": false}")));
        assertThrows(RuntimeException.class, () -> NoDamage.Rule.read(json("{\"blocks\": \"#a:wood\"}")));
        assertThrows(RuntimeException.class, () -> NoDamage.Rule.read(json("{\"blocks\": \"#a:wood\", \"when\": {}}")));
        assertThrows(RuntimeException.class, () -> NoDamage.When.read(json("{\"witout\": \"axe\"}")));
    }

    @Test
    void ownFilesAreRead() throws IOException {
        assertEquals(2, files("no_damage").size());
        for (Path file : files("no_damage")) {
            assertNotNull(NoDamage.Rule.read(json(Files.readString(file))), file.toString());
        }
        for (Path file : files("break")) {
            String kind = json(Files.readString(file)).get("kind").getAsString();
            assertTrue(new TimingConfig().getBreakingHealth().containsKey(kind), kind);
        }
    }
}
