package net.picklejar.epos.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.Factions;
import org.jspecify.annotations.Nullable;

public record Coin(int value, Optional<Identifier> mint) {
    public static final int TENTHS = 10;
    private static final int FOREIGN = 8;
    private static final int OF_A_FOE = 5;

    private static final Codec<Coin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, 100000).fieldOf("value").forGetter(Coin::value),
            Identifier.CODEC.optionalFieldOf("mint").forGetter(Coin::mint)
    ).apply(instance, Coin::new));
    private static final DataMapType<Item, Coin> COINS = DataMapType.builder(
            Identifier.fromNamespaceAndPath(Epos.MODID, "coin"), Registries.ITEM, CODEC).synced(CODEC, true).build();

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(COINS));
        modEventBus.addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry(Wares.REGISTRY, Wares.CODEC));
    }

    public static @Nullable Coin of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.typeHolder().getData(COINS);
    }

    public static ToIntFunction<ItemStack> worth(Factions factions, @Nullable Identifier trader) {
        return stack -> {
            Coin coin = of(stack);
            if (coin == null) {
                return 0;
            }
            if (coin.mint.isEmpty() || coin.mint.get().equals(trader)) {
                return coin.value * TENTHS;
            }
            Faction.Relation relation = trader == null ? Faction.Relation.NEUTRAL : factions.relation(trader, coin.mint.get());
            return coin.value * (relation == Faction.Relation.ALLY ? TENTHS : relation.hostile() ? OF_A_FOE : FOREIGN);
        };
    }

    public static List<ItemStack> minted(@Nullable Identifier mint, int value) {
        record Die(Item item, int value) {
        }
        List<Die> dies = new ArrayList<>();
        List<Die> others = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            Coin coin = of(new ItemStack(item));
            if (coin != null && coin.mint.isPresent()) {
                (coin.mint.get().equals(mint) ? dies : others).add(new Die(item, coin.value));
            }
        }
        if (dies.isEmpty()) {
            dies = others;
        }
        dies.sort(Comparator.comparingInt(Die::value).reversed());
        List<ItemStack> coins = new ArrayList<>();
        int left = value;
        for (Die die : dies) {
            int count = left / die.value;
            left -= count * die.value;
            while (count > 0) {
                ItemStack stack = new ItemStack(die.item);
                stack.setCount(Math.min(count, stack.getMaxStackSize()));
                count -= stack.getCount();
                coins.add(stack);
            }
        }
        return coins;
    }

    static int @Nullable [] pay(int[] counts, int[] worth, int price) {
        int[] taken = new int[counts.length];
        Integer[] order = new Integer[counts.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, Comparator.comparingInt(i -> worth[i]));
        int sum = 0;
        for (int i : order) {
            if (worth[i] <= 0) {
                continue;
            }
            int needs = Math.clamp(Math.ceilDiv(price - sum, worth[i]), 0, counts[i]);
            taken[i] = needs;
            sum += needs * worth[i];
        }
        if (sum < price) {
            return null;
        }
        for (int i : order) {
            if (worth[i] > 0) {
                int back = Math.min(taken[i], (sum - price) / worth[i]);
                taken[i] -= back;
                sum -= back * worth[i];
            }
        }
        return taken;
    }

    public static boolean take(Player player, ToIntFunction<ItemStack> worth, int price, @Nullable Identifier mint) {
        var inventory = player.getInventory();
        int size = inventory.getContainerSize();
        int[] counts = new int[size];
        int[] worths = new int[size];
        for (int i = 0; i < size; i++) {
            counts[i] = inventory.getItem(i).getCount();
            worths[i] = worth.applyAsInt(inventory.getItem(i));
        }
        int[] taken = pay(counts, worths, price * TENTHS);
        if (taken == null) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < size; i++) {
            if (taken[i] > 0) {
                sum += taken[i] * worths[i];
                inventory.removeItem(i, taken[i]);
            }
        }
        give(player, minted(mint, (sum - price * TENTHS) / TENTHS));
        return true;
    }

    static void give(Player player, List<ItemStack> stacks) {
        stacks.forEach(stack -> player.getInventory().placeItemBackInInventory(stack));
    }
}
