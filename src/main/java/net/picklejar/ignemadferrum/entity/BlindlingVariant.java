package net.picklejar.ignemadferrum.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.advancements.criterion.MinMaxBounds;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record BlindlingVariant(Identifier texture, List<Climate> climates, Optional<HolderSet<Biome>> biomes, int priority,
        Optional<Float> chance, float strength) {
    public static final ResourceKey<Registry<BlindlingVariant>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "blindling_variant"));

    private static final Codec<BlindlingVariant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("texture").forGetter(BlindlingVariant::texture),
            Climate.CODEC.listOf().optionalFieldOf("climates", List.of()).forGetter(BlindlingVariant::climates),
            RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("biomes").forGetter(BlindlingVariant::biomes),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(BlindlingVariant::priority),
            Codec.floatRange(0, 1).optionalFieldOf("chance").forGetter(BlindlingVariant::chance),
            Codec.floatRange(0.1F, 10).optionalFieldOf("strength", 1F).forGetter(BlindlingVariant::strength)
    ).apply(instance, BlindlingVariant::new));

    public record Climate(MinMaxBounds.Doubles temperature, MinMaxBounds.Doubles downfall) {
        private static final Codec<Climate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                MinMaxBounds.Doubles.CODEC.optionalFieldOf("temperature", MinMaxBounds.Doubles.ANY).forGetter(Climate::temperature),
                MinMaxBounds.Doubles.CODEC.optionalFieldOf("downfall", MinMaxBounds.Doubles.ANY).forGetter(Climate::downfall)
        ).apply(instance, Climate::new));

        private boolean suits(Biome biome) {
            Biome.ClimateSettings climate = biome.getModifiedClimateSettings();
            return temperature.matches(climate.temperature()) && downfall.matches(climate.downfall());
        }
    }

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC);
    }

    private boolean suits(Holder<Biome> biome) {
        return (biomes.isEmpty() || biomes.get().contains(biome))
                && (climates.isEmpty() || climates.stream().anyMatch(climate -> climate.suits(biome.value())));
    }

    public static Optional<Holder.Reference<BlindlingVariant>> choose(Registry<BlindlingVariant> registry, Holder<Biome> biome,
            RandomSource random) {
        List<Holder.Reference<BlindlingVariant>> suitable = registry.listElements().filter(variant -> variant.value().suits(biome)).toList();
        float roll = random.nextFloat();
        for (Holder.Reference<BlindlingVariant> variant : suitable) {
            roll -= variant.value().chance().orElse(0F);
            if (roll < 0) {
                return Optional.of(variant);
            }
        }
        List<Holder.Reference<BlindlingVariant>> usual = suitable.stream().filter(variant -> variant.value().chance().isEmpty()).toList();
        int highest = usual.stream().mapToInt(variant -> variant.value().priority()).max().orElse(0);
        List<Holder.Reference<BlindlingVariant>> best = usual.stream().filter(variant -> variant.value().priority() == highest).toList();
        return best.isEmpty() ? Optional.empty() : Optional.of(best.get(random.nextInt(best.size())));
    }
}
