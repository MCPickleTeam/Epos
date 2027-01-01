package net.picklejar.epos.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.picklejar.epos.Epos;

public record Wares(int purseMin, int purseMax, int restockDays, List<Sells> sells, List<Buys> buys) {
    public static final ResourceKey<Registry<Wares>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "trade"));

    public static final Codec<Wares> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("purse_min").forGetter(Wares::purseMin),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("purse_max").forGetter(Wares::purseMax),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("restock_days", 2).forGetter(Wares::restockDays),
            Sells.CODEC.listOf().optionalFieldOf("sells", List.of()).forGetter(Wares::sells),
            Buys.CODEC.listOf().optionalFieldOf("buys", List.of()).forGetter(Wares::buys)
    ).apply(instance, Wares::new));

    public record Sells(Holder<Item> item, int count, int price, int stock, float chance, float reputation, int rank) {
        private static final Codec<Sells> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("item").forGetter(Sells::item),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Sells::count),
                ExtraCodecs.POSITIVE_INT.fieldOf("price").forGetter(Sells::price),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("stock", 3).forGetter(Sells::stock),
                Codec.floatRange(0, 1).optionalFieldOf("chance", 1.0F).forGetter(Sells::chance),
                Codec.FLOAT.optionalFieldOf("reputation", -1000.0F).forGetter(Sells::reputation),
                Codec.intRange(0, 2).optionalFieldOf("rank", 0).forGetter(Sells::rank)
        ).apply(instance, Sells::new));
    }

    public record Buys(HolderSet<Item> items, int count, int price, int limit) {
        private static final Codec<Buys> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.ITEM).fieldOf("items").forGetter(Buys::items),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Buys::count),
                ExtraCodecs.POSITIVE_INT.fieldOf("price").forGetter(Buys::price),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("limit", 5).forGetter(Buys::limit)
        ).apply(instance, Buys::new));
    }
}
