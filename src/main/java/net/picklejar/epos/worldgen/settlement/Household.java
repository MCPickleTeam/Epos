package net.picklejar.epos.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.NpcRecipes;
import net.picklejar.epos.entity.Person;

public record Household(List<Identifier> settlements, List<Identifier> buildings, boolean instead, List<Dweller> people) {
    public static final ResourceKey<Registry<Household>> REGISTRY = ResourceKey.createRegistryKey(
            Identifier.fromNamespaceAndPath(Epos.MODID, "household"));
    private static final int SALT = 14;
    private static final int OUTSIDE = 2;

    static final Codec<Household> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("settlements", List.of()).forGetter(Household::settlements),
            Identifier.CODEC.listOf().optionalFieldOf("buildings", List.of()).forGetter(Household::buildings),
            Codec.BOOL.optionalFieldOf("instead", false).forGetter(Household::instead),
            Dweller.CODEC.listOf().fieldOf("people").forGetter(Household::people)
    ).apply(instance, Household::new));

    public record Dweller(Optional<Identifier> npc, List<Identifier> professions, IntProvider count, float chance) {
        static final Codec<Dweller> CODEC = RecordCodecBuilder.<Dweller>create(instance -> instance.group(
                Identifier.CODEC.optionalFieldOf("npc").forGetter(Dweller::npc),
                ExtraCodecs.compactListCodec(Identifier.CODEC).optionalFieldOf("profession", List.of()).forGetter(Dweller::professions),
                IntProviders.codec(1, 16).optionalFieldOf("count", ConstantInt.of(1)).forGetter(Dweller::count),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Dweller::chance)
        ).apply(instance, Dweller::new)).validate(one -> one.npc.isPresent() == one.professions.isEmpty() ? DataResult.success(one)
                : DataResult.error(() -> "a dweller needs either 'npc' or 'profession'"));

        private Optional<Identifier> who(Identifier land, RandomSource random) {
            return npc.or(() -> Optional.ofNullable(NpcRecipes.local(land, professions.get(random.nextInt(professions.size())))));
        }
    }

    private static List<Household> only(Stream<Household> some) {
        List<Household> all = some.toList();
        List<Household> instead = all.stream().filter(Household::instead).toList();
        return instead.isEmpty() ? all : instead;
    }

    static void settle(WorldGenLevel level, SettlementType type, YardPlan yard, BoundingBox area) {
        Building building = yard.building();
        if (yard.decay().isPresent()) {
            return;
        }
        Identifier settlement = level.registryAccess().lookupOrThrow(SettlementType.REGISTRY).getKey(type);
        Optional<Identifier> id = building.type().flatMap(Holder::unwrapKey).map(ResourceKey::identifier);
        List<Household> local = level.registryAccess().lookupOrThrow(REGISTRY).listElements().map(Holder::value)
                .filter(one -> one.settlements.isEmpty() ? NpcRecipes.land(settlement) : one.settlements.contains(settlement)).toList();
        List<Household> own = only(local.stream().filter(one -> id.filter(one.buildings::contains).isPresent()));
        Optional<Room> home = building.rooms().stream().filter(Room::main).findFirst();
        if (own.isEmpty() && home.isPresent() && !building.common()) {
            own = only(local.stream().filter(one -> one.buildings.isEmpty()));
        }
        if (own.isEmpty()) {
            return;
        }
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(yard.x(), SALT, yard.z()));
        List<BlockPos> places = home.map(room -> inside(yard, room)).orElseGet(() -> outside(yard));
        int next = 0;
        for (Dweller dweller : own.stream().flatMap(one -> one.people.stream()).toList()) {
            boolean lives = random.nextFloat() < dweller.chance();
            int count = dweller.count().sample(random);
            for (int i = 0; lives && i < count; i++) {
                BlockPos place = places.get(next++ % places.size());
                Optional<Identifier> who = dweller.who(settlement, random);
                if (who.isPresent() && area.intersects(place.getX(), place.getZ(), place.getX(), place.getZ())) {
                    Person.settle(level, who.get(), home.isPresent() ? place
                            : place.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place.getX(), place.getZ())));
                }
            }
        }
    }

    private static List<BlockPos> inside(YardPlan yard, Room room) {
        List<BlockPos> places = new ArrayList<>();
        for (int ahead = 0; ahead < room.size().depth() / 2; ahead++) {
            places.add(yard.at(room.side(), room.forward() + ahead).atY(room.floor(yard) + 1));
        }
        return places;
    }

    private static List<BlockPos> outside(YardPlan yard) {
        int ahead = yard.building().depth() / 2 + OUTSIDE;
        return List.of(yard.at(yard.door(), ahead), yard.at(yard.door() - 1, ahead), yard.at(yard.door() + 1, ahead));
    }
}
