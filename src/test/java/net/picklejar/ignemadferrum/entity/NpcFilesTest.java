package net.picklejar.ignemadferrum.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class NpcFilesTest {
    private static final Path DATA = Path.of("src", "main", "resources", "data", "epos");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static Map<Identifier, JsonObject> files(String folder) throws IOException {
        Map<Identifier, JsonObject> files = new TreeMap<>();
        try (Stream<Path> all = Files.list(DATA.resolve(folder))) {
            for (Path file : all.toList()) {
                files.put(Identifier.parse("epos:" + file.getFileName().toString().replace(".json", "")), json(Files.readString(file)));
            }
        }
        return files;
    }

    @Test
    void aChildChangesOnlyWhatItNames() {
        Map<Identifier, JsonObject> files = Map.of(
                Identifier.parse("a:old"), json("{'worth':1,'spawn':{},'attributes':{'x':1,'y':1},'outfit':[{'slot':'shirt','chance':1},{'slot':'hat','chance':1}]}"),
                Identifier.parse("a:new"), json("{'parent':'a:old','spawn':null,'attributes':{'y':2},'outfit':[{'slot':'hat','chance':0}]}"));
        JsonObject whole = NpcParents.whole(files, Identifier.parse("a:new"));
        assertEquals(json("{'worth':1,'attributes':{'x':1,'y':2},'outfit':[{'slot':'shirt','chance':1},{'slot':'hat','chance':0}]}"), whole);
        assertTrue(files.get(Identifier.parse("a:old")).has("spawn"));
    }

    @Test
    void circlesAndMissingParentsAreRefused() {
        Map<Identifier, JsonObject> files = Map.of(Identifier.parse("a:one"), json("{'parent':'a:two'}"),
                Identifier.parse("a:two"), json("{'parent':'a:one'}"), Identifier.parse("a:three"), json("{'parent':'a:none'}"));
        assertThrows(IllegalArgumentException.class, () -> NpcParents.whole(files, Identifier.parse("a:one")));
        assertThrows(IllegalArgumentException.class, () -> NpcParents.whole(files, Identifier.parse("a:three")));
    }

    @Test
    void everyFileLeadsSomewhere() throws IOException {
        Map<Identifier, JsonObject> people = files("npc");
        Map<Identifier, JsonObject> behaviors = files("epos/behavior");
        Map<Identifier, JsonObject> factions = files("epos/faction");
        for (Identifier id : people.keySet()) {
            JsonObject whole = NpcParents.whole(people, id);
            assertTrue(behaviors.containsKey(Identifier.parse(whole.get("behavior").getAsString())), id + " has no behavior");
            assertFalse(whole.has("faction") && !factions.containsKey(Identifier.parse(whole.get("faction").getAsString())), id + " has no faction");
        }
        for (JsonObject behavior : behaviors.values()) {
            assertTrue(!behavior.has("parent") || behaviors.containsKey(Identifier.parse(behavior.get("parent").getAsString())));
        }
        for (JsonObject band : files("epos/road_band").values()) {
            band.getAsJsonArray("members").forEach(one -> {
                JsonObject whole = NpcParents.whole(people, Identifier.parse(one.getAsJsonObject().get("data").getAsString()));
                assertEquals(band.get("faction"), whole.get("faction"));
            });
        }
        for (JsonObject household : files("epos/household").values()) {
            household.getAsJsonArray("people").forEach(one -> assertTrue(people.containsKey(Identifier.parse(one.getAsJsonObject().get("npc").getAsString())), one + ""));
        }
    }
}
