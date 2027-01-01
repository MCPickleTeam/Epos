package net.picklejar.epos.faction;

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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.epos.Epos;
import net.picklejar.epos.api.EposEvents;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.common.config.WorldGameplayConfig;
import net.picklejar.epos.entity.Downed;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.entity.Quarrel;
import net.picklejar.epos.guide.Guide;
import net.picklejar.epos.worldgen.TerrumbraMapRuntime;
import net.picklejar.epos.worldgen.MappedLand;

public final class Reputation {
    public static final float MOST = 1000;
    private static final float SAVED = 40;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Epos.MODID);
    private static final Supplier<AttachmentType<Map<Identifier, Float>>> REPUTATION = ATTACHMENTS.register("reputation",
            () -> AttachmentType.<Map<Identifier, Float>>builder(() -> Map.of())
                    .serialize(Codec.unboundedMap(Identifier.CODEC, Codec.FLOAT).fieldOf("factions"))
                    .sync((holder, to) -> holder == to, ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.FLOAT))
                    .copyOnDeath().build());

    private Reputation() {
    }

    public static void register(IEventBus modEventBus) {
        Deed.attachments(ATTACHMENTS);
        Villages.attachments(ATTACHMENTS);
        FactionLore.attachments(ATTACHMENTS);
        FactionLore.register();
        ATTACHMENTS.register(modEventBus);
        modEventBus.addListener(Deed::registries);
        modEventBus.addListener(ReputationRank::registries);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Reputation::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Reputation::onDefended);
        NeoForge.EVENT_BUS.addListener(Reputation::onHurt);
    }

    public static Map<Identifier, Float> all(Player player) {
        return player.getData(REPUTATION.get());
    }

    public static float of(Player player, Identifier faction) {
        return faction == null ? 0 : all(player).getOrDefault(faction, 0.0F);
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
        var event = NeoForge.EVENT_BUS.post(new EposEvents.ReputationChange(player, faction, amount));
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
        if (known != null && FactionLore.knows(player, faction) && after.isPresent() && !after.equals(before)) {
            player.sendSystemMessage(Component.translatable("reputation.epos.changed", known.name(), after.get().name()));
        }
        if (known != null && after.filter(ReputationRank::outlaw).isPresent() && before.filter(ReputationRank::outlaw).isEmpty()) {
            Guide.did(player, "outlaw");
        }
        if (known != null && was != of(player, faction)) {
            Guide.did(player, "reputation");
        }
    }

    private static void onDefended(LivingDeathEvent event) {
        if (event.getEntity() instanceof Mob foe && foe.getTarget() instanceof Person saved && saved.isAlive() && saved.faction() != null
                && !(foe instanceof Person person && saved.faction().equals(person.faction()))
                && event.getSource().getEntity() instanceof ServerPlayer player && player != foe.getTarget()) {
            FactionLore.met(player, saved);
            saved.think(player, SAVED);
            Deed.did(player, saved.faction(), Deed.DEFENDED, saved.worth());
        }
    }

    private static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Person person && person.isAlive() && event.getInflictedDamage() > 0 && person.faction() != null
                && event.getSource().getEntity() instanceof ServerPlayer player) {
            FactionLore.met(player, person);
            if (!person.outlaw() && !player.getAbilities().invulnerable && !(Downed.is(person) && Quarrel.gentle(player))) {
                Quarrel.hurt(person, player);
            }
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Person person && (person.faction() != null || person.outlaw()) && person.level() instanceof ServerLevel level
                && (event.getSource().getEntity() == null ? person.getKillCredit() : event.getSource().getEntity()) instanceof ServerPlayer player) {
            if (!person.outlaw()) {
                Quarrel.killed(person, player);
            }
            WorldGameplayConfig config = ModConfigs.getGameplay();
            Factions factions = Factions.of(level.registryAccess());
            factions.all().keySet().forEach(faction -> {
                Faction.Relation relation = person.outlaw() ? Faction.Relation.ENEMY : factions.relation(faction, person.faction());
                double reach = relation.hostile() ? reach(level, factions, faction, person) : 0;
                float amount = Factions.verdict(!person.outlaw() && faction.equals(person.faction()), relation, person.worth(), reach,
                        config.getReputationKillShare(), config.getReputationAllyShare(), config.getReputationEnemyShare());
                boolean hearsLater = person.village() != null && faction.equals(person.faction());
                if (amount != 0 && !hearsLater) {
                    change(player, faction, amount);
                }
            });
        }
    }

    private static double reach(ServerLevel level, Factions factions, Identifier faction, Person fallen) {
        double witnessed = ModConfigs.getGameplay().getReputationWitnessShare();
        double sphere = 0;
        if (MappedLand.is(level)) {
            var map = TerrumbraMapRuntime.current().map().descriptor();
            sphere = factions.influence(faction, (fallen.getX() - map.originX()) / map.blocksPerPixel(),
                    (fallen.getZ() - map.originZ()) / map.blocksPerPixel());
        }
        return sphere >= witnessed || level.getEntitiesOfClass(Person.class, fallen.getBoundingBox().inflate(ModConfigs.getGameplay().getReputationWitnessBlocks()),
                one -> one.isAlive() && faction.equals(one.faction())).isEmpty() ? sphere : witnessed;
    }
}
