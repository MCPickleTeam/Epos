package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class FireBlocks {
    private static final int HEAP = 8;
    private static final int ASH_LOOKS = 5;
    private static final int ROWS = 3;
    private static final int SCORCHED = 0xFF2A2622;
    private static final int ROW = 3;
    private static final String[] SIDES = {"north", "east", "south", "west"};

    private FireBlocks() {
    }

    public enum Entry implements BlockDefinition {
        BRUSHWOOD("brushwood", "epos:hearth", 0.3F, MineableTool.AXE),
        ASH_LAYER("ash_layer", "epos:ash_layer", 0.2F, MineableTool.SHOVEL),
        CHARCOAL_PILE("charcoal_pile", "epos:charcoal_pile", 0.8F, MineableTool.SHOVEL),
        EMBER("ember", "epos:ember", 1.0F, MineableTool.AXE),
        SCORCHED_GRASS("scorched_grass", "epos:scorched_grass", "minecraft:grass_block", 0.6F, MineableTool.SHOVEL);

        private final String id;
        private final String factory;
        private final String base;
        private final float hardness;
        private final MineableTool tool;

        Entry(String id, String factory, float hardness, MineableTool tool) {
            this(id, factory, "minecraft:oak_planks", hardness, tool);
        }

        Entry(String id, String factory, String base, float hardness, MineableTool tool) {
            this.id = id;
            this.factory = factory;
            this.base = base;
            this.hardness = hardness;
            this.tool = tool;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public BlockEntry toEntry() {
            return BlockEntry.builder(id).factory(factory).ownModel().baseBlock(base).strength(hardness, hardness)
                    .mineableWith(tool).creativeTab(CatalogTabs.MATERIALS_IAF).build();
        }
    }

    public static void generate(Path resources) throws IOException {
        heap(resources, "ash_layer", ASH_LOOKS);
        heap(resources, "charcoal_pile", 1);
        ember(resources);
        write(resources, "models/block/scorched_grass", "{ \"parent\": \"minecraft:block/grass_block\" }");
        write(resources, "blockstates/scorched_grass", "{ \"variants\": { \"\": [\n" + IntStream.range(0, SIDES.length).mapToObj(turn ->
                "  { \"model\": \"epos:block/scorched_grass\", \"y\": " + turn * 90 + " }").collect(Collectors.joining(",\n")) + "\n] } }");
        write(resources, "items/scorched_grass", "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"epos:block/scorched_grass\", "
                + "\"tints\": [{ \"type\": \"minecraft:constant\", \"value\": " + SCORCHED + " }] } }");
    }

    private static void heap(Path resources, String id, int looks) throws IOException {
        List<String> layers = new ArrayList<>();
        for (int layer = 1; layer <= HEAP; layer++) {
            String parent = layer == HEAP ? "minecraft:block/cube_all" : "minecraft:block/snow_height" + layer * 2;
            List<String> models = new ArrayList<>();
            for (int look = 0; look < looks; look++) {
                String suffix = look == 0 ? "" : "_look" + look;
                String texture = "epos:block/" + id + suffix;
                write(resources, "models/block/" + id + "_" + layer + suffix, "{ \"parent\": \"" + parent + "\", \"textures\": { \"particle\": \"" + texture
                        + "\", \"texture\": \"" + texture + "\", \"all\": \"" + texture + "\" } }");
                for (int turn = 0; turn < 360; turn += 90) {
                    models.add(String.format("{ \"model\": \"epos:block/%s_%d%s\", \"y\": %d }", id, layer, suffix, turn));
                }
            }
            layers.add(String.format("  \"layers=%d\": [%s]", layer, String.join(", ", models)));
        }
        write(resources, "models/block/" + id, "{ \"parent\": \"epos:block/" + id + "_1\" }");
        write(resources, "blockstates/" + id, "{ \"variants\": {\n" + String.join(",\n", layers) + "\n} }");
    }

    private static void ember(Path resources) throws IOException {
        List<String> parts = new ArrayList<>();
        for (int count = 1; count <= ROWS * ROW; count++) {
            parts.add(String.format("  { \"when\": { \"count\": \"%1$d\" }, \"apply\": { \"type\": \"epos:charred\", \"veins\": \"epos:block/ember_veins\", \"specks\": \"epos:block/ember_specks\", \"count\": %1$d } }", count));
        }
        for (int row = 1; row <= ROWS; row++) {
            double top = Math.round(1600.0 * row / ROWS) / 100.0;
            String count = IntStream.rangeClosed((row - 1) * ROW + 1, row * ROW).mapToObj(String::valueOf).collect(Collectors.joining("|"));
            write(resources, "models/block/ember_flame_side_" + row, flame("  { \"from\": [0, 0, -0.4], \"to\": [16, " + (top + 5) + ", -0.4], " + lick("north", "south") + " }"));
            write(resources, "models/block/ember_flame_top_" + row, flame(tongue(top, "x", -22.5, "[0, %s, 9]", "[16, %s, 9]") + ",\n"
                    + tongue(top, "x", 22.5, "[0, %s, 7]", "[16, %s, 7]") + ",\n" + tongue(top, "z", 22.5, "[7, %s, 0]", "[7, %s, 16]") + ",\n"
                    + tongue(top, "z", -22.5, "[9, %s, 0]", "[9, %s, 16]")));
            parts.add(String.format("  { \"when\": { \"count\": \"%s\", \"up\": \"true\" }, \"apply\": { \"model\": \"epos:block/ember_flame_top_%d\" } }", count, row));
            for (int i = 0; i < SIDES.length; i++) {
                parts.add(String.format("  { \"when\": { \"count\": \"%s\", \"%s\": \"true\" }, \"apply\": { \"model\": \"epos:block/ember_flame_side_%d\", \"y\": %d } }",
                        count, SIDES[i], row, i * 90));
            }
        }
        write(resources, "models/block/ember", "{ \"parent\": \"minecraft:block/block\", \"textures\": { \"particle\": \"epos:block/charcoal_pile\", \"coals\": \"epos:block/charcoal_pile\", "
                + "\"veins\": \"epos:block/ember_veins\" }, \"elements\": [\n" + cube("coals", "") + ",\n" + cube("veins", "\"light_emission\": 15, \"shade\": false, ") + "\n] }");
        write(resources, "blockstates/ember", "{ \"multipart\": [\n" + String.join(",\n", parts) + "\n] }");
    }

    private static String cube(String texture, String glow) {
        String faces = Stream.concat(Stream.of(SIDES), Stream.of("up", "down")).map(side -> "\"" + side + "\": { \"texture\": \"#" + texture + "\", \"cullface\": \"" + side + "\" }")
                .collect(Collectors.joining(", "));
        return "  { \"from\": [0, 0, 0], \"to\": [16, 16, 16], " + glow + "\"faces\": { " + faces + " } }";
    }

    private static String flame(String elements) {
        return "{ \"ambientocclusion\": false, \"textures\": { \"particle\": \"minecraft:block/fire_0\", \"fire\": \"minecraft:block/fire_0\" }, \"elements\": [\n" + elements + "\n] }";
    }

    private static String tongue(double top, String axis, double angle, String from, String to) {
        return "  { \"from\": " + String.format(from, top) + ", \"to\": " + String.format(to, top + 14) + ", \"rotation\": { \"origin\": [8, " + top + ", 8], \"axis\": \"" + axis
                + "\", \"angle\": " + angle + " }, " + (axis.equals("x") ? lick("north", "south") : lick("east", "west")) + " }";
    }

    private static String lick(String front, String back) {
        String face = "\": { \"uv\": [0, 0, 16, 16], \"texture\": \"#fire\" }";
        return "\"light_emission\": 15, \"shade\": false, \"faces\": { \"" + front + face + ", \"" + back + face + " }";
    }

    private static void write(Path resources, String name, String json) throws IOException {
        Path file = resources.resolve("assets/epos/" + name + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
