package net.picklejar.epos.entity;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.talk.Talks;
import org.jspecify.annotations.Nullable;

public final class Reports {
    private static final int TELLERS = 2;
    private static final int RUMOUR_AFTER = 2400;
    private static final int LOOKS_EVERY = 20;
    private static final double GUARD_WITHIN = 96;
    private static final int STRANGE_FINE = 15;
    private static final int FREED_FINE = 10;
    private static final float TIED = -30;
    private static final float SAW_STRANGE = -12;
    private static final float SAW_OUTLAW_TIED = 2;

    private static final class Case {
        private final UUID player;
        private final String village;
        private final Set<Person> tellers = new HashSet<>();
        private final long until;
        private int fine;

        private Case(UUID player, String village, long until) {
            this.player = player;
            this.village = village;
            this.until = until;
        }
    }

    private static final Map<String, Case> CASES = ServerState.perServer(new HashMap<>());

    private Reports() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (!CASES.isEmpty() && event.getServer().getTickCount() % LOOKS_EVERY == 0) {
                look(event.getServer());
            }
        });
    }

    static void saw(ServerPlayer player, List<Person> witnesses, String village, int fine) {
        List<Person> own = witnesses.stream().filter(one -> village.equals(one.village()) && !Captivity.helpless(one)).toList();
        if (own.stream().anyMatch(Talks::lawful)) {
            fined(player, village, fine);
            return;
        }
        if (own.isEmpty()) {
            return;
        }
        Case open = CASES.computeIfAbsent(village + "|" + player.getUUID(), key -> new Case(player.getUUID(), village, player.level().getGameTime() + RUMOUR_AFTER));
        open.fine += fine;
        own.stream().filter(one -> !open.tellers.contains(one)).sorted(Comparator.comparingDouble(player::distanceToSqr))
                .limit(Math.max(0, TELLERS - open.tellers.size())).forEach(open.tellers::add);
    }

    static void strange(ServerPlayer player, Person victim) {
        if (player.getAbilities().invulnerable) {
            return;
        }
        List<Person> witnesses = Theft.witnesses(player).stream().filter(one -> one != victim).toList();
        if (victim.outlaw()) {
            witnesses.stream().filter(one -> one.once(player, "justice")).forEach(one -> one.think(player, SAW_OUTLAW_TIED));
            return;
        }
        victim.think(player, TIED);
        offends(player, witnesses, SAW_STRANGE, STRANGE_FINE);
    }

    static void broken(ServerPlayer player) {
        if (!player.getAbilities().invulnerable) {
            offends(player, Theft.witnesses(player), SAW_STRANGE / 2, FREED_FINE);
        }
    }

    private static void offends(ServerPlayer player, List<Person> witnesses, float opinion, int fine) {
        witnesses.forEach(one -> one.think(player, opinion));
        witnesses.stream().map(Person::village).filter(java.util.Objects::nonNull).distinct().forEach(village -> saw(player, witnesses, village, fine));
        witnesses.stream().filter(one -> one.voice() != null && one.getTarget() == null).findFirst().ifPresent(one -> {
            one.getLookControl().setLookAt(player);
            one.voice().bark("strange");
        });
    }

    private static void fined(ServerPlayer player, String village, int fine) {
        Villages villages = Villages.of(player.level());
        villages.fine(village, player, Fines.sum(villages.fine(village, player), fine));
    }

    static final class Fines {
        private static final int MOST = 60;

        private Fines() {
        }

        static int sum(int owed, int more) {
            return Math.max(owed, Math.min(MOST, owed + more));
        }
    }

    private static void look(MinecraftServer server) {
        for (Iterator<Case> all = CASES.values().iterator(); all.hasNext();) {
            Case open = all.next();
            open.tellers.removeIf(one -> !one.isAlive() || one.isRemoved() || Downed.is(one) || Captivity.helpless(one));
            ServerPlayer player = server.getPlayerList().getPlayer(open.player);
            if (open.tellers.isEmpty() || player == null) {
                all.remove();
            } else if (player.level().getGameTime() >= open.until) {
                all.remove();
                fined(player, open.village, open.fine);
            }
        }
    }

    public static boolean tells(Person person) {
        return CASES.values().stream().anyMatch(open -> open.tellers.contains(person));
    }

    public static @Nullable Person guard(Person person) {
        return person.level().getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(GUARD_WITHIN), one -> one != person && one.isAlive() && person.village() != null
                        && person.village().equals(one.village()) && !Downed.is(one) && !Captivity.helpless(one) && Talks.lawful(one))
                .stream().min(Comparator.comparingDouble(person::distanceToSqr)).orElse(null);
    }

    public static void told(Person person, Person guard) {
        for (Iterator<Case> all = CASES.values().iterator(); all.hasNext();) {
            Case open = all.next();
            if (open.tellers.contains(person)) {
                all.remove();
                person.voice().bark("reports");
                if (person.level().getPlayerByUUID(open.player) instanceof ServerPlayer player) {
                    fined(player, open.village, open.fine);
                    guard.getNavigation().moveTo(player, 1.1);
                }
            }
        }
    }
}
