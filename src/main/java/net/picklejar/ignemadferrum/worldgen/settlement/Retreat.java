package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.entity.Gang;
import net.picklejar.ignemadferrum.faction.Unrest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public record Retreat(int spacing, float chance, int woods, int settlements, Path path, Optional<Water> water, Optional<Border> border, Optional<Unrest> unrest, Optional<Gang> people,
                      WeightedList<Layout> layouts, List<Variant> variants, Optional<Identifier> sign) {
    public static final ResourceKey<Registry<Retreat>> REGISTRY = ResourceKey.createRegistryKey(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "retreat"));
    static final int MARGIN = 32;
    private static final int TRIES = 48;
    private static final int JOINS = 3;
    private static final int STEP = 24;

    public static final Codec<Retreat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(MARGIN * 4, 16_384).fieldOf("spacing").forGetter(Retreat::spacing),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Retreat::chance),
            Codec.intRange(0, 256).optionalFieldOf("woods", 0).forGetter(Retreat::woods),
            Codec.intRange(0, 1024).fieldOf("settlements").forGetter(Retreat::settlements),
            Path.CODEC.fieldOf("path").forGetter(Retreat::path),
            Water.CODEC.optionalFieldOf("water").forGetter(Retreat::water),
            Border.CODEC.optionalFieldOf("border").forGetter(Retreat::border),
            Unrest.CODEC.optionalFieldOf("unrest").forGetter(Retreat::unrest),
            Gang.CODEC.codec().optionalFieldOf("people").forGetter(Retreat::people),
            WeightedList.nonEmptyCodec(Layout.CODEC).fieldOf("layouts").forGetter(Retreat::layouts),
            ExtraCodecs.nonEmptyList(Variant.CODEC.listOf()).fieldOf("variants").forGetter(Retreat::variants),
            Identifier.CODEC.optionalFieldOf("sign").forGetter(Retreat::sign)
    ).apply(instance, Retreat::new));

    record Path(int width, int least, int most) {
        static final int ASIDE = 32;
        static final Codec<Path> CODEC = RecordCodecBuilder.<Path>create(instance -> instance.group(
                Codec.intRange(1, 7).optionalFieldOf("width", 2).forGetter(Path::width),
                Codec.intRange(0, 256).fieldOf("least").forGetter(Path::least),
                Codec.intRange(1, 2048).fieldOf("most").forGetter(Path::most)
        ).apply(instance, Path::new)).validate(path -> path.least < path.most ? DataResult.success(path)
                : DataResult.error(() -> "the road has to be nearer at the least than at the most"));

        int reach() {
            return MARGIN + most + ASIDE;
        }
    }

    record Way(Trail trail, RoadStyle style) {
    }

    record Place(Camp camp, Optional<Way> way, Optional<Gang> people) {
        private static final int BESIDE = 2;

        boolean near(int x, int z, int reach) {
            return camp.near(x, z, reach) || way.filter(path -> path.trail().passes(x, z, Math.min(reach, path.style().width() / 2 + BESIDE))).isPresent();
        }

        boolean touches(BoundingBox area) {
            return camp.touches(area) || way.filter(path -> path.trail().box()
                    .intersects(area.minX(), area.minZ(), area.maxX(), area.maxZ())).isPresent();
        }
    }

    record Water(int least, int most) {
        static final Codec<Water> CODEC = RecordCodecBuilder.<Water>create(instance -> instance.group(
                Codec.intRange(0, 256).fieldOf("least").forGetter(Water::least),
                Codec.intRange(1, 256).fieldOf("most").forGetter(Water::most)
        ).apply(instance, Water::new)).validate(water -> water.least < water.most ? DataResult.success(water)
                : DataResult.error(() -> "water has to be nearer at the least than at the most"));
    }

    record Border(Identifier faction, double least, double most) {
        static final Codec<Border> CODEC = RecordCodecBuilder.<Border>create(instance -> instance.group(
                Identifier.CODEC.fieldOf("faction").forGetter(Border::faction),
                Codec.doubleRange(0.0, 1.0).fieldOf("least").forGetter(Border::least),
                Codec.doubleRange(0.0, 1.0).fieldOf("most").forGetter(Border::most)
        ).apply(instance, Border::new)).validate(border -> border.least < border.most ? DataResult.success(border)
                : DataResult.error(() -> "the threat at a border has to be lower at the least than at the most"));

        boolean holds(double threat) {
            return threat >= least && threat <= most;
        }
    }

    interface Threat {
        double at(Identifier faction, int x, int z);
    }

    interface Wildness {
        double at(int x, int z);
    }

    record Variant(HolderSet<Biome> biomes, Map<String, Layout.Mark> key) {
        static final Codec<Variant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Variant::biomes),
                Codec.unboundedMap(Codec.string(1, 1), Layout.Mark.CODEC).optionalFieldOf("key", Map.of()).forGetter(Variant::key)
        ).apply(instance, Variant::new));
    }

    interface Climate {
        Holder<Biome> at(int x, int z);
    }

    Optional<Place> settle(Terrain terrain, Climate climate, Threat threat, Wildness wildness, RandomSource random, int cellX, int cellZ, Function<Camp, Optional<Place>> join) {
        float luck = random.nextFloat();
        if (luck >= chance) {
            return Optional.empty();
        }
        Layout drawn = layouts.getRandomOrThrow(random).built(random);
        int joins = 0;
        for (int attempt = 0; attempt < TRIES && joins < JOINS; attempt++) {
            int x = cellX * spacing + MARGIN + random.nextInt(spacing - MARGIN * 2);
            int z = cellZ * spacing + MARGIN + random.nextInt(spacing - MARGIN * 2);
            Holder<Biome> home = climate.at(x, z);
            Optional<Variant> variant = variants.stream().filter(found -> found.biomes().contains(home)).findFirst();
            if (variant.isEmpty() || border.filter(line -> !line.holds(threat.at(line.faction(), x, z))).isPresent()
                    || unrest.filter(share -> luck >= chance * share.at(wildness.at(x, z))).isPresent()
                    || terrain.wet(x, z) || !deep(variant.get(), climate, x, z)) {
                continue;
            }
            Optional<Camp> camp = water.map(near -> shore(near, terrain, x, z)).orElseGet(() -> Optional.of(Direction.Plane.HORIZONTAL.getRandomDirection(random)))
                    .flatMap(way -> Camp.around(terrain, drawn.with(variant.get().key()), x, z, way.getOpposite()));
            if (camp.isPresent()) {
                Optional<Place> place = join.apply(camp.get());
                if (place.isPresent()) {
                    return place;
                }
                joins++;
            }
        }
        return Optional.empty();
    }

    private boolean deep(Variant variant, Climate climate, int x, int z) {
        return Direction.Plane.HORIZONTAL.stream().allMatch(way -> variant.biomes().contains(
                climate.at(x + way.getStepX() * woods, z + way.getStepZ() * woods)));
    }

    private Optional<Direction> shore(Water water, Terrain terrain, int x, int z) {
        double nearest = water.most();
        Direction way = null;
        for (int nodeX = Math.ceilDiv(x - water.most(), STEP) * STEP; nodeX <= x + water.most(); nodeX += STEP) {
            for (int nodeZ = Math.ceilDiv(z - water.most(), STEP) * STEP; nodeZ <= z + water.most(); nodeZ += STEP) {
                double away = Math.hypot(nodeX - x, nodeZ - z);
                if (away < nearest && terrain.wet(nodeX, nodeZ)) {
                    nearest = away;
                    way = Direction.getApproximateNearest(nodeX - x, 0.0, nodeZ - z);
                }
            }
        }
        return way == null || nearest < water.least() ? Optional.empty() : Optional.of(way);
    }
}
