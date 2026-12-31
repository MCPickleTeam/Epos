package net.picklejar.ignemadferrum.common.map;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

public final class Islets {
    public static final double NONE = -1.0E6;
    private static final double CHANNEL = 0.8;
    private static final double LONGEST = 0.85;
    private static final double TAPER = 0.6;
    private static final int KEPT = 4096;
    private static final int LOOKS = 4;
    private static final double ASIDE = 1.5;
    private static final double STRAIGHT = 0.7;
    private static final double BENDS = 0.6;

    public record Style(double spacing, double chance, double from, double narrowest, double widest, double shortest, double longest, double aside) {
        public Style {
            if (spacing < 32 || chance < 0 || chance > 1 || narrowest <= 0 || widest < narrowest || widest >= 1 || shortest <= 0 || longest < shortest
                    || aside < 0 || aside > 1) {
                throw new IllegalArgumentException("An island needs a spacing of 32 or more, a chance, a width below the river's and a length");
            }
        }

        Style enlarged(int times) {
            return new Style(spacing * times, chance, from * times, narrowest, widest, shortest, longest, aside);
        }
    }

    record Islet(double x, double z, double alongX, double alongZ, double half, double wide, double offset) {
        double inside(double atX, double atZ, RiverNetwork.Near near, double scale) {
            double along = Math.abs((atX - x) * alongX + (atZ - z) * alongZ);
            double across = Math.abs((near.awayZ() * alongX - near.awayX() * alongZ) * scale - offset);
            if (Math.hypot(near.x() * scale - x, near.z() * scale - z) > half * 2 + wide) {
                return NONE;
            }
            return along >= half ? -Math.hypot(along - half, across)
                    : Math.min(half - along, wide * Math.pow(1 - along * along / (half * half), TAPER) - across);
        }
    }

    private record Cell(int style, long x, long z) {
    }

    private final RiverNetwork rivers;
    private final MapDescriptor.Rivers look;
    private final double scale;
    private final long seed;
    private final Map<Cell, Optional<Islet>> known = new ConcurrentHashMap<>();

    public Islets(RiverNetwork rivers, MapDescriptor.Rivers look, double scale, long seed) {
        this.rivers = rivers;
        this.look = look;
        this.scale = scale;
        this.seed = seed;
    }

    public double inside(double pixelX, double pixelZ, RiverNetwork.Near near) {
        double x = pixelX * scale;
        double z = pixelZ * scale;
        double best = NONE;
        List<Style> styles = look.islands();
        for (int style = 0; style < styles.size(); style++) {
            double spacing = styles.get(style).spacing();
            long cellX = (long) Math.floor(x / spacing);
            long cellZ = (long) Math.floor(z / spacing);
            for (int side = 0; side < 9; side++) {
                Optional<Islet> islet = islet(new Cell(style, cellX + side % 3 - 1, cellZ + side / 3 - 1), styles.get(style));
                if (islet.isPresent()) {
                    best = Math.max(best, islet.get().inside(x, z, near, scale));
                }
            }
        }
        return best;
    }

    private Optional<Islet> islet(Cell cell, Style style) {
        Optional<Islet> found = known.get(cell);
        if (found == null) {
            found = find(cell, style);
            if (known.size() > KEPT) {
                known.clear();
            }
            known.put(cell, found);
        }
        return found;
    }

    private Optional<Islet> find(Cell cell, Style style) {
        SplittableRandom random = new SplittableRandom(seed ^ cell.x() * 0x9E3779B97F4A7C15L ^ cell.z() * 0xC2B2AE3D27D4EB4FL ^ cell.style() * 0x165667B19E3779F9L);
        random.nextLong();
        if (random.nextDouble() >= style.chance()) {
            return Optional.empty();
        }
        RiverNetwork.Near near = rivers.nearest((cell.x() + random.nextDouble()) * style.spacing() / scale, (cell.z() + random.nextDouble()) * style.spacing() / scale);
        if (near == null) {
            return Optional.empty();
        }
        double x = near.x() * scale;
        double z = near.z() * scale;
        double river = look.width(near.breadth());
        if (river < style.from() || Math.floor(x / style.spacing()) != cell.x() || Math.floor(z / style.spacing()) != cell.z()) {
            return Optional.empty();
        }
        double wide = river * 0.5 * between(random, style.narrowest(), style.widest());
        double half = Math.min(style.spacing() * LONGEST, river * 0.5 * between(random, style.shortest(), style.longest()));
        double offset = between(random, -1, 1) * style.aside() * Math.max(0, river * 0.5 * CHANNEL - wide);
        return alone(near, x, z, half, river) ? Optional.of(new Islet(x, z, near.alongX(), near.alongZ(), half, wide, offset)) : Optional.empty();
    }

    private boolean alone(RiverNetwork.Near middle, double x, double z, double half, double river) {
        for (int part = -LOOKS; part <= LOOKS; part++) {
            double along = (half + river) * part / LOOKS;
            for (int side = -1; side <= 1; side++) {
                double across = river * ASIDE * side;
                RiverNetwork.Near near = rivers.nearest((x + middle.alongX() * along - middle.alongZ() * across) / scale,
                        (z + middle.alongZ() * along + middle.alongX() * across) / scale);
                if (near == null || Math.abs(near.alongX() * middle.alongX() + near.alongZ() * middle.alongZ()) < STRAIGHT
                        || Math.abs(near.distance() * scale - Math.abs(across)) > river * BENDS) {
                    return false;
                }
            }
        }
        return true;
    }

    private static double between(SplittableRandom random, double least, double most) {
        return least + (most - least) * random.nextDouble();
    }
}
