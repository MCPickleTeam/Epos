package net.picklejar.epos.map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.worldgen.LandFiles;
import net.picklejar.epos.worldgen.LandLoader;

public final class MapPackInfo {
    public record Pack(String name, String color, boolean water, double temperature, double downfall, int biomes) {}

    private static Map<String, Pack> packs;

    private MapPackInfo() {
    }

    public static synchronized Map<String, Pack> all() {
        if (packs == null) {
            Map<String, Pack> loaded = new TreeMap<>();
            try {
                LandFiles lands = LandLoader.shipped();
                List<Map.Entry<String, JsonElement>> drawn = lands.maps().stream().flatMap(map -> lands.of(map).packs().entrySet().stream()).toList();
                for (Map.Entry<String, JsonElement> entry : drawn) {
                    JsonObject pack = entry.getValue().getAsJsonObject();
                    JsonObject climate = pack.has("climate") ? pack.getAsJsonObject("climate") : new JsonObject();
                    String name = pack.get("name").getAsString();
                    loaded.put(name, new Pack(name, entry.getKey(), "water".equals(pack.get("terrain").getAsString()),
                            climate.has("temperature") ? climate.get("temperature").getAsDouble() : 0.5,
                            climate.has("downfall") ? climate.get("downfall").getAsDouble() : 0.5,
                            pack.getAsJsonArray("biomes").size()));
                }
            } catch (Exception exception) {
                Epos.LOGGER.warn("Couldnt read the lands of the map: " + exception);
            }
            packs = Collections.unmodifiableMap(new LinkedHashMap<>(loaded));
        }
        return packs;
    }

    public static Pack get(String name) {
        return name == null ? null : all().get(name);
    }
}
