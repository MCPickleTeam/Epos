package net.picklejar.ignemadferrum.faction;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.api.IafEvents;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.config.WorldGameplayConfig;
import net.picklejar.ignemadferrum.entity.Person;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapRuntime;

public final class Reputation {
    public static final float MOST = 1000;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<Map<Identifier, Float>>> REPUTATION = ATTACHMENTS.register("reputation",
            () -> AttachmentType.<Map<Identifier, Float>>builder(() -> Map.of())
                    .serialize(Codec.unboundedMap(Identifier.CODEC, Codec.FLOAT).fieldOf("factions"))
                    .sync((holder, to) -> holder == to, ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.FLOAT))
                    .copyOnDeath().build());

    private Reputation() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        modEventBus.addListener(ReputationRank::registries);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Reputation::onDeath);
        NeoForge.EVENT_BUS.addListener(Reputation::onHurt);
    }

    public static Map<Identifier, Float> all(Player player) {
        return player.getData(REPUTATION.get());
    }

    public static float of(Player player, Identifier faction) {
        return all(player).getOrDefault(faction, 0.0F);
    }

    public static Optional<ReputationRank> rank(Player player, Identifier faction) {
        return ReputationRank.of(player.registryAccess(), of(player, faction));
    }

    public static boolean outlawed(Player player, Identifier faction) {
        return rank(player, faction).filter(ReputationRank::outlaw).isPresent();
    }

    public static Component words(Player player, Identifier faction) {
        Component rank = rank(player, faction).map(ReputationRank::name).orElse(Component.empty());
        return Component.translatable("reputation.epos.standing", rank, String.format(java.util.Locale.ROOT, "%.1f", of(player, faction)));
    }

    public static void change(ServerPlayer player, Identifier faction, float amount) {
        var event = NeoForge.EVENT_BUS.post(new IafEvents.ReputationChange(player, faction, amount));
        if (!event.isCanceled() && event.amount() != 0) {
            set(player, faction, of(player, faction) + event.amount());
        }
    }

    public static void set(ServerPlayer player, Identifier faction, float reputation) {
        Optional<ReputationRank> before = rank(player, faction);
        float was = of(player, faction);
        Map<Identifier, Float> next = new TreeMap<>(all(player));
        next.put(faction, Math.clamp(reputation, -MOST, MOST));
        player.setData(REPUTATION.get(), Map.copyOf(next));
        Optional<ReputationRank> after = rank(player, faction);
        Faction known = Factions.of(player.registryAccess()).all().get(faction);
        if (known != null && after.isPresent() && !after.equals(before)) {
            player.sendSystemMessage(Component.translatable("reputation.epos.changed", known.name(), after.get().name()));
        }
        if (known != null && after.filter(ReputationRank::outlaw).isPresent() && before.filter(ReputationRank::outlaw).isEmpty()) {
            Guide.did(player, "outlaw");
        }
        if (known != null && was != of(player, faction)) {
            Guide.did(player, "reputation");
        }
    }

    private static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Person person && person.isAlive() && event.getInflictedDamage() > 0 && person.faction() != null
                && event.getSource().getEntity() instanceof ServerPlayer player) {
            change(player, person.faction(), (float) (-person.worth() * ModConfigs.getGameplay().getReputationWoundShare()));
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Person person && (person.faction() != null || person.outlaw()) && person.level() instanceof ServerLevel level
                && event.getSource().getEntity() instanceof ServerPlayer player) {
            WorldGameplayConfig config = ModConfigs.getGameplay();
            Factions factions = Factions.of(level.registryAccess());
            factions.all().keySet().forEach(faction -> {
                Faction.Relation relation = person.outlaw() ? Faction.Relation.ENEMY : factions.relation(faction, person.faction());
                double reach = relation.hostile() ? reach(level, factions, faction, person) : 0;
                float amount = Factions.verdict(!person.outlaw() && faction.equals(person.faction()), relation, person.worth(), reach,
                        config.getReputationKillShare(), config.getReputationAllyShare(), config.getReputationEnemyShare());
                if (amount != 0) {
                    change(player, faction, amount);
                }
            });
        }
    }

    private static double reach(ServerLevel level, Factions factions, Identifier faction, Person fallen) {
        double witnessed = ModConfigs.getGameplay().getReputationWitnessShare();
        double sphere = 0;
        if (level == IgnemAdFerrum.terrumbra(level.getServer())) {
            var map = TerrumbraMapRuntime.current().map().descriptor();
            sphere = factions.influence(faction, (fallen.getX() - map.originX()) / map.blocksPerPixel(),
                    (fallen.getZ() - map.originZ()) / map.blocksPerPixel());
        }
        return sphere >= witnessed || level.getEntitiesOfClass(Person.class, fallen.getBoundingBox().inflate(ModConfigs.getGameplay().getReputationWitnessBlocks()),
                one -> one.isAlive() && faction.equals(one.faction())).isEmpty() ? sphere : witnessed;
    }
}
