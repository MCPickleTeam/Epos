package net.picklejar.epos.common.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LandFilesTest {
    private static final JsonObject PLAIN = json("{ 'ground': { 'patches': [] } }");
    private static final JsonObject LAND = json("{ 'color': '#010203', 'name': 'Land', 'terrain': 'land', 'biomes': [{ 'biome': 'epos:field', 'weight': 1 }] }");

    @Test
    void anAddonAddsItsBiomeToALand() {
        JsonObject packs = files(Map.of("epos:land", LAND, "addon:more",
                json("{ 'land': 'epos:land', 'biomes': [{ 'biome': 'addon:sinkholes', 'weight': 2 }] }")), Map.of(), Map.of()).packs();
        assertEquals(2, packs.getAsJsonObject("#010203").getAsJsonArray("biomes").size());
        assertEquals(1, LAND.getAsJsonArray("biomes").size());
    }

    @Test
    void aBiomeTakesItsTemplateAndChangesIt() {
        JsonObject relief = files(Map.of("epos:land", LAND),
                Map.of("epos:field", json("{ 'template': 'epos:steppe', 'relief': { 'forms': { 'addon:pits': 12 } } }")),
                Map.of("epos:steppe", json("{ 'template': 'epos:flat', 'relief': { 'forms': { 'epos:relief/cuesta': 20 } } }"),
                        "epos:flat", json("{ 'relief': { 'base_height': 70 } }"))).index()
                .getAsJsonObject("biome_terrain_profiles").getAsJsonObject("epos:field");
        assertEquals(json("{ 'base_height': 70, 'forms': { 'epos:relief/cuesta': 20, 'addon:pits': 12 } }"), relief);
    }

    @Test
    void everyMapHasItsOwnLands() {
        JsonObject far = LAND.deepCopy();
        far.addProperty("map", "addon:maps/far");
        LandFiles files = files(Map.of("epos:land", LAND, "addon:far", far, "addon:more",
                json("{ 'land': 'addon:far', 'biomes': [{ 'biome': 'addon:dunes', 'weight': 2 }] }")), Map.of(), Map.of());
        assertEquals(Set.of(LandFiles.MAP, "addon:maps/far"), files.maps());
        assertEquals(1, files.of(LandFiles.MAP).packs().getAsJsonObject("#010203").getAsJsonArray("biomes").size());
        assertEquals(2, files.of("addon:maps/far").packs().getAsJsonObject("#010203").getAsJsonArray("biomes").size());
    }

    @Test
    void biomesOutsideAnyLandAreLeftOut() {
        JsonObject index = files(Map.of("epos:land", LAND), Map.of("addon:lost", json("{ 'relief': {} }")), Map.of()).index();
        assertFalse(index.getAsJsonObject("biome_terrain_profiles").has("addon:lost"));
    }

    @Test
    void brokenFilesAreNamed() {
        assertThrows(IllegalArgumentException.class, () -> files(Map.of("epos:land", LAND, "addon:copy", LAND), Map.of(), Map.of()).packs());
        assertThrows(IllegalArgumentException.class, () -> files(Map.of("epos:land", LAND),
                Map.of("epos:field", json("{ 'template': 'addon:loop' }")), Map.of("addon:loop", json("{ 'template': 'addon:loop' }"))).index());
    }

    private static LandFiles files(Map<String, JsonObject> lands, Map<String, JsonObject> biomes, Map<String, JsonObject> templates) {
        Map<String, JsonObject> all = new java.util.HashMap<>(templates);
        all.put(LandFiles.DEFAULTS, PLAIN);
        return new LandFiles(lands, biomes, all, Map.of());
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
    }
}
