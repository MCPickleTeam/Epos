package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record Ways(int reach, Map<Identifier, Integer> widths, Optional<Highway> highway, Optional<Footpath> footpath) {
    static final Codec<Ways> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, 4096).fieldOf("reach").forGetter(Ways::reach),
            Codec.unboundedMap(Identifier.CODEC, Codec.intRange(1, 7)).optionalFieldOf("widths", Map.of()).forGetter(Ways::widths),
            Highway.CODEC.optionalFieldOf("highway").forGetter(Ways::highway),
            Footpath.CODEC.optionalFieldOf("footpath").forGetter(Ways::footpath)
    ).apply(instance, Ways::new));

    public record Highway(int width, int reach, Set<Identifier> sizes, int most, int keys, int apart) {
        static final Codec<Highway> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, 7).fieldOf("width").forGetter(Highway::width),
                Codec.intRange(0, 16_384).fieldOf("reach").forGetter(Highway::reach),
                Identifier.CODEC.listOf().xmap(Set::copyOf, List::copyOf).fieldOf("sizes").forGetter(Highway::sizes),
                Codec.intRange(1, 16).optionalFieldOf("most", 3).forGetter(Highway::most),
                Codec.intRange(2, 256).optionalFieldOf("keys", 8).forGetter(Highway::keys),
                Codec.intRange(0, 16_384).optionalFieldOf("apart", 2500).forGetter(Highway::apart)
        ).apply(instance, Highway::new));
    }

    public record Footpath(int width, int reach) {
        static final Codec<Footpath> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, 3).fieldOf("width").forGetter(Footpath::width),
                Codec.intRange(64, 4096).fieldOf("reach").forGetter(Footpath::reach)
        ).apply(instance, Footpath::new));
    }

    boolean main(SettlementType.Size size) {
        return highway.filter(road -> road.sizes().contains(size.name())).isPresent();
    }
}
