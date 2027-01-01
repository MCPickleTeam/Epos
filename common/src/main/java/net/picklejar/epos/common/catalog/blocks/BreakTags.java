package net.picklejar.epos.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class BreakTags {
    private static final Pattern ORE = Pattern.compile("\"epos:(\\w+_ore)\"");
    private static final List<String> LAID = List.of("_slab", "_stairs", "_wall");

    private BreakTags() {
    }

    public static void generate(Path resources) throws IOException {
        List<String> rock = new ArrayList<>();
        List<String> masonry = new ArrayList<>();
        for (BuildingBlocks.Entry entry : BuildingBlocks.Entry.values()) {
            if (entry.type() == BlockType.NATURAL_STONE) {
                rock.add(entry.id());
            } else if (entry.type() == BlockType.ARTIFICIAL_STONE) {
                masonry.add(entry.id());
            } else {
                continue;
            }
            LAID.forEach(shape -> masonry.add(entry.id() + shape));
        }
        for (BlockDefinition definition : MasonryBlocks.definitions()) {
            masonry.add(definition.id());
        }
        for (ColumnBlocks.Entry entry : ColumnBlocks.Entry.values()) {
            masonry.add(entry.id());
        }
        masonry.addAll(List.of("chimney", "brick_chimney"));
        String pickaxe = Files.readString(resources.resolve("data/minecraft/tags/block/mineable/pickaxe.json"), StandardCharsets.UTF_8);
        List<String> ores = ORE.matcher(pickaxe).results().map(found -> found.group(1)).toList();
        write(resources, "own_rock", rock);
        write(resources, "own_masonry", masonry);
        write(resources, "own_ores", ores);
    }

    private static void write(Path resources, String tag, List<String> blocks) throws IOException {
        Path file = resources.resolve("data/epos/tags/block/" + tag + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, blocks.stream().map(id -> "    \"epos:" + id + "\"")
                .collect(Collectors.joining(",\n", "{\n  \"values\": [\n", "\n  ]\n}\n")), StandardCharsets.UTF_8);
    }
}
