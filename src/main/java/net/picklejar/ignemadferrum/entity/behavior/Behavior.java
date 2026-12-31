package net.picklejar.ignemadferrum.entity.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record Behavior(Optional<Identifier> parent, Optional<Integer> roams, Optional<Integer> chases, Optional<Boolean> talks,
                       Map<String, Entry> acts) {
    public static final ResourceKey<Registry<Behavior>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "behavior"));
    public static final Identifier BANDIT = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bandit");
    public static final Identifier NEUTRAL = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "neutral");

    private static final Codec<Behavior> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("parent").forGetter(Behavior::parent),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("roams").forGetter(Behavior::roams),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("chases").forGetter(Behavior::chases),
            Codec.BOOL.optionalFieldOf("talks").forGetter(Behavior::talks),
            Codec.unboundedMap(Codec.STRING, Entry.CODEC).optionalFieldOf("acts", Map.of()).forGetter(Behavior::acts)
    ).apply(instance, Behavior::new));

    public record Entry(int priority, Act act) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 100).optionalFieldOf("priority", 5).forGetter(Entry::priority),
                Acts.CODEC.forGetter(Entry::act)
        ).apply(instance, Entry::new));
    }

    public record Whole(int roams, int chases, boolean talks, List<Entry> acts) {
        public static final Whole NONE = new Whole(32, Integer.MAX_VALUE, false, List.of());
    }

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC);
    }

    public static Whole of(HolderLookup.Provider registries, Identifier id) {
        List<Behavior> line = new ArrayList<>();
        Set<Identifier> seen = new HashSet<>();
        Optional<Identifier> next = Optional.of(id);
        while (next.isPresent()) {
            Identifier current = next.get();
            Optional<Behavior> found = registries.lookupOrThrow(REGISTRY).get(ResourceKey.create(REGISTRY, current)).map(holder -> holder.value());
            if (found.isEmpty() || !seen.add(current)) {
                IgnemAdFerrum.LOGGER.warn("Behavior " + id + (found.isEmpty() ? " needs a missing one: " : " goes in circles through ") + current);
                break;
            }
            line.addFirst(found.get());
            next = found.get().parent();
        }
        return merge(line);
    }

    static Whole merge(List<Behavior> line) {
        Whole whole = Whole.NONE;
        Map<String, Entry> acts = new TreeMap<>();
        for (Behavior one : line) {
            acts.putAll(one.acts);
            whole = new Whole(one.roams.orElse(whole.roams()), one.chases.orElse(whole.chases()), one.talks.orElse(whole.talks()), List.of());
        }
        return new Whole(whole.roams(), whole.chases(), whole.talks(), List.copyOf(acts.values()));
    }
}
