package net.picklejar.epos.talk;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.Util;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.worldgen.MappedLand;
import net.picklejar.epos.worldgen.settlement.Settlements;

public record Hearsay(double unrest, Map<Hearsay.Fact, Component> facts, Map<Hearsay.Fact, Identifier> factions) {
    public static final Hearsay NOTHING = new Hearsay(0, Map.of(), Map.of());
    private static final Identifier ROBBERS = Identifier.fromNamespaceAndPath(Epos.MODID, "robber_camp");
    private static final int KNOWS_WITHIN = 8000;
    private static final int ROBBERS_WITHIN = 1200;
    private static final int RUINS_WITHIN = 3000;
    private static final double BLOCKS_A_MINUTE = 4.317 * 60;
    private static final double NEIGHBOURS_WITHIN = 40;
    private static final int PATIENCE_MS = 1500;
    private static final String[] WINDS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};

    public enum Fact implements StringRepresentable {
        HERE, NEXT, NEXT_WAY, NEXT_WALK, RUIN_WAY, RUIN_WALK, ROBBERS_WAY, RULER, FOE, NEIGHBOUR, NEIGHBOUR_TRADE, NAME;

        public static final Codec<Fact> CODEC = StringRepresentable.fromEnum(Fact::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    boolean knows(Dialogue.Line line) {
        return facts.keySet().containsAll(line.facts());
    }

    List<Identifier> tellsOf(Dialogue.Line line) {
        return line.facts().stream().filter(factions::containsKey).map(factions::get).toList();
    }

    Component words(Dialogue.Line line) {
        return Component.translatable(line.say(), line.facts().stream().map(facts::get).toArray());
    }

    static CompletableFuture<Hearsay> of(Person person) {
        Map<Fact, Component> facts = new EnumMap<>(Fact.class);
        ServerLevel level = (ServerLevel) person.level();
        BlockPos at = person.hasHome() ? person.getHomePosition() : person.blockPosition();
        Map<Fact, Identifier> named = factions(person, facts);
        facts.put(Fact.NAME, person.getName());
        person.level().getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(NEIGHBOURS_WITHIN), other -> other != person && other.named() && !other.getName().equals(person.getName())
                && other.faction() != null).stream().min(java.util.Comparator.comparingDouble(person::distanceToSqr)).ifPresent(other -> {
                    facts.put(Fact.NEIGHBOUR, other.getName());
                    facts.put(Fact.NEIGHBOUR_TRADE, other.trade());
                });
        if (!MappedLand.is(level)) {
            return CompletableFuture.completedFuture(new Hearsay(0, Map.copyOf(facts), named));
        }
        CompletableFuture<Map<Fact, Component>> places = ask(() -> places(Settlements.of(level), at));
        CompletableFuture<Map<Fact, Component>> robbers = ask(() -> Settlements.of(level)
                .retreat(ROBBERS, at.getX(), at.getZ(), ROBBERS_WITHIN).map(camp -> Map.of(Fact.ROBBERS_WAY, way(at, camp))).orElse(Map.of()));
        double unrest = Settlements.of(level).unrest(at.getX(), at.getZ());
        return places.thenCombine(robbers, (some, others) -> {
            facts.putAll(some);
            facts.putAll(others);
            return new Hearsay(unrest, Map.copyOf(facts), named);
        });
    }

    private static CompletableFuture<Map<Fact, Component>> ask(Supplier<Map<Fact, Component>> what) {
        return CompletableFuture.supplyAsync(what, Util.backgroundExecutor()).completeOnTimeout(Map.of(), PATIENCE_MS, TimeUnit.MILLISECONDS)
                .exceptionally(failure -> {
                    Epos.LOGGER.warn("Nobody could tell about the places around", failure);
                    return Map.of();
                });
    }

    private static Map<Fact, Identifier> factions(Person person, Map<Fact, Component> facts) {
        Factions factions = Factions.of(person.level().registryAccess());
        Faction own = factions.all().get(person.faction());
        if (own != null) {
            facts.put(Fact.RULER, own.name());
            List<Identifier> foes = factions.all().entrySet().stream()
                    .filter(entry -> factions.relation(person.faction(), entry.getKey()).hostile()).map(Map.Entry::getKey).toList();
            if (!foes.isEmpty()) {
                Identifier foe = foes.get(person.getRandom().nextInt(foes.size()));
                facts.put(Fact.FOE, factions.all().get(foe).name());
                return Map.of(Fact.RULER, person.faction(), Fact.FOE, foe);
            }
            return Map.of(Fact.RULER, person.faction());
        }
        return Map.of();
    }

    private static Map<Fact, Component> places(Settlements settlements, BlockPos at) {
        Map<Fact, Component> facts = new EnumMap<>(Fact.class);
        List<Settlements.Site> here = settlements.visited(at.getX(), at.getZ());
        here.stream().flatMap(site -> settlements.title(site).stream()).findFirst().ifPresent(name -> facts.put(Fact.HERE, name));
        boolean ruined = false;
        for (Settlements.Site site : settlements.near(at.getX(), at.getZ(), KNOWS_WITHIN)) {
            if (here.contains(site)) {
                continue;
            }
            if (site.abandoned()) {
                if (!ruined && site.distance(at.getX(), at.getZ()) <= RUINS_WITHIN) {
                    facts.put(Fact.RUIN_WAY, way(at, site.centre()));
                    facts.put(Fact.RUIN_WALK, walk(at, site.centre()));
                    ruined = true;
                }
                continue;
            }
            Optional<Component> name = settlements.title(site);
            if (name.isPresent()) {
                facts.put(Fact.NEXT, name.get());
                facts.put(Fact.NEXT_WAY, way(at, site.centre()));
                facts.put(Fact.NEXT_WALK, walk(at, site.centre()));
                break;
            }
        }
        return facts;
    }

    private static Component way(BlockPos from, BlockPos to) {
        return Component.translatable("dialogue.epos.way." + wind(to.getX() - from.getX(), to.getZ() - from.getZ()));
    }

    static String wind(double x, double z) {
        return WINDS[Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-x, z)) / 45), WINDS.length)];
    }

    static List<String> winds() {
        return Arrays.asList(WINDS);
    }

    private static Component walk(BlockPos from, BlockPos to) {
        return Component.literal(Long.toString(minutes(Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ()))));
    }

    static long minutes(double blocks) {
        return Math.max(1, Math.round(blocks / BLOCKS_A_MINUTE));
    }
}
