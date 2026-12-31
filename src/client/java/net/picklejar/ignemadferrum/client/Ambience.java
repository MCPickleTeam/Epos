package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.registry.ModSounds;

public final class Ambience {
    private static final TagKey<Biome> BIRDLESS = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "birdless"));
    private static final int LOOK_EVERY = 20;
    private static final float WINDIEST_ABOVE_SEA = 140;

    private static final Loop BREEZE = new Loop();
    private static final Loop LEAVES = new Loop();
    private static final Loop GALE = new Loop();

    private static ClientLevel heardIn;
    private static float open;
    private static float wooded;
    private static int untilBird;

    private static final class Loop {
        private WindLoop playing;

        private void blow(Minecraft minecraft, SoundEvent sound, float strength) {
            if (playing != null && (playing.isStopped() || !minecraft.getSoundManager().isActive(playing))) {
                playing = null;
            }
            if (playing == null && strength > 0) {
                playing = new WindLoop(sound);
                minecraft.getSoundManager().play(playing);
            }
            if (playing != null) {
                playing.blow(strength);
            }
        }
    }

    private Ambience() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || minecraft.isPaused()) {
            return;
        }
        if (level != heardIn) {
            heardIn = level;
            open = 0;
            wooded = 0;
            untilBird = 100;
        }
        long time = level.getGameTime();
        if (time % LOOK_EVERY == 0) {
            lookAround(level, player);
            wind(minecraft, level, player, time);
        }
        if (--untilBird <= 0) {
            untilBird = bird(minecraft, level, player);
        }
    }

    private static void lookAround(ClientLevel level, LocalPlayer player) {
        boolean outdoors = level.dimensionType().hasSkyLight() && !player.isEyeInFluid(FluidTags.WATER);
        float sky = outdoors ? level.getBrightness(LightLayer.SKY, BlockPos.containing(player.getEyePosition())) / 15F : 0;
        open += (sky - open) * 0.5F;
        RandomSource random = level.getRandom();
        int leaves = 0;
        for (int i = 0; i < 8; i++) {
            if (top(level, near(level, player, random, 3, 14)).is(BlockTags.LEAVES)) {
                leaves++;
            }
        }
        wooded += (leaves / 8F - wooded) * 0.3F;
    }

    private static void wind(Minecraft minecraft, ClientLevel level, LocalPlayer player, long time) {
        float height = Math.clamp((float) (player.getY() - level.getSeaLevel()) / WINDIEST_ABOVE_SEA, 0, 1);
        float weather = level.getRainLevel(1) * 0.25F + level.getThunderLevel(1) * 0.25F;
        double seconds = time / 20.0;
        float gust = (float) (Math.sin(seconds / 7.3) + Math.sin(seconds / 17.9 + 2) + Math.sin(seconds / 41 + 4)) / 3;
        float strength = Math.clamp(0.28F + height * 0.45F + weather + gust * 0.16F, 0, 1);
        float heard = ClientSettings.windVolume / 100F * open * open;
        BREEZE.blow(minecraft, ModSounds.WIND_BREEZE.get(), heard * strength * 0.7F);
        LEAVES.blow(minecraft, ModSounds.WIND_LEAVES.get(), heard * strength * wooded);
        GALE.blow(minecraft, ModSounds.WIND_GALE.get(), heard * Math.max(0, strength - 0.45F) * 1.3F);
    }

    private static int bird(Minecraft minecraft, ClientLevel level, LocalPlayer player) {
        RandomSource random = level.getRandom();
        if (ClientSettings.birdVolume <= 0 || open < 0.2F || level.getRainLevel(1) > 0.3F) {
            return 60;
        }
        long day = level.getOverworldClockTime() % 24000;
        boolean night = day > 13500 && day < 22500;
        BlockPos perch = near(level, player, random, 10, 30);
        if (level.getBiome(perch).is(BIRDLESS) || Math.abs(perch.getY() - player.getY()) > 32) {
            return 60;
        }
        SoundEvent song = song(level, perch, night);
        if (song == null || !recorded(minecraft, song)) {
            return 40;
        }
        boolean aloft = song == ModSounds.BIRDS_FIELD.get() || song == ModSounds.BIRDS_SHORE.get();
        float loud = ClientSettings.birdVolume / 100F * Math.min(1, open * 1.2F) * (0.55F + random.nextFloat() * 0.4F);
        minecraft.getSoundManager().play(new SimpleSoundInstance(song, SoundSource.AMBIENT, loud, 0.95F + random.nextFloat() * 0.1F,
                RandomSource.create(random.nextLong()), perch.getX() + 0.5, perch.getY() + (aloft ? 12 : 0), perch.getZ() + 0.5));
        boolean dawn = day > 22500 || day < 2500;
        return night ? 500 + random.nextInt(900) : dawn ? 50 + random.nextInt(90) : 130 + random.nextInt(260);
    }

    private static SoundEvent song(ClientLevel level, BlockPos perch, boolean night) {
        BlockState under = top(level, perch);
        if (under.is(BlockTags.LEAVES)) {
            return night ? ModSounds.BIRDS_NIGHT.get() : ModSounds.BIRDS_WOODS.get();
        }
        if (night) {
            return null;
        }
        if (level.getBiome(perch).is(BiomeTags.IS_OCEAN) || level.getBiome(perch).is(BiomeTags.IS_BEACH)) {
            return ModSounds.BIRDS_SHORE.get();
        }
        return under.is(BlockTags.GRASS_BLOCKS) ? ModSounds.BIRDS_FIELD.get() : null;
    }

    private static boolean recorded(Minecraft minecraft, SoundEvent song) {
        WeighedSoundEvents known = minecraft.getSoundManager().getSoundEvent(song.location());
        return known != null && known.getWeight() > 0;
    }

    private static BlockPos near(ClientLevel level, LocalPlayer player, RandomSource random, int closest, int farthest) {
        double turn = random.nextDouble() * Math.PI * 2;
        double away = closest + random.nextDouble() * (farthest - closest);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                BlockPos.containing(player.getX() + Math.cos(turn) * away, 0, player.getZ() + Math.sin(turn) * away));
    }

    private static BlockState top(ClientLevel level, BlockPos above) {
        return level.getBlockState(above.below());
    }
}
