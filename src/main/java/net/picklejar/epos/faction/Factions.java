package net.picklejar.epos.faction;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public record Factions(Map<Identifier, Faction> all) {
    private static final double DISPUTED = 0.5;
    private static final double RAIDS = 1.5;

    public static Factions of(HolderLookup.Provider registries) {
        Map<Identifier, Faction> found = new TreeMap<>();
        registries.lookupOrThrow(Faction.REGISTRY).listElements()
                .forEach(holder -> found.put(holder.key().identifier(), holder.value()));
        return new Factions(found);
    }

    public Factions within(Predicate<String> elsewhere) {
        Map<Identifier, Faction> left = new TreeMap<>(all);
        left.values().removeIf(faction -> !faction.lands().isEmpty() && faction.lands().stream().allMatch(elsewhere));
        return new Factions(left);
    }

    public record Hold(Identifier id, Faction faction, double influence) {
        public Component words() {
            return Component.translatable("factions.epos.strength", faction.name(), Math.max(1, Math.round(influence * 100)));
        }
    }

    public record Sphere(List<Hold> holds, List<Hold> rivals) {
        public boolean disputed() {
            return !rivals.isEmpty();
        }
    }

    public Faction.Relation relation(Identifier one, Identifier other) {
        Faction.Relation there = stance(one, other);
        Faction.Relation back = stance(other, one);
        return one.equals(other) ? Faction.Relation.ALLY : there.compareTo(back) > 0 ? there : back;
    }

    private Faction.Relation stance(Identifier from, Identifier to) {
        Faction faction = all.get(from);
        return faction == null ? Faction.Relation.NEUTRAL : faction.relations().getOrDefault(to, Faction.Relation.NEUTRAL);
    }

    public double influence(Identifier id, double pixelX, double pixelZ) {
        return all.containsKey(id) ? all.get(id).influence(pixelX, pixelZ) : 0;
    }

    public double threat(Identifier id, double pixelX, double pixelZ) {
        double foe = all.entrySet().stream().filter(entry -> relation(id, entry.getKey()).hostile())
                .mapToDouble(entry -> entry.getValue().influence(pixelX, pixelZ, RAIDS)).max().orElse(0);
        return foe == 0 ? 0 : foe / (foe + influence(id, pixelX, pixelZ));
    }

    public double unrest(double pixelX, double pixelZ) {
        List<Hold> holds = at(pixelX, pixelZ).holds();
        return holds.isEmpty() ? 1 : wildness(holds.getFirst().influence(), threat(holds.getFirst().id(), pixelX, pixelZ));
    }

    static double wildness(double influence, double threat) {
        return Math.clamp(Math.max(1 - influence, threat * 2), 0.0, 1.0);
    }

    public Sphere at(double pixelX, double pixelZ) {
        List<Hold> holds = all.entrySet().stream()
                .map(entry -> new Hold(entry.getKey(), entry.getValue(), entry.getValue().influence(pixelX, pixelZ)))
                .filter(hold -> hold.influence() > 0).sorted(Comparator.comparingDouble(Hold::influence).reversed()).toList();
        return new Sphere(holds, holds.stream().skip(1)
                .filter(hold -> hold.influence() >= holds.getFirst().influence() * DISPUTED
                        && relation(holds.getFirst().id(), hold.id()).hostile()).toList());
    }

    static float verdict(boolean own, Faction.Relation relation, float worth, double reach, double kill, double ally, double enemy) {
        return (float) (own ? -worth * kill : relation == Faction.Relation.ALLY ? -worth * ally
                : relation.hostile() ? worth * enemy * Math.min(1, reach) : 0);
    }
}
