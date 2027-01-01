package net.picklejar.epos.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.equipment.Looks;
import net.picklejar.epos.faction.Reputation;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.handler.ServerState;
import org.jspecify.annotations.Nullable;

public final class Losses extends SavedData {
    private static final long DAY = 24000;
    private static final int LOOKS_EVERY = 40;
    private static final int ABOUT = 1200;
    private static final int NOTICED_AFTER = 6000;
    private static final int SUSPECTED_DAYS = 3;
    private static final double GOSSIPS_WITHIN = 48;
    private static final float SUSPECTS = -6;
    private static final float DISLIKED = -10;
    private static final float ASKED = 0.6F;

    private record Loss(UUID thief, String village, long at, long noticed, boolean seenAbout) {
        private static final Codec<Loss> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("thief").forGetter(Loss::thief),
                Codec.STRING.fieldOf("village").forGetter(Loss::village),
                Codec.LONG.fieldOf("at").forGetter(Loss::at),
                Codec.LONG.fieldOf("noticed").forGetter(Loss::noticed),
                Codec.BOOL.fieldOf("seen_about").forGetter(Loss::seenAbout)
        ).apply(instance, Loss::new));
    }

    private static final Codec<Map<String, Long>> TIMES = Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(HashMap::new, map -> map);
    private static final Codec<Losses> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Loss.CODEC.listOf().fieldOf("losses").forGetter(all -> all.losses),
            TIMES.fieldOf("suspected").forGetter(all -> all.suspected),
            TIMES.fieldOf("searched").forGetter(all -> all.searched)
    ).apply(instance, Losses::new));
    private static final SavedDataType<Losses> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Epos.MODID, "losses"), Losses::new, CODEC);

    private static final Map<String, Long> ABOUT_LAST = ServerState.perServer(new HashMap<>());

    private final List<Loss> losses;
    private final Map<String, Long> suspected;
    private final Map<String, Long> searched;

    private Losses() {
        this(List.of(), Map.of(), Map.of());
    }

    private Losses(List<Loss> losses, Map<String, Long> suspected, Map<String, Long> searched) {
        this.losses = new ArrayList<>(losses);
        this.suspected = new HashMap<>(suspected);
        this.searched = new HashMap<>(searched);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % LOOKS_EVERY == 0 && !player.isSpectator()) {
                of(player.level()).look(player);
            }
        });
    }

    public static Losses of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private static String key(String village, ServerPlayer player) {
        return village + "|" + player.getUUID();
    }

    void missing(String village, ServerPlayer player) {
        if (losses.stream().anyMatch(loss -> loss.thief.equals(player.getUUID()) && loss.village.equals(village))) {
            return;
        }
        long now = player.level().getGameTime();
        losses.add(new Loss(player.getUUID(), village, now, now + NOTICED_AFTER + player.getRandom().nextInt(NOTICED_AFTER),
                near(now, ABOUT_LAST.get(key(village, player)))));
        setDirty();
    }

    static boolean near(long theft, @Nullable Long seen) {
        return seen != null && Math.abs(theft - seen) <= ABOUT;
    }

    private void look(ServerPlayer player) {
        long now = player.level().getGameTime();
        for (Person one : Theft.witnesses(player)) {
            if (one.village() != null) {
                ABOUT_LAST.put(key(one.village(), player), now);
            }
        }
        for (int i = losses.size() - 1; i >= 0; i--) {
            Loss loss = losses.get(i);
            if (!loss.thief.equals(player.getUUID())) {
                continue;
            }
            if (!loss.seenAbout && near(loss.at, ABOUT_LAST.get(key(loss.village, player)))) {
                loss = new Loss(loss.thief, loss.village, loss.at, loss.noticed, true);
                losses.set(i, loss);
                setDirty();
            }
            if (now >= loss.noticed && noticed(player, loss)) {
                losses.remove(i);
                setDirty();
            }
        }
    }

    private boolean noticed(ServerPlayer player, Loss loss) {
        List<Person> people = player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(GOSSIPS_WITHIN),
                one -> one.isAlive() && !one.asleep() && !Downed.is(one) && loss.village.equals(one.village()));
        if (people.isEmpty()) {
            return false;
        }
        if (loss.seenAbout) {
            suspected.put(key(loss.village, player), player.level().getGameTime() + SUSPECTED_DAYS * DAY);
            people.forEach(one -> one.think(player, SUSPECTS));
        }
        people.stream().filter(one -> one.voice() != null && one.getTarget() == null).min(java.util.Comparator.comparingDouble(player::distanceToSqr))
                .ifPresent(one -> one.voice().bark(loss.seenAbout ? "suspects" : "missing"));
        return true;
    }

    private boolean suspects(String village, ServerPlayer player) {
        return suspected.getOrDefault(key(village, player), 0L) > player.level().getGameTime();
    }

    public boolean wants(Person guard, ServerPlayer player) {
        String village = guard.village();
        if (village == null) {
            return false;
        }
        if (suspects(village, player)) {
            return true;
        }
        long today = player.level().getGameTime() / DAY;
        return searched.getOrDefault(key(village, player), -1L) != today
                && (Villages.of(player.level()).standing(village, player) <= DISLIKED || Reputation.of(player, guard.faction()) <= DISLIKED
                        || Looks.of(player) <= -Looks.STRIKING)
                && RandomSource.create(key(village, player).hashCode() * 31L + today).nextFloat() < ASKED;
    }

    public void searched(@Nullable String village, ServerPlayer player) {
        if (village != null) {
            suspected.remove(key(village, player));
            searched.put(key(village, player), player.level().getGameTime() / DAY);
            setDirty();
        }
    }
}
