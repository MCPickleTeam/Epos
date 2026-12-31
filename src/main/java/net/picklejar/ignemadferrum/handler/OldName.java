package net.picklejar.ignemadferrum.handler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.fml.ModList;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class OldName {
    private static final String OLD = "iaf";
    private static final String BEFORE = OLD + ":";
    private static final String NOW = IgnemAdFerrum.MODID + ":";
    private static final List<String> LEADS = List.of("", "#", "!", "!#", "mod/");
    private static final String PACK = "mod/";
    private static final int DEEPEST_FOLDER = 6;
    private static Boolean needed;

    private OldName() {
    }

    private static boolean needed() {
        if (needed == null) {
            if (ModList.get() == null) {
                return false;
            }
            needed = !BEFORE.equals(NOW) && !ModList.get().isLoaded(OLD);
        }
        return needed;
    }

    private static String now(String text) {
        if (text.equals(PACK + OLD)) {
            return PACK + IgnemAdFerrum.MODID;
        }
        for (String lead : LEADS) {
            if (text.startsWith(lead + BEFORE)) {
                return lead + NOW + text.substring(lead.length() + BEFORE.length());
            }
        }
        return text;
    }

    public static void rename(Tag tag) {
        if (needed()) {
            walk(tag);
        }
    }

    private static void walk(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            for (String key : List.copyOf(compound.keySet())) {
                Tag value = compound.get(key);
                Tag fresh = fresh(value);
                String name = now(key);
                if (!name.equals(key)) {
                    compound.remove(key);
                    compound.put(name, fresh);
                } else if (fresh != value) {
                    compound.put(key, fresh);
                }
            }
        } else if (tag instanceof ListTag list) {
            for (int i = 0; i < list.size(); i++) {
                Tag value = list.get(i);
                Tag fresh = fresh(value);
                if (fresh != value) {
                    list.setTag(i, fresh);
                }
            }
        }
    }

    private static Tag fresh(Tag value) {
        if (value instanceof StringTag text) {
            String name = now(text.value());
            return name.equals(text.value()) ? value : StringTag.valueOf(name);
        }
        walk(value);
        return value;
    }

    public static void moveFolders(Path world) {
        if (!needed() || !Files.isDirectory(world)) {
            return;
        }
        List<Path> old;
        try (Stream<Path> found = Files.walk(world, DEEPEST_FOLDER)) {
            old = found.filter(path -> path.getFileName().toString().equals(OLD) && Files.isDirectory(path)).toList();
        } catch (IOException exception) {
            IgnemAdFerrum.LOGGER.warn("Couldnt look for old folders in " + world + ": " + exception);
            return;
        }
        for (Path path : old.reversed()) {
            move(path, path.resolveSibling(IgnemAdFerrum.MODID));
        }
        for (String name : List.of("stats", "advancements")) {
            texts(world.resolve("players").resolve(name));
        }
    }

    private static void texts(Path folder) {
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (Stream<Path> found = Files.list(folder)) {
            for (Path file : found.filter(path -> path.toString().endsWith(".json")).toList()) {
                String old = Files.readString(file);
                String fresh = old.replace("\"" + BEFORE, "\"" + NOW);
                if (!fresh.equals(old)) {
                    Files.writeString(file, fresh);
                }
            }
        } catch (IOException exception) {
            IgnemAdFerrum.LOGGER.warn("Couldnt rename ids in " + folder + ": " + exception);
        }
    }

    public static void moveConfig(Path configs) {
        move(configs.resolve("ignemadferrum"), configs.resolve("epos"));
    }

    private static void move(Path from, Path to) {
        if (Files.notExists(from)) {
            return;
        }
        try {
            if (Files.notExists(to)) {
                Files.move(from, to);
            } else if (Files.isDirectory(from) && Files.isDirectory(to)) {
                List<Path> inside;
                try (Stream<Path> found = Files.list(from)) {
                    inside = found.toList();
                }
                for (Path path : inside) {
                    move(path, to.resolve(path.getFileName().toString()));
                }
                try (Stream<Path> left = Files.list(from)) {
                    if (left.findAny().isPresent()) {
                        return;
                    }
                }
                Files.delete(from);
            }
        } catch (IOException exception) {
            IgnemAdFerrum.LOGGER.warn("Couldnt move " + from + " to " + to + ": " + exception);
        }
    }
}
