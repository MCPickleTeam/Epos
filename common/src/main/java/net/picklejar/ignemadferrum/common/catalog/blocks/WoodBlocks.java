package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import dev.theroer.datacraft.common.data.PackContributions;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class WoodBlocks {
    public static final String FIREWOOD = "epos:firewood";
    static final String CHARRED = "charred";
    private static final String CHARRED_WOOD = "c:charred_wood";
    private static final int PILE = 9;
    private static final int FIREWOOD_PER_LOG = 8;
    private static final int PLANKS_PER_FIREWOOD = 2;
    private static final int LEAST_BARK = 2;
    private static final int MOST_BARK = 4;
    private static final List<String> BARK_OUTSIDE = List.of(
            "................",
            "....5789##975...",
            "...57.....#975..",
            "...5......9975..",
            "...57....8#975..",
            "....5789##975...",
            "....5789##975...",
            "....5789##975...",
            "....5789##97....",
            "....5789##975...",
            "....5789##975...",
            ".....789##975...",
            "....5789##975...",
            "....578.##975...",
            ".....7...#97....",
            "................");
    private static final List<String> BARK_INSIDE = List.of(
            "................",
            "................",
            ".....45678......",
            "....345678......",
            ".....5678.......",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................");
    private static final int BEAMS = 3;
    private static final int BOUND = 3;
    private static final int ROLLS = 3;
    private static final double ROLL = 16.0 / ROLLS;
    private static final double SKIN = 0.5;
    private static final double CURL = 2.6;
    private static final String[] SIDES = {"north", "east", "south", "west"};
    private static final List<String> FURNITURE = List.of("shelf", "table", "chair", "stool", "bench", "beam", "chopping_block");
    private static final Map<String, String> SHAPES = new TreeMap<>(Map.of("planks", "", "wooden_slabs", "_slab", "wooden_stairs", "_stairs", "wooden_fences", "_fence",
            "fence_gates", "_fence_gate", "wooden_doors", "_door", "wooden_trapdoors", "_trapdoor", "wooden_buttons", "_button", "wooden_pressure_plates", "_pressure_plate"));
    private static final List<String> NETHER = List.of("crimson", "warped");

    private record Wood(String id, String logs, String log, String stripped, String planks, String bark, String split, String end,
                        String boards) {
        private boolean own() {
            return log.startsWith("epos:");
        }

        private boolean charred() {
            return id.equals(CHARRED);
        }
    }

    private WoodBlocks() {
    }

    private static List<Wood> woods() {
        List<Wood> woods = new ArrayList<>();
        for (ShelfBlocks.Wood wood : ShelfBlocks.woods()) {
            String id = wood.id().substring(0, wood.id().length() - "_shelf".length());
            String name = wood.planks().substring(wood.planks().indexOf('/') + 1).replace("_planks", "");
            if (wood.planks().startsWith("epos:")) {
                String texture = "epos:block/stripped_" + name + "_log";
                woods.add(new Wood(id, null, "epos:" + name + "_log", "epos:stripped_" + name + "_log", "epos:" + name + "_planks", wood.log(),
                        texture + "_side", texture + "_top", wood.planks()));
            } else {
                woods.add(vanilla(name, "log", "logs"));
            }
        }
        NETHER.forEach(name -> woods.add(vanilla(name, "stem", "stems")));
        return woods;
    }

    private static Wood vanilla(String name, String log, String logs) {
        String texture = "minecraft:block/" + name + "_" + log;
        String stripped = "minecraft:block/stripped_" + name + "_" + log;
        return new Wood(name, "#minecraft:" + name + "_" + logs, "minecraft:" + name + "_" + log, "minecraft:stripped_" + name + "_" + log,
                "minecraft:" + name + "_planks", texture, stripped, stripped + "_top", "minecraft:block/" + name + "_planks");
    }

    public static List<String> replacedRecipes() {
        return woods().stream().filter(wood -> !wood.own()).map(Wood::planks).toList();
    }

    private static BlockDefinition block(String id, BlockEntry entry) {
        return new BlockDefinition() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public BlockEntry toEntry() {
                return entry;
            }
        };
    }

    public static BlockDefinition[] blocks() {
        List<BlockDefinition> blocks = new ArrayList<>();
        for (Wood wood : woods()) {
            String stump = wood.id() + "_chopping_block";
            blocks.add(block(stump, BlockEntry.builder(stump).factory("epos:chopping_block").ownModel().baseBlock("minecraft:oak_log")
                    .strength(2.0F, 2.0F).mineableWith(MineableTool.AXE).dropSelf().creativeTab(CatalogTabs.WOOD_IAF).build()));
            String beam = wood.id() + "_beam";
            blocks.add(block(beam, BlockEntry.builder(beam).pillarTextures(beam, beam + "_top").baseBlock("minecraft:oak_log")
                    .strength(2.0F, 2.0F).mineableWith(MineableTool.AXE).dropSelf().flammable(5, 5).creativeTab(CatalogTabs.WOOD_IAF).build()));
            String firewood = wood.id() + "_firewood";
            BlockEntry.Builder split = BlockEntry.builder(firewood).factory("epos:firewood").ownModel().baseBlock("minecraft:oak_log")
                    .strength(0.6F, 1.0F).mineableWith(MineableTool.AXE).dropSelf().flammable(5, 20).blockTag("epos:gathered").creativeTab(CatalogTabs.WOOD_IAF);
            blocks.add(block(firewood, (wood.charred() ? split : split.itemTag(FIREWOOD)).build()));
            if (!wood.charred()) {
                String bark = wood.id() + "_bark";
                blocks.add(block(bark, BlockEntry.builder(bark).factory("epos:firewood").ownModel().baseBlock("minecraft:oak_log").strength(0.4F, 0.6F)
                        .mineableWith(MineableTool.AXE).dropSelf().flammable(5, 20).blockTag("epos:gathered").blockTag("epos:leaves_ash").creativeTab(CatalogTabs.WOOD_IAF).build()));
            }
        }
        return blocks.toArray(BlockDefinition[]::new);
    }

    public static ItemDefinition[] planks() {
        return woods().stream().map(wood -> (ItemDefinition) () -> ItemEntry.builder(wood.id() + "_plank").ownModel(false)
                .tab(CatalogTabs.MATERIALS_IAF).build()).toArray(ItemDefinition[]::new);
    }

    public static void contribute() {
        List<String> planks = woods().stream().map(wood -> "epos:" + wood.id() + "_plank").toList();
        List<String> stacked = new ArrayList<>(planks);
        woods().forEach(wood -> stacked.add("epos:" + wood.id() + "_firewood"));
        PackContributions.itemTag("epos:planks", planks);
        PackContributions.itemTag("epos:bark", woods().stream().filter(wood -> !wood.charred()).map(wood -> "epos:" + wood.id() + "_bark").toList());
        PackContributions.itemTag("epos:shelf/stacked", stacked);
    }

    private static void flat(Path resources, String id) throws IOException {
        write(resources.resolve("assets/epos/models/item/" + id + "_icon.json"),
                "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"epos:item/" + id + "\" } }");
        write(resources.resolve("assets/epos/items/" + id + ".json"), "{ \"model\": { \"type\": \"minecraft:select\", \"property\": \"minecraft:display_context\", "
                + "\"cases\": [{ \"when\": \"gui\", \"model\": { \"type\": \"minecraft:model\", \"model\": \"epos:item/" + id + "_icon\" } }], "
                + "\"fallback\": { \"type\": \"minecraft:model\", \"model\": \"epos:item/" + id + "\" } } }");
    }

    private static void bark(Path resources, Wood wood, List<String> cuts) throws IOException {
        String id = wood.id() + "_bark";
        pile(resources, id);
        cuts.add(cut(wood.bark(), id, BARK_OUTSIDE));
        cuts.add(cut(wood.split(), id + "_inside", BARK_INSIDE));
        write(resources.resolve("assets/epos/models/item/" + id + ".json"), "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"epos:item/"
                + id + "\", \"layer1\": \"epos:item/" + id + "_inside\" } }");
        write(resources.resolve("assets/epos/items/" + id + ".json"), "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"epos:item/" + id + "\" } }");
    }

    private static String cut(String texture, String sprite, List<String> shape) {
        return "  { \"type\": \"epos:cut\", \"texture\": \"" + texture + "\", \"sprites\": { \"epos:item/" + sprite + "\": { \"shape\": [\n    \""
                + String.join("\",\n    \"", shape) + "\"\n  ] } } }";
    }

    private static List<String> barked(Wood wood) {
        if (wood.own()) {
            return List.of(wood.log());
        }
        return List.of(wood.log(), NETHER.contains(wood.id()) ? wood.log().replace("_stem", "_hyphae") : wood.log().replace("_log", "_wood"));
    }

    private static String bound(String wood, String axis, String turn) {
        return String.format("  \"axis=%s\": { \"type\": \"epos:bound\", \"every\": %d, \"base\": { \"model\": \"epos:block/%s_beam\"%s }, "
                + "\"band\": { \"model\": \"epos:block/beam_rope\"%s }, \"deep_band\": { \"model\": \"epos:block/beam_rope_deep\"%s } }", axis, BOUND, wood, turn, turn, turn);
    }

    private static void pile(Path resources, String id) throws IOException {
        List<String> parts = new ArrayList<>();
        for (int piece = 1; piece <= PILE; piece++) {
            String counts = java.util.stream.IntStream.rangeClosed(piece, PILE).mapToObj(String::valueOf).collect(Collectors.joining("|"));
            for (int i = 0; i < SIDES.length; i++) {
                parts.add(String.format("  { \"when\": { \"facing\": \"%s\", \"count\": \"%s\" }, \"apply\": { \"model\": \"epos:block/%s_%d\", \"y\": %d } }",
                        SIDES[i], counts, id, piece, i * 90));
            }
        }
        write(resources.resolve("assets/epos/blockstates/" + id + ".json"), "{ \"multipart\": [\n" + String.join(",\n", parts) + "\n] }");
    }

    private static String roll(Wood wood, int index) {
        double x = (index % ROLLS + 0.5) * ROLL;
        double y = (index / ROLLS + 0.5) * ROLL;
        double start = index % 2 == 0 ? 0.6 : 0;
        double end = index % 2 == 0 ? 16 : 15.2;
        double half = CURL * Math.tan(Math.PI / 8);
        List<String> strips = new ArrayList<>();
        for (boolean turned : new boolean[] {false, true}) {
            double from = turned ? start + 0.02 : start;
            double to = turned ? end - 0.02 : end;
            strips.add(strip(x - half, y - CURL, from, x + half, y - CURL + SKIN, to, x, y, turned, "down", "up"));
            strips.add(strip(x - CURL, y - half, from, x - CURL + SKIN, y + half, to, x, y, turned, "west", "east"));
            strips.add(strip(x + CURL - SKIN, y - half, from, x + CURL, y + half, to, x, y, turned, "east", "west"));
            if (!turned) {
                strips.add(strip(x - half, y + CURL - SKIN, from, x + half, y + CURL, to, x, y, false, "up", "down"));
            }
        }
        return "{ \"parent\": \"minecraft:block/block\", \"textures\": { \"particle\": \"" + wood.bark() + "\", \"bark\": \"" + wood.bark() + "\", \"inside\": \"" + wood.split() + "\" }, \"elements\": [\n"
                + String.join(",\n", strips) + "\n] }";
    }

    private static String strip(double x1, double y1, double z1, double x2, double y2, double z2, double midX, double midY, boolean turned, String outside, String inside) {
        boolean flat = outside.equals("up") || outside.equals("down");
        double across = flat ? x2 - x1 : y2 - y1;
        double u = 2 + (flat ? 0 : 4) + (turned ? 6 : 0);
        String along = String.format(Locale.ROOT, "\"uv\": [%.2f, %.2f, %.2f, %.2f]%s", u, z1, u + across, z2, flat ? "" : ", \"rotation\": 90");
        String edge = String.format(Locale.ROOT, "\"uv\": [4, 4, %.2f, %.2f]", 4 + x2 - x1, 4 + y2 - y1);
        String turn = turned ? String.format(Locale.ROOT, ", \"rotation\": { \"origin\": [%.3f, %.3f, 8], \"axis\": \"z\", \"angle\": 45 }", midX, midY) : "";
        return String.format(Locale.ROOT, "  { \"from\": [%.3f, %.3f, %.2f], \"to\": [%.3f, %.3f, %.2f]%s, \"faces\": { \"%s\": { %s, \"texture\": \"#bark\" }, \"%s\": { %s, \"texture\": \"#inside\" }, "
                + "\"north\": { %s, \"texture\": \"#inside\" }, \"south\": { %s, \"texture\": \"#inside\" } } }", x1, y1, z1, x2, y2, z2, turn, outside, along, inside, along, edge, edge);
    }

    public static void generate(Path resources) throws IOException {
        Path models = resources.resolve("assets/epos/models");
        List<String> chops = new ArrayList<>();
        List<String> hews = new ArrayList<>();
        List<String> strips = new ArrayList<>();
        List<String> barks = new ArrayList<>();
        List<String> cuts = new ArrayList<>();
        for (Wood wood : woods()) {
            String textures = "\"textures\": { \"particle\": \"" + wood.bark() + "\", \"bark\": \"" + wood.bark() + "\", \"split\": \"" + wood.split()
                    + "\", \"end\": \"" + wood.end() + "\" }";
            String bare = "\"textures\": { \"particle\": \"" + wood.split() + "\", \"bark\": \"" + wood.bark() + "\", \"split\": \"" + wood.split() + "\", \"end\": \"" + wood.end() + "\" }";
            String stump = wood.id() + "_chopping_block";
            String firewood = wood.id() + "_firewood";
            String plank = wood.id() + "_plank";
            ShapedRecipes.write(resources, wood.id() + "_beam", BEAMS, List.of("L", "L", "L"), Map.of('L', wood.own() ? wood.log() : wood.logs()));
            write(resources.resolve("assets/epos/blockstates/" + wood.id() + "_beam.json"), "{ \"variants\": {\n" + String.join(",\n",
                    bound(wood.id(), "x", ", \"x\": 90, \"y\": 90"), bound(wood.id(), "y", ""), bound(wood.id(), "z", ", \"x\": 90")) + "\n} }");
            write(models.resolve("block/" + stump + ".json"), "{ \"parent\": \"epos:block/template_chopping_block\", " + textures + " }");
            write(resources.resolve("assets/epos/blockstates/" + stump + ".json"),
                    "{ \"variants\": { \"\": { \"model\": \"epos:block/" + stump + "\" } } }");
            write(models.resolve("item/" + firewood + ".json"), "{ \"parent\": \"epos:item/template_firewood\", " + bare + " }");
            write(models.resolve("item/" + plank + ".json"), "{ \"parent\": \"epos:item/template_plank\", \"textures\": { \"particle\": \""
                    + wood.boards() + "\", \"planks\": \"" + wood.boards() + "\" } }");
            flat(resources, firewood);
            flat(resources, plank);
            if (!wood.charred()) {
                bark(resources, wood, cuts);
                barked(wood).forEach(log -> barks.add(chop(log, wood.id() + "_bark", LEAST_BARK, MOST_BARK)));
            }
            for (int piece = 1; piece <= PILE; piece++) {
                write(models.resolve("block/" + firewood + "_" + piece + ".json"),
                        "{ \"parent\": \"epos:block/template_firewood_" + piece + "\", " + bare + " }");
                if (!wood.charred()) {
                    write(models.resolve("block/" + wood.id() + "_bark_" + piece + ".json"), roll(wood, piece - 1));
                }
            }
            pile(resources, firewood);
            write(resources.resolve("data/epos/recipe/" + wood.id() + "_planks_from_plank.json"),
                    "{ \"type\": \"minecraft:crafting_shaped\", \"category\": \"building\", \"group\": \"planks\", \"pattern\": [\"PP\", \"PP\"], "
                            + "\"key\": { \"P\": \"epos:" + plank + "\" }, \"result\": { \"id\": \"" + wood.planks() + "\", \"count\": 1 } }");
            for (String log : wood.own() ? List.of(wood.log(), wood.stripped()) : List.of(wood.logs())) {
                chops.add(chop(log, firewood, FIREWOOD_PER_LOG, FIREWOOD_PER_LOG));
            }
            chops.add(chop("epos:" + firewood, plank, 1, PLANKS_PER_FIREWOOD));
            hews.add("  \"" + wood.stripped() + "\": \"epos:" + stump + "\"");
            if (wood.own()) {
                strips.add("  \"" + wood.log() + "\": { \"stripped_block\": \"" + wood.stripped() + "\" }");
            }
        }
        write(resources.resolve("data/epos/data_maps/item/chops_into.json"), values(chops));
        write(resources.resolve("data/epos/data_maps/block/hews_into.json"), values(hews));
        write(resources.resolve("data/epos/data_maps/block/bark.json"), values(barks));
        write(resources.resolve("assets/minecraft/atlases/items.json"), "{ \"sources\": [\n" + String.join(",\n", cuts) + "\n] }");
        write(resources.resolve("data/neoforge/data_maps/block/strippables.json"), values(strips));
        charring(resources);
        shared(resources);
    }

    private static void charring(Path resources) throws IOException {
        List<String> turns = new ArrayList<>();
        List.of("#minecraft:bamboo_blocks", "#minecraft:logs_that_burn").forEach(logs -> turns.add(into(logs, "charred_log")));
        List.of("#c:stripped_logs", "#c:stripped_woods").forEach(logs -> turns.add(into(logs, "stripped_charred_log")));
        SHAPES.forEach((tag, shape) -> turns.add(into("#minecraft:" + tag, "charred_planks" + shape)));
        woods().stream().filter(wood -> !wood.charred() && !NETHER.contains(wood.id())).forEach(wood -> FURNITURE.forEach(piece -> turns.add(into("epos:" + wood.id() + "_" + piece, "charred_" + piece))));
        write(resources.resolve("data/epos/data_maps/block/charring.json"), values(turns));
    }

    private static String into(String from, String to) {
        return "  \"" + from + "\": { \"into\": \"epos:" + to + "\" }";
    }

    private static void shared(Path resources) throws IOException {
        List<Wood> own = woods().stream().filter(Wood::own).toList();
        for (Map.Entry<String, String> shape : SHAPES.entrySet()) {
            tag(resources, "minecraft:" + shape.getKey(), own.stream().map(wood -> wood.planks() + shape.getValue()).toList());
        }
        tag(resources, "c:stripped_logs", own.stream().map(Wood::stripped).toList());
        tag(resources, "c:charred_logs", List.of("epos:charred_log", "epos:stripped_charred_log"));
        tag(resources, "c:charred_planks", List.of("epos:charred_planks"));
        List<String> charred = new ArrayList<>(List.of("#c:charred_logs", "#c:charred_planks", "epos:charred_firewood"));
        SHAPES.values().stream().filter(shape -> !shape.isEmpty()).forEach(shape -> charred.add("epos:charred_planks" + shape));
        FURNITURE.forEach(piece -> charred.add("epos:charred_" + piece));
        tag(resources, CHARRED_WOOD, charred);
        write(resources.resolve("data/epos/tags/block/nether_wood.json"), "{ \"values\": [" + NETHER.stream()
                .flatMap(wood -> Stream.of("beam", "chopping_block").map(piece -> "\"epos:" + wood + "_" + piece + "\""))
                .collect(Collectors.joining(", ")) + "] }");
        write(resources.resolve("data/minecraft/tags/item/non_flammable_wood.json"), "{ \"values\": [\"#" + CHARRED_WOOD + "\"] }");
        for (String kind : List.of("block", "item")) {
            Path burning = resources.resolve("data/minecraft/tags/" + kind + "/logs_that_burn.json");
            if (Files.exists(burning)) {
                Files.writeString(burning, Files.readString(burning).replaceAll("\"epos:(stripped_)?charred_log\"\\s*,\\s*|,\\s*\"epos:(stripped_)?charred_log\"", ""), StandardCharsets.UTF_8);
            }
        }
    }

    private static void tag(Path resources, String id, List<String> values) throws IOException {
        String[] name = id.split(":");
        for (String kind : List.of("block", "item")) {
            write(resources.resolve("data/" + name[0] + "/tags/" + kind + "/" + name[1] + ".json"),
                    "{ \"values\": [\n  \"" + String.join("\",\n  \"", values) + "\"\n] }");
        }
    }

    private static String chop(String from, String to, int min, int max) {
        return "  \"" + from + "\": { \"result\": \"epos:" + to + "\", \"min\": " + min + ", \"max\": " + max + " }";
    }

    private static String values(List<String> lines) {
        return "{ \"values\": {\n" + String.join(",\n", lines) + "\n} }";
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
