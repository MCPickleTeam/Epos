package net.picklejar.epos.talk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

public final class Memories {
    public static final float MOST = 100;
    private static final int KEEPS = 64;

    public static final Codec<Memories> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC).xmap(Memories::new, memories -> Map.copyOf(memories.entries));

    private final Map<UUID, Entry> entries;

    private record Entry(float opinion, long day, int met, List<String> today) {
        private static final Entry NEW = new Entry(0, 0, 0, List.of());
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("opinion").forGetter(Entry::opinion),
                Codec.LONG.fieldOf("day").forGetter(Entry::day),
                Codec.INT.fieldOf("met").forGetter(Entry::met),
                Codec.STRING.listOf().optionalFieldOf("today", List.of()).forGetter(Entry::today)
        ).apply(instance, Entry::new));

        private Entry on(long now, float forgives) {
            if (now <= day) {
                return this;
            }
            float fades = forgives * (now - day);
            return new Entry(opinion > 0 ? Math.max(0, opinion - fades / 4) : Math.min(0, opinion + fades), now, met, List.of());
        }
    }

    public Memories() {
        this(Map.of());
    }

    private Memories(Map<UUID, Entry> entries) {
        this.entries = new HashMap<>(entries);
    }

    public float opinion(UUID of, long day, Nature nature) {
        return entries.getOrDefault(of, Entry.NEW).on(day, nature.forgives()).opinion;
    }

    public int met(UUID of) {
        return entries.getOrDefault(of, Entry.NEW).met;
    }

    public void met(UUID of, long day, Nature nature) {
        if (once(of, "met", day, nature)) {
            Entry now = entries.get(of);
            entries.put(of, new Entry(now.opinion, now.day, now.met + 1, now.today));
        }
    }

    public boolean once(UUID of, String what, long day, Nature nature) {
        Entry now = entries.getOrDefault(of, Entry.NEW).on(day, nature.forgives());
        Set<String> today = new HashSet<>(now.today);
        if (!today.add(what)) {
            return false;
        }
        put(of, new Entry(now.opinion, day, now.met, List.copyOf(today)));
        return true;
    }

    public void think(UUID of, float by, long day, Nature nature) {
        Entry now = entries.getOrDefault(of, Entry.NEW).on(day, nature.forgives());
        float felt = by * (by > 0 ? nature.pleased() : nature.offended());
        put(of, new Entry(Math.clamp(now.opinion + felt, -MOST, MOST), day, now.met, now.today));
    }

    private void put(UUID of, Entry entry) {
        if (entries.size() >= KEEPS && !entries.containsKey(of)) {
            entries.entrySet().stream().min(Map.Entry.comparingByValue(java.util.Comparator.comparingLong(Entry::day)))
                    .map(Map.Entry::getKey).ifPresent(entries::remove);
        }
        entries.put(of, entry);
    }
}
