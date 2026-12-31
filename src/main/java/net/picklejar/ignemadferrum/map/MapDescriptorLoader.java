package net.picklejar.ignemadferrum.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.picklejar.ignemadferrum.common.map.Islets;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;

public final class MapDescriptorLoader {
    private MapDescriptorLoader() {
    }

    public static MapDescriptor load(ResourceManager manager, Identifier descriptorId) throws IOException {
        var resource = manager.getResource(descriptorId);
        if (resource.isEmpty()) {
            Identifier jsonId = Identifier.tryParse(descriptorId.getNamespace() + ":" + descriptorId.getPath() + ".json");
            resource = jsonId == null ? Optional.empty() : manager.getResource(jsonId);
        }
        if (resource.isEmpty()) {
            throw new IOException("Map descriptor not found: " + descriptorId);
        }

        try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject origin = root.getAsJsonObject("origin");
            JsonObject spawn = root.getAsJsonObject("spawn");
            String map = root.get("map").getAsString();
            Identifier mapId = Identifier.tryParse(map);
            if (mapId == null) {
                throw new IllegalArgumentException("Invalid map identifier: " + map);
            }
            return new MapDescriptor(mapId.toString(), root.get("blocks_per_pixel").getAsInt(),
                    origin.get("x").getAsInt(), origin.get("z").getAsInt(),
                    new MapDescriptor.SpawnPixel(spawn.get("pixel_x").getAsInt(), spawn.get("pixel_z").getAsInt()),
                    Optional.ofNullable(root.getAsJsonObject("rivers")).map(MapDescriptorLoader::rivers),
                    Optional.ofNullable(root.getAsJsonObject("cliffs")).map(MapDescriptorLoader::cliffs), 1,
                    root.has("metres_per_block") ? root.get("metres_per_block").getAsDouble() : 0);
        }
    }

    private static MapDescriptor.Rivers rivers(JsonObject json) {
        return new MapDescriptor.Rivers(Integer.parseInt(json.get("color").getAsString().substring(1), 16),
                json.get("level").getAsInt(),
                json.get("narrowest").getAsDouble(), json.get("widening").getAsDouble(),
                json.get("depth").getAsDouble(), json.get("deepening").getAsDouble(),
                json.get("valley").getAsDouble(), json.get("winding").getAsDouble(),
                json.getAsJsonArray("bed").asList().stream().map(JsonElement::getAsString).toList(),
                json.getAsJsonArray("bank").asList().stream().map(JsonElement::getAsString).toList(),
                json.getAsJsonArray("marsh").asList().stream().map(JsonElement::getAsString).toList(),
                json.has("islands") ? json.getAsJsonArray("islands").asList().stream().map(JsonElement::getAsJsonObject).map(MapDescriptorLoader::island).toList() : List.of());
    }

    private static Islets.Style island(JsonObject json) {
        JsonArray width = json.getAsJsonArray("width");
        JsonArray length = json.getAsJsonArray("length");
        return new Islets.Style(json.get("spacing").getAsDouble(), json.get("chance").getAsDouble(), json.get("river").getAsDouble(),
                width.get(0).getAsDouble(), width.get(1).getAsDouble(), length.get(0).getAsDouble(), length.get(1).getAsDouble(),
                json.has("aside") ? json.get("aside").getAsDouble() : 0.0);
    }

    private static MapDescriptor.Cliffs cliffs(JsonObject json) {
        return new MapDescriptor.Cliffs(json.get("reach").getAsInt(), json.get("drop").getAsInt(), json.get("depth").getAsInt(),
                json.get("noise").getAsString(), json.get("turf").getAsDouble(),
                json.getAsJsonArray("faces").asList().stream().map(JsonElement::getAsJsonObject).map(MapDescriptorLoader::face).toList());
    }

    private static MapDescriptor.Face face(JsonObject json) {
        return new MapDescriptor.Face(json.get("rock").getAsString(),
                json.getAsJsonArray("mix").asList().stream().map(JsonElement::getAsJsonObject)
                        .map(part -> new MapDescriptor.Part(part.get("block").getAsString(), part.get("weight").getAsInt(),
                                part.has("min_downfall") ? part.get("min_downfall").getAsDouble() : 0.0)).toList(),
                Optional.ofNullable(json.getAsJsonObject("seam"))
                        .map(seam -> new MapDescriptor.Seam(seam.get("rock").getAsString(), seam.get("share").getAsDouble())));
    }
}
