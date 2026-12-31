package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.entity.Person;

public record Household(List<Identifier> settlements, List<Identifier> buildings, List<Dweller> people) {
    public static final ResourceKey<Registry<Household>> REGISTRY = ResourceKey.createRegistryKey(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "household"));
    private static final int SALT = 14;
    private static final int OUTSIDE = 2;

    static final Codec<Household> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.listOf().fieldOf("settlements").forGetter(Household::settlements),
            Identifier.CODEC.listOf().optionalFieldOf("buildings", List.of()).forGetter(Household::buildings),
            Dweller.CODEC.listOf().fieldOf("people").forGetter(Household::people)
    ).apply(instance, Household::new));

    public record Dweller(Identifier npc, IntProvider count, float chance) {
        static final Codec<Dweller> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("npc").forGetter(Dweller::npc),
                IntProviders.codec(1, 16).fieldOf("count").forGetter(Dweller::count),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Dweller::chance)
        ).apply(instance, Dweller::new));
    }

    static void settle(WorldGenLevel level, SettlementType type, YardPlan yard, BoundingBox area) {
        Building building = yard.building();
        if (yard.decay().isPresent()) {
            return;
        }
        Identifier settlement = level.registryAccess().lookupOrThrow(SettlementType.REGISTRY).getKey(type);
        Optional<Identifier> id = building.type().flatMap(Holder::unwrapKey).map(ResourceKey::identifier);
        List<Household> local = level.registryAccess().lookupOrThrow(REGISTRY).listElements().map(Holder::value)
                .filter(one -> one.settlements.contains(settlement)).toList();
        List<Household> own = local.stream().filter(one -> id.filter(one.buildings::contains).isPresent()).toList();
        Optional<Room> home = building.rooms().stream().filter(Room::main).findFirst();
        if (own.isEmpty() && home.isPresent() && !building.common()) {
            own = local.stream().filter(one -> one.buildings.isEmpty()).toList();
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
                if (area.intersects(place.getX(), place.getZ(), place.getX(), place.getZ())) {
                    Person.settle(level, dweller.npc(), home.isPresent() ? place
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
