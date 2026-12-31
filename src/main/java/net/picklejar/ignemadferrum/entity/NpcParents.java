package net.picklejar.ignemadferrum.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;

final class NpcParents {
    private NpcParents() {
    }

    static JsonObject whole(Map<Identifier, JsonObject> files, Identifier id) {
        return whole(files, id, new HashSet<>());
    }

    private static JsonObject whole(Map<Identifier, JsonObject> files, Identifier id, Set<Identifier> seen) {
        JsonObject own = files.get(id);
        if (own == null) {
            throw new IllegalArgumentException("there is no parent " + id);
        }
        if (!seen.add(id)) {
            throw new IllegalArgumentException("parents go in circles through " + id);
        }
        JsonObject whole = own.has("parent") ? whole(files, Identifier.parse(own.get("parent").getAsString()), seen) : new JsonObject();
        for (Map.Entry<String, JsonElement> entry : own.entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();
            if (value.isJsonNull()) {
                whole.remove(key);
            } else if (key.equals("outfit") && whole.has(key)) {
                whole.add(key, dressed(whole.getAsJsonArray(key), value.getAsJsonArray()));
            } else if ((key.equals("palettes") || key.equals("attributes")) && whole.has(key)) {
                JsonObject all = whole.getAsJsonObject(key).deepCopy();
                value.getAsJsonObject().entrySet().forEach(one -> all.add(one.getKey(), one.getValue()));
                whole.add(key, all);
            } else {
                whole.add(key, value.deepCopy());
            }
        }
        whole.remove("parent");
        return whole;
    }

    private static JsonArray dressed(JsonArray parent, JsonArray own) {
        Map<String, JsonElement> slots = new LinkedHashMap<>();
        parent.forEach(slot -> slots.put(slot.getAsJsonObject().get("slot").getAsString(), slot));
        own.forEach(slot -> slots.put(slot.getAsJsonObject().get("slot").getAsString(), slot));
        JsonArray all = new JsonArray();
        slots.values().forEach(slot -> all.add(slot.deepCopy()));
        return all;
    }
}
