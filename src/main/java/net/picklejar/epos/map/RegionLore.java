package net.picklejar.epos.map;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import net.picklejar.epos.knowledge.Knowledge;

public final class RegionLore {
    public static final String CATEGORY = "epos:region";
    private static final String PREFIX = "epos:region/";

    private RegionLore() {
    }

    public static String id(String region) {
        return PREFIX + slug(region);
    }

    public static String slug(String region) {
        return region.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    public static boolean isRegion(String id) {
        return id.startsWith(PREFIX);
    }

    public static Optional<String> region(String id) {
        return isRegion(id) ? MapPackInfo.all().keySet().stream().filter(name -> id(name).equals(id)).findFirst() : Optional.empty();
    }

    public static Map<String, String> ids() {
        Map<String, String> found = new HashMap<>();
        MapPackInfo.all().keySet().forEach(name -> found.put(id(name), CATEGORY));
        return found;
    }

    public static List<String> ids(Collection<String> regions) {
        return regions.stream().map(RegionLore::id).toList();
    }

    public static boolean knowsAny(Player player, Collection<String> regions) {
        return regions.stream().anyMatch(region -> Knowledge.knows(player, id(region)));
    }
}
