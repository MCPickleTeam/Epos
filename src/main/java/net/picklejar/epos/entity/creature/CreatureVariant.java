package net.picklejar.epos.entity.creature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.BlindlingVariant.Climate;

public record CreatureVariant(Identifier creature, Optional<Identifier> model, Optional<Identifier> texture, Optional<Identifier> glow,
        Map<String, Identifier> sounds, List<String> hides, Map<Holder<Attribute>, Double> attributes, List<Climate> climates, Optional<HolderSet<Biome>> biomes,
        int priority, int weight) {
    public static final ResourceKey<Registry<CreatureVariant>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "creature_variant"));

    private static final Codec<CreatureVariant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("creature").forGetter(CreatureVariant::creature),
            Identifier.CODEC.optionalFieldOf("model").forGetter(CreatureVariant::model),
            Identifier.CODEC.optionalFieldOf("texture").forGetter(CreatureVariant::texture),
            Identifier.CODEC.optionalFieldOf("glow").forGetter(CreatureVariant::glow),
            Codec.unboundedMap(Codec.STRING, Identifier.CODEC).optionalFieldOf("sounds", Map.of()).forGetter(CreatureVariant::sounds),
            Codec.STRING.listOf().optionalFieldOf("hides", List.of()).forGetter(CreatureVariant::hides),
            CreatureKind.attributesCodec().optionalFieldOf("attributes", Map.of()).forGetter(CreatureVariant::attributes),
            Climate.CODEC.listOf().optionalFieldOf("climates", List.of()).forGetter(CreatureVariant::climates),
            RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("biomes").forGetter(CreatureVariant::biomes),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(CreatureVariant::priority),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(CreatureVariant::weight)
    ).apply(instance, CreatureVariant::new));

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC, CODEC);
    }

    private boolean suits(Holder<Biome> biome) {
        return (biomes.isEmpty() || biomes.get().contains(biome))
                && (climates.isEmpty() || climates.stream().anyMatch(climate -> climate.suits(biome.value())));
    }

    static Optional<Identifier> choose(HolderLookup.Provider registries, Identifier creature, Holder<Biome> biome, RandomSource random) {
        List<Holder.Reference<CreatureVariant>> suitable = registries.lookupOrThrow(REGISTRY).listElements()
                .filter(variant -> variant.value().creature.equals(creature) && variant.value().suits(biome)).toList();
        int highest = suitable.stream().mapToInt(variant -> variant.value().priority).max().orElse(0);
        List<Holder.Reference<CreatureVariant>> best = suitable.stream().filter(variant -> variant.value().priority == highest).toList();
        int left = random.nextInt(Math.max(1, best.stream().mapToInt(variant -> variant.value().weight).sum()));
        for (Holder.Reference<CreatureVariant> variant : best) {
            left -= variant.value().weight;
            if (left < 0) {
                return Optional.of(variant.key().identifier());
            }
        }
        return Optional.empty();
    }
}
