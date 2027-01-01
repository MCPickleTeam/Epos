package net.picklejar.epos.worldgen.settlement;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.entity.Gang;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.worldgen.MapDrivenBiomeSource;
import net.picklejar.epos.worldgen.TerrumbraMapData;
import net.picklejar.epos.common.worldgen.DryRivers;
import net.picklejar.epos.worldgen.TerrumbraMapRuntime;
import net.picklejar.epos.worldgen.TerrumbraSurfaceChunkGenerator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public final class Settlements {
    private static final Map<RandomState, Settlements> WORLDS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int LANDING = 16;
    private static final int SPOTS = 12;
    private static final int BANKS = 24;
    private static final double BANK = 10.0;
    private static final int STRIP = 8192;
    private static final int ROAD_STEP = 16;
    private static final int APART = 8192;
    private static final int BRIDGE_GROWTH = 3;
    private static final int KEEP = 6;
    private static final int LANE_STEP = 8;
    private static final int JOIN_STEP = 4;
    private static final int EXITS = 2;
    private static final int LANE_TRIES = 24;
    private static final double LANE_WAIT = 0.3;
    private static final int LANE_LEAST = 45;
    private static final int LANE_ROOM = 44;
    private static final int CLIMB = 384;
    private static final int STRIDE = 8;
    private static final int FOOT_TRIES = 3;
    private static final int FOOT_APART = 48;
    private static final double SERVED = 0.6;
    private static final int CLIMB_STEP = 24;
    private static final double PROMINENT = 2.0;
    private static final double LANE_TURN = 0.45;
    private static final int CACHE = 512;
    private static final int KEPT = 1 << 17;
    private static final int VERGE = 2;
    private static final int NAMESAKES = 8000;
    private static final int TURNS = 8;
    private static final double SAFE = 0.1;
    private static final double OVERRUN = 0.5;
    private static final int WAY_OUT = 4;
    private static final int REGION = 1024;
    private static final int TARGETS = 3;
    private static final int BYPASS = 24;
    private static final double TOLL = 12.0;
    private static final int MEET = 2;
    private static final int HUBS = 2;
    private static final int TOIL_STEP = 48;
    private static final double SWIM = 6.0;
    private static final int CROSSINGS = 4;
    private static final double CROSSINGS_APART = 2.0;
    private static final int GOALS = 8;
    private static final int LOOP_LEAST = 20;
    private static final int LOOP_MOST = 72;
    private static final int LOOP_TRIES = 4;

    private final ChunkGenerator generator;
    private final RandomState randomState;
    private static final int JETTY_STEP = 8;

    private final long seed;
    private final Terrain terrain;
    private final Factions factions;
    private final Map<BuildingType, List<Building>> buildings = new IdentityHashMap<>();
    private final RoadBook book;
    private final Map<Identifier, SettlementType> types;
    private final TreeMap<Identifier, Retreat> retreats;
    private final int mapSize;
    private final int reach;
    private final int far;
    private final int widest;
    private final int crowd;
    private final int sown;
    private final Map<Cell, Optional<Site>> candidates = new ConcurrentHashMap<>();
    private final Map<BlockPos, Boolean> settled = new ConcurrentHashMap<>();
    private final Map<BlockPos, List<Site>> hubs = new ConcurrentHashMap<>();
    private final boolean paved;
    private final Map<Link, FutureTask<Optional<Road>>> highways = cache(CACHE * 2);
    private final Map<BlockPos, FutureTask<Optional<Road>>> paths = cache(CACHE * 4);
    private final Map<BlockPos, FutureTask<Optional<Road>>> links = cache(CACHE * 4);
    private final Map<BlockPos, FutureTask<Optional<Road>>> footpaths = cache(CACHE * 4);
    private final Map<ChunkPos, FutureTask<List<Road>>> trunks = cache(CACHE);
    private final Map<String, FutureTask<List<List<Site>>>> lines = cache(CACHE);
    private final Map<String, FutureTask<Map<String, int[]>>> bounds = cache(CACHE);
    private final Map<String, FutureTask<List<List<Crossing>>>> crossings = cache(CACHE);
    private final Map<ChunkPos, FutureTask<List<Road>>> network = cache(CACHE);
    private final Map<Link, List<Camp>> camps = cache(CACHE);
    private final Map<BlockPos, Boolean> apart = cache(CACHE);
    private final Map<Cell, FutureTask<Optional<Retreat.Place>>> hidden = cache(CACHE * 8);
    private final Map<BlockPos, Plan> plans = cache(CACHE);
    private final Map<Turned, Trail> turned = cache(CACHE);
    private final Map<BlockPos, List<String>> titles = cache(CACHE);

    public record Site(SettlementType type, SettlementType.Size size, BlockPos centre, long rank, boolean abandoned, boolean burnt) {
        private static final String ABANDONED = "_abandoned";

        public Identifier name() {
            return abandoned ? size.name().withSuffix(ABANDONED) : size.name();
        }

        public Identifier sign() {
            return abandoned ? size.abandonedSign().orElse(size.sign()) : size.sign();
        }

        Optional<Ruin> ruin() {
            return abandoned ? type.ruins().map(ruin -> burnt ? ruin : ruin.unburnt()) : Optional.empty();
        }

        public boolean main() {
            return type.ways().main(size);
        }

        private boolean town() {
            return main() && !abandoned && size.role().kind() == SettlementType.Kind.LARGE;
        }

        private boolean above(Site other) {
            return main() != other.main() ? main() : size.radius() != other.size.radius() ? size.radius() > other.size.radius()
                    : rank != other.rank ? rank > other.rank : centre.compareTo(other.centre) > 0;
        }

        double distance(Site other) {
            return distance(other.centre.getX(), other.centre.getZ());
        }

        public double distance(int x, int z) {
            return Math.hypot(centre.getX() - x, centre.getZ() - z);
        }

        private boolean yields(Site other) {
            return rank < other.rank && distance(other) < size.radius() + other.size.radius()
                    + Math.max(type.placement().gap(), other.type.placement().gap());
        }
    }

    public record Road(Site from, Optional<Site> to, Trail trail, RoadStyle style, boolean main, boolean foot) {
        private static final int LINE_STEP = 24;
        private static final Comparator<Road> ORDER = Comparator.comparing((Road road) -> !road.main).thenComparing(Road::foot)
                .thenComparing(road -> road.from.centre()).thenComparing(Road::end);

        private BlockPos end() {
            Router.Point last = trail.points().getLast();
            return new BlockPos(last.x(), 0, last.z());
        }

        private Link link() {
            return new Link(from.centre(), end());
        }

        public boolean joins(Site site) {
            return from.equals(site) || to.filter(site::equals).isPresent();
        }

        public Optional<Site> other(Site site) {
            return from.equals(site) ? to : Optional.of(from);
        }

        public List<BlockPos> between(int x, int z, int near, int far) {
            return trail.points().stream().filter(point -> {
                double away = Math.hypot(point.x() - x, point.z() - z);
                return away >= near && away <= far;
            }).map(point -> new BlockPos(point.x(), point.y(), point.z())).toList();
        }

        public int[] line() {
            return line(trail);
        }

        private static int[] line(Trail trail) {
            List<Router.Point> points = trail.points();
            int parts = Math.max(1, points.size() / LINE_STEP);
            int[] line = new int[(parts + 1) * 2];
            for (int i = 0; i <= parts; i++) {
                Router.Point point = points.get((points.size() - 1) * i / parts);
                line[i * 2] = point.x();
                line[i * 2 + 1] = point.z();
            }
            return line;
        }

        public boolean crosses(Predicate<ChunkPos> chunks) {
            ChunkPos last = null;
            for (Router.Point point : trail.points()) {
                ChunkPos chunk = new ChunkPos(point.x() >> 4, point.z() >> 4);
                if (!chunk.equals(last) && chunks.test(chunk)) {
                    return true;
                }
                last = chunk;
            }
            return false;
        }
    }

    record Plan(List<Trail> paths, Plots plots, Fields fields, List<Signs.Post> posts, List<Jetty> jetties, List<Camp> gates) {
    }

    private record Cell(Identifier type, int x, int z) {
    }

    private record Link(BlockPos from, BlockPos to) {
    }

    private record Crossing(Site from, Site to) {
        double away(Crossing other) {
            return Math.hypot(from.centre().getX() + to.centre().getX() - other.from.centre().getX() - other.to.centre().getX(),
                    from.centre().getZ() + to.centre().getZ() - other.from.centre().getZ() - other.to.centre().getZ()) / 2.0;
        }
    }

    private Settlements(StructureTemplateManager templates, RegistryAccess registries, ChunkGenerator generator,
                                  RandomState randomState, long seed) {
        this.generator = generator;
        this.randomState = randomState;
        this.seed = seed;
        this.book = RoadBook.of(randomState);
        this.paved = ModConfigs.getGameplay().isRoads();
        this.terrain = new Terrain(randomState, generator.getSeaLevel());
        this.factions = Factions.of(registries);
        Map<Identifier, SettlementType> found = new TreeMap<>();
        TreeMap<Identifier, Retreat> lone = new TreeMap<>();
        if (generator instanceof TerrumbraSurfaceChunkGenerator) {
            registries.lookupOrThrow(SettlementType.REGISTRY).entrySet()
                    .forEach(entry -> found.put(entry.getKey().identifier(), entry.getValue()));
            registries.lookupOrThrow(Retreat.REGISTRY).entrySet()
                    .forEach(entry -> lone.put(entry.getKey().identifier(), entry.getValue()));
        }
        this.types = found;
        this.retreats = lone;
        registries.lookupOrThrow(BuildingType.REGISTRY).listElements()
                .forEach(holder -> buildings.put(holder.value(), Building.load(holder, templates)));
        this.mapSize = generator.getBiomeSource() instanceof MapDrivenBiomeSource source ? source.mapSize() : 1;
        this.reach = found.values().stream().mapToInt(type -> type.pathReach(mapSize)).max().orElse(0);
        this.far = found.values().stream().mapToInt(type -> type.highwayReach(mapSize)).max().orElse(0);
        this.sown = found.values().stream().mapToInt(type -> type.outskirts()).max().orElse(0);
        this.widest = found.values().stream().mapToInt(SettlementType::widest).max().orElse(0);
        this.crowd = widest * 2 + found.values().stream().mapToInt(type -> type.placement().gap()).max().orElse(0);
    }

    private static <K, V> Map<K, V> cache(int limit) {
        return Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > limit;
            }
        });
    }

    private static <K, V> V keep(Map<K, V> cache, K key, Supplier<V> value) {
        V known = cache.get(key);
        if (known == null) {
            known = value.get();
            if (cache.size() >= KEPT) {
                cache.clear();
            }
            cache.put(key, known);
        }
        return known;
    }

    private static <K, V> V remember(Map<K, V> cache, K key, Supplier<V> value) {
        V known = cache.get(key);
        if (known == null) {
            known = value.get();
            cache.put(key, known);
        }
        return known;
    }

    private static <K, V> V once(Map<K, FutureTask<V>> cache, K key, Supplier<V> value) {
        FutureTask<V> own = new FutureTask<>(value::get);
        FutureTask<V> known = cache.putIfAbsent(key, own);
        return Crew.done(known == null ? own : known);
    }

    public static Settlements of(ServerLevel level) {
        return of(level.getServer().getStructureManager(), level.registryAccess(), level.getChunkSource().getGenerator(),
                level.getChunkSource().randomState(), level.getSeed());
    }

    static Settlements of(StructureTemplateManager templates, RegistryAccess registries, ChunkGenerator generator,
                                  RandomState randomState, long seed) {
        return WORLDS.computeIfAbsent(randomState, state -> new Settlements(templates, registries, generator, state, seed));
    }

    public Terrain terrain() {
        return terrain;
    }

    private Optional<Site> candidate(Identifier id, SettlementType type, int cellX, int cellZ) {
        return keep(candidates, new Cell(id, cellX, cellZ), () -> {
            RandomSource random = RandomSource.create(seed ^ Mth.getSeed(cellX, id.toString().hashCode(), cellZ));
            int spacing = type.placement().spacing(mapSize);
            int x = cellX * spacing + random.nextInt(spacing);
            int z = cellZ * spacing + random.nextInt(spacing);
            if (random.nextFloat() >= type.placement().chance() || !welcome(type, x, z)) {
                return Optional.empty();
            }
            SettlementType.Size size = size(type, random);
            if (size.garrison().isPresent() && random.nextFloat() >= strength(type, size.garrison().get(), x, z)) {
                return Optional.empty();
            }
            RandomSource drawn = RandomSource.create(random.nextLong());
            BlockPos bank = drawn.nextFloat() < type.placement().riverside()
                    ? waterfront(type, size, cellX * spacing, cellZ * spacing, spacing, drawn) : null;
            BlockPos centre = bank != null ? bank : spot(type, size, cellX * spacing, cellZ * spacing, spacing, x, z, random);
            if (centre == null) {
                return Optional.empty();
            }
            double peril = peril(type, centre.getX(), centre.getZ());
            return Optional.of(new Site(type, size, centre, random.nextLong(), random.nextFloat() < size.abandoned() * peril,
                    random.nextFloat() < type.ruins().flatMap(Ruin::blaze).map(Ruin.Blaze::chance).orElse(0.0F) * peril));
        });
    }

    private boolean welcome(SettlementType type, int x, int z) {
        return type.biomes().contains(biome(x, z)) || contested(type, x, z);
    }

    private BlockPos spot(SettlementType type, SettlementType.Size size, int fromX, int fromZ, int spacing, int x, int z, RandomSource random) {
        BlockPos high = size.mounted() ? height(type, size, fromX, fromZ, spacing, x, z) : null;
        if (high != null) {
            return high;
        }
        int atX = x;
        int atZ = z;
        for (int look = 0; look < SPOTS; look++) {
            if (terrain.spread(atX, atZ, size.radius() / 3) <= type.layout().maxSlope() * 3 && (look == 0 || welcome(type, atX, atZ))) {
                return new BlockPos(atX, terrain.top(atX, atZ), atZ);
            }
            atX = fromX + random.nextInt(spacing);
            atZ = fromZ + random.nextInt(spacing);
        }
        return null;
    }

    private BlockPos waterfront(SettlementType type, SettlementType.Size size, int fromX, int fromZ, int spacing, RandomSource random) {
        TerrumbraMapData map = TerrumbraMapRuntime.current().map();
        for (int look = 0; look < BANKS; look++) {
            int x = fromX + random.nextInt(spacing);
            int z = fromZ + random.nextInt(spacing);
            DryRivers.River water = map.waterNear(x, z, TerrumbraMapRuntime.current().seed());
            if (water == null || water.distance() < 1.0) {
                continue;
            }
            double out = (water.half() + size.radius() / 3.0 + BANK) / water.distance();
            int atX = Mth.floor(water.x() + (x - water.x()) * out);
            int atZ = Mth.floor(water.z() + (z - water.z()) * out);
            if (atX >= fromX && atZ >= fromZ && atX < fromX + spacing && atZ < fromZ + spacing && welcome(type, atX, atZ)
                    && terrain.spread(atX, atZ, size.radius() / 3) <= type.layout().maxSlope() * 3) {
                return new BlockPos(atX, terrain.top(atX, atZ), atZ);
            }
        }
        return null;
    }

    private BlockPos height(SettlementType type, SettlementType.Size size, int fromX, int fromZ, int spacing, int x, int z) {
        BlockPos best = null;
        double most = PROMINENT;
        for (int atX = Math.max(fromX, x - CLIMB); atX <= Math.min(fromX + spacing - 1, x + CLIMB); atX += CLIMB_STEP) {
            for (int atZ = Math.max(fromZ, z - CLIMB); atZ <= Math.min(fromZ + spacing - 1, z + CLIMB); atZ += CLIMB_STEP) {
                double height = terrain.wet(atX, atZ) ? 0.0 : terrain.prominence(atX, atZ, size.radius() / 3);
                if (height > most && terrain.spread(atX, atZ, size.radius() / 6) <= type.layout().maxSlope() * 3
                        && welcome(type, atX, atZ)) {
                    most = height;
                    best = new BlockPos(atX, terrain.top(atX, atZ), atZ);
                }
            }
        }
        return best;
    }

    private boolean contested(SettlementType type, int x, int z) {
        return type.frontier().filter(frontier -> frontier.biomes().contains(biome(x, z)) && type.faction().filter(faction ->
                factions.influence(faction, pixelX(x), pixelZ(z)) >= frontier.influence()
                        && threat(faction, x, z) >= frontier.threat()).isPresent()).isPresent();
    }

    private double strength(SettlementType type, SettlementType.Garrison garrison, int x, int z) {
        return type.faction().map(faction -> Mth.lerp(factions.influence(faction, pixelX(x), pixelZ(z)), garrison.far(), 1.0)).orElse(1.0);
    }

    private double peril(SettlementType type, int x, int z) {
        return type.faction().map(faction -> Terrain.ease((threat(faction, x, z) - SAFE) / (OVERRUN - SAFE))).orElse(1.0);
    }

    private Customs customs(Site site) {
        SettlementType type = site.type();
        if (type.custom().isEmpty() || site.size().role().kind() == SettlementType.Kind.FORT) {
            return Customs.own(type, site.size());
        }
        double pixelX = pixelX(site.centre().getX());
        double pixelZ = pixelZ(site.centre().getZ());
        List<Customs.Custom> all = new ArrayList<>();
        double own = type.custom().get() + factions.all().keySet().stream().mapToDouble(faction -> factions.influence(faction, pixelX, pixelZ)).sum();
        for (SettlementType other : types.values()) {
            double weight = other == type || other.faction().equals(type.faction()) ? 0.0
                    : other.faction().map(faction -> factions.influence(faction, pixelX, pixelZ)).orElse(0.0);
            Optional<SettlementType.Size> alike = other.sizes().stream().filter(size -> size.role().kind() == site.size().role().kind())
                    .max(Comparator.comparingInt(size -> size.role().share()));
            if (weight > 0.0 && alike.isPresent()) {
                own -= weight;
                all.add(new Customs.Custom(other, alike.get(), weight));
            }
        }
        all.addFirst(new Customs.Custom(type, site.size(), own));
        Customs customs = new Customs(List.copyOf(all));
        return site.size().role().kind() == SettlementType.Kind.SMALL ? customs.settled(RandomSource.create(site.rank())) : customs;
    }

    private double threat(Identifier faction, int x, int z) {
        return factions.threat(faction, pixelX(x), pixelZ(z));
    }

    public double unrest(int x, int z) {
        return factions.unrest(pixelX(x), pixelZ(z));
    }

    public Optional<Identifier> holder(int x, int z) {
        return factions.at(pixelX(x), pixelZ(z)).holds().stream().findFirst().map(Factions.Hold::id);
    }

    private static double pixelX(int x) {
        var map = TerrumbraMapRuntime.current().map().descriptor();
        return (double) (x - map.originX()) / map.blocksPerPixel();
    }

    private static double pixelZ(int z) {
        var map = TerrumbraMapRuntime.current().map().descriptor();
        return (double) (z - map.originZ()) / map.blocksPerPixel();
    }

    private Holder<Biome> biome(int x, int z) {
        return generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(generator.getSeaLevel()),
                QuartPos.fromBlock(z), randomState.sampler());
    }

    private static SettlementType.Size size(SettlementType type, RandomSource random) {
        Map<SettlementType.Kind, Integer> mix = type.placement().mix();
        List<SettlementType.Kind> kinds = Arrays.stream(SettlementType.Kind.values()).filter(mix::containsKey).toList();
        SettlementType.Kind kind = pick(kinds, mix::get, random);
        return pick(type.sizes().stream().filter(size -> size.role().kind() == kind).toList(), size -> size.role().share(), random);
    }

    private static <T> T pick(List<T> all, ToIntFunction<T> share, RandomSource random) {
        int choice = random.nextInt(all.stream().mapToInt(share).sum());
        int index = 0;
        while (choice >= share.applyAsInt(all.get(index))) {
            choice -= share.applyAsInt(all.get(index));
            index++;
        }
        return all.get(index);
    }

    private boolean settled(Site site) {
        int x = site.centre().getX();
        int z = site.centre().getZ();
        return keep(settled, site.centre(), () -> candidates(x - crowd, z - crowd, x + crowd, z + crowd).stream()
                .noneMatch(site::yields));
    }

    public List<Site> near(int x, int z, int distance) {
        List<Site> found = within(x - distance, z - distance, x + distance, z + distance);
        found.removeIf(site -> site.distance(x, z) > distance);
        found.sort(Comparator.comparingDouble((Site site) -> site.distance(x, z)).thenComparing(Site::centre));
        return found;
    }

    public List<Site> visited(int x, int z) {
        List<Site> found = near(x, z, widest);
        found.removeIf(site -> site.distance(x, z) > site.size().radius());
        return found;
    }

    public record Lone(Identifier id, Identifier sign, BlockPos pos, List<Integer> way) {
    }

    public List<Lone> lone(int x, int z, int reach) {
        return Stream.concat(retreats(x, z, reach), roadsIn(x - reach, z - reach, x + reach, z + reach).stream()
                .flatMap(road -> rests(road, camp -> camp.near(x, z, reach)))).toList();
    }

    public Set<Lone> beside(Road road) {
        Set<Lone> found = new LinkedHashSet<>();
        rests(road, camp -> true).forEach(found::add);
        int most = retreats.values().stream().mapToInt(retreat -> retreat.path().most()).max().orElse(0);
        for (int i = 0; most > 0 && i < road.trail().points().size(); i += most) {
            Router.Point point = road.trail().points().get(i);
            retreats(point.x(), point.z(), most).forEach(found::add);
        }
        return found;
    }

    private Stream<Lone> rests(Road road, Predicate<Camp> close) {
        return road.style().camps().flatMap(Camp.Style::sign).stream()
                .flatMap(sign -> camps(road, close).map(camp -> new Lone(sign, sign, camp.front(), List.of())));
    }

    private Stream<Lone> retreats(int x, int z, int reach) {
        return retreats.entrySet().stream().flatMap(entry -> entry.getValue().sign().stream().flatMap(sign ->
                camped(entry.getKey(), entry.getValue(), x, z, reach).filter(place -> place.camp().near(x, z, reach))
                        .map(place -> new Lone(entry.getKey(), sign, place.camp().front(),
                                place.way().map(way -> Arrays.stream(Road.line(way.trail())).boxed().toList()).orElse(List.of())))));
    }

    public Optional<BlockPos> landing(ServerLevel level, int x, int z) {
        if (near(x, z, 0).isEmpty()) {
            return Optional.empty();
        }
        return StreamSupport.stream(BlockPos.spiralAround(new BlockPos(x, 0, z), LANDING, Direction.EAST, Direction.SOUTH).spliterator(), false)
                .map(column -> new BlockPos(column.getX(), terrain.top(column.getX(), column.getZ()) + 1, column.getZ()))
                .filter(spot -> {
                    int y = level.getChunk(spot).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.getX(), spot.getZ()) + 1;
                    return Math.abs(y - spot.getY()) <= 1 && level.getFluidState(spot.below()).isEmpty();
                }).findFirst();
    }

    public Set<Identifier> kinds() {
        Set<Identifier> kinds = new TreeSet<>(retreats.keySet());
        types.values().forEach(type -> type.sizes().forEach(size -> {
            kinds.add(size.name());
            if (size.abandoned() > 0) {
                kinds.add(size.name().withSuffix(Site.ABANDONED));
            }
        }));
        return kinds;
    }

    public boolean isRetreat(Identifier kind) {
        return retreats.containsKey(kind);
    }

    public List<Site> all() {
        TerrumbraMapData map = TerrumbraMapRuntime.current().map();
        int originX = map.descriptor().originX();
        int originZ = map.descriptor().originZ();
        int endX = originX + map.width() * map.descriptor().blocksPerPixel();
        int endZ = originZ + map.height() * map.descriptor().blocksPerPixel();
        List<Site> found = new ArrayList<>();
        for (int fromZ = originZ; fromZ < endZ && !types.isEmpty(); fromZ += STRIP) {
            int low = fromZ;
            within(originX, low, endX, low + STRIP - 1).stream()
                    .filter(site -> site.centre().getZ() >= low && site.centre().getZ() < low + STRIP).forEach(found::add);
        }
        return found;
    }

    private List<Site> within(int minX, int minZ, int maxX, int maxZ) {
        List<Site> found = candidates(minX, minZ, maxX, maxZ);
        List<Boolean> settled = Crew.each(found, Crew.FEW, this::settled);
        return IntStream.range(0, found.size()).filter(settled::get).mapToObj(found::get).collect(Collectors.toCollection(ArrayList::new));
    }

    private List<Site> candidates(int minX, int minZ, int maxX, int maxZ) {
        return candidates(minX, minZ, maxX, maxZ, cell -> true);
    }

    private List<Site> candidates(int minX, int minZ, int maxX, int maxZ, Predicate<BoundingBox> fits) {
        List<Supplier<Optional<Site>>> cells = new ArrayList<>();
        types.forEach((id, type) -> {
            int size = type.placement().spacing(mapSize);
            for (int cellX = Math.floorDiv(minX, size); cellX <= Math.floorDiv(maxX, size); cellX++) {
                for (int cellZ = Math.floorDiv(minZ, size); cellZ <= Math.floorDiv(maxZ, size); cellZ++) {
                    int x = cellX;
                    int z = cellZ;
                    cells.add(() -> fits.test(new BoundingBox(x * size, 0, z * size, (x + 1) * size - 1, 0, (z + 1) * size - 1))
                            ? candidate(id, type, x, z) : Optional.empty());
                }
            }
        });
        return Crew.each(cells, Crew.FEW, Supplier::get).stream().flatMap(Optional::stream).collect(Collectors.toCollection(ArrayList::new));
    }

    private int margin(int distance) {
        return Mth.ceil(distance + Router.margin(distance)) + ROAD_STEP * 3;
    }

    private Stream<Site> stops(Site site) {
        return site.main() ? highwaysOf(region(site.centre().getX(), site.centre().getZ())).stream()
                .flatMap(line -> IntStream.range(0, line.size()).filter(i -> line.get(i).equals(site))
                        .boxed().flatMap(i -> Stream.of(i - 1, i + 1)).filter(i -> i >= 0 && i < line.size()).map(line::get)).distinct() : Stream.empty();
    }

    private List<List<Site>> highwaysOf(String region) {
        return once(lines, region, () -> {
            int[] box = bounds().get(region);
            if (box == null) {
                return List.of();
            }
            TerrumbraMapData map = TerrumbraMapRuntime.current().map();
            List<Site> keys = candidates(box[0], box[1], box[2], box[3], cell -> map.holds(region, cell.minX(), cell.minZ(), cell.maxX(), cell.maxZ()));
            keys.removeIf(site -> !site.main() || site.abandoned() || !region.equals(region(site.centre().getX(), site.centre().getZ())) || !settled(site));
            if (keys.size() < 2) {
                return keys.isEmpty() ? List.of() : List.of(List.copyOf(keys));
            }
            keys.sort(Comparator.comparing(Site::centre));
            SettlementType type = keys.stream().map(Site::type).collect(Collectors.groupingBy(one -> one, IdentityHashMap::new, Collectors.counting()))
                    .entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
            Ways.Highway highway = type.ways().highway().orElseThrow();
            return Highways.plan(keys.size(), (a, b) -> keys.get(a).distance(keys.get(b)), (a, b) -> toil(keys.get(a).centre(), keys.get(b).centre()),
                    Highways.wanted(keys.size(), highway.keys(), highway.most()), type.highwayReach(mapSize) * 1.5, type.highwayApart(mapSize)).stream()
                    .map(line -> line.stream().map(keys::get).toList()).toList();
        });
    }

    private Map<String, int[]> bounds() {
        return once(bounds, "", () -> TerrumbraMapRuntime.current().map().bounds());
    }

    private double toil(BlockPos from, BlockPos to) {
        double length = Math.hypot(from.getX() - to.getX(), from.getZ() - to.getZ());
        int parts = Math.max(1, (int) (length / TOIL_STEP));
        int wet = 0;
        for (int part = 1; part < parts; part++) {
            wet += terrain.sketchWet(Mth.lerpInt((float) part / parts, from.getX(), to.getX()), Mth.lerpInt((float) part / parts, from.getZ(), to.getZ())) ? 1 : 0;
        }
        return length * (1 + (double) wet / parts * SWIM);
    }

    private List<List<Crossing>> crossings(String one, String other) {
        return once(crossings, one + "|" + other, () -> {
            List<Site> here = highwaysOf(one).stream().flatMap(List::stream).distinct().toList();
            List<Site> there = highwaysOf(other).stream().flatMap(List::stream).distinct().toList();
            List<Crossing> all = here.stream().flatMap(a -> there.stream()
                            .filter(b -> a.distance(b) <= Math.min(a.type().highwayReach(mapSize), b.type().highwayReach(mapSize)))
                            .map(b -> Map.entry(a, b)))
                    .sorted(Comparator.comparingDouble(pair -> pair.getKey().distance(pair.getValue())))
                    .map(pair -> new Crossing(pair.getKey(), pair.getValue())).toList();
            if (all.isEmpty()) {
                return List.of();
            }
            List<Crossing> first = all.stream().limit(CROSSINGS).toList();
            double apart = all.getFirst().from().type().highwayApart(mapSize) * CROSSINGS_APART;
            List<Crossing> second = all.stream().filter(place -> first.stream().allMatch(near -> place.away(near) >= apart)).limit(CROSSINGS).toList();
            return second.isEmpty() ? List.of(first) : List.of(first, second);
        });
    }

    private Optional<Road> crossing(List<Crossing> places) {
        return places.stream().flatMap(place -> highway(place.from(), place.to()).stream()).findFirst();
    }

    private static String region(int x, int z) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        return runtime.map().locationAt(x, z, runtime.seed()).name();
    }

    private Router.Land bypass(Site from, BlockPos end, Optional<Site> to, boolean crossing) {
        int margin = margin((int) Math.hypot(end.getX() - from.centre().getX(), end.getZ() - from.centre().getZ())) / 2 + widest;
        int x = (from.centre().getX() + end.getX()) / 2;
        int z = (from.centre().getZ() + end.getZ()) / 2;
        List<Site> others = near(x, z, margin * 2);
        others.removeIf(site -> site.equals(from) || to.filter(site::equals).isPresent());
        return land(others, crossing ? Optional.empty() : Optional.of(region(from.centre().getX(), from.centre().getZ())));
    }

    private Router.Land land(List<Site> others, Optional<String> region) {
        return new Router.Land() {
            @Override
            public int top(int x, int z) {
                return terrain.top(x, z);
            }

            @Override
            public boolean wet(int x, int z) {
                return terrain.wet(x, z);
            }

            @Override
            public int sketch(int x, int z) {
                return terrain.sketch(x, z);
            }

            @Override
            public boolean sketchWet(int x, int z) {
                return terrain.sketchWet(x, z);
            }

            @Override
            public double toll(int x, int z) {
                return region.filter(own -> !own.equals(region(x, z))).isPresent() ? Double.POSITIVE_INFINITY
                        : others.stream().anyMatch(site -> site.distance(x, z) < site.size().radius() + BYPASS) ? TOLL : 0.0;
            }
        };
    }

    private Optional<List<Router.Point>> route(Site from, BlockPos end, Optional<Site> to, RoadStyle style, boolean crossing) {
        double distance = Math.hypot(end.getX() - from.centre().getX(), end.getZ() - from.centre().getZ());
        return Optional.ofNullable(Router.route(bypass(from, end, to, crossing), seed, from.centre().getX(), from.centre().getZ(),
                end.getX(), end.getZ(), roadStep(distance), style.winding(), longest(style), terrain.deckY(), style.effort().cost(style.bridge().longest() * mapSize)));
    }

    private <K> Optional<Road> laid(Map<K, FutureTask<Optional<Road>>> cache, K key, String kind, Site from, boolean foot,
                                    Function<Optional<Site>, RoadStyle> style, Supplier<Optional<Road>> find) {
        return once(cache, key, () -> {
            String name = kind + " " + (key instanceof Link link ? link.from().toShortString() + " " + link.to().toShortString()
                    : from.centre().toShortString());
            Optional<RoadBook.Entry> known = book.read(name);
            if (known.isPresent()) {
                RoadBook.Entry entry = known.get();
                Optional<Site> to = entry.to().flatMap(end -> near(end.getX(), end.getZ(), 0).stream().filter(site -> site.centre().equals(end)).findFirst());
                if (entry.empty()) {
                    return Optional.empty();
                }
                if (to.isPresent() || entry.to().isEmpty()) {
                    RoadStyle look = entry.main() ? wide(from, to) : style.apply(to);
                    return Optional.of(new Road(from, to, entry.trail(look), look, entry.main(), foot));
                }
            }
            Optional<Road> road = find.get();
            book.write(name, road);
            return road;
        });
    }

    private RoadStyle wide(Site from, Optional<Site> to) {
        SettlementType type = to.filter(Site::main).or(() -> hubs(from).stream().findFirst()).orElse(from).type();
        return type.ways().highway().map(highway -> type.road().widened(highway.width())).orElse(type.road());
    }

    private static RoadStyle style(Site site) {
        return site.type().road().path(site.type().pathWidth(site.size()));
    }

    private Optional<Road> highway(Site a, Site b) {
        boolean ordered = a.centre().compareTo(b.centre()) < 0;
        Site from = ordered ? a : b;
        Site to = ordered ? b : a;
        return laid(highways, new Link(from.centre(), to.centre()), "highway", from, false, any -> wide(from, Optional.of(to)), () -> {
            RoadStyle style = wide(from, Optional.of(to));
            return route(from, to.centre(), Optional.of(to), style, true)
                    .map(points -> new Road(from, Optional.of(to), Trail.of(points, style, terrain), style, true, false));
        });
    }

    private List<Road> trunks(int minX, int minZ, int maxX, int maxZ) {
        return gather(trunks, minX, minZ, maxX, maxZ, region -> {
            List<Road> found = new ArrayList<>();
            List<Supplier<Optional<Road>>> wanted = new ArrayList<>();
            int margin = margin(far);
            List<String> close = bounds().entrySet().stream().filter(entry -> region.intersects(entry.getValue()[0] - margin, entry.getValue()[1] - margin,
                    entry.getValue()[2] + margin, entry.getValue()[3] + margin)).map(Map.Entry::getKey).toList();
            close.forEach(own -> Crew.ahead(() -> highwaysOf(own)));
            for (String own : close) {
                for (List<Site> line : highwaysOf(own)) {
                    for (int i = 1; i < line.size(); i++) {
                        Site from = line.get(i - 1);
                        Site to = line.get(i);
                        if (reaches(from, to, region)) {
                            Crew.ahead(() -> highway(from, to));
                            wanted.add(() -> highway(from, to));
                        }
                    }
                }
                close.stream().filter(other -> own.compareTo(other) < 0 && !highwaysOf(own).isEmpty() && !highwaysOf(other).isEmpty())
                        .flatMap(other -> crossings(own, other).stream()).filter(places -> places.stream().anyMatch(place -> reaches(place.from(), place.to(), region)))
                        .forEach(places -> {
                            Crew.ahead(() -> crossing(places));
                            wanted.add(() -> crossing(places));
                        });
            }
            wanted.forEach(road -> road.get().ifPresent(found::add));
            return found;
        });
    }

    private static boolean reaches(Site from, Site to, BoundingBox region) {
        return BoundingBox.fromCorners(from.centre(), to.centre()).inflatedBy(Mth.ceil(Router.margin(from.distance(to))) + ROAD_STEP * 3)
                .intersects(region.minX(), region.minZ(), region.maxX(), region.maxZ());
    }

    private List<Road> gather(Map<ChunkPos, FutureTask<List<Road>>> cache, int minX, int minZ, int maxX, int maxZ,
                              Function<BoundingBox, List<Road>> find) {
        Map<Link, Road> found = new LinkedHashMap<>();
        for (int regionX = Math.floorDiv(minX, REGION); regionX <= Math.floorDiv(maxX, REGION); regionX++) {
            for (int regionZ = Math.floorDiv(minZ, REGION); regionZ <= Math.floorDiv(maxZ, REGION); regionZ++) {
                BoundingBox region = new BoundingBox(regionX * REGION, 0, regionZ * REGION,
                        (regionX + 1) * REGION - 1, 0, (regionZ + 1) * REGION - 1);
                once(cache, new ChunkPos(regionX, regionZ), () -> find.apply(region).stream().filter(road -> road.trail().box()
                        .intersects(region.minX(), region.minZ(), region.maxX(), region.maxZ())).toList())
                        .forEach(road -> found.put(road.link(), road));
            }
        }
        List<Road> roads = new ArrayList<>(found.values());
        roads.removeIf(road -> !road.trail().box().intersects(minX, minZ, maxX, maxZ));
        roads.sort(Road.ORDER);
        return roads;
    }

    private List<Site> above(Site site) {
        int x = site.centre().getX();
        int z = site.centre().getZ();
        String region = region(x, z);
        return near(x, z, site.type().pathReach(mapSize)).stream().filter(other -> other.above(site)
                && region.equals(region(other.centre().getX(), other.centre().getZ()))).limit(TARGETS).toList();
    }

    private int pathReach(Site site, List<Site> above) {
        return above.size() < TARGETS ? site.type().pathReach(mapSize) : Mth.ceil(site.distance(above.getLast()));
    }

    private record Goal(BlockPos end, Optional<Site> to, double away) {
    }

    private Optional<Goal> nearest(Site site, List<Road> roads, String region, double most) {
        Goal nearest = null;
        double least = most;
        for (Road road : roads) {
            List<Router.Point> points = road.trail().points();
            for (int i = 0; i < points.size(); i += JOIN_STEP) {
                Router.Point point = points.get(i);
                double away = site.distance(point.x(), point.z());
                if (away < least && !road.trail().bridged().get(i) && !inside(road, point)
                        && region.equals(region(point.x(), point.z()))) {
                    least = away;
                    nearest = new Goal(new BlockPos(point.x(), point.y(), point.z()), Optional.empty(), away);
                }
            }
        }
        return Optional.ofNullable(nearest);
    }

    private Optional<Road> branch(Site site, List<Road> trunks, String region, int most) {
        RoadStyle style = wide(site, Optional.empty());
        List<Road> close = trunks.stream().filter(road -> !road.joins(site)).toList();
        return close.stream().flatMap(road -> nearest(site, List.of(road), region, most).stream())
                .sorted(Comparator.comparingDouble(Goal::away)).limit(GOALS)
                .map(goal -> new Goal(goal.end(), goal.to(), toil(site.centre(), goal.end())))
                .sorted(Comparator.comparingDouble(Goal::away))
                .flatMap(goal -> path(site, goal, style, close, false).stream()).findFirst();
    }

    private Optional<Road> path(Site site) {
        return laid(paths, site.centre(), "path", site, false, to -> style(site), () -> track(site)
                .map(road -> ranked(site, road)));
    }

    private static Road ranked(Site site, Road road) {
        return site.town() ? new Road(road.from(), road.to(), road.trail(), road.style(), true, false) : road;
    }

    private Optional<Road> track(Site site) {
        if (site.main() && stops(site).anyMatch(other -> highway(site, other).isPresent())) {
            return Optional.empty();
        }
        int x = site.centre().getX();
        int z = site.centre().getZ();
        List<Site> above = above(site);
        int most = pathReach(site, above);
        String region = region(x, z);
        RoadStyle style = site.town() ? wide(site, Optional.empty()) : style(site);
        List<Road> close = trunks(x - most, z - most, x + most, z + most);
        Optional<Road> branch = site.town() ? branch(site, close, region, most) : Optional.empty();
        if (branch.isPresent()) {
            return branch;
        }
        List<Road> lesser = above.stream().flatMap(other -> path(other).stream()).toList();
        List<Road> all = Stream.concat(close.stream(), lesser.stream()).toList();
        return Stream.concat(all.stream().flatMap(road -> nearest(site, List.of(road), region, most).stream()),
                        above.stream().map(other -> new Goal(other.centre(), Optional.of(other), site.distance(other))))
                .sorted(Comparator.comparingDouble(Goal::away)).limit(GOALS)
                .map(goal -> new Goal(goal.end(), goal.to(), toil(site.centre(), goal.end())))
                .sorted(Comparator.comparingDouble(Goal::away))
                .flatMap(goal -> path(site, goal, style, all, false).stream()).findFirst()
                .or(() -> above.stream().findFirst().flatMap(other -> path(site, new Goal(other.centre(), Optional.of(other), site.distance(other)),
                        style, List.of(), true)));
    }

    private Optional<Road> footpath(Site site) {
        int most = site.type().footReach(mapSize);
        if (most == 0 || site.main()) {
            return Optional.empty();
        }
        RoadStyle style = site.type().road().narrowed(site.type().ways().footpath().orElseThrow().width());
        return laid(footpaths, site.centre(), "footpath", site, true, to -> style, () -> {
            int x = site.centre().getX();
            int z = site.centre().getZ();
            String region = region(x, z);
            Optional<Road> own = path(site);
            List<Site> around = near(x, z, most).stream().filter(other -> !other.equals(site)).toList();
            List<Road> others = Stream.concat(trunks(x - most, z - most, x + most, z + most).stream(),
                    around.stream().flatMap(other -> path(other).stream())).toList();
            return Stream.concat(others.stream().flatMap(road -> nearest(site, List.of(road), region, most).stream()),
                            around.stream().filter(other -> other.above(site) && !other.main() && site.distance(other) <= most
                                            && region.equals(region(other.centre().getX(), other.centre().getZ())))
                                    .map(other -> new Goal(other.centre(), Optional.of(other), site.distance(other))))
                    .filter(goal -> own.filter(road -> road.trail().passes(goal.end().getX(), goal.end().getZ(),
                            (int) (goal.away() * SERVED))).isEmpty())
                    .sorted(Comparator.comparingDouble(Goal::away)).limit(FOOT_TRIES)
                    .flatMap(goal -> path(site, goal, style, others, false).stream())
                    .filter(road -> road.trail().bridged().isEmpty() && own.filter(other -> beside(road, other)).isEmpty())
                    .findFirst().map(road -> new Road(road.from(), road.to(), road.trail(), road.style(), false, true));
        });
    }

    private static boolean beside(Road road, Road other) {
        Router.Point middle = road.trail().points().get(road.trail().points().size() / 2);
        return other.trail().passes(middle.x(), middle.z(), FOOT_APART);
    }

    private List<Site> hubs(Site site) {
        return keep(hubs, site.centre(), () -> near(site.centre().getX(), site.centre().getZ(), far * 2).stream()
                .filter(other -> other.main() && !other.equals(site)).limit(HUBS).toList());
    }

    private boolean answered(Site site, Site hub) {
        return site.main() && hub.above(site) && hubs(hub).getFirst().equals(site) && stops(hub).findAny().isEmpty();
    }

    private Optional<Road> link(Site site) {
        if (site.main() ? stops(site).findAny().isPresent() : !above(site).isEmpty()) {
            return Optional.empty();
        }
        return laid(links, site.centre(), "link", site, false, to -> style(site), () -> {
            if (path(site).isPresent()) {
                return Optional.empty();
            }
            return hubs(site).stream().filter(hub -> !answered(site, hub)).flatMap(hub -> {
                RoadStyle style = site.town() ? wide(site, Optional.of(hub)) : style(site);
                return path(site, new Goal(hub.centre(), Optional.of(hub), site.distance(hub)), style, List.of(), true).stream();
            }).findFirst().map(road -> ranked(site, road));
        });
    }

    private List<Road> along(List<Router.Point> points) {
        Map<Link, Road> found = new LinkedHashMap<>();
        for (int i = 0; i < points.size(); i += REGION / 2) {
            Router.Point point = points.get(i);
            trunks(point.x() - REGION / 2, point.z() - REGION / 2, point.x() + REGION / 2, point.z() + REGION / 2)
                    .forEach(road -> found.put(road.link(), road));
        }
        return List.copyOf(found.values());
    }

    private Optional<Road> path(Site site, Goal goal, RoadStyle style, List<Road> close, boolean crossing) {
        Optional<Site> to = goal.to();
        return route(site, goal.end(), to, style, crossing).map(points -> {
            List<Road> trunks = crossing ? along(points) : close;
            LongOpenHashSet main = new LongOpenHashSet();
            for (Road road : trunks) {
                List<Router.Point> line = road.trail().points();
                for (int i = 0; i < line.size(); i++) {
                    if (!road.trail().bridged().get(i) && !inside(road, line.get(i))) {
                        main.add(ChunkPos.pack(line.get(i).x(), line.get(i).z()));
                    }
                }
            }
            for (int i = 0; i < points.size(); i++) {
                Router.Point point = points.get(i);
                if (!within(site, point) && BlockPos.betweenClosedStream(-MEET, 0, -MEET, MEET, 0, MEET)
                        .anyMatch(off -> main.contains(ChunkPos.pack(point.x() + off.getX(), point.z() + off.getZ())))) {
                    return new Road(site, Optional.empty(), Trail.of(points.subList(0, i + 1), style, terrain), style, false, false);
                }
            }
            return new Road(site, to, Trail.of(points, style, terrain), style, false, false);
        }).filter(road -> crossing || home(road.trail().points()));
    }

    private static boolean home(List<Router.Point> points) {
        String own = region(points.getFirst().x(), points.getFirst().z());
        return IntStream.range(0, points.size()).filter(i -> i % STRIDE == 0 || i == points.size() - 1).mapToObj(points::get)
                .allMatch(point -> own.equals(region(point.x(), point.z())));
    }

    public List<Road> roads(Site site) {
        int x = site.centre().getX();
        int z = site.centre().getZ();
        List<Road> found = roadsIn(x, z, x, z);
        found.removeIf(road -> !road.joins(site));
        return found;
    }

    private static int longest(RoadStyle style) {
        return style.bridge().longest() * Math.min(BRIDGE_GROWTH, TerrumbraMapRuntime.current().map().descriptor().size());
    }

    private static int roadStep(double distance) {
        return ROAD_STEP * Mth.clamp((int) Math.round(distance / 40.0 / ROAD_STEP), 1, 3);
    }

    private Stream<Camp> camps(Road road, Predicate<Camp> close) {
        return remember(camps, road.link(), () -> road.style().camps()
                .map(style -> style.along(road.trail(), road.style(), terrain, seed, camp -> secluded(camp.front(), style.clear())))
                .orElse(List.of())).stream().filter(close).filter(camp -> apart(road, camp));
    }

    private boolean secluded(BlockPos pos, int clear) {
        int x = pos.getX();
        int z = pos.getZ();
        return near(x, z, widest + sown + clear).stream()
                .noneMatch(site -> site.distance(x, z) <= site.size().radius() + site.type().outskirts() + clear);
    }

    private Optional<Retreat.Place> join(Identifier id, Retreat retreat, Camp camp) {
        int x = camp.front().getX();
        int z = camp.front().getZ();
        int most = retreat.path().most();
        if (!secluded(camp.front(), retreat.settlements()) || retreats.headMap(id).entrySet().stream().anyMatch(other ->
                hidden(other.getKey(), other.getValue(), x, z, Retreat.MARGIN).anyMatch(place -> place.near(x, z, Retreat.MARGIN)))) {
            return Optional.empty();
        }
        String region = region(x, z);
        double nearest = most;
        Router.Point end = null;
        RoadStyle style = null;
        for (Road road : roadsIn(x - most, z - most, x + most, z + most)) {
            List<Router.Point> points = road.trail().points();
            for (int i = 0; i < points.size(); i += JOIN_STEP) {
                Router.Point point = points.get(i);
                double away = Math.hypot(point.x() - x, point.z() - z);
                if (away < retreat.path().least()) {
                    return Optional.empty();
                }
                if (away < nearest && !road.trail().bridged().get(i) && !inside(road, point)
                        && region.equals(region(point.x(), point.z()))) {
                    nearest = away;
                    end = point;
                    style = road.from().type().road();
                }
            }
        }
        if (end == null) {
            return near(x, z, reach).isEmpty() ? Optional.of(new Retreat.Place(camp, Optional.empty(), retreat.people())) : Optional.empty();
        }
        return path(camp, end, style.narrowed(retreat.path().width()), most + Retreat.Path.ASIDE, retreat.people());
    }

    private static boolean inside(Road road, Router.Point point) {
        return within(road.from(), point) || road.to().filter(to -> within(to, point)).isPresent();
    }

    private static boolean within(Site site, Router.Point point) {
        return site.distance(point.x(), point.z()) <= site.size().radius() + site.type().outskirts();
    }

    private Optional<Retreat.Place> path(Camp camp, Router.Point end, RoadStyle style, int most, Optional<Gang> people) {
        Router.Land land = land(List.of(), Optional.of(region(end.x(), end.z())));
        return camp.exits().stream().sorted(Comparator.comparingDouble(exit -> Math.hypot(exit.getX() - end.x(), exit.getZ() - end.z()))).limit(EXITS)
                .flatMap(exit -> Stream.ofNullable(Router.route(land, seed, exit.getX(), exit.getZ(), end.x(), end.z(), LANE_STEP,
                        style.winding(), 0, terrain.deckY())))
                .map(route -> Trail.of(route, style, terrain))
                .filter(trail -> trail.bridged().isEmpty() && trail.points().stream().allMatch(point -> camp.near(point.x(), point.z(), most))
                        && trail.points().stream().noneMatch(point -> camp.near(point.x(), point.z(), 0))
                        && secluded(trail))
                .findFirst().map(trail -> new Retreat.Place(camp, Optional.of(new Retreat.Way(trail, style)), people));
    }

    private boolean secluded(Trail trail) {
        for (int i = 0; i < trail.points().size(); i += ROAD_STEP) {
            Router.Point point = trail.points().get(i);
            if (!secluded(new BlockPos(point.x(), point.y(), point.z()), 0)) {
                return false;
            }
        }
        return true;
    }

    private Stream<Retreat.Place> hidden(Identifier id, Retreat retreat, int x, int z, int reach) {
        return camped(id, retreat, x, z, reach + retreat.path().reach());
    }

    private Stream<Retreat.Place> camped(Identifier id, Retreat retreat, int x, int z, int around) {
        List<Supplier<Optional<Retreat.Place>>> cells = new ArrayList<>();
        boolean fresh = false;
        int size = retreat.spacing();
        for (int cellX = Math.floorDiv(x - around, size); cellX <= Math.floorDiv(x + around, size); cellX++) {
            for (int cellZ = Math.floorDiv(z - around, size); cellZ <= Math.floorDiv(z + around, size); cellZ++) {
                Cell cell = new Cell(id, cellX, cellZ);
                fresh |= !hidden.containsKey(cell);
                cells.add(() -> once(hidden, cell, () -> retreat.settle(terrain, this::biome, this::threat, this::unrest,
                        RandomSource.create(seed ^ Mth.getSeed(cell.x(), id.toString().hashCode(), cell.z())), cell.x(), cell.z(),
                        camp -> join(id, retreat, camp))));
            }
        }
        if (fresh) {
            cells.stream().skip(1).forEach(cell -> Crew.ahead(cell::get));
        }
        return cells.stream().map(Supplier::get).flatMap(Optional::stream).toList().stream();
    }

    private Stream<Retreat.Place> hidden(int x, int z, int reach) {
        return retreats.entrySet().stream().flatMap(entry -> hidden(entry.getKey(), entry.getValue(), x, z, reach));
    }

    private boolean hides(int x, int z, int reach) {
        return hidden(x, z, reach).anyMatch(place -> place.near(x, z, reach));
    }

    public Optional<BlockPos> retreat(Identifier id, int x, int z, int reach) {
        return Optional.ofNullable(retreats.get(id)).flatMap(retreat -> hidden(id, retreat, x, z, reach).map(place -> place.camp().front())
                .filter(pos -> Math.hypot(pos.getX() - x, pos.getZ() - z) <= reach)
                .min(Comparator.comparingDouble(pos -> Math.hypot(pos.getX() - x, pos.getZ() - z))));
    }

    private boolean apart(Road road, Camp camp) {
        int x = camp.front().getX();
        int z = camp.front().getZ();
        int around = road.style().camps().map(Camp.Style::reach).orElse(0);
        return remember(apart, camp.front(), () -> roadsIn(x - around, z - around, x + around, z + around).stream()
                .noneMatch(other -> !other.link().equals(road.link())
                        && other.trail().passes(x, z, around)));
    }

    private static double closeness(Road road, Router.Point point) {
        return road.style().roadside().map(side -> Math.max(closeness(road.from(), point, side.reach()),
                road.to().map(to -> closeness(to, point, side.reach())).orElse(0.0))).orElse(0.0);
    }

    private static double closeness(Site site, Router.Point point, int reach) {
        double out = site.distance(point.x(), point.z()) - site.size().radius();
        return site.abandoned() ? 0.0 : Math.clamp(1.0 - out / Math.max(1, reach), 0.0, 1.0);
    }

    private static double kept(Site site, Router.Point point) {
        return site.ruin().filter(ruin -> site.distance(point.x(), point.z()) <= site.size().radius()).map(Ruin::paths).orElse(1.0F);
    }

    private static double kept(Road road, Router.Point point) {
        return road.main() ? 1.0 : Math.min(road.from().ruin().map(Ruin::paths).orElse(1.0F),
                road.to().map(to -> kept(to, point)).orElse(1.0));
    }

    private record Turned(Router.Point from, Router.Point to, int size, BlockPos gate) {
    }

    private Trail led(Trail trail, RoadStyle style, List<Site> here) {
        Trail led = trail;
        for (Site site : here) {
            for (Camp gate : plan(site).gates()) {
                BlockPos middle = gate.front();
                BoundingBox reach = new BoundingBox(middle).inflatedBy(Mth.ceil(Trail.BEND));
                Trail from = led;
                if (from.box().intersects(reach.minX(), reach.minZ(), reach.maxX(), reach.maxZ())) {
                    led = remember(turned, new Turned(from.points().getFirst(), from.points().getLast(), from.points().size(), middle), () -> from.through(gate, style, terrain));
                }
            }
        }
        return led;
    }

    void build(WorldGenLevel level, BoundingBox area) {
        Lanes lanes = new Lanes(area);
        List<Road> roads = roadsIn(area.minX(), area.minZ(), area.maxX(), area.maxZ());
        BlockPos middle = area.getCenter();
        List<Retreat.Place> places = hidden(middle.getX(), middle.getZ(), Retreat.MARGIN).filter(place -> place.touches(area)).toList();
        List<Camp> rests = Stream.concat(roads.stream().flatMap(road -> camps(road, camp -> camp.touches(area))),
                places.stream().map(Retreat.Place::camp)).toList();
        List<Trail.Pass> passes = new ArrayList<>();
        List<Camp> gates = new ArrayList<>();
        int x = middle.getX();
        int z = middle.getZ();
        int margin = area.getXSpan() + Plots.DEEPEST;
        List<Site> here = near(x, z, widest + margin + sown);
        here.removeIf(site -> site.distance(x, z) > site.size().radius() + margin + site.type().outskirts());
        for (Road road : roads) {
            passes.add(led(road.trail(), road.style(), here).measure(road.style(), lanes, seed, point -> closeness(road, point),
                    point -> kept(road, point), false));
        }
        for (Retreat.Place place : places) {
            place.way().ifPresent(way -> passes.add(way.trail().measure(way.style(), lanes, seed, point -> 0.0, point -> 1.0, false)));
        }
        for (Site site : here) {
            plan(site).gates().stream().filter(gate -> gate.touches(area)).forEach(gates::add);
            for (Trail path : plan(site).paths()) {
                if (path.box().intersects(area.minX(), area.minZ(), area.maxX(), area.maxZ())) {
                    passes.add(path.measure(site.type().road(), lanes, seed, point -> 0.0, point -> kept(site, point), true));
                }
            }
        }
        lanes.shape(level, terrain, new Lanes.Ground() {
            @Override
            public double at(int x, int z, int natural) {
                double ground = natural;
                for (Site site : here) {
                    double own = plan(site).plots().ground(terrain, x, z, natural);
                    ground = own == natural ? ground : own;
                }
                for (Camp camp : rests) {
                    ground = camp.ground(x, z, ground);
                }
                for (Camp gate : gates) {
                    ground = gate.ground(x, z, ground);
                }
                return ground;
            }

            @Override
            public boolean firm(int x, int z) {
                return here.stream().anyMatch(site -> plan(site).plots().firm(x, z)) || rests.stream().anyMatch(camp -> camp.near(x, z, 0))
                        || gates.stream().anyMatch(gate -> gate.near(x, z, 0));
            }
        });
        lanes.survey(level, terrain);
        passes.reversed().forEach(pass -> pass.pave(level, terrain, lanes));
        List<int[]> owners = here.stream().map(site -> plan(site).plots().claim(lanes, area)).toList();
        for (Site site : here) {
            plan(site).fields().sow(level, generator, terrain, lanes, area);
        }
        gates.forEach(gate -> gate.build(level, terrain, area));
        for (int i = 0; i < here.size(); i++) {
            Plan plan = plan(here.get(i));
            Identifier land = level.registryAccess().lookupOrThrow(SettlementType.REGISTRY).getKey(here.get(i).type());
            plan.plots().build(level, generator, terrain, land, lanes, owners.get(i), plan.fields().acres(terrain), plan.gates(), area);
            for (YardPlan yard : plan.plots().yards()) {
                Household.settle(level, here.get(i).type(), yard, area);
            }
            for (Jetty jetty : plan.jetties()) {
                jetty.build(level, generator, terrain, here.get(i).type(), land, area);
            }
        }
        rests.forEach(camp -> camp.build(level, terrain, area));
        places.forEach(place -> place.people().ifPresent(gang -> place.camp().settle(level, gang, area)));
        roads.stream().findFirst().flatMap(road -> road.from().type().road().roadside())
                .ifPresent(style -> roadside(level, style, lanes, area, here));
        passes.forEach(pass -> pass.sides(level, generator, terrain, lanes, (sideX, sideZ) -> !trodden(here, sideX, sideZ)
                && rests.stream().noneMatch(camp -> camp.near(sideX, sideZ, Trail.SHOULDER))));
        for (Site site : here) {
            named(site).ifPresent(names -> site.type().signs().raise(level, terrain, area, plan(site).posts(), names.value().board(words(site))));
        }
        for (int blockX = area.minX(); blockX <= area.maxX(); blockX++) {
            for (int blockZ = area.minZ(); blockZ <= area.maxZ(); blockZ++) {
                step(level, lanes, passes, here, blockX, blockZ);
            }
        }
    }

    private static int tread(Lanes lanes, List<Trail.Pass> passes, List<Site> here, int x, int z, Function<Site, Plan> plans) {
        int most = passes.stream().mapToInt(pass -> pass.tread(lanes, x, z)).max().orElse(Trail.NONE);
        return most == Trail.NONE && here.stream().anyMatch(site -> plans.apply(site).plots().walked(x, z)) ? lanes.top(x, z) : most;
    }

    private void step(WorldGenLevel level, Lanes lanes, List<Trail.Pass> passes, List<Site> here, int x, int z) {
        int own = tread(lanes, passes, here, x, z, this::plan);
        if (own == Trail.NONE || own != lanes.top(x, z)) {
            return;
        }
        BlockPos ground = new BlockPos(x, own, z);
        if (Direction.Plane.HORIZONTAL.stream().noneMatch(side -> tread(lanes, passes, here, x + side.getStepX(), z + side.getStepZ(),
                this::plan) == own + 1) || !level.getBlockState(ground.above()).isAir() || !level.getBlockState(ground).blocksMotion()) {
            return;
        }
        RoadStyle style = passes.isEmpty() ? here.getFirst().type().road() : passes.getFirst().style();
        style.step().ifPresent(blocks -> {
            level.setBlock(ground.above(), blocks.getState(level, RandomSource.create(seed ^ Mth.getSeed(x, 12, z)), ground.above()), 2);
            if (!level.getBlockState(ground).canSurvive(level, ground)) {
                level.setBlock(ground, Blocks.DIRT.defaultBlockState(), 2);
            }
        });
    }

    private void roadside(WorldGenLevel level, RoadStyle.Roadside style, Lanes lanes, BoundingBox area,
                          List<Site> here) {
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                long part = lanes.stretch(x, z);
                if (part == 0L || !lanes.verge(x, z) || terrain.wet(x, z) || lanes.claimed(x, z) || trodden(here, x, z)) {
                    continue;
                }
                RandomSource random = RandomSource.create(seed ^ Mth.getSeed(x, 4, z));
                if (RandomSource.create(part).nextFloat() < style.fenceChance()) {
                    Fence.raise(level, terrain, random, style.fence(), x, z);
                } else if (random.nextFloat() < style.propChance()) {
                    BlockPos pos = new BlockPos(x, terrain.found(level, x, z) + 1, z);
                    level.setBlock(pos, style.props().getState(level, random, pos), 2);
                }
            }
        }
    }

    private boolean trodden(List<Site> here, int x, int z) {
        return here.stream().anyMatch(site -> plan(site).plots().trodden(x, z)
                || plan(site).jetties().stream().anyMatch(jetty -> jetty.takes(x, z, 1)));
    }

    public List<Road> roadsIn(int minX, int minZ, int maxX, int maxZ) {
        return types.isEmpty() || !paved ? new ArrayList<>() : gather(network, minX, minZ, maxX, maxZ, region -> {
            List<Road> found = new ArrayList<>(trunks(region.minX(), region.minZ(), region.maxX(), region.maxZ()));
            List<Supplier<Optional<Road>>> wanted = new ArrayList<>();
            int margin = margin(reach);
            for (Site site : within(region.minX() - margin, region.minZ() - margin, region.maxX() + margin, region.maxZ() + margin)) {
                int most = margin(pathReach(site, above(site)));
                if (Math.abs(site.centre().getX() - region.getCenter().getX()) <= most + REGION / 2
                        && Math.abs(site.centre().getZ() - region.getCenter().getZ()) <= most + REGION / 2) {
                    wanted.add(() -> path(site));
                }
                int near = margin(site.type().footReach(mapSize));
                if (Math.abs(site.centre().getX() - region.getCenter().getX()) <= near + REGION / 2
                        && Math.abs(site.centre().getZ() - region.getCenter().getZ()) <= near + REGION / 2) {
                    wanted.add(() -> footpath(site));
                }
            }
            int span = margin(far * 2);
            within(region.minX() - span, region.minZ() - span, region.maxX() + span, region.maxZ() + span).stream()
                    .filter(site -> hubs(site).stream().anyMatch(hub -> reaches(site, hub, region))).toList()
                    .forEach(site -> wanted.add(() -> link(site)));
            wanted.forEach(road -> Crew.ahead(road::get));
            wanted.forEach(road -> road.get().ifPresent(found::add));
            return found;
        });
    }

    Plan plan(Site site) {
        return remember(plans, site.centre(), () -> draw(site));
    }

    public int yards(Site site) {
        return plan(site).plots().yards().size();
    }

    private record Branch(Trail path, int street, int parent, double at) {
    }

    private double luck(int x, int z) {
        return Mth.frac(RandomSource.create(seed).nextDouble() + Math.floorDiv(x, APART) * 0.618 + Math.floorDiv(z, APART) * 0.2);
    }

    private Plan draw(Site site) {
        int centreX = site.centre().getX();
        int centreZ = site.centre().getZ();
        RandomSource random = RandomSource.create(seed ^ Mth.getSeed(centreX, site.name().toString().hashCode(), centreZ));
        List<Street> streets = new ArrayList<>();
        List<Road> roads = roads(site);
        int width = Math.max(site.type().road().width(), roads.stream().mapToInt(road -> road.style().width()).max().orElse(0));
        SettlementType type = site.type().kept(site.size()).paved(width);
        for (Road road : roads) {
            List<Router.Point> points = road.trail().points();
            streets.add(street(site, road.from().equals(site) ? points : points.reversed(), 0.0));
        }
        List<Branch> branches = new ArrayList<>();
        if (streets.isEmpty()) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int length = site.size().radius();
            List<Router.Point> route = Router.route(terrain, seed, centreX, centreZ,
                    centreX + Mth.floor(Math.cos(angle) * length), centreZ + Mth.floor(Math.sin(angle) * length),
                    ROAD_STEP, type.road().winding(), longest(type.road()), terrain.deckY());
            if (route != null) {
                Trail path = Trail.of(route, type.road(), terrain);
                branches.add(new Branch(path, 0, 0, 0.0));
                streets.add(street(site, path.points(), 0.0));
            }
        }
        int wanted = site.size().yards().sample(random);
        for (int lane = 0; lane < site.size().lanes(); lane++) {
            lane(site, streets, branches, random);
        }
        long plotSeed = random.nextLong();
        Customs customs = customs(site);
        Plots plots = Plots.of(type, customs, buildings, site.size(), site.ruin(), List.copyOf(streets), terrain, RandomSource.create(plotSeed), wanted, luck(centreX, centreZ));
        for (int lane = site.size().lanes(); lane < site.size().mostLanes() && plots.homes() < wanted; lane++) {
            lane(site, streets, branches, random);
            plots = Plots.of(type, customs, buildings, site.size(), site.ruin(), List.copyOf(streets), terrain, RandomSource.create(plotSeed), wanted, luck(centreX, centreZ));
        }
        double[] used = new double[streets.size()];
        for (int i = 0; i < used.length; i++) {
            used[i] = plots.used(i);
        }
        List<Trail> paths = new ArrayList<>();
        for (Branch branch : branches.reversed()) {
            int street = branch.street();
            if (branch.path() == branches.getFirst().path() && branches.getFirst().at() == 0.0 && plots.palisade().isPresent()) {
                Street way = streets.get(street);
                int last = way.points().size() - 1;
                while (last > 0 && !plots.palisade().get().guards(way.points().get(last).x(), way.points().get(last).z(), WAY_OUT)) {
                    last--;
                }
                used[street] = Math.max(used[street], way.arc()[Math.min(last + 1, way.points().size() - 1)]);
            }
            streets.set(street, streets.get(street).cut(used[street]));
            if (!streets.get(street).points().isEmpty()) {
                used[branch.parent()] = Math.max(used[branch.parent()], branch.at());
                paths.add(branch.path().cut(streets.get(street).points().size(), type.road(), terrain));
            }
        }
        plots = plots.along(List.copyOf(streets));
        paths.addAll(loops(site, type.road(), streets, branches, plots));
        List<Signs.Post> posts = posts(site, streets, plots, width);
        List<Camp> gates = plots.palisade().map(wall -> wall.gates(streets, terrain)).orElse(List.of());
        List<Jetty> jetties = new ArrayList<>();
        for (Jetty.Style style : site.abandoned() ? List.<Jetty.Style>of() : type.waterside()) {
            if (style.sizes().isPresent() && !style.sizes().get().contains(site.name())) {
                continue;
            }
            Plots taken = plots;
            Optional<Jetty> jetty = Jetty.find(style, terrain, seed, type, ways(site, streets), (x, z) -> taken.owned(taken.streets(), x, z)
                    || jetties.stream().anyMatch(other -> other.near(x, z)), random);
            if (jetty.isPresent()) {
                jetties.add(jetty.get());
                paths.add(jetty.get().path());
                if (style.home().isPresent()) {
                    plots = plots.beside(Street.of(jetty.get().path().points(), 0.0),
                            Building.of(style.home().get(), type.houses(), buildings, random), terrain, random);
                }
            }
        }
        return new Plan(List.copyOf(paths), plots, Fields.of(type, seed, site, plots), posts, List.copyOf(jetties), gates);
    }

    private List<Trail> loops(Site site, RoadStyle style, List<Street> streets, List<Branch> branches, Plots plots) {
        Router.Land land = new Router.Land() {
            @Override
            public int top(int x, int z) {
                return terrain.top(x, z);
            }

            @Override
            public boolean wet(int x, int z) {
                return terrain.wet(x, z);
            }

            @Override
            public double toll(int x, int z) {
                return plots.owned(streets, x, z) && !Street.paved(streets, x, z, style.width() / 2.0 + MEET) ? Double.POSITIVE_INFINITY : 0.0;
            }
        };
        List<Router.Point> ways = ways(site, streets);
        List<Trail> loops = new ArrayList<>();
        for (Branch branch : branches) {
            Street lane = streets.get(branch.street());
            if (lane.points().isEmpty()) {
                continue;
            }
            Router.Point end = lane.points().getLast();
            ToDoubleFunction<Router.Point> away = point -> Math.hypot(point.x() - end.x(), point.z() - end.z());
            ways.stream().filter(way -> away.applyAsDouble(way) <= LOOP_MOST && !Street.paved(List.of(lane), way.x(), way.z(), LOOP_LEAST))
                    .sorted(Comparator.comparingDouble(away)).limit(LOOP_TRIES)
                    .flatMap(way -> Stream.ofNullable(Router.route(land, seed, end.x(), end.z(), way.x(), way.z(), LANE_STEP,
                            style.winding(), 0, terrain.deckY())))
                    .filter(route -> route.stream().allMatch(point -> land.toll(point.x(), point.z()) == 0.0))
                    .map(route -> Trail.of(route, style, terrain)).filter(trail -> trail.bridged().isEmpty())
                    .findFirst().ifPresent(loops::add);
        }
        return loops;
    }

    private List<Router.Point> ways(Site site, List<Street> streets) {
        List<Router.Point> points = new ArrayList<>();
        for (Street street : streets) {
            for (int i = 0; i < street.points().size(); i += JETTY_STEP) {
                points.add(street.points().get(i));
            }
        }
        for (Road road : roads(site)) {
            List<Router.Point> trail = road.trail().points();
            for (int i = 0; i < trail.size(); i += JETTY_STEP) {
                if (site.distance(trail.get(i).x(), trail.get(i).z()) <= site.size().radius()) {
                    points.add(trail.get(i));
                }
            }
        }
        points.removeIf(point -> Router.spans(terrain, point));
        return points;
    }

    private List<Signs.Post> posts(Site site, List<Street> streets, Plots plots, int width) {
        List<Signs.Post> posts = new ArrayList<>();
        if (named(site).isEmpty()) {
            return posts;
        }
        double beside = width / 2.0 + VERGE;
        for (int i = 0; i < streets.size(); i++) {
            Street street = streets.get(i);
            double used = plots.used(i);
            if (used <= 0.0 || street.away() > 0.0) {
                continue;
            }
            for (double along = used + VERGE; along < street.length(); along += VERGE) {
                int at = street.at(along);
                double[] heading = street.heading(at);
                int x = Mth.floor(street.points().get(at).x() + heading[1] * beside);
                int z = Mth.floor(street.points().get(at).z() - heading[0] * beside);
                if (!terrain.wet(x, z) && !plots.owned(streets, x, z)
                        && !Street.paved(streets, x, z, width / 2.0 + 1.0)) {
                    posts.add(new Signs.Post(x, z, Direction.getApproximateNearest(heading[0], 0.0, heading[1])));
                    break;
                }
            }
        }
        return List.copyOf(posts);
    }

    private static Optional<Holder<NameBank>> named(Site site) {
        return site.size().names().filter(names -> !site.abandoned());
    }

    public Optional<Component> title(Site site) {
        return named(site).map(names -> names.value().spell(words(site)));
    }

    private List<String> words(Site site) {
        return remember(titles, site.centre(), () -> {
            List<List<String>> around = near(site.centre().getX(), site.centre().getZ(), NAMESAKES).stream()
                    .filter(other -> !other.equals(site)).flatMap(other -> name(other, 0).stream()).toList();
            int turn = 0;
            while (turn < TURNS && around.contains(name(site, turn).orElseThrow())) {
                turn++;
            }
            return name(site, turn).orElseThrow();
        });
    }

    private Optional<List<String>> name(Site site, int turn) {
        return named(site).map(names -> names.value().pick(
                RandomSource.create(seed ^ Mth.getSeed(site.centre().getX(), 40 + turn, site.centre().getZ()))));
    }

    private boolean takes(Road road, int x, int z, int reach) {
        return road.trail().passes(x, z, reach) || camps(road, camp -> camp.near(x, z, reach)).findAny().isPresent();
    }

    public boolean clears(int x, int z, int reach) {
        return roadsIn(x - reach, z - reach, x + reach, z + reach).stream().anyMatch(road -> takes(road, x, z, reach))
                || hides(x, z, reach) || near(x, z, widest + sown + reach).stream()
                .filter(site -> site.distance(x, z) <= site.size().radius() + site.type().outskirts() + reach)
                .anyMatch(site -> plan(site).paths().stream().anyMatch(path -> path.passes(x, z, reach))
                        || plan(site).plots().walled(x, z, reach));
    }

    public boolean keeps(int x, int z, int radius) {
        int reach = radius + KEEP;
        if (roadsIn(x - reach, z - reach, x + reach, z + reach).stream().anyMatch(road -> takes(road, x, z, reach))
                || hides(x, z, reach)) {
            return true;
        }
        for (Site site : near(x, z, widest + sown + reach)) {
            if (site.distance(x, z) > site.size().radius() + site.type().outskirts() + reach) {
                continue;
            }
            Plan plan = plan(site);
            if (plan.jetties().stream().anyMatch(jetty -> jetty.takes(x, z, reach))) {
                return true;
            }
            List<Street> close = plan.plots().close(new BoundingBox(x - reach, 0, z - reach, x + reach, 0, z + reach));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (plan.plots().takes(close, x + dx * radius, z + dz * radius)
                            || plan.fields().grows(terrain, x + dx * radius, z + dz * radius)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void lane(Site site, List<Street> streets, List<Branch> branches, RandomSource random) {
        for (int attempt = 0; attempt < LANE_TRIES && !streets.isEmpty(); attempt++) {
            int parent = random.nextInt(streets.size());
            Street main = streets.get(parent);
            if (main.points().isEmpty()) {
                continue;
            }
            int at = main.at(main.length() * (0.2 + 0.45 * random.nextDouble()));
            double[] heading = main.heading(at);
            double angle = Math.atan2(heading[1], heading[0]) + (random.nextBoolean() ? 1.0 : -1.0)
                    * (Math.PI / 2.0 + LANE_TURN * (random.nextDouble() * 2.0 - 1.0));
            double length = Math.max(LANE_LEAST, site.size().radius() * (0.4 + 0.3 * random.nextDouble()));
            Router.Point from = main.points().get(at);
            int toX = from.x() + Mth.floor(Math.cos(angle) * length);
            int toZ = from.z() + Mth.floor(Math.sin(angle) * length);
            if (site.distance(toX, toZ) > site.size().radius() || Street.nearest(streets, toX, toZ, LANE_ROOM) != null) {
                continue;
            }
            List<Router.Point> route = Router.route(terrain, seed, from.x(), from.z(), toX, toZ, LANE_STEP,
                    site.type().road().winding(), longest(site.type().road()), terrain.deckY());
            if (route == null || route.stream().anyMatch(point -> Math.hypot(point.x() - from.x(), point.z() - from.z())
                    > LANE_ROOM && Street.nearest(streets, point.x(), point.z(), LANE_ROOM * 0.75) != null)) {
                continue;
            }
            Trail path = Trail.of(route, site.type().road(), terrain);
            branches.add(new Branch(path, streets.size(), parent, main.arc()[at]));
            streets.add(street(site, path.points(), main.away() + main.arc()[at] * LANE_WAIT));
            return;
        }
    }

    private static Street street(Site site, List<Router.Point> outward, double away) {
        int end = 0;
        while (end < outward.size() && site.distance(outward.get(end).x(), outward.get(end).z()) <= site.size().radius()) {
            end++;
        }
        return Street.of(outward.subList(0, end), away);
    }
}
