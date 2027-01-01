package net.picklejar.epos.faction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;

public record Deed(float amount, Optional<Float> daily, float upTo, float allies, float enemies) {
    public static final ResourceKey<Registry<Deed>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "deed"));
    public static final Identifier DEFENDED = Identifier.fromNamespaceAndPath(Epos.MODID, "defended");
    private static final long DAY = 24000;

    private static final Codec<Deed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("amount").forGetter(Deed::amount),
            Codec.floatRange(0, Reputation.MOST).optionalFieldOf("daily").forGetter(Deed::daily),
            Codec.FLOAT.optionalFieldOf("up_to", Reputation.MOST).forGetter(Deed::upTo),
            Codec.floatRange(0, 1).optionalFieldOf("allies", 0.0F).forGetter(Deed::allies),
            Codec.floatRange(0, 1).optionalFieldOf("enemies", 0.0F).forGetter(Deed::enemies)
    ).apply(instance, Deed::new));

    record Tally(long day, Map<String, Float> earned) {
        static final Codec<Tally> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("day").forGetter(Tally::day),
                Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("earned").forGetter(Tally::earned)
        ).apply(instance, Tally::new));
    }

    private static Supplier<AttachmentType<Tally>> tally;

    static void attachments(DeferredRegister<AttachmentType<?>> attachments) {
        tally = attachments.register("deeds", () -> AttachmentType.builder(() -> new Tally(0, Map.of()))
                .serialize(Tally.CODEC.fieldOf("deeds")).copyOnDeath().build());
    }

    static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC);
    }

    public static void did(ServerPlayer player, Identifier faction, Identifier id, float times) {
        Deed deed = player.registryAccess().lookupOrThrow(REGISTRY).getValue(id);
        if (deed == null || faction == null) {
            return;
        }
        long day = player.level().getGameTime() / DAY;
        Tally now = player.getData(tally.get());
        Map<String, Float> earned = new HashMap<>(now.day() == day ? now.earned() : Map.of());
        String key = faction + " " + id;
        float already = earned.getOrDefault(key, 0.0F);
        float amount = deed.worth(Reputation.of(player, faction), already, times);
        if (amount == 0) {
            return;
        }
        earned.put(key, already + Math.abs(amount));
        player.setData(tally.get(), new Tally(day, Map.copyOf(earned)));
        Reputation.change(player, faction, amount);
        Factions factions = Factions.of(player.registryAccess());
        for (Identifier other : factions.all().keySet()) {
            Faction.Relation relation = factions.relation(other, faction);
            float share = other.equals(faction) ? 0 : relation == Faction.Relation.ALLY ? deed.allies : relation.hostile() ? -deed.enemies : 0;
            if (share != 0) {
                Reputation.change(player, other, amount * share);
            }
        }
    }

    float worth(float reputation, float already, float times) {
        float worth = amount * times;
        if (daily.isPresent()) {
            float left = Math.max(0, daily.get() - already);
            worth = Math.clamp(worth, -left, left);
        }
        return worth > 0 ? Math.clamp(upTo - reputation, 0, worth) : worth;
    }
}
