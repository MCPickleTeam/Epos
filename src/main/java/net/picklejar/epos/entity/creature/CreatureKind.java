package net.picklejar.epos.entity.creature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.AttackDirection;

public record CreatureKind(Optional<Identifier> parent, boolean template, Optional<Size> size, Map<Holder<Attribute>, Double> attributes,
        Map<String, Move> moves, Map<String, Identifier> sounds, Optional<Integer> callsEvery, Optional<Identifier> loot,
        Optional<Identifier> eggModel, Map<String, Entry> acts) {
    public static final ResourceKey<Registry<CreatureKind>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "creature"));

    private static final Codec<CreatureKind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("parent").forGetter(CreatureKind::parent),
            Codec.BOOL.optionalFieldOf("template", false).forGetter(CreatureKind::template),
            Size.CODEC.optionalFieldOf("size").forGetter(CreatureKind::size),
            attributesCodec().optionalFieldOf("attributes", Map.of()).forGetter(CreatureKind::attributes),
            Codec.unboundedMap(Codec.STRING, Move.CODEC).optionalFieldOf("moves", Map.of()).forGetter(CreatureKind::moves),
            Codec.unboundedMap(Codec.STRING, Identifier.CODEC).optionalFieldOf("sounds", Map.of()).forGetter(CreatureKind::sounds),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("calls_every").forGetter(CreatureKind::callsEvery),
            Identifier.CODEC.optionalFieldOf("loot").forGetter(CreatureKind::loot),
            Identifier.CODEC.optionalFieldOf("egg_model").forGetter(CreatureKind::eggModel),
            Codec.unboundedMap(Codec.STRING, Entry.CODEC).optionalFieldOf("acts", Map.of()).forGetter(CreatureKind::acts)
    ).apply(instance, CreatureKind::new));

    static Codec<Map<Holder<Attribute>, Double>> attributesCodec() {
        return Codec.unboundedMap(BuiltInRegistries.ATTRIBUTE.holderByNameCodec(), Codec.DOUBLE);
    }

    public record Size(float width, float height, Optional<Float> eyes) {
        private static final Codec<Float> BLOCKS = Codec.floatRange(0.1F, 16);
        private static final Codec<Size> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BLOCKS.fieldOf("width").forGetter(Size::width),
                BLOCKS.fieldOf("height").forGetter(Size::height),
                BLOCKS.optionalFieldOf("eyes").forGetter(Size::eyes)
        ).apply(instance, Size::new));
    }

    public record Move(String animation, int ticks, int hitsAt, double reach, int rest, AttackDirection direction, Optional<Identifier> sound) {
        private static final Codec<AttackDirection> DIRECTION = Codec.STRING.xmap(
                name -> AttackDirection.valueOf(name.toUpperCase(java.util.Locale.ROOT)),
                direction -> direction.name().toLowerCase(java.util.Locale.ROOT));
        private static final Codec<Move> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("animation").forGetter(Move::animation),
                ExtraCodecs.POSITIVE_INT.fieldOf("ticks").forGetter(Move::ticks),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("hits_at", 0).forGetter(Move::hitsAt),
                Codec.doubleRange(0, 16).optionalFieldOf("reach", 1.0).forGetter(Move::reach),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("rest", 25).forGetter(Move::rest),
                DIRECTION.optionalFieldOf("direction", AttackDirection.THRUST).forGetter(Move::direction),
                Identifier.CODEC.optionalFieldOf("sound").forGetter(Move::sound)
        ).apply(instance, Move::new));
    }

    public record Entry(int priority, CreatureAct act) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 100).optionalFieldOf("priority", 5).forGetter(Entry::priority),
                CreatureActs.CODEC.forGetter(Entry::act)
        ).apply(instance, Entry::new));
    }

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC, CODEC);
    }

    public static List<Identifier> line(HolderLookup.Provider registries, Identifier id) {
        List<Identifier> line = new ArrayList<>();
        Optional<Identifier> next = Optional.of(id);
        while (next.isPresent()) {
            Identifier current = next.get();
            Optional<CreatureKind> found = find(registries, current);
            if (found.isEmpty() || line.contains(current)) {
                Epos.LOGGER.warn("Creature " + id + (found.isEmpty() ? " needs a missing one: " : " goes in circles through ") + current);
                break;
            }
            line.add(current);
            next = found.get().parent();
        }
        return line;
    }

    private static Optional<CreatureKind> find(HolderLookup.Provider registries, Identifier id) {
        return registries.lookupOrThrow(REGISTRY).get(ResourceKey.create(REGISTRY, id)).map(Holder::value);
    }

    public static Optional<CreatureKind> of(HolderLookup.Provider registries, Identifier id) {
        return line(registries, id).reversed().stream().map(one -> find(registries, one).orElseThrow()).reduce(CreatureKind::with);
    }

    private CreatureKind with(CreatureKind child) {
        return new CreatureKind(child.parent, child.template, child.size.or(() -> size), join(attributes, child.attributes), join(moves, child.moves),
                join(sounds, child.sounds), child.callsEvery.or(() -> callsEvery), child.loot.or(() -> loot), child.eggModel.or(() -> eggModel),
                new TreeMap<>(join(acts, child.acts)));
    }

    private static <K, V> Map<K, V> join(Map<K, V> mine, Map<K, V> theirs) {
        Map<K, V> all = new HashMap<>(mine);
        all.putAll(theirs);
        return all;
    }
}
