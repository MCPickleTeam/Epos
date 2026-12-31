package net.picklejar.ignemadferrum.worldgen.ore;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.worldgen.DepositBelt;
import net.picklejar.ignemadferrum.common.worldgen.DepositShape;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.worldgen.TerrumbraSurfaceChunkGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class DepositFeature extends Feature<DepositFeature.Config> {
    private static final double SMALL = 0.35;
    private static final double LARGEST = 1.15;
    private static final int COVER = 4;
    private static final int TURN_SALT = 31_337;
    private static final long BELT_SALT = 0x9E3779B97F4A7C15L;
    private static final double STRAYS_OFF = 0.35;
    private static final Codec<DepositShape.Kind> KIND = Codec.STRING.xmap(
            name -> DepositShape.Kind.valueOf(name.toUpperCase(Locale.ROOT)), kind -> kind.name().toLowerCase(Locale.ROOT));

    public record Body(double reach, double rise, double thickness, int beds) {
        static final com.mojang.serialization.MapCodec<Body> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(1, 256).fieldOf("reach").forGetter(Body::reach),
                Codec.doubleRange(1, 128).fieldOf("rise").forGetter(Body::rise),
                Codec.doubleRange(1, 32).fieldOf("thickness").forGetter(Body::thickness),
                Codec.intRange(1, 8).optionalFieldOf("beds", 1).forGetter(Body::beds)
        ).apply(instance, Body::new));
    }

    public record Land(HolderSet<Biome> biomes, double chance, double greatChance) {
        static final Codec<Land> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Land::biomes),
                Codec.doubleRange(0, 1).fieldOf("chance").forGetter(Land::chance),
                Codec.doubleRange(0, 1).optionalFieldOf("great_chance", 0.0).forGetter(Land::greatChance)
        ).apply(instance, Land::new));
    }

    public record Config(DepositShape.Kind shape, Block ore, HolderSet<Block> hosts, int salt, int spacing, double chance,
                         double greatChance, List<Land> lands, int minY, int maxY, Body body, double density, double richShare, int belt, Optional<Item> trace)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                KIND.fieldOf("shape").forGetter(Config::shape),
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("ore").forGetter(Config::ore),
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("hosts").forGetter(Config::hosts),
                Codec.INT.fieldOf("salt").forGetter(Config::salt),
                Codec.intRange(1, 1024).fieldOf("spacing").forGetter(Config::spacing),
                Codec.doubleRange(0, 1).fieldOf("chance").forGetter(Config::chance),
                Codec.doubleRange(0, 1).optionalFieldOf("great_chance", 0.0).forGetter(Config::greatChance),
                Land.CODEC.listOf().optionalFieldOf("lands", List.of()).forGetter(Config::lands),
                Codec.INT.fieldOf("min_y").forGetter(Config::minY),
                Codec.INT.fieldOf("max_y").forGetter(Config::maxY),
                Body.CODEC.forGetter(Config::body),
                Codec.doubleRange(0, 1).fieldOf("density").forGetter(Config::density),
                Codec.doubleRange(0, 1).fieldOf("rich_share").forGetter(Config::richShare),
                Codec.intRange(0, 65536).optionalFieldOf("belt", 0).forGetter(Config::belt),
                BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("trace").forGetter(Config::trace)
        ).apply(instance, Config::new));

        public int farthest() {
            return Mth.ceil(LARGEST * (body.reach() + body.rise()) + body.beds() * (body.thickness() * 2 + 4) + 8);
        }

        @Override
        public boolean equals(Object other) {
            return this == other;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }
    }

    public record Site(DepositShape shape, boolean great, boolean stray) {
    }

    private record Cell(Config config, ChunkGenerator generator, int x, int z, int turn) {
    }

    private static final Map<Cell, Optional<Site>> SITES = ServerState.perServer(new ConcurrentHashMap<>());

    public DepositFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        if (!ModConfigs.getOres().deposits()) {
            return false;
        }
        Config config = context.config();
        ServerLevel level = context.level().getLevel();
        ChunkPos chunkPos = ChunkPos.containing(context.origin());
        ChunkAccess chunk = context.level().getChunk(context.origin());
        boolean placed = false;
        for (Site site : near(level, config, chunkPos.getMiddleBlockX(), chunkPos.getMiddleBlockZ(), config.farthest() + 8)) {
            placed |= lay(chunk, chunkPos, config, site);
        }
        return placed;
    }

    private static boolean lay(ChunkAccess chunk, ChunkPos at, Config config, Site site) {
        DepositShape shape = site.shape();
        int span = shape.span();
        int fromX = Math.max(at.getMinBlockX(), shape.x() - span);
        int toX = Math.min(at.getMaxBlockX(), shape.x() + span);
        int fromZ = Math.max(at.getMinBlockZ(), shape.z() - span);
        int toZ = Math.min(at.getMaxBlockZ(), shape.z() + span);
        int fromY = Math.max(chunk.getMinY(), shape.y() - shape.tall());
        int toY = Math.min(chunk.getMaxY(), shape.y() + shape.tall());
        boolean placed = false;
        for (int y = fromY; y <= toY; y++) {
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
            if (section.hasOnlyAir()) {
                continue;
            }
            for (int x = fromX; x <= toX; x++) {
                for (int z = fromZ; z <= toZ; z++) {
                    BlockState rock = section.getBlockState(x & 15, y & 15, z & 15);
                    if (!(site.stray() ? hostsAny(rock) : rock.is(config.hosts()))) {
                        continue;
                    }
                    DepositShape.Grain grain = shape.grain(config.density(), config.richShare(), x, y, z);
                    if (grain == DepositShape.Grain.NONE) {
                        continue;
                    }
                    section.setBlockState(x & 15, y & 15, z & 15,
                            OreVariants.in(rock.getBlock(), config.ore(), grain == DepositShape.Grain.POOR), false);
                    placed = true;
                }
            }
        }
        if (placed) {
            chunk.markUnsaved();
        }
        return placed;
    }

    public static List<Site> near(ServerLevel level, Config config, int blockX, int blockZ, int reach) {
        int side = config.spacing() * 16;
        int turns = Mth.ceil(Math.max(1.0, Math.max(ModConfigs.getOres().depositShare(), ModConfigs.getOres().strayShare())));
        List<Site> sites = new ArrayList<>();
        for (int x = Math.floorDiv(blockX - reach, side); x <= Math.floorDiv(blockX + reach, side); x++) {
            for (int z = Math.floorDiv(blockZ - reach, side); z <= Math.floorDiv(blockZ + reach, side); z++) {
                for (int turn = 0; turn < turns; turn++) {
                    site(level, config, x, z, turn).ifPresent(sites::add);
                }
            }
        }
        return sites;
    }

    private static Optional<Site> site(ServerLevel level, Config config, int cellX, int cellZ, int turn) {
        Cell cell = new Cell(config, level.getChunkSource().getGenerator(), cellX, cellZ, turn);
        Optional<Site> known = SITES.get(cell);
        if (known == null) {
            known = settle(level, cell);
            SITES.put(cell, known);
        }
        return known;
    }

    private static Optional<Site> settle(ServerLevel level, Cell cell) {
        Config config = cell.config();
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(cell.x(), config.salt() + cell.turn() * TURN_SALT, cell.z()));
        random.nextLong();
        double luck = random.nextDouble();
        int side = config.spacing() * 16;
        int x = cell.x() * side + side / 10 + random.nextInt(Math.max(1, side * 4 / 5));
        int z = cell.z() * side + side / 10 + random.nextInt(Math.max(1, side * 4 / 5));
        int y = Mth.nextInt(random, config.minY(), Math.max(config.minY(), config.maxY()));
        RandomState randomState = level.getChunkSource().randomState();
        DepositBelt belt = new DepositBelt(level.getSeed() ^ config.salt() * BELT_SALT, Math.max(1, config.belt()));
        boolean belted = config.belt() == 0 || belt.holds(config.shape(), x, z);
        Optional<Land> land = belted ? land(cell.generator(), randomState, config, x, y, z) : Optional.empty();
        boolean owned = !config.lands().isEmpty();
        double homeChance = owned ? land.map(Land::chance).orElse(0.0) : belted ? config.chance() : 0.0;
        boolean homeLuck = luck < homeChance * ModConfigs.getOres().depositShare() - cell.turn();
        boolean strayLuck = owned && luck < config.chance() * ModConfigs.getOres().strayShare() - cell.turn();
        if (!homeLuck && !strayLuck) {
            return Optional.empty();
        }
        Block rock = rockAt(cell.generator(), randomState, x, y, z);
        boolean home = homeLuck && config.hosts().contains(rock.builtInRegistryHolder());
        boolean stray = !home && strayLuck && hostsAny(rock.defaultBlockState());
        if (!home && !stray
                || y + COVER > cell.generator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState)) {
            return Optional.empty();
        }
        boolean great = random.nextDouble() < (stray ? 0.0 : land.map(Land::greatChance).orElse(config.greatChance()));
        double size = (great ? 1.0 : SMALL) * Mth.lerp(random.nextDouble(), 0.85, LARGEST);
        Body body = config.body();
        int beds = 1 + random.nextInt(great ? body.beds() : (body.beds() + 1) / 2);
        double tilt = Math.toRadians(config.shape() == DepositShape.Kind.LODE
                ? Mth.lerp(random.nextDouble(), 55.0, 80.0) : random.nextDouble() * 8.0);
        double yaw = random.nextDouble() * Math.PI * 2.0;
        if (config.shape() == DepositShape.Kind.LODE && config.belt() > 0) {
            yaw = belt.course(x, z) + (random.nextDouble() - 0.5) * STRAYS_OFF;
        }
        return Optional.of(new Site(new DepositShape(config.shape(), random.nextLong(), x, y, z, body.reach() * size,
                body.rise() * size, Math.max(1.6, body.thickness() * Math.sqrt(size)), beds,
                yaw, tilt), great, stray));
    }

    private static Optional<Land> land(ChunkGenerator generator, RandomState randomState, Config config, int x, int y, int z) {
        if (config.lands().isEmpty()) {
            return Optional.empty();
        }
        if (!(generator instanceof TerrumbraSurfaceChunkGenerator)) {
            return Optional.of(config.lands().getFirst());
        }
        Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), randomState.sampler());
        return config.lands().stream().filter(land -> land.biomes().contains(biome)).findFirst();
    }

    private static boolean hostsAny(BlockState rock) {
        return rock.is(BlockTags.STONE_ORE_REPLACEABLES) || rock.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
    }

    private static Block rockAt(ChunkGenerator generator, RandomState randomState, int x, int y, int z) {
        return generator instanceof TerrumbraSurfaceChunkGenerator terrumbra ? terrumbra.rockAt(randomState, x, y, z)
                : y < 0 ? Blocks.DEEPSLATE : Blocks.STONE;
    }
}
