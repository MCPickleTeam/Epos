package net.picklejar.epos.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.Epos;

record NpcParents(Map<Identifier, JsonObject> people, Map<Identifier, JsonObject> lands, Map<Identifier, JsonObject> professions,
        Map<Identifier, JsonObject> gear) {
    private static final Set<String> BY_KEY = Set.of("palettes", "attributes", "levels");
    private static final Set<String> NOT_OF_A_PERSON = Set.of("parent", "gear", "grades", "professions");

    static Identifier id(Identifier land, Identifier profession) {
        boolean known = profession.getNamespace().equals(Epos.MODID) || profession.getNamespace().equals(land.getNamespace());
        return land.withSuffix("_" + (known ? "" : profession.getNamespace() + ".") + profession.getPath());
    }

    static Identifier graded(Identifier person, String grade) {
        return person.withSuffix("/" + grade);
    }

    JsonObject person(Identifier id) {
        JsonObject whole = new JsonObject();
        add(whole, people, id);
        return whole;
    }

    JsonObject person(Identifier land, Identifier profession, String grade) {
        JsonObject whole = new JsonObject();
        add(whole, professions, profession);
        whole.addProperty("title", "profession." + profession.toLanguageKey() + (grade == null ? "" : "." + grade));
        if (grade != null) {
            add(whole, grades(profession).getAsJsonObject(grade));
        }
        if (land != null) {
            add(whole, lands, land);
            List<Identifier> kin = chain(professions, profession);
            for (Identifier one : chain(lands, land)) {
                JsonObject changes = lands.get(one).getAsJsonObject("professions");
                for (int i = 0; changes != null && i < kin.size(); i++) {
                    if (changes.has(kin.get(i).toString())) {
                        add(whole, changes.getAsJsonObject(kin.get(i).toString()));
                    }
                }
            }
        }
        return whole;
    }

    JsonObject grades(Identifier profession) {
        JsonObject all = new JsonObject();
        for (Identifier one : chain(professions, profession)) {
            JsonElement own = professions.get(one).get("grades");
            if (own == null) {
                continue;
            }
            if (own.isJsonNull()) {
                all = new JsonObject();
                continue;
            }
            for (Map.Entry<String, JsonElement> grade : own.getAsJsonObject().entrySet()) {
                JsonObject whole = all.has(grade.getKey()) ? all.getAsJsonObject(grade.getKey()) : new JsonObject();
                grade.getValue().getAsJsonObject().entrySet().forEach(entry -> merge(whole, entry.getKey(), entry.getValue(), true));
                all.add(grade.getKey(), whole);
            }
        }
        return all;
    }

    Map<Identifier, JsonObject> all() {
        Map<Identifier, JsonObject> all = new HashMap<>();
        people.keySet().forEach(id -> tryAdd(all, id, () -> person(id)));
        List<Identifier> trades = new ArrayList<>(professions.keySet());
        trades.sort((one, other) -> Boolean.compare(one.getNamespace().equals(Epos.MODID), other.getNamespace().equals(Epos.MODID)));
        for (Identifier profession : trades) {
            for (Identifier land : lands.keySet()) {
                compose(all, id(land, profession), land, profession);
            }
            if (chain(professions, profession).stream().anyMatch(one -> professions.get(one).has("faction"))) {
                compose(all, profession, null, profession);
            }
        }
        return all;
    }

    private void compose(Map<Identifier, JsonObject> all, Identifier id, Identifier land, Identifier profession) {
        if (all.containsKey(id)) {
            return;
        }
        tryAdd(all, id, () -> {
            JsonObject whole = person(land, profession, null);
            JsonObject others = new JsonObject();
            grades(profession).entrySet().forEach(grade -> {
                JsonElement weight = grade.getValue().getAsJsonObject().get("weight");
                others.addProperty(graded(id, grade.getKey()).toString(), weight == null ? 1 : weight.getAsInt());
            });
            whole.add("others", others);
            return whole;
        });
        grades(profession).keySet().forEach(grade -> tryAdd(all, graded(id, grade), () -> person(land, profession, grade)));
    }

    private static void tryAdd(Map<Identifier, JsonObject> all, Identifier id, java.util.function.Supplier<JsonObject> made) {
        try {
            all.put(id, made.get());
        } catch (RuntimeException exception) {
            Epos.LOGGER.warn("Bad npc recipe " + id + ": " + exception.getMessage());
        }
    }

    private void add(JsonObject whole, Map<Identifier, JsonObject> files, Identifier id) {
        chain(files, id).forEach(one -> add(whole, files.get(one)));
    }

    private void add(JsonObject whole, JsonObject own) {
        if (own.has("gear")) {
            add(whole, gear, Identifier.parse(own.get("gear").getAsString()));
        }
        own.entrySet().stream().filter(entry -> !NOT_OF_A_PERSON.contains(entry.getKey()))
                .forEach(entry -> merge(whole, entry.getKey(), entry.getValue(), false));
    }

    private static List<Identifier> chain(Map<Identifier, JsonObject> files, Identifier id) {
        List<Identifier> chain = new ArrayList<>();
        Set<Identifier> seen = new HashSet<>();
        for (Identifier one = id; one != null; ) {
            JsonObject file = files.get(one);
            if (file == null) {
                throw new IllegalArgumentException("there is no " + one);
            }
            if (!seen.add(one)) {
                throw new IllegalArgumentException("parents go in circles through " + one);
            }
            chain.addFirst(one);
            one = file.has("parent") ? Identifier.parse(file.get("parent").getAsString()) : null;
        }
        return chain;
    }

    private static void merge(JsonObject whole, String key, JsonElement value, boolean keepsNulls) {
        if (value.isJsonNull() && !keepsNulls) {
            whole.remove(key);
        } else if (key.equals("outfit") && whole.has(key) && whole.get(key).isJsonArray() && value.isJsonArray()) {
            whole.add(key, dressed(whole.getAsJsonArray(key), value.getAsJsonArray()));
        } else if (BY_KEY.contains(key) && whole.has(key) && whole.get(key).isJsonObject() && value.isJsonObject()) {
            JsonObject all = whole.getAsJsonObject(key).deepCopy();
            value.getAsJsonObject().entrySet().forEach(one -> all.add(one.getKey(), one.getValue().deepCopy()));
            whole.add(key, all);
        } else {
            whole.add(key, value.deepCopy());
        }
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
