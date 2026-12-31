package net.picklejar.ignemadferrum.debug;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record DebugCheck(Component title, Map<Item, Integer> items, List<String> commands, List<Component> steps) {
    public static final ResourceKey<Registry<DebugCheck>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "debug_check"));

    private static final Codec<DebugCheck> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("title").forGetter(DebugCheck::title),
            Codec.unboundedMap(BuiltInRegistries.ITEM.byNameCodec(), ExtraCodecs.POSITIVE_INT)
                    .optionalFieldOf("items", Map.of()).forGetter(DebugCheck::items),
            Codec.STRING.listOf().optionalFieldOf("commands", List.of()).forGetter(DebugCheck::commands),
            ComponentSerialization.CODEC.listOf().fieldOf("steps").forGetter(DebugCheck::steps)
    ).apply(instance, DebugCheck::new));

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(REGISTRY, CODEC);
    }
}
