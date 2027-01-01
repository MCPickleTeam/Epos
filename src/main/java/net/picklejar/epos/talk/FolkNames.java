package net.picklejar.epos.talk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.epos.Epos;
import org.jspecify.annotations.Nullable;

public record FolkNames(List<Identifier> factions, List<String> names) {
    public static final ResourceKey<Registry<FolkNames>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "folk_names"));

    public static final Codec<FolkNames> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("factions", List.of()).forGetter(FolkNames::factions),
            Codec.STRING.listOf().fieldOf("names").forGetter(FolkNames::names)
    ).apply(instance, FolkNames::new));

    static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC);
    }

    public static String roll(HolderLookup.Provider registries, @Nullable Identifier faction, RandomSource random) {
        List<FolkNames> all = registries.lookupOrThrow(REGISTRY).listElements().map(holder -> holder.value()).toList();
        List<String> own = all.stream().filter(bank -> faction != null && bank.factions.contains(faction)).flatMap(bank -> bank.names.stream()).toList();
        List<String> names = own.isEmpty() ? all.stream().filter(bank -> bank.factions.isEmpty()).flatMap(bank -> bank.names.stream()).toList() : own;
        return names.isEmpty() ? "" : names.get(random.nextInt(names.size()));
    }

    public static String key(String name) {
        return "name.epos.folk." + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    public static Component shown(String name) {
        return Component.translatableWithFallback(key(name), name);
    }
}
