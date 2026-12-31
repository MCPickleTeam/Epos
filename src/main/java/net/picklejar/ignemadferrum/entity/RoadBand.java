package net.picklejar.ignemadferrum.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.faction.Unrest;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;

public record RoadBand(Optional<Identifier> faction, Gang gang, int every, Unrest chance, int near, int far, int crowd, int settlements) {
    public static final ResourceKey<Registry<RoadBand>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "road_band"));
    private static final Codec<RoadBand> CODEC = RecordCodecBuilder.<RoadBand>create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("faction").forGetter(RoadBand::faction),
            Gang.CODEC.forGetter(RoadBand::gang),
            ExtraCodecs.POSITIVE_INT.fieldOf("every").forGetter(RoadBand::every),
            Unrest.CODEC.fieldOf("chance").forGetter(RoadBand::chance),
            Codec.intRange(16, 112).optionalFieldOf("near", 40).forGetter(RoadBand::near),
            Codec.intRange(17, 120).optionalFieldOf("far", 80).forGetter(RoadBand::far),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("crowd", 3).forGetter(RoadBand::crowd),
            Codec.intRange(0, 512).optionalFieldOf("settlements", 48).forGetter(RoadBand::settlements)
    ).apply(instance, RoadBand::new)).validate(band -> band.near < band.far ? DataResult.success(band)
            : DataResult.error(() -> "a band has to come nearer at the near than at the far"));
    private static final int SECOND = 20;
    private static final int TRIES = 12;
    private static final int CROWD_REACH = 128;

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry(REGISTRY, CODEC));
        NeoForge.EVENT_BUS.addListener(RoadBand::onTick);
    }

    private static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % SECOND == 0
                && level == IgnemAdFerrum.terrumbra(level.getServer()) && level.getDifficulty() != Difficulty.PEACEFUL) {
            long second = level.getGameTime() / SECOND;
            level.registryAccess().lookupOrThrow(REGISTRY).stream().filter(band -> second % band.every == 0)
                    .forEach(band -> level.players().stream().filter(player -> !player.isSpectator()).toList().forEach(player -> band.meet(level, player)));
        }
    }

    private void meet(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.getRandom();
        Settlements settlements = Settlements.of(level);
        double share = faction.isEmpty() ? ModConfigs.getGameplay().getRoadBandShare() : ModConfigs.getGameplay().getPatrolShare();
        if (faction.isPresent() && !faction.equals(settlements.holder(player.getBlockX(), player.getBlockZ()))
                || random.nextDouble() >= share * chance.at(settlements.unrest(player.getBlockX(), player.getBlockZ()))
                || level.getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(CROWD_REACH), this::alike).size() >= crowd) {
            return;
        }
        List<BlockPos> places = places(settlements, player);
        for (int i = 0; i < TRIES && !places.isEmpty(); i++) {
            BlockPos place = places.get(random.nextInt(places.size()));
            if (level.isLoaded(place) && lonely(settlements, place)) {
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place);
                if (Gang.unseen(level, ground)) {
                    gang.roll(random).forEach(kind -> Person.arrive(level, kind, ground, EntitySpawnReason.EVENT));
                    return;
                }
            }
        }
    }

    private boolean alike(Person person) {
        return faction.isEmpty() ? person.outlaw() : !person.hasHome() && faction.get().equals(person.faction());
    }

    private List<BlockPos> places(Settlements settlements, ServerPlayer player) {
        int x = player.getBlockX();
        int z = player.getBlockZ();
        return settlements.roadsIn(x - far, z - far, x + far, z + far).stream().flatMap(road -> road.between(x, z, near, far).stream()).toList();
    }

    private boolean lonely(Settlements all, BlockPos place) {
        return all.near(place.getX(), place.getZ(), CROWD_REACH * 4).stream()
                .noneMatch(site -> site.distance(place.getX(), place.getZ()) < site.size().radius() + settlements);
    }
}
