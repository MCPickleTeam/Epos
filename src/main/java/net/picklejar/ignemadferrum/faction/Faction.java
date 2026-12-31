package net.picklejar.ignemadferrum.faction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record Faction(Component name, int color, List<String> lands, List<String> looselyHeld, List<Seat> seats, Map<Identifier, Relation> relations) {
    public static final ResourceKey<Registry<Faction>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "faction"));

    private static final Codec<Faction> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(Faction::name),
            ExtraCodecs.STRING_RGB_COLOR.fieldOf("color").forGetter(Faction::color),
            Codec.STRING.listOf().optionalFieldOf("lands", List.of()).forGetter(Faction::lands),
            Codec.STRING.listOf().optionalFieldOf("loosely_held", List.of()).forGetter(Faction::looselyHeld),
            Seat.CODEC.listOf().optionalFieldOf("seats", List.of()).forGetter(Faction::seats),
            Codec.unboundedMap(Identifier.CODEC, Relation.CODEC).optionalFieldOf("relations", Map.of()).forGetter(Faction::relations)
    ).apply(instance, Faction::new));

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC, CODEC);
    }

    public double influence(double pixelX, double pixelZ) {
        return influence(pixelX, pixelZ, 1);
    }

    double influence(double pixelX, double pixelZ, double reach) {
        return seats.stream().mapToDouble(seat -> seat.influence(pixelX, pixelZ, reach)).max().orElse(0);
    }

    public enum Relation implements StringRepresentable {
        ALLY("ally"),
        FRIEND("friend"),
        NEUTRAL("neutral"),
        ENEMY("enemy"),
        MORTAL_ENEMY("mortal_enemy");

        private static final Codec<Relation> CODEC = StringRepresentable.fromEnum(Relation::values);

        private final String name;

        Relation(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public Component title() {
            return Component.translatable("factions.epos.relation." + name);
        }

        public boolean hostile() {
            return this == ENEMY || this == MORTAL_ENEMY;
        }
    }

    public record Seat(double x, double z, float radius, float strength) {
        private static final Codec<Seat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("x").forGetter(Seat::x),
                Codec.DOUBLE.fieldOf("z").forGetter(Seat::z),
                ExtraCodecs.POSITIVE_FLOAT.fieldOf("radius").forGetter(Seat::radius),
                ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("strength", 1.0F).forGetter(Seat::strength)
        ).apply(instance, Seat::new));

        double influence(double pixelX, double pixelZ, double reach) {
            return strength * Math.max(0, 1 - Math.hypot(pixelX - x, pixelZ - z) / (radius * reach));
        }
    }
}
