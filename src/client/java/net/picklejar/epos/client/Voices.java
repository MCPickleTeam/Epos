package net.picklejar.epos.client;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.talk.Manner;
import net.picklejar.epos.talk.Patter;

public final class Voices {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "voices");
    private static final String FOLDER = "epos_voices";
    private static final float LOUD = 0.45F;
    private static final int LATE = 150;

    private record Kind(int weight, Identifier sound, float low, float high) {
        private static final Codec<Kind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Kind::weight),
                Identifier.CODEC.fieldOf("sound").forGetter(Kind::sound),
                Codec.floatRange(0.5F, 2).optionalFieldOf("low", 0.85F).forGetter(Kind::low),
                Codec.floatRange(0.5F, 2).optionalFieldOf("high", 1.15F).forGetter(Kind::high)
        ).apply(instance, Kind::new));
    }

    private record Saying(Identifier sound, float pitch, Deque<Patter.Beat> left, long since) {
    }

    private static volatile List<Kind> kinds = List.of();
    private static final Map<Integer, Saying> SAYING = new HashMap<>();

    private Voices() {
    }

    static Patter speak(Entity speaker, String words) {
        Manner manner = speaker instanceof Person person ? person.character().speech() : Manner.PLAIN;
        Patter patter = Patter.of(words, manner, new Random());
        List<Kind> all = kinds;
        if (!all.isEmpty() && ClientSettings.voices && speaker instanceof LivingEntity) {
            Random own = new Random(speaker.getUUID().hashCode());
            int roll = own.nextInt(all.stream().mapToInt(Kind::weight).sum());
            int at = 0;
            while (roll >= all.get(at).weight()) {
                roll -= all.get(at++).weight();
            }
            Kind kind = all.get(at);
            SAYING.put(speaker.getId(), new Saying(kind.sound(), kind.low() + (kind.high() - kind.low()) * own.nextFloat(),
                    new ArrayDeque<>(patter.beats()), System.currentTimeMillis()));
        }
        return patter;
    }

    static void hush(int speaker) {
        SAYING.remove(speaker);
    }

    public static void clear() {
        SAYING.clear();
    }

    public static void onFrame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || SAYING.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        SAYING.entrySet().removeIf(one -> {
            Saying saying = one.getValue();
            if (!(mc.level.getEntity(one.getKey()) instanceof LivingEntity speaker) || !speaker.isAlive()) {
                return true;
            }
            long passed = now - saying.since();
            while (!saying.left().isEmpty() && saying.left().peek().at() <= passed) {
                Patter.Beat beat = saying.left().poll();
                if (passed - beat.at() < LATE && !mc.isPaused()) {
                    mc.getSoundManager().play(new SimpleSoundInstance(saying.sound(), SoundSource.VOICE, Math.min(1, LOUD * beat.loud()),
                            saying.pitch() * beat.pitch(), RandomSource.create(), false, 0, SoundInstance.Attenuation.LINEAR,
                            speaker.getX(), speaker.getEyeY(), speaker.getZ(), false));
                }
            }
            return saying.left().isEmpty();
        });
    }

    public static final class Loader implements ResourceManagerReloadListener {
        @Override
        public void onResourceManagerReload(ResourceManager manager) {
            List<Kind> read = new ArrayList<>();
            for (Map.Entry<Identifier, Resource> file : new TreeMap<>(manager.listResources(FOLDER, path -> path.getPath().endsWith(".json"))).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    read.add(Kind.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow());
                } catch (IOException | RuntimeException exception) {
                    Epos.LOGGER.warn("Bad voice " + file.getKey() + ": " + exception.getMessage());
                }
            }
            kinds = List.copyOf(read);
        }
    }
}
