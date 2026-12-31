package net.picklejar.ignemadferrum.guide;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class HintFilesTest {
    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    @Test
    void everyHintHasAPageWithTextInBothLanguages() throws IOException {
        List<JsonObject> languages = List.of(read(Path.of("src/main/lang/en_us.json")), read(Path.of("src/main/lang/uk_ua.json")));
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/data/epos/hints"))) {
            for (Path file : files.toList()) {
                JsonObject hint = read(file);
                String chapter = hint.get("chapter").getAsString().replace("epos:", "");
                int page = hint.has("page") ? hint.get("page").getAsInt() : 0;
                int pages = read(Path.of("src/main/resources/assets/epos/iaf_info/" + chapter + ".json")).getAsJsonArray("pages").size();
                assertTrue(page < pages, file + " points past the end of " + chapter);
                String text = "info.epos." + chapter.replace('/', '.') + "." + page;
                languages.forEach(language -> assertTrue(language.has(text), file + " has no text " + text));
            }
        }
    }
}
