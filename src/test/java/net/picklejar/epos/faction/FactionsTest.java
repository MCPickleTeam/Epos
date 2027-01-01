package net.picklejar.epos.faction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class FactionsTest {
    private static final Path DATA = Path.of("src", "main", "resources", "data", "epos");
    private static final Identifier NORTH = Identifier.parse("test:north");
    private static final Identifier SOUTH = Identifier.parse("test:south");
    private static final Identifier EAST = Identifier.parse("test:east");

    private static Faction faction(double x, double z, Map<Identifier, Faction.Relation> relations) {
        return new Faction(Component.literal("test"), 0, List.of(), List.of(), List.of(new Faction.Seat(x, z, 100, 1)), relations);
    }

    private static final Factions FACTIONS = new Factions(new TreeMap<>(Map.of(
            NORTH, faction(0, 0, Map.of(SOUTH, Faction.Relation.ENEMY)),
            SOUTH, faction(0, 120, Map.of()),
            EAST, faction(120, 0, Map.of()))));

    @Test
    void theSphereFadesFromTheSeatToItsEdge() {
        Faction north = FACTIONS.all().get(NORTH);
        assertEquals(1, north.influence(0, 0));
        assertEquals(0.5, north.influence(50, 0), 1.0E-9);
        assertEquals(0, north.influence(-100, 0));
    }

    @Test
    void factionsStayWhereTheirLandsAre() {
        Factions some = new Factions(new TreeMap<>(Map.of(NORTH, holder("Hills"), SOUTH, holder("Coast", "Marsh"), EAST, holder())));
        assertEquals(Set.of(SOUTH, EAST), some.within(Set.of("Hills", "Coast")::contains).all().keySet());
        assertEquals(Set.of(EAST), some.within(land -> true).all().keySet());
        assertEquals(some, some.within(land -> false));
    }

    private static Faction holder(String... lands) {
        return new Faction(Component.literal("test"), 0, List.of(lands), List.of(), List.of(), Map.of());
    }

    @Test
    void theWorseStanceDecidesForBoth() {
        assertEquals(Faction.Relation.ENEMY, FACTIONS.relation(NORTH, SOUTH));
        assertEquals(Faction.Relation.ENEMY, FACTIONS.relation(SOUTH, NORTH));
        assertEquals(Faction.Relation.NEUTRAL, FACTIONS.relation(NORTH, EAST));
        assertEquals(Faction.Relation.ALLY, FACTIONS.relation(NORTH, NORTH));
    }

    @Test
    void robbersLikeWeakAndDisputedLand() {
        assertEquals(1.0, Factions.wildness(0.0, 0.0), 1.0E-6);
        assertEquals(0.1, Factions.wildness(0.9, 0.0), 1.0E-6);
        assertEquals(1.0, Factions.wildness(0.9, 0.5), 1.0E-6);
        assertEquals(0.6, new Unrest(0.2, 1.0).at(0.5), 1.0E-6);
    }

    @Test
    void deathsWeighOnTheOwnAlliesAndEnemies() {
        assertEquals(-10, Factions.verdict(true, Faction.Relation.ALLY, 10, 1, 1, 0.5, 0.1), 1.0E-6);
        assertEquals(-5, Factions.verdict(false, Faction.Relation.ALLY, 10, 1, 1, 0.5, 0.1), 1.0E-6);
        assertEquals(0, Factions.verdict(false, Faction.Relation.NEUTRAL, 10, 1, 1, 0.5, 0.1), 1.0E-6);
        assertEquals(1, Factions.verdict(false, Faction.Relation.ENEMY, 10, 1, 1, 0.5, 0.1), 1.0E-6);
        assertEquals(0.5, Factions.verdict(false, Faction.Relation.ENEMY, 10, 0.5, 1, 0.5, 0.1), 1.0E-6);
        assertEquals(0, Factions.verdict(false, Faction.Relation.ENEMY, 10, 0, 1, 0.5, 0.1), 1.0E-6);
    }

    @Test
    void theHighestReachedRankCounts() {
        List<ReputationRank> ranks = Stream.of(0, -100, 20).map(from -> new ReputationRank(Component.literal("" + from), from, from < 0, 1, List.of())).toList();
        assertEquals(0, ReputationRank.of(ranks, 19.9F).orElseThrow().from());
        assertEquals(20, ReputationRank.of(ranks, 20).orElseThrow().from());
        assertEquals(-100, ReputationRank.of(ranks, -1).orElseThrow().from());
        assertEquals(-100, ReputationRank.of(ranks, -500).orElseThrow().from());
    }

    @Test
    void onlyEnemiesOfNearlyEqualStrengthDispute() {
        assertTrue(FACTIONS.at(0, 60).disputed());
        assertFalse(FACTIONS.at(0, 25).disputed());
        assertFalse(FACTIONS.at(60, 0).disputed());
    }

    @Test
    void enemiesThreatenBeyondTheirSphereAndNeutralsDoNot() {
        assertEquals(0, FACTIONS.threat(EAST, 0, 60));
        assertEquals(0.6, FACTIONS.threat(NORTH, 0, 60), 1.0E-9);
        assertEquals(1, FACTIONS.threat(NORTH, 0, 130));
        assertTrue(FACTIONS.threat(NORTH, 0, 0) < 0.2);
        assertTrue(FACTIONS.threat(NORTH, 0, -20) < FACTIONS.threat(NORTH, 0, 20));
        assertEquals(0, FACTIONS.threat(NORTH, 0, -40));
    }

    @Test
    void everySeatStandsOnItsOwnLand() throws IOException {
        JsonObject map = read(DATA.resolve("maps/terral_map.json"));
        JsonObject names = map.getAsJsonObject("color_names");
        BufferedImage picture = ImageIO.read(DATA.resolve("maps/terralbiomepackmap.png").toFile());
        try (Stream<Path> files = Files.list(DATA.resolve("epos/faction"))) {
            for (Path file : files.toList()) {
                JsonObject faction = read(file);
                List<String> lands = new ArrayList<>();
                for (String field : List.of("lands", "loosely_held")) {
                    if (faction.has(field)) {
                        faction.getAsJsonArray(field).forEach(land -> lands.add(land.getAsString()));
                    }
                }
                lands.forEach(land -> assertTrue(names.asMap().values().stream().anyMatch(name -> name.getAsString().equals(land)),
                        file + " names no land of the map: " + land));
                for (JsonElement seat : faction.getAsJsonArray("seats")) {
                    int colour = picture.getRGB(seat.getAsJsonObject().get("x").getAsInt(), seat.getAsJsonObject().get("z").getAsInt());
                    JsonElement name = names.get(String.format("#%06X", colour & 0xFFFFFF));
                    assertTrue(name != null && lands.contains(name.getAsString()), file + " " + seat + " stands on " + name);
                }
                JsonObject relations = faction.has("relations") ? faction.getAsJsonObject("relations") : new JsonObject();
                for (String other : relations.keySet()) {
                    assertTrue(Files.exists(DATA.resolve("epos/faction/" + Identifier.parse(other).getPath() + ".json")), file + " knows no " + other);
                }
            }
        }
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
}
