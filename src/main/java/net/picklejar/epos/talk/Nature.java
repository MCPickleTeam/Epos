package net.picklejar.epos.talk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.epos.Epos;

public record Nature(int weight, float trust, float forgives, float pleased, float offended, float yields, float brawls, float mercy, Manner speech) {
    public static final ResourceKey<Registry<Nature>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "nature"));
    public static final Nature PLAIN = new Nature(0, 0, 2, 1, 1, 0, 0.5F, 0.5F, Manner.PLAIN);

    public static final Codec<Nature> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, 1000).optionalFieldOf("weight", 10).forGetter(Nature::weight),
            Codec.floatRange(-100, 100).optionalFieldOf("trust", 0.0F).forGetter(Nature::trust),
            Codec.floatRange(0, 100).optionalFieldOf("forgives", 2.0F).forGetter(Nature::forgives),
            Codec.floatRange(0, 10).optionalFieldOf("pleased", 1.0F).forGetter(Nature::pleased),
            Codec.floatRange(0, 10).optionalFieldOf("offended", 1.0F).forGetter(Nature::offended),
            Codec.floatRange(-1, 1).optionalFieldOf("yields", 0.0F).forGetter(Nature::yields),
            Codec.floatRange(0, 1).optionalFieldOf("brawls", 0.5F).forGetter(Nature::brawls),
            Codec.floatRange(0, 1).optionalFieldOf("mercy", 0.5F).forGetter(Nature::mercy),
            Manner.CODEC.optionalFieldOf("speech", Manner.PLAIN).forGetter(Nature::speech)
    ).apply(instance, Nature::new));

    static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC, CODEC);
    }

    public static Nature of(HolderLookup.Provider registries, Identifier id) {
        return id == null ? PLAIN : registries.lookupOrThrow(REGISTRY).get(ResourceKey.create(REGISTRY, id)).map(Holder::value).orElse(PLAIN);
    }

    public static Identifier roll(HolderLookup.Provider registries, RandomSource random) {
        List<Holder.Reference<Nature>> all = registries.lookupOrThrow(REGISTRY).listElements().toList();
        int roll = random.nextInt(Math.max(1, all.stream().mapToInt(one -> one.value().weight()).sum()));
        for (Holder.Reference<Nature> one : all) {
            roll -= one.value().weight();
            if (roll < 0) {
                return one.key().identifier();
            }
        }
        return null;
    }
}
