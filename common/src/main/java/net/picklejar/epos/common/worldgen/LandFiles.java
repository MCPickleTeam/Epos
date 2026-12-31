package net.picklejar.epos.common.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class LandFiles {
    public static final String LAND = "epos/land";
    public static final String BIOME = "epos/biome";
    public static final String TEMPLATE = "epos/biome_template";
    public static final String VARIANT = "epos/land_variant";
    public static final String DEFAULTS = "epos:default";
    public static final String MAP = "epos:maps/terral_map";

    private final Map<String, JsonObject> lands;
    private final Map<String, JsonObject> biomes;
    private final Map<String, JsonObject> templates;
    private final Map<String, JsonObject> variants;

    public LandFiles(Map<String, JsonObject> lands, Map<String, JsonObject> biomes, Map<String, JsonObject> templates,
                     Map<String, JsonObject> variants) {
        this.lands = new TreeMap<>(lands);
        this.biomes = new TreeMap<>(biomes);
        this.templates = new TreeMap<>(templates);
        this.variants = new TreeMap<>(variants);
    }

    public LandFiles of(String map) {
        Map<String, JsonObject> own = new TreeMap<>(lands);
        own.values().removeIf(land -> !map.equals(map(land)));
        return new LandFiles(own, biomes, templates, variants);
    }

    public Set<String> maps() {
        Set<String> maps = new TreeSet<>();
        lands.values().forEach(land -> maps.add(map(land)));
        return maps;
    }

    private String map(JsonObject land) {
        JsonObject target = land.has("land") ? lands.getOrDefault(land.get("land").getAsString(), land) : land;
        return target.has("map") ? target.get("map").getAsString() : MAP;
    }

    public JsonObject index() {
        JsonObject packs = packs();
        Set<String> used = usedBiomes(packs);
        JsonObject profiles = new JsonObject();
        JsonObject surfaces = new JsonObject();
        JsonObject runtime = new JsonObject();
        for (Map.Entry<String, JsonObject> entry : biomes.entrySet()) {
            if (!used.contains(entry.getKey())) {
                continue;
            }
            JsonObject body = body(entry.getKey(), entry.getValue(), new HashSet<>());
            if (body.has("relief")) {
                profiles.add(entry.getKey(), body.getAsJsonObject("relief"));
            }
            if (body.has("ground")) {
                surfaces.add(entry.getKey(), body.getAsJsonObject("ground"));
            }
            if (body.has("variants")) {
                JsonObject own = new JsonObject();
                own.add("variants", shortNames(body.getAsJsonObject("variants")));
                runtime.add(entry.getKey(), own);
            }
        }

        JsonObject surfaceMaterials = new JsonObject();
        surfaceMaterials.add("defaults", template(DEFAULTS, "land files", new HashSet<>()).getAsJsonObject("ground"));
        surfaceMaterials.add("biomes", surfaces);
        JsonObject definitions = new JsonObject();
        variants.forEach((id, json) -> definitions.add(shortName(id), json));

        JsonObject index = new JsonObject();
        index.add("biome_packs", packs);
        index.add("biome_terrain_profiles", profiles);
        index.add("surface_materials", surfaceMaterials);
        index.add("biome_runtime", runtime);
        index.add("variant_definitions", definitions);
        return index;
    }

    public JsonObject packs() {
        JsonObject packs = new JsonObject();
        for (Map.Entry<String, JsonObject> land : lands.entrySet()) {
            if (land.getValue().has("land")) {
                continue;
            }
            require(land.getValue().has("color"), "Land " + land.getKey() + " needs a map color, or the land it adds biomes to");
            String color = land.getValue().get("color").getAsString();
            require(!packs.has(color), "Land " + land.getKey() + " takes the map color " + color + " of another land");
            packs.add(color, land.getValue().deepCopy());
        }
        for (Map.Entry<String, JsonObject> addition : lands.entrySet()) {
            if (!addition.getValue().has("land")) {
                continue;
            }
            JsonObject land = lands.get(addition.getValue().get("land").getAsString());
            require(land != null && land.has("color"),
                    "Land " + addition.getKey() + " adds biomes to an unknown land " + addition.getValue().get("land"));
            JsonArray list = packs.getAsJsonObject(land.get("color").getAsString()).getAsJsonArray("biomes");
            for (JsonElement biome : addition.getValue().getAsJsonArray("biomes")) {
                list.add(biome.deepCopy());
            }
        }
        return packs;
    }

    private JsonObject body(String id, JsonObject json, Set<String> seen) {
        if (!json.has("template")) {
            return json;
        }
        JsonObject own = json.deepCopy();
        String template = own.remove("template").getAsString();
        return BodyMerge.merge(template(template, id, seen), own);
    }

    private JsonObject template(String id, String user, Set<String> seen) {
        JsonObject json = templates.get(id);
        require(json != null, "Unknown biome template " + id + " in " + user);
        require(seen.add(id), "Biome template " + id + " is built on itself");
        return body(id, json, seen);
    }

    private static Set<String> usedBiomes(JsonObject packs) {
        Set<String> used = new HashSet<>();
        for (Map.Entry<String, JsonElement> entry : packs.entrySet()) {
            JsonObject pack = entry.getValue().getAsJsonObject();
            pack.getAsJsonArray("biomes").forEach(biome -> used.add(biome.getAsJsonObject().get("biome").getAsString()));
            if (pack.has("shore")) {
                used.add(pack.getAsJsonObject("shore").get("biome").getAsString());
            }
        }
        return used;
    }

    private static JsonObject shortNames(JsonObject variants) {
        JsonObject result = variants.deepCopy();
        for (String scale : new String[]{"large", "small"}) {
            if (!result.has(scale)) {
                continue;
            }
            JsonArray list = new JsonArray();
            for (JsonElement element : result.getAsJsonArray(scale)) {
                JsonArray pair = new JsonArray();
                pair.add(shortName(element.getAsJsonArray().get(0).getAsString()));
                pair.add(element.getAsJsonArray().get(1));
                list.add(pair);
            }
            result.add(scale, list);
        }
        return result;
    }

    private static String shortName(String id) {
        return id.startsWith("epos:") ? id.substring(id.indexOf(':') + 1) : id;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
