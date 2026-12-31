package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

record Palisade(Style style, List<double[]> hull, List<Front> fronts, double middleX, double middleZ, int beds, long seed) {
    private static final int SHALLOW = 6;
    private static final int UPHILL = 2;
    private static final int ABUT = 5;
    private static final int REACH = 4;
    private static final double BREACH = 5.0;
    private static final double GATE = 0.8;
    private static final double POST = 2.2;
    private static final int LINTEL = 6;
    private static final int WING = 4;
    private static final int SLOPE = 3;
    private static final int PUSH = 32;
    private static final int DITCH = 2;
    private static final int BED = 16;
    private static final double BED_GAP = 0.8;
    private static final double ROAD_GAP = 1.3;
    private static final double STRUT_GAP = 3.0;
    private static final double PATCH = 4.0;
    private static final double OUTSIDE = -64.0;
    private static final double WING_ROAD = 3.0;
    private static final int WING_GATE = 2;
    private static final int WING_BEDS = 2;
    private static final int SAMPLES = 3;

    private record Front(BoundingBox box, Direction outward) {
        double out(int x, int z) {
            return Math.hypot(Math.max(0, Math.max(box.minX() - x, x - box.maxX())), Math.max(0, Math.max(box.minZ() - z, z - box.maxZ())));
        }
    }

    static Palisade around(Style style, List<YardPlan> yards, long seed) {
        List<double[]> corners = new ArrayList<>();
        for (YardPlan yard : yards) {
            if (yard.building().mound().flatMap(Mound::ditch).isPresent()) {
                int front = yard.building().depth() / 2 + yard.building().apart();
                int side = Math.max(1, yard.building().width() / 2 - style.margin() - ABUT);
                for (int corner = 0; corner < 4; corner++) {
                    BlockPos at = yard.at((corner % 2 * 2 - 1) * side, corner < 2 ? yard.building().depth() / 2 - REACH : front);
                    corners.add(new double[]{at.getX(), at.getZ()});
                }
                continue;
            }
            int half = yard.building().half() + 1 + yard.building().apart() / 2;
            for (int side = 0; side < 4; side++) {
                corners.add(new double[]{yard.x() + (side % 2 * 2 - 1) * half, yard.z() + (side / 2 * 2 - 1) * half});
            }
        }
        List<double[]> hull = hull(corners);
        double perimeter = 0.0;
        for (int i = 0; i < hull.size(); i++) {
            double[] next = hull.get((i + 1) % hull.size());
            perimeter += Math.hypot(next[0] - hull.get(i)[0], next[1] - hull.get(i)[1]);
        }
        return new Palisade(style, hull, List.of(), hull.stream().mapToDouble(at -> at[0]).average().orElse(0.0),
                hull.stream().mapToDouble(at -> at[1]).average().orElse(0.0),
                Math.max(4, (int) ((perimeter + style.margin() * Mth.TWO_PI) / BED)), seed);
    }

    private static List<double[]> hull(List<double[]> points) {
        List<double[]> sorted = new ArrayList<>(points);
        sorted.sort(Comparator.<double[]>comparingDouble(at -> at[0]).thenComparingDouble(at -> at[1]));
        List<double[]> hull = new ArrayList<>();
        for (int pass = 0; pass < 2; pass++) {
            int base = hull.size();
            for (double[] at : pass == 0 ? sorted : sorted.reversed()) {
                while (hull.size() >= base + 2 && turn(hull.get(hull.size() - 2), hull.getLast(), at) <= 0.0) {
                    hull.removeLast();
                }
                hull.add(at);
            }
            hull.removeLast();
        }
        return hull;
    }

    private static double turn(double[] a, double[] b, double[] c) {
        return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    }

    Palisade fronted(List<Street> streets) {
        if (style.gate().isEmpty()) {
            return this;
        }
        int half = style.gate().get().width() / 2 + WING;
        List<Front> found = new ArrayList<>();
        for (Street street : streets) {
            int at = street.away() > 0.0 ? -1 : crossing(street);
            if (at >= 0) {
                Router.Point point = street.points().get(at);
                Direction outward = facing(street, at);
                Direction side = outward.getClockWise();
                int most = -PUSH;
                for (int across = -half; across <= half; across++) {
                    int ahead = PUSH;
                    while (ahead > most && hulled(point.x() + side.getStepX() * across + outward.getStepX() * ahead,
                            point.z() + side.getStepZ() * across + outward.getStepZ() * ahead) > 0.0) {
                        ahead--;
                    }
                    most = Math.max(most, ahead);
                }
                BlockPos middle = new BlockPos(point.x(), 0, point.z());
                found.add(new Front(BoundingBox.fromCorners(middle.relative(outward, most).relative(side, half),
                        middle.relative(outward, most - half * 2).relative(side, -half)), outward));
            }
        }
        return new Palisade(style, hull, List.copyOf(found), middleX, middleZ, beds, seed);
    }

    private int crossing(Street street) {
        int at = street.points().size() - 1;
        if (at < 0 || out(street.points().get(at).x(), street.points().get(at).z()) <= style.margin()) {
            return -1;
        }
        while (at >= 0 && out(street.points().get(at).x(), street.points().get(at).z()) > style.margin()) {
            at--;
        }
        return at;
    }

    private Direction facing(Street street, int at) {
        Router.Point point = street.points().get(at);
        double[] heading = street.heading(at);
        double wallX = hulled(point.x() + SLOPE, point.z()) - hulled(point.x() - SLOPE, point.z());
        double wallZ = hulled(point.x(), point.z() + SLOPE) - hulled(point.x(), point.z() - SLOPE);
        double length = Math.max(1.0E-6, Math.hypot(wallX, wallZ));
        return Direction.getApproximateNearest(wallX / length + heading[0], 0.0, wallZ / length + heading[1]);
    }

    private double out(int x, int z) {
        double best = hulled(x, z);
        for (Front front : fronts) {
            best = Math.min(best, front.out(x, z));
        }
        return best;
    }

    private double hulled(int x, int z) {
        double[] at = {x, z};
        double best = Double.MAX_VALUE;
        boolean inside = true;
        for (int i = 0; i < hull.size(); i++) {
            double[] a = hull.get(i);
            double[] b = hull.get((i + 1) % hull.size());
            inside &= turn(a, b, at) >= 0.0;
            double dx = b[0] - a[0];
            double dz = b[1] - a[1];
            double t = Math.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / Math.max(1.0E-6, dx * dx + dz * dz), 0.0, 1.0);
            best = Math.min(best, Math.hypot(a[0] + dx * t - x, a[1] + dz * t - z));
        }
        return inside ? 0.0 : best;
    }

    private boolean rim(int x, int z) {
        if (out(x, z) > style.margin()) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (out(x + dx, z + dz) > style.margin()) {
                    return true;
                }
            }
        }
        return false;
    }

    private double bed(int x, int z) {
        return (Math.atan2(z - middleZ, x - middleX) / (Math.PI * 2.0) + 0.5) * beds;
    }

    private RandomSource random(int bed) {
        return RandomSource.create(seed ^ Mth.getSeed(bed, 7, beds));
    }

    private boolean sown(int x, int z, double out) {
        return out > apron() && out <= skirt()
                && random(Mth.floor(bed(x, z)) % beds).nextFloat() < style.gardenChance();
    }

    int apron() {
        return style.margin() + style.rampart().map(Rampart::outward).orElse(DITCH);
    }

    double ground(int x, int z, double ground) {
        return style.rampart().isEmpty() ? ground : ground + style.rampart().get().rise(out(x, z) - style.margin());
    }

    List<Camp> gates(List<Street> streets, Terrain terrain) {
        List<Camp> gates = new ArrayList<>();
        if (style.gate().isEmpty()) {
            return gates;
        }
        Layout layout = style.gate().get().built(RandomSource.create(seed));
        for (Street street : streets) {
            int at = crossing(street);
            if (at < 0) {
                continue;
            }
            Router.Point point = street.points().get(at);
            Direction inward = fronts.stream().filter(front -> front.out(point.x(), point.z()) <= style.margin() + 1.0)
                    .min(Comparator.comparingDouble(front -> front.out(point.x(), point.z()))).map(Front::outward)
                    .orElseGet(() -> facing(street, at)).getOpposite();
            if (!terrain.wet(point.x(), point.z()) && gates.stream().noneMatch(other -> other.near(point.x(), point.z(), layout.width()))) {
                gates.add(new Camp(layout, new BlockPos(point.x(), point.y(), point.z()).relative(inward, -(layout.depth() / 2)), inward));
            }
        }
        return List.copyOf(gates);
    }

    boolean guards(int x, int z, int reach) {
        return out(x, z) <= apron() + reach;
    }

    int skirt() {
        return apron() + style.garden();
    }

    boolean takes(int x, int z) {
        double out = out(x, z);
        return out <= apron() || sown(x, z, out);
    }

    void claim(Lanes lanes) {
        for (int index = 0; index < lanes.size(); index++) {
            if (takes(lanes.x(index), lanes.z(index))) {
                lanes.claim(index, Math.max(1.0, lanes.depth(lanes.x(index), lanes.z(index))));
            }
        }
    }

    void build(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, Lanes lanes, List<Fields.Crop> gardens,
               Optional<Ruin> ruin, List<Camp> gates, Plots plots, BoundingBox area) {
        Optional<Wing> wing = ruin.isPresent() ? Optional.empty() : style.gallery().map(gallery -> new Wing(this, gallery, terrain, lanes, gates, plots, new HashMap<>()));
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                if (plots.built(x, z)) {
                    continue;
                }
                RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 8, z));
                if (wing.isPresent() && wing.get().gallery().build(level, terrain, random, wing.get(), x, z)) {
                    continue;
                }
                if (terrain.wet(x, z)) {
                    if (rim(x, z) && terrain.deckY() - terrain.top(x, z) <= SHALLOW) {
                        wall(level, terrain, random, ruin, gates, plots, x, z, lanes.edge(x, z));
                    }
                    continue;
                }
                double out = out(x, z);
                if (lanes.edge(x, z) >= ROAD_GAP) {
                    bare(level, terrain, random, x, z, out - style.margin());
                }
                if (rim(x, z)) {
                    wall(level, terrain, random, ruin, gates, plots, x, z, lanes.edge(x, z));
                } else if (out < style.margin() && ruin.isEmpty() && lanes.edge(x, z) >= STRUT_GAP) {
                    strut(level, terrain, random, gates, x, z);
                } else if (lanes.edge(x, z) >= ROAD_GAP && sown(x, z, out)) {
                    garden(level, generator, terrain, random, gardens, x, z);
                }
            }
        }
    }

    private record Wing(Palisade wall, Gallery gallery, Terrain terrain, Lanes lanes, List<Camp> gates, Plots plots,
                        Map<Integer, Integer> levels) implements Gallery.Run {
        @Override
        public double inside(int x, int z) {
            return open(x, z) ? wall.style.margin() - wall.out(x, z) : OUTSIDE;
        }

        private boolean open(int x, int z) {
            return level(x, z) != Gallery.NONE && !terrain.wet(x, z) && lanes.edge(x, z) >= WING_ROAD
                    && gates.stream().noneMatch(gate -> gate.near(x, z, WING_GATE)) && !plots.built(x, z);
        }

        @Override
        public int level(int x, int z) {
            return levels.computeIfAbsent(Mth.floor(wall.bed(x, z)) % wall.beds, this::even);
        }

        private int even(int bed) {
            if (wall.random(-1 - bed / WING_BEDS).nextFloat() >= gallery.chance()) {
                return Gallery.NONE;
            }
            int[] tops = new int[SAMPLES];
            for (int i = 0; i < SAMPLES; i++) {
                double angle = ((bed + (i + 0.5) / SAMPLES) / wall.beds - 0.5) * Math.PI * 2.0;
                int far = 0;
                while (wall.out(at(wall.middleX, Math.cos(angle), far), at(wall.middleZ, Math.sin(angle), far)) < wall.style.margin() - gallery.depth() / 2.0) {
                    far++;
                }
                tops[i] = terrain.top(at(wall.middleX, Math.cos(angle), far), at(wall.middleZ, Math.sin(angle), far));
            }
            return gallery.level(tops);
        }

        private static int at(double middle, double way, int far) {
            return Mth.floor(middle + way * far);
        }

        @Override
        public double door(int x, int z) {
            double at = wall.bed(x, z);
            return Math.abs(at - Math.floor(at) - 0.5) * Math.hypot(x - wall.middleX, z - wall.middleZ) * Math.PI * 2.0 / wall.beds;
        }
    }

    private void bare(WorldGenLevel level, Terrain terrain, RandomSource random, int x, int z, double beyond) {
        Optional<RoadStyle.Patch> soil = style.rampart().filter(rampart -> rampart.covers(beyond)).flatMap(Rampart::soil);
        BlockPos ground = soil.filter(patch -> Ruin.wear(level.getSeed(), x / PATCH, z / PATCH) < patch.chance()).isEmpty() ? null
                : Fields.soil(level, terrain, x, z);
        if (ground != null) {
            level.setBlock(ground, soil.get().blocks().getState(level, random, ground), 2);
        }
    }

    private void strut(WorldGenLevel level, Terrain terrain, RandomSource random, List<Camp> gates, int x, int z) {
        if (style.strut().isEmpty() || gates.stream().anyMatch(gate -> gate.near(x, z, 1))) {
            return;
        }
        Strut strut = style.strut().get();
        for (Direction way : Direction.Plane.HORIZONTAL) {
            if (Math.floorMod(way.getAxis() == Direction.Axis.X ? z : x, strut.every()) != 0) {
                continue;
            }
            boolean near = rim(x + way.getStepX(), z + way.getStepZ());
            if (!near && !rim(x + way.getStepX() * 2, z + way.getStepZ() * 2)) {
                continue;
            }
            BlockPos foot = new BlockPos(x, terrain.found(level, x, z) + 1, z);
            if (near) {
                level.setBlock(foot, strut.post().getState(level, random, foot), 2);
            }
            BlockPos lean = near ? foot.above() : foot;
            level.setBlock(lean, Room.rotated(strut.slope().getState(level, random, lean), way), 2);
            return;
        }
    }

    private void wall(WorldGenLevel level, Terrain terrain, RandomSource random, Optional<Ruin> ruin, List<Camp> gates, Plots plots, int x, int z,
                      double road) {
        if (gates.stream().anyMatch(gate -> gate.near(x, z, 0)) || ruin.isPresent() && road <= GATE) {
            return;
        }
        double wear = ruin.isEmpty() ? 1.0 : Ruin.wear(level.getSeed(), x / BREACH, z / BREACH);
        double breach = ruin.map(Ruin::breach).orElse(0.0F);
        int lost = ruin.isEmpty() ? 0 : wear < breach ? style.height() - random.nextInt(2) : random.nextInt(2);
        int bed = terrain.found(level, x, z);
        int ground = Math.max(bed, terrain.deckY() - 1);
        Pole pole = style.wall().getRandomOrThrow(random);
        if (road <= GATE && gates.stream().anyMatch(gate -> gate.near(x, z, LINTEL))) {
            return;
        }
        int uphill = ground;
        for (int dx = -UPHILL; dx <= UPHILL; dx++) {
            for (int dz = -UPHILL; dz <= UPHILL; dz++) {
                uphill = Math.max(uphill, (int) Math.round(plots.ground(terrain, x + dx, z + dz, terrain.top(x + dx, z + dz))));
            }
        }
        int top = Math.min(uphill, ground + style.height()) + style.height() - lost + (road <= POST ? 1 : 0);
        for (int y = road <= GATE ? top : bed + 1; y <= top; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            int up = y - ground;
            BlockStateProvider blocks = style.foot().filter(foot -> up <= foot.height()).map(Foot::blocks).orElse(pole.block());
            level.setBlock(pos, blocks.getState(level, random, pos), 2);
        }
        if (pole.tip().isPresent() && ruin.isEmpty() && road > POST) {
            BlockPos pos = new BlockPos(x, top + 1, z);
            level.setBlock(pos, pole.tip().get().getState(level, random, pos), 2);
        }
    }

    private void garden(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, RandomSource random,
                        List<Fields.Crop> gardens, int x, int z) {
        double at = bed(x, z);
        double share = at - Math.floor(at);
        double width = Math.hypot(x - middleX, z - middleZ) * Math.PI * 2.0 / beds;
        BlockPos ground = Fields.soil(level, terrain, x, z);
        if (ground == null || Math.min(share, 1.0 - share) * width < BED_GAP) {
            return;
        }
        RandomSource own = random(Mth.floor(at) % beds);
        own.nextFloat();
        Fields.crop(level, generator, random, gardens.get(own.nextInt(gardens.size())), ground,
                Mth.floor(own.nextBoolean() ? at * width : out(x, z)));
    }

    public record Style(IntProvider frontage, int margin, int height, WeightedList<Pole> wall, int garden,
                        float gardenChance, Optional<Rampart> rampart, Optional<Layout> gate, Optional<Strut> strut,
                        Optional<Foot> foot, Optional<Gallery> gallery) {
        static final Codec<Style> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                IntProviders.codec(8, 128).fieldOf("frontage").forGetter(Style::frontage),
                Codec.intRange(2, 16).fieldOf("margin").forGetter(Style::margin),
                Codec.intRange(1, 8).fieldOf("height").forGetter(Style::height),
                Pole.WALL.fieldOf("wall").forGetter(Style::wall),
                Codec.intRange(0, 32).fieldOf("garden").forGetter(Style::garden),
                Codec.floatRange(0.0F, 1.0F).fieldOf("garden_chance").forGetter(Style::gardenChance),
                Rampart.CODEC.optionalFieldOf("rampart").forGetter(Style::rampart),
                Layout.CODEC.optionalFieldOf("gate").forGetter(Style::gate),
                Strut.CODEC.optionalFieldOf("strut").forGetter(Style::strut),
                Foot.CODEC.optionalFieldOf("foot").forGetter(Style::foot),
                Gallery.CODEC.optionalFieldOf("gallery").forGetter(Style::gallery)
        ).apply(instance, Style::new));
    }

    public record Foot(int height, BlockStateProvider blocks) {
        static final Codec<Foot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, 8).fieldOf("height").forGetter(Foot::height),
                BlockStateProvider.CODEC.fieldOf("blocks").forGetter(Foot::blocks)
        ).apply(instance, Foot::new));
    }

    public record Pole(BlockStateProvider block, Optional<BlockStateProvider> tip) {
        private static final Codec<Pole> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("block").forGetter(Pole::block),
                BlockStateProvider.CODEC.optionalFieldOf("tip").forGetter(Pole::tip)
        ).apply(instance, Pole::new));
        static final Codec<WeightedList<Pole>> WALL = Codec.withAlternative(WeightedList.nonEmptyCodec(CODEC),
                BlockStateProvider.CODEC, block -> WeightedList.of(new Pole(block, Optional.empty())));
    }

    public record Rampart(int height, int ditch, Optional<RoadStyle.Patch> soil) {
        static final Codec<Rampart> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, 6).fieldOf("height").forGetter(Rampart::height),
                Codec.intRange(0, 6).optionalFieldOf("ditch", 0).forGetter(Rampart::ditch),
                RoadStyle.Patch.CODEC.optionalFieldOf("soil").forGetter(Rampart::soil)
        ).apply(instance, Rampart::new));

        int outward() {
            return height + ditch * 2 + 1;
        }

        boolean covers(double beyond) {
            return beyond > -height - 1.0 && beyond <= outward();
        }

        double rise(double beyond) {
            if (beyond <= 0.0) {
                return Math.max(0.0, height - Math.max(0.0, -1.0 - beyond));
            }
            double bottom = height + ditch;
            return beyond <= bottom ? height - beyond : Math.min(0.0, Math.max(0.0, beyond - bottom - 1.0) - ditch);
        }
    }

    public record Strut(int every, BlockStateProvider post, BlockStateProvider slope) {
        static final Codec<Strut> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(2, 32).fieldOf("every").forGetter(Strut::every),
                BlockStateProvider.CODEC.fieldOf("post").forGetter(Strut::post),
                BlockStateProvider.CODEC.fieldOf("slope").forGetter(Strut::slope)
        ).apply(instance, Strut::new));
    }
}
