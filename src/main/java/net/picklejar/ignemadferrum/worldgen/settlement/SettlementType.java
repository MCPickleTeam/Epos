package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public record SettlementType(HolderSet<Biome> biomes, Optional<Identifier> faction, Optional<Float> custom, Placement placement, List<Size> sizes, Layout layout, Yard yard,
                             List<House> houses, List<Fields.Crop> gardens, Fields.Style fields, RoadStyle road, Ways ways,
                             Signs signs, List<Jetty.Style> waterside, Optional<Ruin> ruins, Optional<Frontier> frontier) {
    static final int ROOM = 5;
    public static final Identifier PLAIN_SIGN = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "homestead");
    public static final ResourceKey<Registry<SettlementType>> REGISTRY = ResourceKey.createRegistryKey(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "settlement"));

    public static final Codec<SettlementType> CODEC = RecordCodecBuilder.<SettlementType>create(
            instance -> instance.group(
                    RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(SettlementType::biomes),
                    Identifier.CODEC.optionalFieldOf("faction").forGetter(SettlementType::faction),
                    Codec.floatRange(0.01F, 1.0F).optionalFieldOf("custom").forGetter(SettlementType::custom),
                    Placement.CODEC.fieldOf("placement").forGetter(SettlementType::placement),
                    ExtraCodecs.nonEmptyList(Size.CODEC.listOf()).fieldOf("sizes").forGetter(SettlementType::sizes),
                    Layout.CODEC.fieldOf("layout").forGetter(SettlementType::layout),
                    Yard.CODEC.fieldOf("yard").forGetter(SettlementType::yard),
                    ExtraCodecs.nonEmptyList(House.CODEC.listOf()).fieldOf("houses").forGetter(SettlementType::houses),
                    ExtraCodecs.nonEmptyList(Fields.Crop.CODEC.listOf()).fieldOf("gardens").forGetter(SettlementType::gardens),
                    Fields.Style.CODEC.fieldOf("fields").forGetter(SettlementType::fields),
                    RoadStyle.CODEC.fieldOf("road").forGetter(SettlementType::road),
                    Ways.CODEC.fieldOf("ways").forGetter(SettlementType::ways),
                    Signs.CODEC.fieldOf("signs").forGetter(SettlementType::signs),
                    Jetty.Style.CODEC.listOf().optionalFieldOf("waterside", List.of()).forGetter(SettlementType::waterside),
                    Ruin.CODEC.optionalFieldOf("ruins").forGetter(SettlementType::ruins),
                    Frontier.CODEC.optionalFieldOf("frontier").forGetter(SettlementType::frontier)
            ).apply(instance, SettlementType::new)).validate(SettlementType::validate);

    private DataResult<SettlementType> validate() {
        if (houses.stream().noneMatch(house -> house.buildings().isEmpty())) {
            return DataResult.error(() -> "there has to be a house without buildings, for ordinary homes");
        }
        if (ruins.isEmpty() && sizes.stream().anyMatch(size -> size.abandoned() > 0.0F || size.emptyHouse() > 0.0F)) {
            return DataResult.error(() -> "abandoned places need ruins");
        }
        if (placement.mix().isEmpty() || !sizes.stream().map(size -> size.role().kind()).collect(Collectors.toSet()).containsAll(placement.mix().keySet())) {
            return DataResult.error(() -> "the mix needs a kind, and every kind in it needs a size");
        }
        int least = houses.stream().filter(house -> house.buildings().isEmpty()).flatMap(house -> house.bodies().unwrap().stream())
                .mapToInt(body -> Math.max(body.value().width(), body.value().depth())).max().orElse(0) / 2 * 2 + ROOM;
        return layout.frontage().minInclusive() < least || sizes.stream().flatMap(size -> size.palisade().stream())
                .anyMatch(palisade -> palisade.frontage().minInclusive() < least)
                ? DataResult.error(() -> "frontage is too narrow for the house, the least is " + least)
                : DataResult.success(this);
    }

    SettlementType kept(Size size) {
        return size.garrison().flatMap(Garrison::yard).map(own -> new SettlementType(biomes, faction, custom, placement, sizes, layout, own, houses,
                gardens, fields, road, ways, signs, waterside, ruins, frontier)).orElse(this);
    }

    SettlementType paved(int width) {
        return new SettlementType(biomes, faction, custom, placement, sizes, layout, yard, houses, gardens, fields, road.widened(width), ways,
                signs, waterside, ruins, frontier);
    }

    private int grown(int reach, int mapSize) {
        return (int) ((long) reach * placement.spacing(mapSize) / placement.spacing());
    }

    int pathReach(int mapSize) {
        return grown(ways.reach(), mapSize);
    }

    int highwayReach(int mapSize) {
        return ways.highway().map(highway -> grown(highway.reach(), mapSize)).orElse(0);
    }

    int highwayApart(int mapSize) {
        return ways.highway().map(highway -> grown(highway.apart(), mapSize)).orElse(0);
    }

    int footReach(int mapSize) {
        return ways.footpath().map(footpath -> grown(footpath.reach(), mapSize)).orElse(0);
    }

    int pathWidth(Size size) {
        return ways.widths().getOrDefault(size.name(), road.width());
    }

    int outskirts() {
        return Math.max(fields.reach(), waterside.stream().mapToInt(style -> style.reach() + Jetty.ROOM * 2).max().orElse(0));
    }

    int widest() {
        return sizes.stream().mapToInt(Size::radius).max().orElse(0);
    }

    public record Frontier(HolderSet<Biome> biomes, double influence, double threat) {
        static final Codec<Frontier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Frontier::biomes),
                Codec.doubleRange(0.0, 1.0).fieldOf("influence").forGetter(Frontier::influence),
                Codec.doubleRange(0.0, 1.0).fieldOf("threat").forGetter(Frontier::threat)
        ).apply(instance, Frontier::new));
    }

    public record Placement(int spacing, float chance, int gap, float growth, float population, float riverside,
                            Map<Kind, Integer> mix) {
        static final Codec<Placement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(64, 16_384).fieldOf("spacing").forGetter(Placement::spacing),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Placement::chance),
                Codec.intRange(0, 4096).fieldOf("gap").forGetter(Placement::gap),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("growth", 0.0F).forGetter(Placement::growth),
                Codec.floatRange(0.05F, 8.0F).optionalFieldOf("population", 1.0F).forGetter(Placement::population),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("riverside", 0.0F).forGetter(Placement::riverside),
                Codec.unboundedMap(Kind.CODEC, ExtraCodecs.POSITIVE_INT).fieldOf("mix").forGetter(Placement::mix)
        ).apply(instance, Placement::new));

        int spacing(int mapSize) {
            return Math.max(64, (int) (spacing * Math.pow(mapSize, growth) / Math.sqrt(population)));
        }
    }

    public enum Kind implements StringRepresentable {
        SMALL("small"),
        MEDIUM("medium"),
        LARGE("large"),
        FORT("fort");

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Role(Kind kind, int share) {
        static final MapCodec<Role> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Kind.CODEC.fieldOf("kind").forGetter(Role::kind),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("share", 1).forGetter(Role::share)
        ).apply(instance, Role::new));
    }

    public record Size(Identifier name, Role role, int radius, IntProvider yards, int lanes, int mostLanes,
                       Optional<Palisade.Style> palisade, List<List<Choice>> required,
                       HolderSet<BuildingType> buildings, List<List<Choice>> outlying,
                       Optional<Holder<NameBank>> names, float abandoned, float emptyHouse,
                       Identifier sign, Optional<Identifier> abandonedSign, Optional<Garrison> garrison) {
        static final Codec<Size> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("name").forGetter(Size::name),
                Role.CODEC.forGetter(Size::role),
                Codec.intRange(16, 384).fieldOf("radius").forGetter(Size::radius),
                IntProviders.codec(1, 128).fieldOf("yards").forGetter(Size::yards),
                Codec.intRange(0, 16).optionalFieldOf("lanes", 0).forGetter(Size::lanes),
                Codec.intRange(0, 16).optionalFieldOf("most_lanes", 0).forGetter(Size::mostLanes),
                Palisade.Style.CODEC.optionalFieldOf("palisade").forGetter(Size::palisade),
                ExtraCodecs.nonEmptyList(Choice.CODEC.listOf()).listOf().optionalFieldOf("required", List.of()).forGetter(Size::required),
                RegistryCodecs.homogeneousList(BuildingType.REGISTRY).optionalFieldOf("buildings", HolderSet.empty()).forGetter(Size::buildings),
                ExtraCodecs.nonEmptyList(Choice.CODEC.listOf()).listOf().optionalFieldOf("outlying", List.of()).forGetter(Size::outlying),
                RegistryFixedCodec.create(NameBank.REGISTRY).optionalFieldOf("names").forGetter(Size::names),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("abandoned", 0.0F).forGetter(Size::abandoned),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("empty_house", 0.0F).forGetter(Size::emptyHouse),
                Identifier.CODEC.optionalFieldOf("sign", PLAIN_SIGN).forGetter(Size::sign),
                Identifier.CODEC.optionalFieldOf("abandoned_sign").forGetter(Size::abandonedSign),
                Garrison.CODEC.optionalFieldOf("garrison").forGetter(Size::garrison)
        ).apply(instance, Size::new));

        boolean mounted() {
            return required.stream().flatMap(List::stream).flatMap(choice -> choice.building().stream())
                    .anyMatch(building -> building.value().mound().isPresent());
        }
    }

    public record Garrison(float far, Optional<Yard> yard) {
        static final Codec<Garrison> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("far", 1.0F).forGetter(Garrison::far),
                Yard.CODEC.optionalFieldOf("yard").forGetter(Garrison::yard)
        ).apply(instance, Garrison::new));
    }

    public record Choice(Optional<Holder<BuildingType>> building, int weight) {
        static final Codec<Choice> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryFixedCodec.create(BuildingType.REGISTRY).optionalFieldOf("building").forGetter(Choice::building),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Choice::weight)
        ).apply(instance, Choice::new));
    }

    public record Layout(IntProvider frontage, IntProvider spacing, IntProvider yard, int depth, float gapChance, int maxSlope) {
        static final Codec<Layout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                IntProviders.codec(8, 128).fieldOf("frontage").forGetter(Layout::frontage),
                IntProviders.codec(0, 32).fieldOf("spacing").forGetter(Layout::spacing),
                IntProviders.codec(1, 32).fieldOf("yard").forGetter(Layout::yard),
                Codec.intRange(16, Plots.DEEPEST - 1).fieldOf("depth").forGetter(Layout::depth),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("gap_chance", 0.0F).forGetter(Layout::gapChance),
                Codec.intRange(0, 32).fieldOf("max_slope").forGetter(Layout::maxSlope)
        ).apply(instance, Layout::new));
    }

    public record Yard(BlockStateProvider fence, float fenceChance, float gaps, BlockStateProvider props, float propChance,
                       BlockStateProvider lawn, float lawnChance, Optional<Holder<ConfiguredFeature<?, ?>>> tree, float treeChance,
                       Optional<BlockStateProvider> gate) {
        static final Codec<Yard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("fence").forGetter(Yard::fence),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("fence_chance", 1.0F).forGetter(Yard::fenceChance),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("gaps", 0.0F).forGetter(Yard::gaps),
                BlockStateProvider.CODEC.fieldOf("props").forGetter(Yard::props),
                Codec.floatRange(0.0F, 1.0F).fieldOf("prop_chance").forGetter(Yard::propChance),
                BlockStateProvider.CODEC.fieldOf("lawn").forGetter(Yard::lawn),
                Codec.floatRange(0.0F, 1.0F).fieldOf("lawn_chance").forGetter(Yard::lawnChance),
                ConfiguredFeature.CODEC.optionalFieldOf("tree").forGetter(Yard::tree),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("tree_chance", 0.0F).forGetter(Yard::treeChance),
                BlockStateProvider.CODEC.optionalFieldOf("gate").forGetter(Yard::gate)
        ).apply(instance, Yard::new));
    }
}

