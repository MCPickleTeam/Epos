package net.picklejar.ignemadferrum.worldgen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;
import net.picklejar.ignemadferrum.common.worldgen.LandFiles;

public final class LandLoader {
    private LandLoader() {
    }

    public static LandFiles load(ResourceManager manager) throws IOException {
        return new LandFiles(read(manager, LandFiles.LAND), read(manager, LandFiles.BIOME), read(manager, LandFiles.TEMPLATE),
                read(manager, LandFiles.VARIANT));
    }

    public static LandFiles shipped() {
        Map<String, JsonObject> lands = new HashMap<>();
        String folder = "/" + LandFiles.LAND + "/";
        ModList.get().getModFiles().forEach(mod -> mod.getFile().getContents().visitContent("data", (path, resource) -> {
            int start = path.indexOf(folder);
            if (start < 0 || !path.endsWith(".json")) {
                return;
            }
            String id = path.substring(path.indexOf('/') + 1, start) + ":" + path.substring(start + folder.length(), path.length() - 5);
            try {
                lands.put(id, JsonParser.parseString(new String(resource.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (IOException exception) {
                throw new IllegalStateException("Unable to read " + path, exception);
            }
        }));
        return new LandFiles(lands, Map.of(), Map.of(), Map.of());
    }

    private static Map<String, JsonObject> read(ResourceManager manager, String folder) throws IOException {
        FileToIdConverter files = FileToIdConverter.json(folder);
        Map<String, JsonObject> read = new HashMap<>();
        for (Map.Entry<Identifier, Resource> entry : files.listMatchingResources(manager).entrySet()) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8))) {
                read.put(files.fileToId(entry.getKey()).toString(), JsonParser.parseReader(reader).getAsJsonObject());
            } catch (RuntimeException exception) {
                throw new IOException("Unable to read " + entry.getKey(), exception);
            }
        }
        return read;
    }
}
