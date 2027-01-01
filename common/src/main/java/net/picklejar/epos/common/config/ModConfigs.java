package net.picklejar.epos.common.config;

import dev.ua.theroer.magicutils.config.ConfigManager;
import dev.ua.theroer.magicutils.platform.Audience;
import dev.ua.theroer.magicutils.platform.Platform;
import dev.ua.theroer.magicutils.platform.PlatformLogger;
import dev.ua.theroer.magicutils.platform.TaskScheduler;
import dev.ua.theroer.magicutils.platform.ThreadContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import lombok.Getter;

public final class ModConfigs {
    private static final List<String> WORLD_FILES = List.of("epos/gameplay.yml", "epos/timing.yml", "epos/ores.yml");

    private static OreConfig installOres;

    @Getter
    private static GameplayConfig install;

    @Getter
    private static List<String> startupWarnings = List.of();

    private static TimingConfig installTiming;
    private static ConfigManager manager;
    private static Platform platform;

    private static volatile World world;
    private static Path worldDir;
    private static boolean worldTerrumbra;

    private record World(ConfigManager manager, WorldGameplayConfig gameplay, TimingConfig timing, OreConfig ores) {}

    private ModConfigs() {}

    public static void init(ConfigManager configManager, Platform configPlatform) {
        manager = configManager;
        platform = configPlatform;
        boolean fresh = WORLD_FILES.stream().noneMatch(name -> Files.exists(platform.configDir().resolve(name)));
        installOres = configManager.register(OreConfig.class);
        List<String> warnings = new ArrayList<>(validate(installOres));
        configManager.save(installOres);
        installTiming = configManager.register(TimingConfig.class);
        configManager.save(installTiming);
        install = configManager.register(GameplayConfig.class);
        configManager.save(install);
        if (fresh) {
            pick(PlayStyle.STANDARD);
        }
        warnings.addAll(validate(install, installTiming));
        startupWarnings = List.copyOf(warnings);
    }

    /** Makes the style the start of every new world. */
    public static void pick(PlayStyle style) {
        style.write(install, installTiming, installOres);
        manager.save(install);
        manager.save(installTiming);
        manager.save(installOres);
    }

    public static WorldGameplayConfig getGameplay() {
        World open = world;
        return open == null ? install : open.gameplay();
    }

    public static TimingConfig getTiming() {
        World open = world;
        return open == null ? installTiming : open.timing();
    }

    public static OreConfig getOres() {
        World open = world;
        return open == null ? installOres : open.ores();
    }

    public static void newWorld(Path dir, WorldChoice choice) throws IOException {
        for (String name : WORLD_FILES) {
            Path from = platform.configDir().resolve(name);
            Path to = dir.resolve(name);
            Files.createDirectories(to.getParent());
            if (Files.exists(from) && !Files.exists(to)) {
                Files.copy(from, to);
            }
        }
        ConfigManager opened = new ConfigManager(new WorldPlatform(platform, dir));
        try {
            OreConfig ores = opened.register(OreConfig.class);
            ores.setMode(choice.getOres());
            ores.setDepositMultiplier(choice.getDeposits());
            ores.setVeinMultiplier(choice.getVeins());
            ores.setStrayMultiplier(choice.getStrays());
            opened.save(ores);
            WorldGameplayConfig gameplay = opened.register(WorldGameplayConfig.class);
            gameplay.setRoads(choice.isRoads());
            opened.save(gameplay);
        } finally {
            opened.shutdown();
        }
    }

    public static List<String> openWorld(Path dir, boolean terrumbra) {
        closeWorld();
        worldDir = dir;
        worldTerrumbra = terrumbra;
        boolean newOres = !Files.exists(dir.resolve("epos/ores.yml"));
        List<String> warnings = new ArrayList<>();
        for (String name : WORLD_FILES) {
            Path from = platform.configDir().resolve(name);
            Path to = dir.resolve(name);
            if (Files.exists(to) || !Files.exists(from)) {
                continue;
            }
            try {
                Files.createDirectories(to.getParent());
                Files.copy(from, to);
            } catch (IOException exception) {
                warnings.add(to + ": couldnt copy the defaults (" + exception.getMessage() + ")");
            }
        }
        ConfigManager opened = new ConfigManager(new WorldPlatform(platform, dir));
        try {
            WorldGameplayConfig gameplay = opened.register(WorldGameplayConfig.class);
            TimingConfig timing = opened.register(TimingConfig.class);
            OreConfig ores = opened.register(OreConfig.class);
            warnings.addAll(validate(gameplay, timing));
            if (newOres) {
                ores.setMode(installOres.startMode(terrumbra));
            }
            warnings.addAll(validate(ores));
            opened.save(ores);
            opened.save(gameplay);
            opened.save(timing);
            world = new World(opened, gameplay, timing, ores);
        } catch (RuntimeException exception) {
            opened.shutdown();
            Throwable cause = exception.getCause() == null ? exception : exception.getCause();
            warnings.add(dir + ": couldnt read the world's settings, using config/epos; changes wont be saved ("
                    + cause.getMessage() + ")");
        }
        return warnings;
    }

    public static void closeWorld() {
        World open = world;
        world = null;
        if (open != null) {
            open.manager().shutdown();
        } else if (worldDir != null) {
            manager.reload(install);
            manager.reload(installTiming);
        }
        worldDir = null;
    }

    public static List<String> reload() {
        World open = world;
        if (open == null) {
            return worldDir == null ? List.of() : openWorld(worldDir, worldTerrumbra);
        }
        open.manager().reload(open.gameplay());
        open.manager().reload(open.timing());
        return validate(open.gameplay(), open.timing());
    }

    public static boolean validMultiplier(double multiplier) {
        return multiplier >= 0 && multiplier <= 20;
    }

    private static List<String> validate(OreConfig ores) {
        List<String> warnings = new ArrayList<>();
        if (OreConfig.OLD_MODE.equals(ores.getMode())) {
            ores.setMode(new OreConfig().getMode());
        }
        if (!OreConfig.MODES.contains(ores.getMode())) {
            String fallback = new OreConfig().getMode();
            warnings.add("ores.yml mode: '" + ores.getMode() + "' is not vanilla/light/epos/custom, using " + fallback);
            ores.setMode(fallback);
        }
        if (!OreConfig.MODES.contains(ores.getVanillaWorldMode())) {
            warnings.add("ores.yml vanilla_world_mode: '" + ores.getVanillaWorldMode() + "' is not vanilla/light/epos/custom, using vanilla");
            ores.setVanillaWorldMode("vanilla");
        }
        if (!(ores.getDepositMultiplier() >= 0 && ores.getDepositMultiplier() <= 4)) {
            warnings.add("ores.yml deposit_multiplier: " + ores.getDepositMultiplier() + " is out of 0..4, using 1.0");
            ores.setDepositMultiplier(1.0);
        }
        if (!(ores.getVeinMultiplier() >= 0 && ores.getVeinMultiplier() <= 2)) {
            warnings.add("ores.yml vein_multiplier: " + ores.getVeinMultiplier() + " is out of 0..2, using 0.5");
            ores.setVeinMultiplier(0.5);
        }
        if (!(ores.getStrayMultiplier() >= 0 && ores.getStrayMultiplier() <= 4)) {
            warnings.add("ores.yml stray_multiplier: " + ores.getStrayMultiplier() + " is out of 0..4, using 1.0");
            ores.setStrayMultiplier(1.0);
        }
        if (!(ores.getPoorShare() >= 0 && ores.getPoorShare() <= 1)) {
            double fallback = new OreConfig().getPoorShare();
            warnings.add("ores.yml poor_share: " + ores.getPoorShare() + " is out of 0..1, using " + fallback);
            ores.setPoorShare(fallback);
        }
        return warnings;
    }

    private static List<String> validate(WorldGameplayConfig gameplay, TimingConfig timing) {
        List<String> warnings = new ArrayList<>();
        if (!Set.of("hard", "standard", "casual").contains(gameplay.getInventory())) {
            String fallback = new WorldGameplayConfig().getInventory();
            warnings.add("gameplay.yml inventory: '" + gameplay.getInventory() + "' is not hard/standard/casual, using " + fallback);
            gameplay.setInventory(fallback);
        }
        int enterTicks = gameplay.getStationEnterTicks();
        if (enterTicks < 0 || enterTicks > 100) {
            int fallback = new WorldGameplayConfig().getStationEnterTicks();
            warnings.add("gameplay.yml station_enter_ticks: " + enterTicks + " is out of 0..100, using " + fallback);
            gameplay.setStationEnterTicks(fallback);
        }
        double multiplier = timing.getGlobalMultiplier();
        if (!validMultiplier(multiplier)) {
            warnings.add("timing.yml globalMultiplier: " + multiplier + " is out of 0..20, using 1.0");
            timing.setGlobalMultiplier(1.0);
        }
        return warnings;
    }

    public static void saveGameplay() {
        World open = world;
        if (open != null) {
            open.manager().save(open.gameplay());
        }
    }

    public static void saveTiming() {
        World open = world;
        if (open != null) {
            open.manager().save(open.timing());
        }
    }

    private record WorldPlatform(Platform parent, Path configDir) implements Platform {
        @Override
        public PlatformLogger logger() {
            return parent.logger();
        }

        @Override
        public Audience console() {
            return parent.console();
        }

        @Override
        public Collection<Audience> onlinePlayers() {
            return parent.onlinePlayers();
        }

        @Override
        public void runOnMain(Runnable task) {
            parent.runOnMain(task);
        }

        @Override
        public boolean isMainThread() {
            return parent.isMainThread();
        }

        @Override
        public ThreadContext threadContext() {
            return parent.threadContext();
        }

        @Override
        public TaskScheduler scheduler() {
            return parent.scheduler();
        }
    }
}
