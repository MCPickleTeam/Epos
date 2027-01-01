package net.picklejar.epos.talk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.skills.Skill;

public record Dialogue(Optional<Identifier> parent, Map<String, Node> nodes, Map<String, List<Dialogue.Line>> barks) {
    public static final ResourceKey<Registry<Dialogue>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "dialogue"));
    public static final Identifier COMMON = Identifier.fromNamespaceAndPath(Epos.MODID, "common");
    public static final String START = "start";
    public static final String OFFENCE = "offence";
    public static final String EXTORT = "extort";
    public static final String BAG = "bag";

    public static final Codec<Dialogue> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("parent").forGetter(Dialogue::parent),
            Codec.unboundedMap(Codec.STRING, Node.CODEC).optionalFieldOf("nodes", Map.of()).forGetter(Dialogue::nodes),
            Codec.unboundedMap(Codec.STRING, Line.CODEC.listOf()).optionalFieldOf("barks", Map.of()).forGetter(Dialogue::barks)
    ).apply(instance, Dialogue::new));

    public record Range(double min, double max) {
        static final Range ANY = new Range(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
        private static final Codec<Range> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.optionalFieldOf("min", ANY.min).forGetter(Range::min),
                Codec.DOUBLE.optionalFieldOf("max", ANY.max).forGetter(Range::max)
        ).apply(instance, Range::new));

        boolean has(double value) {
            return value >= min && value < max;
        }
    }

    public record Line(String say, List<Hearsay.Fact> facts, Range reputation, Range unrest, Range opinion, Range met, List<Identifier> natures) {
        private static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.NON_EMPTY_STRING.fieldOf("say").forGetter(Line::say),
                Hearsay.Fact.CODEC.listOf().optionalFieldOf("facts", List.of()).forGetter(Line::facts),
                Range.CODEC.optionalFieldOf("reputation", Range.ANY).forGetter(Line::reputation),
                Range.CODEC.optionalFieldOf("unrest", Range.ANY).forGetter(Line::unrest),
                Range.CODEC.optionalFieldOf("opinion", Range.ANY).forGetter(Line::opinion),
                Range.CODEC.optionalFieldOf("met", Range.ANY).forGetter(Line::met),
                Identifier.CODEC.listOf().optionalFieldOf("natures", List.of()).forGetter(Line::natures)
        ).apply(instance, Line::new));
    }

    public record Check(Optional<Skill> skill, Range opinion, int level, List<Identifier> natures, String fails) {
        private static final Codec<Check> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.xmap(name -> Skill.valueOf(name.toUpperCase(java.util.Locale.ROOT)), skill -> skill.name().toLowerCase(java.util.Locale.ROOT))
                        .optionalFieldOf("skill").forGetter(Check::skill),
                Range.CODEC.optionalFieldOf("opinion", Range.ANY).forGetter(Check::opinion),
                Codec.INT.optionalFieldOf("level", 0).forGetter(Check::level),
                Identifier.CODEC.listOf().optionalFieldOf("natures", List.of()).forGetter(Check::natures),
                Codec.STRING.fieldOf("fails").forGetter(Check::fails)
        ).apply(instance, Check::new));
    }

    public enum Settles implements StringRepresentable {
        PAYS, FORGIVEN, SERVES, RESISTS, SEARCHED, TRUSTED;

        private static final Codec<Settles> CODEC = StringRepresentable.fromEnum(Settles::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum Opens implements StringRepresentable {
        TRADE;

        private static final Codec<Opens> CODEC = StringRepresentable.fromEnum(Opens::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record Choice(String say, Optional<String> to, Range reputation, Range opinion, Optional<Check> check, float pleases, float offends, boolean daily, Optional<Opens> opens, Range fine, Optional<Settles> settles) {
        private static final Codec<Choice> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.NON_EMPTY_STRING.fieldOf("say").forGetter(Choice::say),
                Codec.STRING.optionalFieldOf("to").forGetter(Choice::to),
                Range.CODEC.optionalFieldOf("reputation", Range.ANY).forGetter(Choice::reputation),
                Range.CODEC.optionalFieldOf("opinion", Range.ANY).forGetter(Choice::opinion),
                Check.CODEC.optionalFieldOf("check").forGetter(Choice::check),
                Codec.FLOAT.optionalFieldOf("pleases", 0.0F).forGetter(Choice::pleases),
                Codec.FLOAT.optionalFieldOf("offends", 0.0F).forGetter(Choice::offends),
                Codec.BOOL.optionalFieldOf("daily", false).forGetter(Choice::daily),
                Opens.CODEC.optionalFieldOf("opens").forGetter(Choice::opens),
                Range.CODEC.optionalFieldOf("fine", Range.ANY).forGetter(Choice::fine),
                Settles.CODEC.optionalFieldOf("settles").forGetter(Choice::settles)
        ).apply(instance, Choice::new));
    }

    public record Node(List<Line> lines, List<Choice> choices, boolean ends, boolean borders) {
        private static final Codec<Node> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Line.CODEC.listOf().optionalFieldOf("lines", List.of()).forGetter(Node::lines),
                Choice.CODEC.listOf().optionalFieldOf("choices", List.of()).forGetter(Node::choices),
                Codec.BOOL.optionalFieldOf("ends", false).forGetter(Node::ends),
                Codec.BOOL.optionalFieldOf("borders", false).forGetter(Node::borders)
        ).apply(instance, Node::new));
    }

    public record Whole(Map<String, Node> nodes, Map<String, List<Line>> barks) {
    }

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC);
        Nature.registries(event);
        FolkNames.registries(event);
    }

    public static Whole of(HolderLookup.Provider registries, Identifier id) {
        List<Dialogue> line = new ArrayList<>();
        Set<Identifier> seen = new HashSet<>();
        Optional<Identifier> next = Optional.of(id);
        while (next.isPresent()) {
            Identifier current = next.get();
            Optional<Dialogue> found = registries.lookupOrThrow(REGISTRY).get(ResourceKey.create(REGISTRY, current)).map(holder -> holder.value());
            if (found.isEmpty() || !seen.add(current)) {
                Epos.LOGGER.warn("Dialogue " + id + (found.isEmpty() ? " needs a missing one: " : " goes in circles through ") + current);
                break;
            }
            line.addFirst(found.get());
            next = found.get().parent();
        }
        return merge(line);
    }

    static Whole merge(List<Dialogue> line) {
        Map<String, Node> nodes = new TreeMap<>();
        Map<String, List<Line>> barks = new TreeMap<>();
        line.forEach(one -> {
            nodes.putAll(one.nodes);
            barks.putAll(one.barks);
        });
        return new Whole(Map.copyOf(nodes), Map.copyOf(barks));
    }

    static List<Choice> choices(Map<String, Node> nodes, String at, Predicate<Choice> open, Predicate<Line> sayable) {
        Node node = nodes.get(at);
        if (node == null || node.ends()) {
            return List.of();
        }
        List<Choice> all = node.choices().isEmpty() && nodes.containsKey(START) ? nodes.get(START).choices() : node.choices();
        return all.stream().filter(choice -> open.test(choice)
                && choice.to().map(nodes::get).map(to -> to.lines().stream().anyMatch(sayable)).orElse(choice.to().isEmpty())).toList();
    }
}
