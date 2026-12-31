package net.picklejar.ignemadferrum.fire;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public final class FireWeather {
    private static final int LOOKS_EVERY = 100;
    private static final int PLACE_BITS = 6;
    private static final int CLEARS_FASTER = 2;
    private static final int STORM_SOONER = 2;
    private static final long MINUTE = 1200;
    private static final int LASTS = 9600;
    private static final int LASTS_LONGER = 8400;
    private static final Map<ServerLevel, Fires> BURNING = new WeakHashMap<>();

    private FireWeather() {
    }

    private static final class Fires {
        private final LongSet blocks = new LongOpenHashSet();
        private int clouds;
    }

    static void burns(ServerLevel level, BlockPos pos) {
        if (level.canHaveWeather()) {
            BURNING.computeIfAbsent(level, key -> new Fires()).blocks.add(pos.asLong());
        }
    }

    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % LOOKS_EVERY != 0) {
            return;
        }
        Fires fires = BURNING.get(level);
        if (fires == null) {
            return;
        }
        int size = largest(fires.blocks);
        fires.blocks.clear();
        var config = ModConfigs.getGameplay();
        int rain = config.getFireRainBlocks();
        boolean storm = config.getFireStormBlocks() > 0 && size >= config.getFireStormBlocks();
        boolean large = storm || rain > 0 && size >= rain;
        fires.clouds = large ? fires.clouds + LOOKS_EVERY : fires.clouds - LOOKS_EVERY * CLEARS_FASTER;
        if (fires.clouds <= 0) {
            BURNING.remove(level);
            return;
        }
        int gathers = config.getFireCloudsSeconds() * 20 / (storm ? STORM_SOONER : 1);
        if (!large || fires.clouds < gathers || !Burning.ours() || !level.getGameRules().get(GameRules.ADVANCE_WEATHER)) {
            return;
        }
        fires.clouds = LOOKS_EVERY;
        WeatherData weather = level.getServer().getWeatherData();
        ServerLevel sky = level.getServer().overworld();
        long now = sky.getGameTime();
        boolean rests = now < sky.getData(Hearths.SKY_RESTS.get());
        if (weather.isRaining()) {
            if (storm && !weather.isThundering()) {
                level.getServer().setWeatherParameters(0, weather.getRainTime(), true, true);
            }
        } else if (!rests) {
            int lasts = LASTS + level.getRandom().nextInt(LASTS_LONGER);
            level.getServer().setWeatherParameters(0, lasts, true, storm);
            sky.setData(Hearths.SKY_RESTS.get(), now + lasts + config.getFireRainRestMinutes() * MINUTE);
        }
    }

    private static int largest(LongSet blocks) {
        Long2IntOpenHashMap places = new Long2IntOpenHashMap();
        blocks.forEach((long block) -> places.addTo(ChunkPos.pack(BlockPos.getX(block) >> PLACE_BITS, BlockPos.getZ(block) >> PLACE_BITS), 1));
        int most = 0;
        for (long place : places.keySet()) {
            int around = 0;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    around += places.get(ChunkPos.pack(ChunkPos.getX(place) + x, ChunkPos.getZ(place) + z));
                }
            }
            most = Math.max(most, around);
        }
        return most;
    }
}
