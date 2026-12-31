package net.picklejar.ignemadferrum.faction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record ReputationRank(Component name, float from, boolean outlaw, List<Component> greetings) {
    public static final ResourceKey<Registry<ReputationRank>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "reputation_rank"));

    private static final Codec<ReputationRank> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(ReputationRank::name),
            Codec.FLOAT.fieldOf("from").forGetter(ReputationRank::from),
            Codec.BOOL.optionalFieldOf("outlaw", false).forGetter(ReputationRank::outlaw),
            ComponentSerialization.CODEC.listOf().optionalFieldOf("greetings", List.of()).forGetter(ReputationRank::greetings)
    ).apply(instance, ReputationRank::new));

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC, CODEC);
    }

    public static Optional<ReputationRank> of(HolderLookup.Provider registries, float reputation) {
        return of(registries.lookupOrThrow(REGISTRY).listElements().map(holder -> holder.value()).toList(), reputation);
    }

    static Optional<ReputationRank> of(List<ReputationRank> ranks, float reputation) {
        Comparator<ReputationRank> order = Comparator.comparingDouble(ReputationRank::from);
        return ranks.stream().filter(rank -> rank.from <= reputation).max(order).or(() -> ranks.stream().min(order));
    }
}
