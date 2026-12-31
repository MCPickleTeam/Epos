package net.picklejar.ignemadferrum.common.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

public final class DryRivers {
    private static final double STEP = 12.0;
    private static final int TILE = 64;
    private static final int SLOTS = 1 << 14;
    private static final int FIELDS = 8;
    private static final double BRANCH_LONGEST = 0.4;
    private static final double REACH = 1.7;
    private static final double DRAINAGE = 1600.0;
    private static final double DROP = 6.0;
    private static final double LOOK = 48.0;
    private static final double FAN = 0.2;
    private static final double SHALLOW_HEAD = 0.2;
    private static final int LEAST_STEPS = 6;

    private final Shape shape;
    private final long seed;
    private final Water water;
    private final Cell[] cells = new Cell[SLOTS];
    private final Tile[] tiles = new Tile[SLOTS];
    private final Level[] levels = new Level[SLOTS];

    public DryRivers(Shape shape, long seed, Water water) {
        this.shape = shape;
        this.seed = seed ^ shape.salt() * 0x9E3779B97F4A7C15L;
        this.water = water;
    }

    public double depthAt(int blockX, int blockZ) {
        double[] parts = tile(Math.floorDiv(blockX, TILE), Math.floorDiv(blockZ, TILE)).parts();
        if (parts.length == 0) {
            return 0.0;
        }
        double ragged = GradientNoise.sample(seed ^ 0x51L, blockX / 13.0, blockZ / 13.0) * shape.ragged();
        double deepest = 0.0;
        for (int at = 0; at < parts.length; at += FIELDS) {
            double alongX = parts[at + 2] - parts[at];
            double alongZ = parts[at + 3] - parts[at + 1];
            double length = alongX * alongX + alongZ * alongZ;
            double t = length == 0.0 ? 0.0
                    : Math.clamp(((blockX - parts[at]) * alongX + (blockZ - parts[at + 1]) * alongZ) / length, 0.0, 1.0);
            double half = parts[at + 4] + (parts[at + 5] - parts[at + 4]) * t;
            double offX = blockX - parts[at] - alongX * t;
            double offZ = blockZ - parts[at + 1] - alongZ * t;
            double out = Math.sqrt(offX * offX + offZ * offZ) / half + ragged;
            if (out >= 1.0) {
                continue;
            }
            double wall = Math.min(1.0, (1.0 - out) / (1.0 - shape.floor()));
            double depth = parts[at + 6] + (parts[at + 7] - parts[at + 6]) * t;
            deepest = Math.max(deepest, depth * wall * wall * (3.0 - 2.0 * wall));
        }
        return deepest;
    }

    private Tile tile(int x, int z) {
        int slot = slot(x, z);
        Tile tile = tiles[slot];
        if (tile == null || tile.x() != x || tile.z() != z) {
            tile = new Tile(x, z, parts(x * TILE, z * TILE));
            tiles[slot] = tile;
        }
        return tile;
    }

    private double[] parts(int minX, int minZ) {
        double reach = shape.longest() * REACH + shape.width() * 2.0;
        int fromX = (int) Math.floor((minX - reach) / shape.spacing());
        int toX = (int) Math.floor((minX + TILE + reach) / shape.spacing());
        int fromZ = (int) Math.floor((minZ - reach) / shape.spacing());
        int toZ = (int) Math.floor((minZ + TILE + reach) / shape.spacing());
        List<double[]> near = new ArrayList<>();
        for (int cellX = fromX; cellX <= toX; cellX++) {
            for (int cellZ = fromZ; cellZ <= toZ; cellZ++) {
                for (double[] part : cell(cellX, cellZ).parts()) {
                    double wide = Math.max(part[4], part[5]) * (1.0 + shape.ragged());
                    if (Math.max(part[0], part[2]) + wide >= minX && Math.min(part[0], part[2]) - wide <= minX + TILE
                            && Math.max(part[1], part[3]) + wide >= minZ && Math.min(part[1], part[3]) - wide <= minZ + TILE) {
                        near.add(part);
                    }
                }
            }
        }
        double[] parts = new double[near.size() * FIELDS];
        for (int index = 0; index < near.size(); index++) {
            System.arraycopy(near.get(index), 0, parts, index * FIELDS, FIELDS);
        }
        return parts;
    }

    private Cell cell(int x, int z) {
        int slot = slot(x, z);
        Cell cell = cells[slot];
        if (cell == null || cell.x() != x || cell.z() != z) {
            cell = new Cell(x, z, grow(x, z));
            cells[slot] = cell;
        }
        return cell;
    }

    private List<double[]> grow(int cellX, int cellZ) {
        SplittableRandom random = new SplittableRandom(seed ^ cellX * 0x4F9939F508L ^ cellZ * 0x1EF1565BD5L);
        random.nextLong();
        if (random.nextDouble() >= shape.chance()) {
            return List.of();
        }
        double throughX = (cellX + random.nextDouble()) * shape.spacing();
        double throughZ = (cellZ + random.nextDouble()) * shape.spacing();
        double length = shape.shortest() + (shape.longest() - shape.shortest()) * random.nextDouble();
        double size = 0.75 + random.nextDouble() * 0.25;
        double heading = GradientNoise.sample(seed ^ 0x33L, throughX / DRAINAGE, throughZ / DRAINAGE) * Math.PI * 2.0 + random.nextDouble() - 0.5;
        River river = water.nearest(throughX, throughZ);
        if (river == null || river.distance() >= length * 0.8) {
            river = lowland(throughX, throughZ, (shape.outlet() ? shape.longest() : length) * 0.8);
        }
        if (river == null && shape.outlet()) {
            return List.of();
        }
        if (river != null && shape.outlet()) {
            length = Math.max(length, river.distance() * 1.25);
        }
        boolean mouth = river != null && river.distance() <= length * 0.8 + 1.0E-6;
        double x = throughX;
        double z = throughZ;
        if (mouth) {
            if (river.distance() < 1.0) {
                return List.of();
            }
            heading = Math.atan2(throughZ - river.z(), throughX - river.x()) + random.nextDouble() * 0.8 - 0.4;
            x = river.x();
            z = river.z();
            length += river.half();
        }
        List<double[]> parts = new ArrayList<>();
        walk(parts, random, x, z, heading, length, size, mouth ? river.half() : 0.0, mouth, 0);
        return parts;
    }

    private River lowland(double x, double z, double farthest) {
        int centreX = (int) Math.round(x / LOOK);
        int centreZ = (int) Math.round(z / LOOK);
        double level = level(centreX, centreZ) - DROP;
        int rings = (int) (farthest / LOOK);
        River best = null;
        for (int ring = 1; ring <= rings && best == null; ring++) {
            for (int side = -ring; side <= ring; side++) {
                best = nearer(best, x, z, centreX + side, centreZ - ring, level);
                best = nearer(best, x, z, centreX + side, centreZ + ring, level);
                best = nearer(best, x, z, centreX - ring, centreZ + side, level);
                best = nearer(best, x, z, centreX + ring, centreZ + side, level);
            }
        }
        return best != null && best.distance() <= farthest ? best : null;
    }

    private River nearer(River best, double x, double z, int gridX, int gridZ, double level) {
        double distance = Math.hypot(gridX * LOOK - x, gridZ * LOOK - z);
        return best != null && best.distance() <= distance || level(gridX, gridZ) >= level ? best
                : new River(gridX * LOOK, gridZ * LOOK, distance, 0.0);
    }

    private double level(int gridX, int gridZ) {
        int slot = slot(gridX, gridZ);
        Level known = levels[slot];
        if (known == null || known.x() != gridX || known.z() != gridZ) {
            known = new Level(gridX, gridZ, water.level(gridX * LOOK, gridZ * LOOK));
            levels[slot] = known;
        }
        return known.height();
    }

    private void walk(List<double[]> parts, SplittableRandom random, double x, double z, double heading, double length,
                      double size, double wet, boolean mouth, int order) {
        int steps = (int) (length / STEP);
        if (steps < LEAST_STEPS) {
            return;
        }
        double phase = random.nextDouble() * 1000.0;
        List<double[]> points = new ArrayList<>();
        points.add(new double[]{x, z, heading});
        for (int step = 1; step <= steps; step++) {
            double turn = GradientNoise.sample(seed ^ 0x77L, phase + step * STEP / 70.0, order * 17.0) * shape.winding();
            x += Math.cos(heading + turn) * STEP;
            z += Math.sin(heading + turn) * STEP;
            if (step * STEP > wet + 60.0) {
                River river = water.nearest(x, z);
                if (river != null && river.distance() < river.half() + shape.width()) {
                    break;
                }
            }
            points.add(new double[]{x, z, heading + turn});
        }
        int last = points.size() - 1;
        if (last < LEAST_STEPS) {
            return;
        }
        for (int step = 0; step < last; step++) {
            double[] from = points.get(step);
            double[] to = points.get(step + 1);
            double here = step / (double) last;
            double next = (step + 1) / (double) last;
            parts.add(new double[]{from[0], from[1], to[0], to[1], half(here, size), half(next, size),
                    depth(here, size, mouth || order > 0), depth(next, size, mouth || order > 0)});
        }
        if (order > 1) {
            return;
        }
        int count = (int) Math.round(shape.branches() * (last * STEP / shape.longest()) * (0.6 + random.nextDouble() * 0.8));
        int side = random.nextBoolean() ? 1 : -1;
        for (int branch = 0; branch < count; branch++) {
            double at = 0.15 + 0.7 * (branch + random.nextDouble()) / count;
            double[] from = points.get((int) (at * last));
            if (Math.hypot(from[0] - points.getFirst()[0], from[1] - points.getFirst()[1]) < wet) {
                continue;
            }
            side = -side;
            double away = from[2] + side * (0.7 + random.nextDouble() * 0.6);
            walk(parts, random, from[0], from[1], away, length * (0.2 + random.nextDouble() * (BRANCH_LONGEST - 0.2)) * (1.0 - at * 0.5),
                    size * (1.0 - at * 0.6) * 0.8, 0.0, true, order + 1);
        }
    }

    private double half(double along, double size) {
        return Math.max(2.5, shape.width() * 0.5 * size * (1.0 - 0.7 * along));
    }

    private static double depth(double along, double size, boolean open) {
        double depth = size * (SHALLOW_HEAD + (1.0 - SHALLOW_HEAD) * Math.sqrt(1.0 - along));
        double end = along > 0.94 ? (1.0 - along) / 0.06 : 1.0;
        return depth * end * (open ? 1.0 : Math.min(1.0, along / FAN));
    }

    private static int slot(int x, int z) {
        return (x & 127) << 7 | z & 127;
    }

    public record Shape(long salt, double spacing, double chance, double shortest, double longest, double width, double floor,
                        double branches, double winding, double ragged, boolean outlet) {
        public Shape {
            if (!(spacing >= 64.0) || !(chance >= 0.0 && chance <= 1.0) || !(shortest >= 48.0) || !(longest >= shortest && longest <= 2048.0)
                    || !(width >= 6.0 && width <= 256.0) || !(floor >= 0.0 && floor < 0.95) || !(branches >= 0.0 && branches <= 12.0)
                    || !(winding >= 0.0 && winding <= 3.0) || !(ragged >= 0.0 && ragged <= 0.5)) {
                throw new IllegalArgumentException("Impossible dry river " + spacing + " " + shortest + ".." + longest + " " + width);
            }
        }
    }

    public record River(double x, double z, double distance, double half) {
    }

    @FunctionalInterface
    public interface Water {
        River nearest(double blockX, double blockZ);

        default double level(double blockX, double blockZ) {
            return 0.0;
        }
    }

    private record Cell(int x, int z, List<double[]> parts) {
    }

    private record Level(int x, int z, double height) {
    }

    private record Tile(int x, int z, double[] parts) {
    }
}
