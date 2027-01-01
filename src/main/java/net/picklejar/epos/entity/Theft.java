package net.picklejar.epos.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.PlayerEquipment;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.furniture.StockedBlockEntity;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.trade.Coin;
import org.jspecify.annotations.Nullable;

public final class Theft {
    private static final double SEEN_WITHIN = 18;
    private static final double SNEAKING_SEEN_WITHIN = 9;
    private static final double HEARD_WITHIN = 3;
    private static final double AHEAD = 0.25;
    private static final int ONE_THEFT = 300;
    private static final float SAW_THEFT = -15;
    private static final int FINE = 5;
    private static final int HOT_DAYS = 5;
    private static final int FORGETS_EVERY = 200;
    private static final long DAY = 24000;

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Epos.MODID);
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> OWNED =
            COMPONENTS.registerComponentType("owned", builder -> builder.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    public record Stolen(String village, long day, boolean seen) {
        private static final Codec<Stolen> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("village").forGetter(Stolen::village),
                Codec.LONG.fieldOf("day").forGetter(Stolen::day),
                Codec.BOOL.fieldOf("seen").forGetter(Stolen::seen)
        ).apply(instance, Stolen::new));
        private static final StreamCodec<ByteBuf, Stolen> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Stolen::village, ByteBufCodecs.VAR_LONG, Stolen::day, ByteBufCodecs.BOOL, Stolen::seen, Stolen::new);
    }

    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Stolen>> STOLEN =
            COMPONENTS.registerComponentType("stolen", builder -> builder.persistent(Stolen.CODEC).networkSynchronized(Stolen.STREAM_CODEC));

    private static final Map<UUID, Spree> SPREES = ServerState.perServer(new HashMap<>());

    private static final class Spree {
        private final Set<UUID> offended = new HashSet<>();
        private long last;
    }

    private Theft() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BreakBlockEvent event) -> {
            if (event.getPlayer() instanceof ServerPlayer player && player.level().getBlockEntity(event.getPos()) instanceof StockedBlockEntity stocked
                    && stocked.holds().stream().anyMatch(Theft::owned)) {
                stole(player, stocked.holds().stream().filter(Theft::owned).toList());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % FORGETS_EVERY == 0) {
                long today = day(player);
                carried(player).forEach(stack -> {
                    if (stolen(stack) instanceof Stolen from && today - from.day >= HOT_DAYS) {
                        stack.remove(STOLEN.get());
                    }
                });
            }
        });
        Losses.register();
    }

    public static boolean owned(ItemStack stack) {
        return stack.has(OWNED.get());
    }

    public static ItemStack own(ItemStack stack) {
        if (!stack.isEmpty()) {
            stack.set(OWNED.get(), Unit.INSTANCE);
        }
        return stack;
    }

    public static ItemStack free(ItemStack stack) {
        stack.remove(OWNED.get());
        return stack;
    }

    public static ItemStack taken(Player player, ItemStack stack) {
        if (owned(stack) && player instanceof ServerPlayer thief) {
            stole(thief, List.of(stack));
        }
        return free(stack);
    }

    public static @Nullable Stolen stolen(ItemStack stack) {
        return stack.get(STOLEN.get());
    }

    static void robbed(Person victim, ServerPlayer player, ItemStack stack) {
        mark(player, stack, victim.village(), true);
    }

    private static void mark(ServerPlayer player, ItemStack stack, @Nullable String village, boolean seen) {
        if (!stack.isEmpty() && Coin.of(stack) == null) {
            stack.set(STOLEN.get(), new Stolen(village == null ? "" : village, day(player), seen));
        }
    }

    private static long day(ServerPlayer player) {
        return player.level().getGameTime() / DAY;
    }

    private static List<ItemStack> carried(ServerPlayer player) {
        List<ItemStack> all = new ArrayList<>();
        player.getInventory().forEach(all::add);
        PlayerEquipment equipment = PlayerEquipment.of(player);
        for (EquipmentSlotKind kind : EquipmentSlotKind.KEPT) {
            all.add(equipment.get(kind));
        }
        return all;
    }

    private static int confiscate(ServerPlayer player, Predicate<Stolen> which) {
        int found = 0;
        for (ItemStack stack : carried(player)) {
            if (stolen(stack) instanceof Stolen from && which.test(from)) {
                found += stack.getCount();
                stack.setCount(0);
            }
        }
        return found;
    }

    public static void returned(ServerPlayer player, @Nullable String village) {
        confiscate(player, from -> from.seen && from.village.equals(village));
    }

    public static boolean searched(ServerPlayer player, Person guard) {
        Losses.of(player.level()).searched(guard.village(), player);
        int found = confiscate(player, from -> true);
        if (found > 0 && guard.village() != null) {
            Reports.saw(player, List.of(guard), guard.village(), FINE * found);
        }
        return found == 0;
    }

    private static void stole(ServerPlayer player, List<ItemStack> things) {
        if (player.getAbilities().invulnerable) {
            return;
        }
        List<Person> witnesses = witnesses(player);
        String village = witnesses.stream().map(Person::village).filter(Objects::nonNull).findFirst()
                .orElseGet(() -> Villages.of(player.level()).near(player.blockPosition()));
        things.forEach(stack -> mark(player, stack, village, !witnesses.isEmpty()));
        if (witnesses.isEmpty() && village != null) {
            Losses.of(player.level()).missing(village, player);
        }
        offended(player, witnesses);
    }

    static List<Person> witnesses(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(SEEN_WITHIN), one -> saw(one, player));
    }

    private static void offended(ServerPlayer player, List<Person> witnesses) {
        if (witnesses.isEmpty()) {
            return;
        }
        long now = player.level().getGameTime();
        Spree spree = SPREES.get(player.getUUID());
        if (spree == null || now - spree.last > ONE_THEFT) {
            spree = new Spree();
            SPREES.put(player.getUUID(), spree);
        }
        spree.last = now;
        Set<String> told = new HashSet<>();
        Person loud = null;
        for (Person witness : witnesses) {
            if (spree.offended.add(witness.getUUID())) {
                witness.think(player, SAW_THEFT);
                loud = loud == null && witness.voice() != null && witness.getTarget() == null ? witness : loud;
            }
            if (witness.village() != null && told.add(witness.village())) {
                Reports.saw(player, witnesses, witness.village(), FINE);
            }
        }
        if (loud != null) {
            loud.getLookControl().setLookAt(player);
            loud.voice().bark("thief");
        }
    }

    private static boolean saw(Person one, ServerPlayer player) {
        if (!one.isAlive() || one.asleep() || Downed.is(one) || one.faction() == null || one.outlaw() || !one.hasLineOfSight(player)) {
            return false;
        }
        Vec3 towards = player.getEyePosition().subtract(one.getEyePosition());
        return Eyes.notice(towards.length(), towards.normalize().dot(Vec3.directionFromRotation(0, one.getYHeadRot())), player.isCrouching());
    }

    static final class Eyes {
        private Eyes() {
        }

        static boolean notice(double distance, double ahead, boolean sneaking) {
            return !sneaking && distance <= HEARD_WITHIN || ahead >= AHEAD && distance <= (sneaking ? SNEAKING_SEEN_WITHIN : SEEN_WITHIN);
        }
    }
}
