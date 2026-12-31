package net.picklejar.epos.entity.creature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.ModEntities;

public record CreatureSpawns(HolderSet<Biome> biomes, List<Flock> creatures) implements BiomeModifier {
    private static final int LIGHT = 8;

    static final MapCodec<CreatureSpawns> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Biome.LIST_CODEC.fieldOf("biomes").forGetter(CreatureSpawns::biomes),
            Flock.CODEC.listOf().fieldOf("creatures").forGetter(CreatureSpawns::creatures)
    ).apply(instance, CreatureSpawns::new));

    public record Flock(Identifier creature, int weight, int min, int max) {
        private static final Codec<Flock> CODEC = RecordCodecBuilder.<Flock>create(instance -> instance.group(
                Identifier.CODEC.fieldOf("creature").forGetter(Flock::creature),
                ExtraCodecs.POSITIVE_INT.fieldOf("weight").forGetter(Flock::weight),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("min", 1).forGetter(Flock::min),
                ExtraCodecs.POSITIVE_INT.fieldOf("max").forGetter(Flock::max)
        ).apply(instance, Flock::new)).validate(flock -> flock.min > flock.max
                ? DataResult.error(() -> "min is more than max for " + flock.creature) : DataResult.success(flock));

        private Optional<EntityType<?>> ownType() {
            return BuiltInRegistries.ENTITY_TYPE.getOptional(creature);
        }
    }

    public static void register(IEventBus modEventBus) {
        DeferredRegister<MapCodec<? extends BiomeModifier>> modifiers =
                DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Epos.MODID);
        modifiers.register("add_creatures", () -> CODEC);
        modifiers.register(modEventBus);
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> ModEntities.CREATURES.forEach(type -> event.register(type.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CreatureSpawns::suits,
                RegisterSpawnPlacementsEvent.Operation.REPLACE)));
    }

    public static boolean suits(EntityType<Creature> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        return (ground.is(BlockTags.ANIMALS_SPAWNABLE_ON) || ground.is(BlockTags.GRASS_BLOCKS) || ground.is(BlockTags.DIRT))
                && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos, 0) > LIGHT)
                && (type != ModEntities.CREATURE.get() || choose(level.registryAccess(), level.getBiome(pos), random).isPresent());
    }

    static Optional<Identifier> choose(HolderLookup.Provider registries, Holder<Biome> biome, RandomSource random) {
        List<Flock> here = registries.lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).listElements().map(Holder::value)
                .filter(CreatureSpawns.class::isInstance).map(CreatureSpawns.class::cast).filter(spawns -> spawns.biomes.contains(biome))
                .flatMap(spawns -> spawns.creatures.stream()).filter(flock -> flock.ownType().isEmpty()).toList();
        int left = random.nextInt(Math.max(1, here.stream().mapToInt(Flock::weight).sum()));
        for (Flock flock : here) {
            left -= flock.weight;
            if (left < 0) {
                return Optional.of(flock.creature);
            }
        }
        return Optional.empty();
    }

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase == Phase.ADD && biomes.contains(biome)) {
            creatures.forEach(flock -> builder.getMobSpawnSettings().addSpawn(MobCategory.CREATURE, flock.weight,
                    new MobSpawnSettings.SpawnerData(flock.ownType().orElseGet(ModEntities.CREATURE), flock.min, flock.max)));
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}
