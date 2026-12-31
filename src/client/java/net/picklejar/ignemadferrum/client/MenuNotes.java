package net.picklejar.ignemadferrum.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.loading.FMLPaths;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class MenuNotes {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "menu_notes");
    private static final String FOLDER = "iaf_menu";
    private static final String FILE = FOLDER + "/notes.json";
    private static final String EMPTY = "{\n  \"replace\": false,\n  \"notes\": []\n}\n";

    public record Note(Component title, Component text, Optional<URI> link) {
        static final Codec<Note> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ComponentSerialization.CODEC.fieldOf("title").forGetter(Note::title),
                ComponentSerialization.CODEC.fieldOf("text").forGetter(Note::text),
                ExtraCodecs.UNTRUSTED_URI.optionalFieldOf("link").forGetter(Note::link)
        ).apply(instance, Note::new));
    }

    private record Sheet(boolean replace, List<Note> notes) {
        static final Codec<Sheet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("replace", false).forGetter(Sheet::replace),
                Note.CODEC.listOf().fieldOf("notes").forGetter(Sheet::notes)
        ).apply(instance, Sheet::new));
    }

    private static volatile List<Note> all = List.of();

    private MenuNotes() {
    }

    public static List<Note> all() {
        return all;
    }

    private static void add(List<Note> notes, Reader reader, String from) {
        try {
            JsonElement json = JsonParser.parseReader(reader);
            Sheet sheet = Sheet.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            if (sheet.replace()) {
                notes.clear();
            }
            notes.addAll(sheet.notes());
        } catch (RuntimeException exception) {
            IgnemAdFerrum.LOGGER.warn("Bad menu notes in " + from + ": " + exception.getMessage());
        }
    }

    private static void addConfig(List<Note> notes) {
        Path file = FMLPaths.CONFIGDIR.get().resolve("epos").resolve("menu_notes.json");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, EMPTY);
                return;
            }
            try (Reader reader = Files.newBufferedReader(file)) {
                add(notes, reader, file.toString());
            }
        } catch (IOException exception) {
            IgnemAdFerrum.LOGGER.warn("Couldnt read " + file + ": " + exception);
        }
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Note>> {
        @Override
        protected List<Note> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Note> notes = new ArrayList<>();
            List<Map.Entry<Identifier, List<Resource>>> files = new ArrayList<>(
                    resources.listResourceStacks(FOLDER, path -> path.getPath().equals(FILE)).entrySet());
            files.sort(Comparator.comparing((Map.Entry<Identifier, List<Resource>> file) ->
                    !file.getKey().getNamespace().equals(IgnemAdFerrum.MODID)).thenComparing(Map.Entry::getKey));
            for (var file : files) {
                for (Resource resource : file.getValue()) {
                    String from = file.getKey() + " of " + resource.sourcePackId();
                    try (Reader reader = resource.openAsReader()) {
                        add(notes, reader, from);
                    } catch (IOException exception) {
                        IgnemAdFerrum.LOGGER.warn("Couldnt read menu notes " + from + ": " + exception);
                    }
                }
            }
            addConfig(notes);
            return List.copyOf(notes);
        }

        @Override
        protected void apply(List<Note> loaded, ResourceManager resources, ProfilerFiller profiler) {
            all = loaded;
        }
    }
}
