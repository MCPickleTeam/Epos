package net.picklejar.epos.faction;

import com.mojang.serialization.Codec;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.common.NeoForge;
import net.picklejar.epos.api.EposEvents;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.knowledge.Knowledge;
import net.picklejar.epos.map.MapPackInfo;
import net.picklejar.epos.map.RegionLore;

public final class FactionLore {
    public static final String CATEGORY = "epos:faction";
    private static final String PREFIX = "epos:faction/";

    private static Supplier<AttachmentType<Set<Identifier>>> heard;

    private FactionLore() {
    }

    static void attachments(DeferredRegister<AttachmentType<?>> attachments) {
        heard = attachments.register("heard_factions", () -> AttachmentType.<Set<Identifier>>builder(() -> Set.of())
                .serialize(Identifier.CODEC.listOf().<Set<Identifier>>xmap(Set::copyOf, List::copyOf).fieldOf("factions"))
                .sync((holder, to) -> holder == to, ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC))
                .copyOnDeath().build());
    }

    public static Set<Identifier> heard(Player player) {
        return player.getData(heard.get());
    }

    public static boolean knows(Player player, Identifier faction) {
        return heard(player).contains(faction);
    }

    public static void met(Player player, Person person) {
        if (player instanceof ServerPlayer one && person.faction() != null) {
            hear(one, Set.of(person.faction()));
        }
    }

    public static void hear(ServerPlayer player, Collection<Identifier> factions) {
        Set<Identifier> all = new TreeSet<>(heard(player));
        if (all.addAll(factions)) {
            player.setData(heard.get(), Set.copyOf(all));
        }
    }

    public static void charted(ServerPlayer player, Collection<String> regions) {
        Knowledge.grant(player, regions.stream().filter(region -> !rulers(player, region).isEmpty()).map(FactionLore::id).toList(), "map");
    }

    public static String id(String region) {
        return PREFIX + RegionLore.slug(region);
    }

    public static Optional<String> region(String id) {
        return id.startsWith(PREFIX) ? MapPackInfo.all().keySet().stream().filter(name -> id(name).equals(id)).findFirst() : Optional.empty();
    }

    public static boolean knowsBorders(Player player, Collection<String> regions) {
        Set<String> known = Knowledge.known(player);
        return regions.stream().anyMatch(region -> known.contains(id(region)));
    }

    public static void taught(ServerPlayer player, Identifier faction) {
        Faction found = Factions.of(player.registryAccess()).all().get(faction);
        if (found != null) {
            Knowledge.grant(player, found.lands().stream().map(FactionLore::id).toList(), "talk");
        }
    }

    private static List<Identifier> rulers(Player player, String region) {
        return Factions.of(player.registryAccess()).all().entrySet().stream()
                .filter(entry -> entry.getValue().lands().contains(region)).map(Map.Entry::getKey).toList();
    }

    static void register() {
        Knowledge.generated(() -> {
            Map<String, String> ids = new HashMap<>();
            MapPackInfo.all().keySet().forEach(region -> ids.put(id(region), CATEGORY));
            return ids;
        });
        NeoForge.EVENT_BUS.addListener((EposEvents.KnowledgeGranted event) -> {
            if (event.player() instanceof ServerPlayer player) {
                region(event.id()).ifPresent(region -> hear(player, rulers(player, region)));
            }
        });
    }
}
