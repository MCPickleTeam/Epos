package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class VatBlocks {
    private static final double EIGHTH = Math.tan(Math.PI / 8);
    private static final double MIDDLE = 8;
    private static final int ROWS = 4;
    private static final List<String> KETTLES = List.of("copper", "bronze");

    private VatBlocks() {
    }

    public enum Entry implements BlockDefinition {
        VAT("vat", "epos:vat", "minecraft:oak_planks", 2.0F, MineableTool.AXE),
        COPPER_KETTLE("copper_kettle", "epos:kettle", "minecraft:copper_block", 2.0F, MineableTool.PICKAXE),
        BRONZE_KETTLE("bronze_kettle", "epos:kettle", "minecraft:copper_block", 2.0F, MineableTool.PICKAXE);

        private final String id;
        private final String factory;
        private final String base;
        private final float hardness;
        private final MineableTool tool;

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
            return BlockEntry.builder(id).factory(factory).ownModel().baseBlock(base).strength(hardness, hardness * 2)
                    .mineableWith(tool).dropSelf().creativeTab(CatalogTabs.MATERIALS_IAF).build();
        }
    }

    public enum Liquids implements ItemDefinition {
        LYE("lye", "Bucket of Lye", "Відро лугу"),
        TANNIN("tannin", "Bucket of Tanning Liquor", "Відро дубильного розчину"),
        BRINE("brine", "Bucket of Brine", "Відро розсолу"),
        PINE_TAR("pine_tar", "Bucket of Pine Tar", "Відро смоли"),
        BIRCH_TAR("birch_tar", "Bucket of Birch Tar", "Відро дьогтю");

        private final String id;
        private final String english;
        private final String ukrainian;

        Liquids(String id, String english, String ukrainian) {
            this.id = id;
            this.english = english;
            this.ukrainian = ukrainian;
        }

        @Override
        public ItemEntry toItemEntry() {
            return ItemEntry.builder(id + "_bucket").factory("epos:liquid_bucket").stack(1).ownItemModel().tab(CatalogTabs.MATERIALS_IAF)
                    .name("en_us", english).name("uk_ua", ukrainian).build();
        }
    }

    private static String box(double x1, double y1, double z1, double x2, double y2, double z2, boolean turned, String texture, double u) {
        double wide = Math.min(16, x2 - x1);
        double deep = Math.min(16, z2 - z1);
        double low = Math.max(0, 16 - (y2 - Math.floor(y1 / 16) * 16));
        double high = Math.min(16, low + y2 - y1);
        double left = Math.min(u, 16 - wide);
        String faces = Stream.of("north", "south", "east", "west", "up", "down").map(side -> {
            boolean flat = side.equals("up") || side.equals("down");
            boolean across = side.equals("east") || side.equals("west");
            double from = across ? Math.min(z1 < 0 ? 0 : z1, 16 - deep) : left;
            double top = flat ? Math.max(0, Math.min(z1, 16 - deep)) : low;
            return String.format(Locale.ROOT, "\"%s\": { \"uv\": [%.2f, %.2f, %.2f, %.2f], \"texture\": \"#%s\" }", side, from, top,
                    from + (across ? deep : wide), flat ? top + deep : high, texture);
        }).collect(Collectors.joining(", "));
        return String.format(Locale.ROOT, "  { \"from\": [%.3f, %.3f, %.3f], \"to\": [%.3f, %.3f, %.3f]%s, \"faces\": { %s } }", x1, y1, z1, x2, y2, z2,
                turned ? ", \"rotation\": { \"origin\": [8, 8, 8], \"axis\": \"y\", \"angle\": 45 }" : "", faces);
    }

    private static List<String> ring(double radius, double thick, double low, double high, String texture) {
        List<String> walls = new ArrayList<>();
        double half = radius * EIGHTH;
        for (boolean turned : new boolean[] {false, true}) {
            double u = turned ? 8 : 1;
            double edge = turned ? 0.01 : 0;
            walls.add(box(MIDDLE - half, low + edge, MIDDLE - radius, MIDDLE + half, high - edge, MIDDLE - radius + thick, turned, texture, u));
            walls.add(box(MIDDLE - half, low + edge, MIDDLE + radius - thick, MIDDLE + half, high - edge, MIDDLE + radius, turned, texture, u + 2));
            walls.add(box(MIDDLE - radius, low + edge, MIDDLE - half, MIDDLE - radius + thick, high - edge, MIDDLE + half, turned, texture, u));
            walls.add(box(MIDDLE + radius - thick, low + edge, MIDDLE - half, MIDDLE + radius, high - edge, MIDDLE + half, turned, texture, u));
        }
        return walls;
    }

    private static List<String> disc(double radius, double low, double high, String texture) {
        List<String> rows = new ArrayList<>();
        double half = radius * EIGHTH;
        double step = (radius - half) / ROWS;
        rows.add(box(MIDDLE - radius, low, MIDDLE - half, MIDDLE + radius, high, MIDDLE + half, false, texture, 0));
        for (int row = 1; row <= ROWS; row++) {
            double reach = radius - step * (row - 1);
            double near = half + step * (row - 1);
            rows.add(box(MIDDLE - reach, low, MIDDLE - near - step, MIDDLE + reach, high, MIDDLE - near, false, texture, 0));
            rows.add(box(MIDDLE - reach, low, MIDDLE + near, MIDDLE + reach, high, MIDDLE + near + step, false, texture, 0));
        }
        return rows;
    }

    private static String model(Map<String, String> textures, List<String> elements) {
        return "{ \"parent\": \"minecraft:block/block\", \"textures\": { " + textures.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(texture -> "\"" + texture.getKey() + "\": \"" + texture.getValue() + "\"").collect(Collectors.joining(", "))
                + " }, \"elements\": [\n" + String.join(",\n", elements) + "\n] }";
    }

    private static void vat(Path resources) throws IOException {
        Map<String, String> textures = Map.of("particle", "epos:block/vat_side", "side", "epos:block/vat_side", "tar", "minecraft:block/brown_terracotta", "hoop", "epos:block/vat_hoop", "planks", "epos:block/vat_planks");
        List<String> open = new ArrayList<>(ring(7, 1.2, 0, 16, "side"));
        open.addAll(ring(7.3, 0.4, 2.5, 4, "hoop"));
        open.addAll(ring(7.3, 0.4, 12, 13.5, "hoop"));
        open.addAll(disc(6, 0.5, 1.5, "planks"));
        write(resources, "models/block/vat", model(textures, open));
        List<String> closed = new ArrayList<>(open);
        closed.addAll(disc(6, 14, 15, "planks"));
        closed.add(box(7, 15, 3, 9, 16, 13, false, "side", 4));
        write(resources, "models/block/vat_closed", model(textures, closed));
        List<String> sealed = new ArrayList<>(closed);
        sealed.addAll(ring(5.9, 0.8, 14.9, 15.4, "tar"));
        write(resources, "models/block/vat_sealed", model(textures, sealed));
        write(resources, "blockstates/vat", "{ \"variants\": { \"closed=false\": { \"model\": \"epos:block/vat\" }, "
                + "\"closed=true,sealed=false\": { \"model\": \"epos:block/vat_closed\" }, "
                + "\"closed=true,sealed=true,axis=y\": { \"model\": \"epos:block/vat_sealed\" }, "
                + "\"closed=true,sealed=true,axis=z\": { \"model\": \"epos:block/vat_sealed\", \"x\": 90 }, "
                + "\"closed=true,sealed=true,axis=x\": { \"model\": \"epos:block/vat_sealed\", \"x\": 90, \"y\": 90 } } }");
        write(resources, "items/vat", "{ \"model\": { \"type\": \"minecraft:select\", \"property\": \"minecraft:block_state\", \"block_state_property\": \"sealed\", "
                + "\"cases\": [{ \"when\": \"true\", \"model\": { \"type\": \"minecraft:model\", \"model\": \"epos:block/vat_sealed\" } }], "
                + "\"fallback\": { \"type\": \"minecraft:select\", \"property\": \"minecraft:block_state\", \"block_state_property\": \"closed\", "
                + "\"cases\": [{ \"when\": \"true\", \"model\": { \"type\": \"minecraft:model\", \"model\": \"epos:block/vat_closed\" } }], "
                + "\"fallback\": { \"type\": \"minecraft:model\", \"model\": \"epos:block/vat\" } } } }");
    }

    private static void kettle(Path resources, String metal) throws IOException {
        String id = metal + "_kettle";
        Map<String, String> textures = Map.of("particle", "epos:block/" + id, "metal", "epos:block/" + id, "iron", "epos:block/kettle_iron");
        List<String> pot = new ArrayList<>(disc(4.2, 0, 0.8, "metal"));
        pot.addAll(ring(5.4, 1.5, 0.8, 2, "metal"));
        pot.addAll(ring(6, 0.8, 2, 7.5, "metal"));
        pot.addAll(ring(5.3, 0.8, 7.5, 8.7, "metal"));
        pot.addAll(ring(6.2, 1.2, 8.7, 9.6, "metal"));
        pot.add(box(1, 6.4, 5.8, 1.9, 7.2, 10.2, false, "iron", 4));
        pot.add(box(14.1, 6.4, 5.8, 15, 7.2, 10.2, false, "iron", 4));
        write(resources, "models/block/" + id, model(textures, pot));
        List<String> stood = new ArrayList<>(pot);
        for (double x : new double[] {2.4, 12.8}) {
            for (double z : new double[] {2.4, 12.8}) {
                stood.add(box(x, 0, z, x + 0.8, 8.4, z + 0.8, false, "iron", 4));
                stood.add(box(x, -16, z, x + 0.8, 0, z + 0.8, false, "iron", 4));
            }
        }
        for (double at : new double[] {2.4, 12.8}) {
            stood.add(box(3.2, 1.1, at + 0.1, 12.8, 1.7, at + 0.7, false, "iron", 3));
            stood.add(box(at + 0.1, 1.1, 3.2, at + 0.7, 1.7, 12.8, false, "iron", 3));
        }
        write(resources, "models/block/" + id + "_stand", model(textures, stood));
        write(resources, "blockstates/" + id, "{ \"variants\": { \"stand=false\": { \"model\": \"epos:block/" + id + "\" }, \"stand=true\": { \"model\": \"epos:block/" + id + "_stand\" } } }");
        write(resources, "items/" + id, "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"epos:block/" + id + "\" } }");
    }

    public static void generate(Path resources) throws IOException {
        vat(resources);
        for (String metal : KETTLES) {
            kettle(resources, metal);
        }
        for (Liquids liquid : Liquids.values()) {
            write(resources, "items/" + liquid.id + "_bucket", "{ \"model\": { \"type\": \"neoforge:fluid_container\", \"fluid\": \"epos:" + liquid.id
                    + "\", \"textures\": { \"base\": \"minecraft:item/bucket\", \"fluid\": \"neoforge:item/mask/bucket_fluid\" } } }");
        }
    }

    private static void write(Path resources, String name, String json) throws IOException {
        Path file = resources.resolve("assets/epos/" + name + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
